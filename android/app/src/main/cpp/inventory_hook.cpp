#include <jni.h>
#include <android/log.h>

#include <atomic>
#include <cerrno>
#include <cstdint>
#include <cstring>
#include <fcntl.h>
#include <mutex>
#include <string>
#include <vector>

#include <dlfcn.h>
#include <elf.h>
#include <link.h>
#include <sys/mman.h>
#include <unistd.h>

namespace {

constexpr const char* kTag = "KsInventoryHook";
constexpr int kMaxSegments = 16;

// Layouts verified by BedrockTools against Minecraft Bedrock 1.26.60/1.26.70.
constexpr std::size_t kPlayerInventory = 0x5A8;
constexpr std::size_t kPlayerInventorySelectedSlot = 0x10;
constexpr std::size_t kPlayerInventoryContainer = 0xB8;
constexpr std::size_t kFillingContainerItems = 0x140;
constexpr std::size_t kItemStackSize = 0x98;
constexpr std::size_t kItemStackItemCounter = 0x08;
constexpr std::size_t kItemStackCount = 0x22;
constexpr std::size_t kItemStackValid = 0x23;
constexpr std::size_t kItemGetDescriptionIdVtableIndex = 5;
constexpr std::size_t kClientInstanceGetLocalPlayerVtableIndex = 31;
constexpr std::size_t kMaxContainerSlots = 64;
constexpr std::size_t kPlayerInventorySlots = 36;

constexpr const char* kClientInstanceUpdateSignature =
        "? ? ? FC ? ? ? A9 ? ? ? A9 ? ? ? A9 ? ? ? A9 ? ? ? A9 ? ? ? A9 "
        "? ? ? 91 ? ? ? D1 59 D0 3B D5 ? ? ? 52 F5 03 02 2A";

constexpr const char* kClientInstanceGetLocalPlayerSignature =
        "? ? ? D1 ? ? ? A9 ? ? ? F9 ? ? ? 91 53 D0 3B D5 E8 03 00 AA "
        "? ? ? 91 ? ? ? F9 ? ? ? 91 ? ? ? F8 ? ? ? ? ? ? ? 91 ? ? ? ? "
        "? ? ? 36 ? ? ? 91 ? ? ? 52 ? ? ? ? ? ? ? ? E0 03 1F AA ? ? ? F9 "
        "? ? ? F8 1F 01 09 EB ? ? ? 54 ? ? ? A9 ? ? ? F9 ? ? ? 91 C0 03 5F D6 "
        "? ? ? ? C0 03 5F D6 C0 03 5F D6 ? ? ? A9 ? ? ? F9";

struct Segment {
    uintptr_t start;
    uintptr_t end;
    uint32_t flags;
};

struct ModuleInfo {
    uintptr_t base = 0;
    Segment segments[kMaxSegments];
    int count = 0;
};

struct PatternByte {
    uint8_t value;
    bool wildcard;
};

using ClientInstanceUpdateFn = void* (*)(void*, bool);
using ClientGetLocalPlayerFn = void* (*)(void*);
using ItemGetDescriptionIdFn = const std::string& (*)(void*);

std::mutex g_mutex;
std::atomic<bool> g_install_attempted{false};
std::atomic<bool> g_installed{false};
std::atomic<void*> g_client_instance{nullptr};
std::atomic<void*> g_local_player{nullptr};
ClientInstanceUpdateFn g_client_update_original = nullptr;
ClientGetLocalPlayerFn g_get_local_player = nullptr;
uintptr_t g_get_local_player_signature = 0;
void* g_trampoline = nullptr;
ModuleInfo g_module;
std::atomic<int> g_mem_fd{-1};

bool safe_read(uintptr_t address, void* out, std::size_t size) {
    if (address < 0x10000u || size == 0 || out == nullptr) {
        return false;
    }
    int fd = g_mem_fd.load(std::memory_order_acquire);
    if (fd < 0) {
        const int opened = open("/proc/self/mem", O_RDONLY | O_CLOEXEC);
        if (opened >= 0) {
            int expected = -1;
            if (g_mem_fd.compare_exchange_strong(expected, opened,
                    std::memory_order_acq_rel)) {
                fd = opened;
            } else {
                close(opened);
                fd = expected;
            }
        }
    }
    if (fd >= 0) {
        ssize_t result;
        do {
            result = pread64(fd, out, size, static_cast<off_t>(address));
        } while (result < 0 && errno == EINTR);
        return result == static_cast<ssize_t>(size);
    }
    std::memcpy(out, reinterpret_cast<const void*>(address), size);
    return true;
}

template <class T>
bool safe_field(uintptr_t object, std::size_t offset, T& out) {
    if (object < 0x10000u) {
        return false;
    }
    return safe_read(object + offset, &out, sizeof(T));
}

int read_module(struct dl_phdr_info* info, size_t, void* data) {
    if (info == nullptr || info->dlpi_name == nullptr
            || std::strstr(info->dlpi_name, "libminecraftpe.so") == nullptr) {
        return 0;
    }
    auto* module = static_cast<ModuleInfo*>(data);
    module->base = static_cast<uintptr_t>(info->dlpi_addr);
    module->count = 0;
    for (int i = 0; i < info->dlpi_phnum && module->count < kMaxSegments; ++i) {
        const ElfW(Phdr)& program = info->dlpi_phdr[i];
        if (program.p_type != PT_LOAD || program.p_memsz == 0
                || (program.p_flags & PF_R) == 0) {
            continue;
        }
        const uintptr_t start = module->base
                + static_cast<uintptr_t>(program.p_vaddr);
        const uintptr_t end = start + static_cast<uintptr_t>(program.p_memsz);
        if (end <= start) {
            continue;
        }
        module->segments[module->count++] = Segment{
                start, end, program.p_flags,
        };
    }
    return 1;
}

bool load_module(ModuleInfo* module) {
    *module = ModuleInfo{};
    dl_iterate_phdr(read_module, module);
    return module->base != 0 && module->count > 0;
}

bool module_contains(const ModuleInfo& module, uintptr_t address,
        uint32_t required_flags) {
    if (address < 0x10000u) {
        return false;
    }
    for (int i = 0; i < module.count; ++i) {
        const Segment& segment = module.segments[i];
        if ((segment.flags & required_flags) == required_flags
                && address >= segment.start && address < segment.end) {
            return true;
        }
    }
    return false;
}

std::vector<PatternByte> parse_pattern(const char* pattern) {
    std::vector<PatternByte> tokens;
    const char* cursor = pattern;
    while (*cursor != '\0') {
        while (*cursor == ' ') {
            cursor++;
        }
        if (*cursor == '\0') {
            break;
        }
        if (*cursor == '?') {
            tokens.push_back(PatternByte{0, true});
            cursor++;
            continue;
        }
        uint8_t value = 0;
        int nibbles = 0;
        while (nibbles < 2 && *cursor != '\0' && *cursor != ' ') {
            const char c = *cursor++;
            uint8_t digit;
            if (c >= '0' && c <= '9') {
                digit = static_cast<uint8_t>(c - '0');
            } else if (c >= 'A' && c <= 'F') {
                digit = static_cast<uint8_t>(c - 'A' + 10);
            } else if (c >= 'a' && c <= 'f') {
                digit = static_cast<uint8_t>(c - 'a' + 10);
            } else {
                return {};
            }
            value = static_cast<uint8_t>((value << 4) | digit);
            nibbles++;
        }
        if (nibbles != 2) {
            return {};
        }
        tokens.push_back(PatternByte{value, false});
    }
    return tokens;
}

uintptr_t find_signature(const ModuleInfo& module, const char* pattern) {
    const std::vector<PatternByte> tokens = parse_pattern(pattern);
    if (tokens.empty()) {
        return 0;
    }
    for (int i = 0; i < module.count; ++i) {
        const Segment& segment = module.segments[i];
        if ((segment.flags & PF_X) == 0 || (segment.flags & PF_R) == 0) {
            continue;
        }
        const uintptr_t size = segment.end - segment.start;
        const std::size_t pattern_size = tokens.size();
        if (size < pattern_size) {
            continue;
        }
        const auto* bytes = reinterpret_cast<const uint8_t*>(segment.start);
        const uintptr_t last = size - pattern_size;
        for (uintptr_t offset = 0; offset <= last; offset += 4) {
            bool matches = true;
            for (std::size_t j = 0; j < pattern_size; ++j) {
                if (!tokens[j].wildcard
                        && bytes[offset + j] != tokens[j].value) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return segment.start + offset;
            }
        }
    }
    return 0;
}

bool set_code_protection(uintptr_t address, std::size_t size,
        int protection) {
    const long page_size = sysconf(_SC_PAGESIZE);
    if (page_size <= 0) {
        return false;
    }
    const uintptr_t mask = static_cast<uintptr_t>(page_size) - 1;
    const uintptr_t page_start = address & ~mask;
    const uintptr_t page_end = (address + size + mask) & ~mask;
    return mprotect(reinterpret_cast<void*>(page_start),
            page_end - page_start, protection) == 0;
}

// Reject instructions whose effect depends on their original PC. The known
// prologues only contain stack saves and integer immediate operations, so a
// simple copy is enough when none of these appear.
bool instruction_is_position_independent(uint32_t insn) {
    // B / BL
    if ((insn & 0x7C000000u) == 0x14000000u) {
        return false;
    }
    // BR / BLR / RET / ERET / DRPS (branch-register group)
    if ((insn & 0xFE000000u) == 0xD6000000u) {
        return false;
    }
    // ADR / ADRP
    if ((insn & 0x1F000000u) == 0x10000000u) {
        return false;
    }
    // Load register literal
    if ((insn & 0x3B000000u) == 0x18000000u) {
        return false;
    }
    // B.cond
    if ((insn & 0xFF000010u) == 0x54000000u) {
        return false;
    }
    // CBZ / CBNZ
    if ((insn & 0x7E000000u) == 0x34000000u) {
        return false;
    }
    // TBZ / TBNZ
    if ((insn & 0x7E000000u) == 0x36000000u) {
        return false;
    }
    return true;
}

void* read_client_instance() {
    return g_client_instance.load(std::memory_order_acquire);
}

void update_local_player(void* self) {
    if (self == nullptr) {
        return;
    }
    void* player = nullptr;
    if (g_get_local_player != nullptr) {
        player = g_get_local_player(self);
    } else if (g_get_local_player_signature != 0) {
        player = reinterpret_cast<ClientGetLocalPlayerFn>(
                g_get_local_player_signature)(self);
    } else {
        void* vtable = nullptr;
        if (safe_field(reinterpret_cast<uintptr_t>(self), 0, vtable)
                && module_contains(g_module,
                        reinterpret_cast<uintptr_t>(vtable), PF_R)) {
            void* candidate = nullptr;
            if (safe_field(reinterpret_cast<uintptr_t>(vtable),
                        kClientInstanceGetLocalPlayerVtableIndex * sizeof(void*),
                        candidate)
                    && module_contains(g_module,
                            reinterpret_cast<uintptr_t>(candidate), PF_X)) {
                g_get_local_player =
                        reinterpret_cast<ClientGetLocalPlayerFn>(candidate);
                player = g_get_local_player(self);
            }
        }
    }
    if (player != nullptr) {
        g_local_player.store(player, std::memory_order_release);
    }
}

void* client_update_detour(void* self, bool param) {
    ClientInstanceUpdateFn original = g_client_update_original;
    void* result = original != nullptr ? original(self, param) : nullptr;
    if (self != nullptr) {
        g_client_instance.store(self, std::memory_order_release);
        update_local_player(self);
    }
    return result;
}

bool install_inline_hook(uintptr_t target, void* detour, void** out_original) {
    if (target == 0 || detour == nullptr || out_original == nullptr
            || (target & 3u) != 0) {
        return false;
    }
    uint32_t original_insns[4] = {};
    if (!safe_read(target, original_insns, sizeof(original_insns))) {
        return false;
    }
    for (uint32_t insn : original_insns) {
        if (!instruction_is_position_independent(insn)) {
            __android_log_print(ANDROID_LOG_WARN, kTag,
                    "ClientInstanceUpdate prologue has PC-relative instruction %08x",
                    insn);
            return false;
        }
    }

    const long page_size = sysconf(_SC_PAGESIZE);
    if (page_size <= 0) {
        return false;
    }
    void* memory = mmap(nullptr, static_cast<std::size_t>(page_size),
            PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
    if (memory == MAP_FAILED) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "Unable to allocate trampoline: %s", std::strerror(errno));
        return false;
    }
    auto* trampoline = static_cast<uint32_t*>(memory);
    std::memcpy(trampoline, original_insns, sizeof(original_insns));
    // ldr x17, #8 ; br x17 ; <return address>
    trampoline[4] = 0x58000051u;
    trampoline[5] = 0xD61F0220u;
    const uintptr_t return_address = target + sizeof(original_insns);
    std::memcpy(&trampoline[6], &return_address, sizeof(return_address));
    if (mprotect(memory, static_cast<std::size_t>(page_size),
            PROT_READ | PROT_EXEC) != 0) {
        munmap(memory, static_cast<std::size_t>(page_size));
        return false;
    }
    __builtin___clear_cache(reinterpret_cast<char*>(memory),
            reinterpret_cast<char*>(memory) + 32);

