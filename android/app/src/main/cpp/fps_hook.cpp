#include <jni.h>
#include <android/log.h>

#include <atomic>
#include <cerrno>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <vector>

#include <dlfcn.h>
#include <elf.h>
#include <link.h>
#include <sys/mman.h>
#include <unistd.h>

namespace {

constexpr const char* kTag = "KsFpsHook";

using SwapFn = int (*)(void*, void*);
using SwapDamageFn = int (*)(void*, void*, int*, int);

std::atomic<uint64_t> g_frame_count{0};
std::mutex g_mutex;
bool g_installed = false;
int g_patched_slots = 0;
SwapFn g_original_swap = nullptr;
SwapDamageFn g_original_swap_damage_khr = nullptr;
SwapDamageFn g_original_swap_damage_ext = nullptr;
std::vector<uintptr_t> g_patched_slots_addresses;

int swap_hook(void* display, void* surface) {
    SwapFn original = g_original_swap;
    if (original == nullptr) {
        return 0;
    }
    const int result = original(display, surface);
    if (result != 0) {
        g_frame_count.fetch_add(1, std::memory_order_relaxed);
    }
    return result;
}

int swap_damage_khr_hook(void* display, void* surface, int* rects,
        int num_rects) {
    SwapDamageFn original = g_original_swap_damage_khr;
    if (original == nullptr) {
        return 0;
    }
    const int result = original(display, surface, rects, num_rects);
    if (result != 0) {
        g_frame_count.fetch_add(1, std::memory_order_relaxed);
    }
    return result;
}

int swap_damage_ext_hook(void* display, void* surface, int* rects,
        int num_rects) {
    SwapDamageFn original = g_original_swap_damage_ext;
    if (original == nullptr) {
        return 0;
    }
    const int result = original(display, surface, rects, num_rects);
    if (result != 0) {
        g_frame_count.fetch_add(1, std::memory_order_relaxed);
    }
    return result;
}

uintptr_t resolve_dynamic_pointer(uintptr_t base, uintptr_t value) {
    if (value == 0) {
        return 0;
    }
    // Android bionic keeps DT_* pointers relative to the load bias in the
    // mapped dynamic section, while other linkers may relocate them. Handle
    // both forms so the hook also works on emulators with alternate linkers.
    return value >= base ? value : base + value;
}

int protection_for_address(const dl_phdr_info* info, uintptr_t address) {
    for (int i = 0; i < info->dlpi_phnum; ++i) {
        const ElfW(Phdr)& program = info->dlpi_phdr[i];
        if (program.p_type != PT_LOAD || program.p_memsz == 0) {
            continue;
        }
        const uintptr_t start = info->dlpi_addr
                + static_cast<uintptr_t>(program.p_vaddr);
        const uintptr_t end = start + static_cast<uintptr_t>(program.p_memsz);
        if (address < start || address >= end) {
            continue;
        }
        int protection = 0;
        if ((program.p_flags & PF_R) != 0) {
            protection |= PROT_READ;
        }
        if ((program.p_flags & PF_W) != 0) {
            protection |= PROT_WRITE;
        }
        if ((program.p_flags & PF_X) != 0) {
            protection |= PROT_EXEC;
        }
        return protection;
    }
    return PROT_READ | PROT_WRITE;
}

bool patch_got_pointer(const dl_phdr_info* info, uintptr_t address,
        uintptr_t new_value, uintptr_t* original_value) {
    *original_value = *reinterpret_cast<volatile uintptr_t*>(address);
    if (*original_value == 0 || *original_value == new_value) {
        return false;
    }
    const long page_size = sysconf(_SC_PAGESIZE);
    if (page_size <= 0) {
        return false;
    }
    const uintptr_t page_mask = static_cast<uintptr_t>(page_size) - 1;
    const uintptr_t page_start = address & ~page_mask;
    const uintptr_t page_end = (address + sizeof(uintptr_t) + page_mask)
            & ~page_mask;
    const int original_protection = protection_for_address(info, address);
    if (mprotect(reinterpret_cast<void*>(page_start), page_end - page_start,
            PROT_READ | PROT_WRITE) != 0) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "mprotect GOT page failed: %s", std::strerror(errno));
        return false;
    }
    __atomic_store_n(reinterpret_cast<uintptr_t*>(address), new_value,
            __ATOMIC_RELEASE);
    __builtin___clear_cache(reinterpret_cast<char*>(address),
            reinterpret_cast<char*>(address) + sizeof(uintptr_t));
    mprotect(reinterpret_cast<void*>(page_start), page_end - page_start,
            original_protection);
    return true;
}

