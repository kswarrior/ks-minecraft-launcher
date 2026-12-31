#include <jni.h>
#include <android/log.h>

#include <atomic>
#include <cerrno>
#include <cstdint>
#include <cstring>
#include <memory>
#include <mutex>
#include <vector>

#include <link.h>
#include <sys/mman.h>
#include <unistd.h>

namespace {

constexpr const char* kTag = "KsFullbright";
constexpr int kMaxSegments = 16;
constexpr int kBuilderCount = 3;
constexpr int kLightFunctionIndex = 5;

// Layout used by Minecraft Bedrock's light texture image builders.
struct BaseLightData {
    float mSunriseColor[4];
    float mGamma;
    float mSkyDarken;
    int mDimensionType;
    float mDarkenWorldAmount;
    float mPreviousDarkenWorldAmount;
    bool mNightvisionActive;
    float mNightvisionScale;
    bool mUnderwaterVision;
    float mUnderwaterScale;
    int mSkyFlashTime;
    float mDarknessFactor;
    float mDarknessFactorPreviousFrame;
};

using LightResult = std::unique_ptr<BaseLightData>;
using LightFn = LightResult (*)(void*, void*, const BaseLightData&);

struct Segment {
    uintptr_t start;
    uintptr_t end;
    uint32_t flags;
};

struct ModuleInfo {
    uintptr_t base = 0;
    Segment segments[kMaxSegments];
    int segment_count = 0;
};

const char* const kBuilderNames[kBuilderCount] = {
        "33OverworldLightTextureImageBuilder",
        "30NetherLightTextureImageBuilder",
        "30TheEndLightTextureImageBuilder",
};

std::atomic<bool> g_enabled{false};
std::atomic<int> g_hook_count{0};
LightFn g_originals[kBuilderCount] = {nullptr, nullptr, nullptr};
bool g_installed[kBuilderCount] = {false, false, false};
bool g_scan_complete = false;
std::mutex g_mutex;

int find_minecraft_module(struct dl_phdr_info* info, size_t, void* data) {
    if (info == nullptr || info->dlpi_name == nullptr
            || std::strstr(info->dlpi_name, "libminecraftpe.so") == nullptr) {
        return 0;
    }
    auto* module = static_cast<ModuleInfo*>(data);
    module->base = static_cast<uintptr_t>(info->dlpi_addr);
    module->segment_count = 0;
    for (int i = 0; i < info->dlpi_phnum && module->segment_count < kMaxSegments; ++i) {
        const ElfW(Phdr)& program = info->dlpi_phdr[i];
        if (program.p_type != PT_LOAD || program.p_memsz == 0
                || (program.p_flags & PF_R) == 0) {
            continue;
        }
        const uintptr_t start = module->base + static_cast<uintptr_t>(program.p_vaddr);
        const uintptr_t end = start + static_cast<uintptr_t>(program.p_memsz);
        if (end <= start) {
            continue;
        }
        module->segments[module->segment_count++] = Segment{
                start, end, program.p_flags,
        };
    }
    return 1;
}

bool load_minecraft_module(ModuleInfo* module) {
    *module = ModuleInfo{};
    dl_iterate_phdr(find_minecraft_module, module);
    return module->base != 0 && module->segment_count > 0;
}

bool is_executable_address(const ModuleInfo& module, uintptr_t address) {
    for (int i = 0; i < module.segment_count; ++i) {
        const Segment& segment = module.segments[i];
        if ((segment.flags & PF_X) != 0
                && address >= segment.start && address < segment.end) {
            return true;
        }
    }
    return false;
}

uintptr_t find_bytes(const ModuleInfo& module, const char* pattern, size_t length,
        bool writable_segments) {
    for (int i = 0; i < module.segment_count; ++i) {
        const Segment& segment = module.segments[i];
        const bool writable = (segment.flags & PF_W) != 0;
        if (writable != writable_segments) {
            continue;
        }
        const uintptr_t size = segment.end - segment.start;
        if (size < length) {
            continue;
        }
        const auto* bytes = reinterpret_cast<const unsigned char*>(segment.start);
        const uintptr_t last = size - length;
        for (uintptr_t offset = 0; offset <= last; ++offset) {
            if (bytes[offset] == static_cast<unsigned char>(pattern[0])
                    && std::memcmp(bytes + offset, pattern, length) == 0) {
                return segment.start + offset;
            }
        }
    }
    return 0;
}

std::vector<uintptr_t> find_pointers(const ModuleInfo& module, uintptr_t target,
        size_t max_results) {
    std::vector<uintptr_t> results;
    for (int i = 0; i < module.segment_count && results.size() < max_results; ++i) {
        const Segment& segment = module.segments[i];
        if ((segment.flags & PF_W) == 0) {
            continue;
        }
        uintptr_t address = (segment.start + sizeof(void*) - 1) & ~(sizeof(void*) - 1);
        const uintptr_t end = segment.end & ~(sizeof(void*) - 1);
        for (; address + sizeof(void*) <= end && results.size() < max_results;
                address += sizeof(void*)) {
            const uintptr_t value =
                    *reinterpret_cast<volatile uintptr_t*>(address);
            if (value == target) {
                results.push_back(address);
            }
        }
    }
    return results;
}

template <int Slot>
LightResult light_hook(void* self, void* client, const BaseLightData& current_data);

LightResult run_light_hook(int slot, void* self, void* client,
        const BaseLightData& current_data) {
    LightFn original = g_originals[slot];
    if (original == nullptr) {
        return nullptr;
    }
    LightResult result = original(self, client, current_data);
    if (result && g_enabled.load(std::memory_order_relaxed)) {
        result->mNightvisionActive = true;
        result->mNightvisionScale = 1.0f;
    }
    return result;
}

template <int Slot>
LightResult light_hook(void* self, void* client, const BaseLightData& current_data) {
    return run_light_hook(Slot, self, client, current_data);
}

uintptr_t hook_address_for_slot(int slot) {
    switch (slot) {
        case 0:
            return reinterpret_cast<uintptr_t>(&light_hook<0>);
        case 1:
            return reinterpret_cast<uintptr_t>(&light_hook<1>);
        case 2:
            return reinterpret_cast<uintptr_t>(&light_hook<2>);
        default:
            return 0;
    }
}

bool patch_vtable_slot(uintptr_t slot_address, int builder_index) {
    const uintptr_t new_value = hook_address_for_slot(builder_index);
    if (new_value == 0) {
        return false;
    }
    const uintptr_t original =
            *reinterpret_cast<volatile uintptr_t*>(slot_address);
    if (original == 0 || original == new_value) {
        return false;
    }
    const long page_size = sysconf(_SC_PAGESIZE);
    if (page_size <= 0) {
        return false;
    }
    const uintptr_t page_mask = static_cast<uintptr_t>(page_size) - 1;
    const uintptr_t page_start = slot_address & ~page_mask;
    const uintptr_t page_end =
            (slot_address + sizeof(void*) + page_mask) & ~page_mask;
    if (mprotect(reinterpret_cast<void*>(page_start), page_end - page_start,
            PROT_READ | PROT_WRITE) != 0) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "mprotect failed for vtable slot: %s", std::strerror(errno));
        return false;
    }
    g_originals[builder_index] = reinterpret_cast<LightFn>(original);
    __atomic_store_n(reinterpret_cast<uintptr_t*>(slot_address), new_value,
            __ATOMIC_RELEASE);
    __builtin___clear_cache(reinterpret_cast<char*>(slot_address),
            reinterpret_cast<char*>(slot_address) + sizeof(void*));
    mprotect(reinterpret_cast<void*>(page_start), page_end - page_start, PROT_READ);
    return true;
}