    uint32_t patch[4] = {};
    patch[0] = 0x58000051u;
    patch[1] = 0xD61F0220u;
    const uintptr_t detour_address = reinterpret_cast<uintptr_t>(detour);
    std::memcpy(&patch[2], &detour_address, sizeof(detour_address));
    if (!set_code_protection(target, sizeof(patch),
            PROT_READ | PROT_WRITE)) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "mprotect code page failed: %s", std::strerror(errno));
        munmap(memory, static_cast<std::size_t>(page_size));
        return false;
    }
    std::memcpy(reinterpret_cast<void*>(target), patch, sizeof(patch));
    __builtin___clear_cache(reinterpret_cast<char*>(target),
            reinterpret_cast<char*>(target) + sizeof(patch));
    if (!set_code_protection(target, sizeof(patch),
            PROT_READ | PROT_EXEC)) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "Unable to restore code protection");
    }
    *out_original = memory;
    g_trampoline = memory;
    return true;
}

bool install_locked() {
    if (g_installed.load(std::memory_order_acquire)) {
        return true;
    }
    if (!load_module(&g_module)) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "libminecraftpe.so is not loaded");
        return false;
    }
    const uintptr_t update_address = find_signature(
            g_module, kClientInstanceUpdateSignature);
    if (update_address == 0) {
        __android_log_print(ANDROID_LOG_WARN, kTag,
                "ClientInstanceUpdate signature not found");
        return false;
    }
    g_get_local_player_signature = find_signature(
            g_module, kClientInstanceGetLocalPlayerSignature);
    void* original = nullptr;
    if (!install_inline_hook(update_address,
            reinterpret_cast<void*>(&client_update_detour), &original)) {
        return false;
    }
    g_client_update_original = reinterpret_cast<ClientInstanceUpdateFn>(original);
    g_installed.store(true, std::memory_order_release);
    __android_log_print(ANDROID_LOG_INFO, kTag,
            "Installed inventory hook on ClientInstanceUpdate at %p",
            reinterpret_cast<void*>(update_address));
    return true;
}