bool was_patched(uintptr_t address) {
    for (uintptr_t existing : g_patched_slots_addresses) {
        if (existing == address) {
            return true;
        }
    }
    return false;
}

void process_relocations(uintptr_t base, uintptr_t table, size_t byte_size,
        size_t entry_size, uintptr_t symtab, const char* strtab,
        const dl_phdr_info* info) {
    if (table == 0 || byte_size == 0 || symtab == 0 || strtab == nullptr) {
        return;
    }
    if (entry_size == 0) {
        entry_size = sizeof(ElfW(Rela));
    }
    const size_t count = byte_size / entry_size;
    const auto* symbols = reinterpret_cast<const ElfW(Sym)*>(symtab);
    for (size_t i = 0; i < count; ++i) {
        const auto* relocation =
                reinterpret_cast<const ElfW(Rela)*>(table + i * entry_size);
#if defined(__aarch64__)
        const unsigned type = static_cast<unsigned>(
                ELF64_R_TYPE(relocation->r_info));
        if (type != R_AARCH64_JUMP_SLOT && type != R_AARCH64_GLOB_DAT) {
            continue;
        }
#else
        continue;
#endif
        const size_t symbol_index = static_cast<size_t>(
                ELF64_R_SYM(relocation->r_info));
        if (symbol_index == 0) {
            continue;
        }
        const char* name = strtab + symbols[symbol_index].st_name;
        uintptr_t hook_address = 0;
        if (std::strcmp(name, "eglSwapBuffers") == 0) {
            hook_address = reinterpret_cast<uintptr_t>(&swap_hook);
        } else if (std::strcmp(name, "eglSwapBuffersWithDamageKHR") == 0) {
            hook_address = reinterpret_cast<uintptr_t>(&swap_damage_khr_hook);
        } else if (std::strcmp(name, "eglSwapBuffersWithDamageEXT") == 0) {
            hook_address = reinterpret_cast<uintptr_t>(&swap_damage_ext_hook);
        } else {
            continue;
        }
        const uintptr_t got_address = base
                + static_cast<uintptr_t>(relocation->r_offset);
        if (was_patched(got_address)) {
            continue;
        }
        uintptr_t original_value = 0;
        if (!patch_got_pointer(info, got_address, hook_address,
                &original_value)) {
            continue;
        }
        if (hook_address == reinterpret_cast<uintptr_t>(&swap_hook)) {
            if (g_original_swap == nullptr) {
                g_original_swap = reinterpret_cast<SwapFn>(original_value);
            }
        } else if (hook_address
                == reinterpret_cast<uintptr_t>(&swap_damage_khr_hook)) {
            if (g_original_swap_damage_khr == nullptr) {
                g_original_swap_damage_khr =
                        reinterpret_cast<SwapDamageFn>(original_value);
            }
        } else if (hook_address
                == reinterpret_cast<uintptr_t>(&swap_damage_ext_hook)) {
            if (g_original_swap_damage_ext == nullptr) {
                g_original_swap_damage_ext =
                        reinterpret_cast<SwapDamageFn>(original_value);
            }
        }
        g_patched_slots_addresses.push_back(got_address);
        g_patched_slots++;
        __android_log_print(ANDROID_LOG_INFO, kTag,
                "Hooked %s GOT slot at %p (original=%p)", name,
                reinterpret_cast<void*>(got_address),
                reinterpret_cast<void*>(original_value));
    }
}