bool hook_builder(const ModuleInfo& module, const char* type_name, int builder_index) {
    const size_t name_length = std::strlen(type_name) + 1;
    uintptr_t name_address = find_bytes(module, type_name, name_length, false);
    if (name_address == 0) {
        name_address = find_bytes(module, type_name, name_length, true);
    }
    if (name_address == 0) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "Type name not found: %s", type_name);
        return false;
    }

    const std::vector<uintptr_t> typeinfo_name_fields =
            find_pointers(module, name_address, 8);
    for (uintptr_t name_field : typeinfo_name_fields) {
        if (name_field < sizeof(void*)) {
            continue;
        }
        const uintptr_t typeinfo_address = name_field - sizeof(void*);
        const std::vector<uintptr_t> vtable_typeinfo_fields =
                find_pointers(module, typeinfo_address, 8);
        for (uintptr_t vtable_typeinfo_field : vtable_typeinfo_fields) {
            const uintptr_t offset_to_top =
                    *reinterpret_cast<volatile uintptr_t*>(
                            vtable_typeinfo_field - sizeof(void*));
            if (offset_to_top != 0) {
                continue;
            }
            const uintptr_t first_virtual =
                    vtable_typeinfo_field + sizeof(void*);
            const uintptr_t slot_address = first_virtual
                    + static_cast<uintptr_t>(kLightFunctionIndex) * sizeof(void*);
            const uintptr_t current =
                    *reinterpret_cast<volatile uintptr_t*>(slot_address);
            if (!is_executable_address(module, current)) {
                continue;
            }
            if (patch_vtable_slot(slot_address, builder_index)) {
                __android_log_print(ANDROID_LOG_INFO, kTag,
                        "Hooked %s at vtable slot %p", type_name,
                        reinterpret_cast<void*>(slot_address));
                return true;
            }
        }
    }
    __android_log_print(ANDROID_LOG_WARN, kTag,
            "Could not find vtable for %s", type_name);
    return false;
}

int ensure_hooks_installed() {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_scan_complete) {
        g_scan_complete = true;
        ModuleInfo module;
        if (!load_minecraft_module(&module)) {
            __android_log_print(ANDROID_LOG_WARN, kTag,
                    "libminecraftpe.so is not loaded");
        } else {
            int hooked = 0;
            for (int i = 0; i < kBuilderCount; ++i) {
                if (hook_builder(module, kBuilderNames[i], i)) {
                    g_installed[i] = true;
                    hooked++;
                }
            }
            g_hook_count.store(hooked, std::memory_order_release);
            __android_log_print(ANDROID_LOG_INFO, kTag,
                    "Installed %d/%d light builder hooks", hooked, kBuilderCount);
        }
    }
    return g_hook_count.load(std::memory_order_acquire);
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL
Java_com_ks_android_minecrft_launcher_GameHostActivity_nativeSetFullbright(
        JNIEnv*, jobject, jboolean enabled) {
    const bool enable = enabled == JNI_TRUE;
    int hooks = g_hook_count.load(std::memory_order_acquire);
    if (enable || hooks == 0) {
        hooks = ensure_hooks_installed();
    }
    if (enable && hooks <= 0) {
        g_enabled.store(false, std::memory_order_release);
        return 0;
    }
    g_enabled.store(enable && hooks > 0, std::memory_order_release);
    return hooks;
}