void ensure_installed() {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_installed.load(std::memory_order_acquire)) {
        return;
    }
    install_locked();
}

bool normalize_description(std::string& name) {
    if (name.empty() || name.size() > 128) {
        return false;
    }
    if (name.compare(0, 5, "item.") == 0) {
        name.erase(0, 5);
    } else if (name.compare(0, 5, "tile.") == 0) {
        name.erase(0, 5);
    }
    if (name.size() > 5 && name.compare(name.size() - 5, 5, ".name") == 0) {
        name.erase(name.size() - 5);
    }
    if (name.compare(0, 10, "minecraft:") == 0) {
        name.erase(0, 10);
    }
    std::string cleaned;
    cleaned.reserve(name.size());
    for (char c : name) {
        const unsigned char u = static_cast<unsigned char>(c);
        if (u >= 0x20 && u < 0x7F && c != '|' && c != '\t' && c != '\r'
                && c != '\n') {
            cleaned.push_back(c);
        }
    }
    name = std::move(cleaned);
    return !name.empty();
}

std::string slot_item_name(uintptr_t stack_address,
        const std::uint8_t* stack_bytes) {
    std::uint64_t counter = 0;
    std::memcpy(&counter,
            stack_bytes + kItemStackItemCounter, sizeof(counter));
    if (counter < 0x10000u) {
        return {};
    }
    std::uint64_t item = 0;
    if (!safe_field(static_cast<uintptr_t>(counter), 0, item)
            || item < 0x10000u) {
        return {};
    }
    std::string result;
    // Preferred path: call the game's Item::getDescriptionId through the
    // item vtable. The vtable slot and returned std::string reference are
    // validated against libminecraftpe's loaded segments first.
    std::uint64_t vtable = 0;
    if (safe_field(static_cast<uintptr_t>(item), 0, vtable)
            && module_contains(g_module, static_cast<uintptr_t>(vtable),
                    PF_R)) {
        std::uint64_t function = 0;
        if (safe_field(static_cast<uintptr_t>(vtable),
                    kItemGetDescriptionIdVtableIndex * sizeof(uint64_t),
                    function)
                && module_contains(g_module,
                        static_cast<uintptr_t>(function), PF_X)) {
            const std::string& identifier =
                    reinterpret_cast<ItemGetDescriptionIdFn>(function)(
                            reinterpret_cast<void*>(
                                    static_cast<uintptr_t>(item)));
            if (identifier.size() <= 128) {
                result = identifier;
            }
        }
    }
    if (!normalize_description(result)) {
        return {};
    }
    (void) stack_address;
    return result;
}