int patch_module(struct dl_phdr_info* info, size_t, void*) {
    if (info == nullptr || info->dlpi_name == nullptr
            || std::strstr(info->dlpi_name, "libminecraftpe.so") == nullptr) {
        return 0;
    }
    const uintptr_t base = static_cast<uintptr_t>(info->dlpi_addr);
    uintptr_t dynamic_address = 0;
    size_t dynamic_size = 0;
    for (int i = 0; i < info->dlpi_phnum; ++i) {
        const ElfW(Phdr)& program = info->dlpi_phdr[i];
        if (program.p_type == PT_DYNAMIC) {
            dynamic_address = base + static_cast<uintptr_t>(program.p_vaddr);
            dynamic_size = static_cast<size_t>(program.p_memsz);
            break;
        }
    }
    if (dynamic_address == 0) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "libminecraftpe.so has no PT_DYNAMIC segment");
        return 0;
    }
    uintptr_t symtab = 0;
    uintptr_t strtab = 0;
    uintptr_t jmprel = 0;
    size_t pltrel_size = 0;
    size_t pltrel_entry_size = sizeof(ElfW(Rela));
    uintptr_t rela = 0;
    size_t rela_size = 0;
    size_t rela_entry_size = sizeof(ElfW(Rela));
    size_t syment = sizeof(ElfW(Sym));
    const size_t max_entries = dynamic_size / sizeof(ElfW(Dyn)) + 1;
    const auto* dynamic = reinterpret_cast<const ElfW(Dyn)*>(dynamic_address);
    for (size_t i = 0; i < max_entries; ++i) {
        const ElfW(Dyn)& entry = dynamic[i];
        if (entry.d_tag == DT_NULL) {
            break;
        }
        switch (entry.d_tag) {
            case DT_SYMTAB:
                symtab = resolve_dynamic_pointer(base, entry.d_un.d_ptr);
                break;
            case DT_STRTAB:
                strtab = resolve_dynamic_pointer(base, entry.d_un.d_ptr);
                break;
            case DT_SYMENT:
                syment = static_cast<size_t>(entry.d_un.d_val);
                break;
            case DT_JMPREL:
                jmprel = resolve_dynamic_pointer(base, entry.d_un.d_ptr);
                break;
            case DT_PLTRELSZ:
                pltrel_size = static_cast<size_t>(entry.d_un.d_val);
                break;
            case DT_PLTREL:
                if (entry.d_un.d_val == DT_REL) {
                    pltrel_entry_size = sizeof(ElfW(Rel));
                } else {
                    pltrel_entry_size = sizeof(ElfW(Rela));
                }
                break;
            case DT_RELA:
                rela = resolve_dynamic_pointer(base, entry.d_un.d_ptr);
                break;
            case DT_RELASZ:
                rela_size = static_cast<size_t>(entry.d_un.d_val);
                break;
            case DT_RELAENT:
                rela_entry_size = static_cast<size_t>(entry.d_un.d_val);
                break;
            default:
                break;
        }
    }
    if (strtab == 0 || symtab == 0) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "libminecraftpe.so has no dynamic symbol table");
        return 0;
    }
    const char* strings = reinterpret_cast<const char*>(strtab);
    process_relocations(base, jmprel, pltrel_size, pltrel_entry_size,
            symtab, strings, info);
    process_relocations(base, rela, rela_size, rela_entry_size,
            symtab, strings, info);
    (void) syment;
    return 1;
}

struct ScanContext {
    uintptr_t swap_address = 0;
    uintptr_t damage_khr_address = 0;
    uintptr_t damage_ext_address = 0;
};

void patch_matching_pointers(const dl_phdr_info* info, uintptr_t segment_start,
        uintptr_t segment_end, uintptr_t target, uintptr_t hook_address,
        const char* symbol_name) {
    if (target == 0 || hook_address == 0 || segment_end <= segment_start) {
        return;
    }
    uintptr_t address = (segment_start + sizeof(uintptr_t) - 1)
            & ~(sizeof(uintptr_t) - 1);
    const uintptr_t end = segment_end & ~(sizeof(uintptr_t) - 1);
    for (; address + sizeof(uintptr_t) <= end; address += sizeof(uintptr_t)) {
        const uintptr_t value = *reinterpret_cast<volatile uintptr_t*>(address);
        if (value != target || was_patched(address)) {
            continue;
        }
        uintptr_t original_value = 0;
        if (!patch_got_pointer(info, address, hook_address, &original_value)) {
            continue;
        }
        if (hook_address == reinterpret_cast<uintptr_t>(&swap_hook)) {
            if (g_original_swap == nullptr) {
                g_original_swap = reinterpret_cast<SwapFn>(original_value);
            }
        } else if (hook_address
                == reinterpret_cast<uintptr_t>(&swap_damage_khr_hook)) {
            if (g_original_swap_damage_khr == nullptr) {
                g_original_swap_damage_khr =
                        reinterpret_cast<SwapDamageFn>(original_value);
            }
        } else if (hook_address
                == reinterpret_cast<uintptr_t>(&swap_damage_ext_hook)) {
            if (g_original_swap_damage_ext == nullptr) {
                g_original_swap_damage_ext =
                        reinterpret_cast<SwapDamageFn>(original_value);
            }
        }
        g_patched_slots_addresses.push_back(address);
        g_patched_slots++;
        __android_log_print(ANDROID_LOG_INFO, kTag,
                "Scanned and hooked %s reference at %p", symbol_name,
                reinterpret_cast<void*>(address));
    }
}

int patch_module_by_scan(struct dl_phdr_info* info, size_t, void* data) {
    if (info == nullptr || info->dlpi_name == nullptr
            || std::strstr(info->dlpi_name, "libminecraftpe.so") == nullptr) {
        return 0;
    }
    const auto* context = static_cast<const ScanContext*>(data);
    const uintptr_t base = static_cast<uintptr_t>(info->dlpi_addr);
    for (int i = 0; i < info->dlpi_phnum; ++i) {
        const ElfW(Phdr)& program = info->dlpi_phdr[i];
        if (program.p_type != PT_LOAD || program.p_memsz == 0
                || (program.p_flags & PF_W) == 0
                || (program.p_flags & PF_R) == 0) {
            continue;
        }
        const uintptr_t start = base + static_cast<uintptr_t>(program.p_vaddr);
        const uintptr_t end = start + static_cast<uintptr_t>(program.p_memsz);
        patch_matching_pointers(info, start, end, context->swap_address,
                reinterpret_cast<uintptr_t>(&swap_hook), "eglSwapBuffers");
        patch_matching_pointers(info, start, end,
                context->damage_khr_address,
                reinterpret_cast<uintptr_t>(&swap_damage_khr_hook),
                "eglSwapBuffersWithDamageKHR");
        patch_matching_pointers(info, start, end,
                context->damage_ext_address,
                reinterpret_cast<uintptr_t>(&swap_damage_ext_hook),
                "eglSwapBuffersWithDamageEXT");
    }
    return 0;
}

void scan_for_swap_pointers() {
    void* egl = dlopen("libEGL.so", RTLD_NOW);
    if (egl == nullptr) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "Unable to open libEGL.so for FPS scan: %s", dlerror());
        return;
    }
    ScanContext context;
    context.swap_address = reinterpret_cast<uintptr_t>(
            dlsym(egl, "eglSwapBuffers"));
    context.damage_khr_address = reinterpret_cast<uintptr_t>(
            dlsym(egl, "eglSwapBuffersWithDamageKHR"));
    context.damage_ext_address = reinterpret_cast<uintptr_t>(
            dlsym(egl, "eglSwapBuffersWithDamageEXT"));
    dl_iterate_phdr(patch_module_by_scan, &context);
    dlclose(egl);
}

void ensure_hooks_installed_locked() {
    if (g_installed) {
        return;
    }
    if (g_patched_slots == 0) {
        dl_iterate_phdr(patch_module, nullptr);
    }
    if (g_patched_slots == 0) {
        scan_for_swap_pointers();
    }
    if (g_patched_slots > 0) {
        g_installed = true;
        __android_log_print(ANDROID_LOG_INFO, kTag,
                "Installed FPS hook on %d GOT slot(s)", g_patched_slots);
    } else {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "No eglSwapBuffers GOT slots hooked in libminecraftpe.so");
    }
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL
Java_com_ks_android_minecrft_launcher_GameHostActivity_nativeInstallFpsHook(
        JNIEnv*, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    ensure_hooks_installed_locked();
    return g_patched_slots;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_ks_android_minecrft_launcher_GameHostActivity_nativeGetFrameCount(
        JNIEnv*, jobject) {
    return static_cast<jlong>(
            g_frame_count.load(std::memory_order_relaxed));
}