std::string read_inventory_locked() {
    if (!g_installed.load(std::memory_order_acquire)) {
        return {};
    }
    void* player = g_local_player.load(std::memory_order_acquire);
    if (player == nullptr) {
        return {};
    }
    const uintptr_t player_address = reinterpret_cast<uintptr_t>(player);
    std::uint64_t proxy = 0;
    if (!safe_field(player_address, kPlayerInventory, proxy)
            || proxy < 0x10000u) {
        return {};
    }
    int selected = -1;
    if (!safe_field(static_cast<uintptr_t>(proxy),
                kPlayerInventorySelectedSlot, selected)
            || selected < 0 || selected >= 9) {
        selected = -1;
    }
    std::uint64_t container = 0;
    if (!safe_field(static_cast<uintptr_t>(proxy),
                kPlayerInventoryContainer, container)
            || container < 0x10000u) {
        return {};
    }
    std::uint64_t begin = 0;
    std::uint64_t end = 0;
    if (!safe_field(static_cast<uintptr_t>(container),
                kFillingContainerItems, begin)
            || !safe_field(static_cast<uintptr_t>(container),
                    kFillingContainerItems + sizeof(void*), end)
            || begin < 0x10000u || end <= begin || (begin & 7u) != 0) {
        return {};
    }
    const std::uint64_t byte_span = end - begin;
    if (byte_span % kItemStackSize != 0) {
        return {};
    }
    const std::size_t count = static_cast<std::size_t>(
            byte_span / kItemStackSize);
    if (count < kPlayerInventorySlots || count > kMaxContainerSlots) {
        return {};
    }

    std::string output;
    output.reserve(512);
    output += "V1\n";
    output += "S|" + std::to_string(selected) + "\n";

    for (std::size_t slot = 0; slot < kPlayerInventorySlots; ++slot) {
        const uintptr_t stack_address = static_cast<uintptr_t>(
                begin + slot * kItemStackSize);
        std::uint8_t stack_bytes[kItemStackSize] = {};
        if (!safe_read(stack_address, stack_bytes, sizeof(stack_bytes))) {
            return {};
        }
        if (stack_bytes[kItemStackValid] == 0) {
            continue;
        }
        const std::uint8_t stack_count = stack_bytes[kItemStackCount];
        if (stack_count == 0) {
            continue;
        }
        const std::string name = slot_item_name(stack_address, stack_bytes);
        if (name.empty()) {
            continue;
        }
        output += std::to_string(slot);
        output.push_back('|');
        output += std::to_string(static_cast<unsigned>(stack_count));
        output.push_back('|');
        output += name;
        output.push_back('\n');
    }
    return output;
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL
Java_com_ks_android_minecrft_launcher_GameHostActivity_nativeInstallInventoryHook(
        JNIEnv*, jobject) {
    ensure_installed();
    return g_installed.load(std::memory_order_acquire) ? 1 : 0;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_ks_android_minecrft_launcher_GameHostActivity_nativeReadInventory(
        JNIEnv* env, jobject) {
    if (!g_install_attempted.exchange(true, std::memory_order_acq_rel)) {
        std::lock_guard<std::mutex> lock(g_mutex);
        if (!g_installed.load(std::memory_order_acquire)) {
            install_locked();
        }
    }
    std::lock_guard<std::mutex> lock(g_mutex);
    const std::string data = read_inventory_locked();
    if (data.empty()) {
        return env->NewStringUTF("");
    }
    return env->NewStringUTF(data.c_str());
}
