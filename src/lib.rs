mod platform;
mod plugins;
mod skin;
mod store;

use jni::JNIEnv;
use slint::{Color, ComponentHandle, Model, ModelRc, SharedString, VecModel};
use std::fs;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::{Arc, Mutex, OnceLock};
use std::time::{Duration, Instant};

slint::include_modules!();

struct AppState {
    versions: Vec<store::VersionInfo>,
    selected_id: String,
    selected_title: String,
    files_root: PathBuf,
    options_json: String,
    resource_json: String,
    behavior_json: String,
    skin_json: String,
    worlds_json: String,
    servers_json: String,
}

static STATE: OnceLock<Arc<Mutex<AppState>>> = OnceLock::new();
static UI: OnceLock<Mutex<Option<slint::Weak<AppWindow>>>> = OnceLock::new();
static POLL_GENERATION: AtomicU64 = AtomicU64::new(0);

fn state() -> Option<Arc<Mutex<AppState>>> {
    STATE.get().cloned()
}

fn ui_weak() -> Option<slint::Weak<AppWindow>> {
    UI.get().and_then(|m| m.lock().ok().and_then(|g| g.clone()))
}

fn status_file_path() -> Option<PathBuf> {
    platform::files_root().map(|root| root.join("ksmcl").join("launch_status.properties"))
}

fn launch_log_path(status_file: &Path) -> PathBuf {
    let mut value = status_file.as_os_str().to_os_string();
    value.push(".log");
    PathBuf::from(value)
}

fn format_bytes(bytes: u64) -> String {
    if bytes >= 1024 * 1024 {
        format!("{:.1} MB", bytes as f64 / (1024.0 * 1024.0))
    } else {
        format!("{:.1} KB", bytes as f64 / 1024.0)
    }
}

fn build_launch_info(version: &store::VersionInfo) -> String {
    let apk_size = fs::metadata(version.dir.join("base.apk"))
        .map(|meta| format_bytes(meta.len()))
        .unwrap_or_else(|_| "Unknown".to_string());
    let lib_dir = version.dir.join("libs").join("arm64-v8a");
    let library_count = fs::read_dir(&lib_dir)
        .map(|entries| {
            entries
                .flatten()
                .filter(|entry| {
                    entry
                        .path()
                        .extension()
                        .and_then(|ext| ext.to_str())
                        .map(|ext| ext.eq_ignore_ascii_case("so"))
                        .unwrap_or(false)
                })
                .count()
        })
        .unwrap_or(0);
    let split_count = fs::read_dir(version.dir.join("splits"))
        .map(|entries| {
            entries
                .flatten()
                .filter(|entry| {
                    entry
                        .path()
                        .extension()
                        .and_then(|ext| ext.to_str())
                        .map(|ext| ext.eq_ignore_ascii_case("apk"))
                        .unwrap_or(false)
                })
                .count()
        })
        .unwrap_or(0);
    let version_name = if version.version_name.is_empty() {
        version.title.as_str()
    } else {
        version.version_name.as_str()
    };
    let version_code = if version.version_code.is_empty() {
        "-"
    } else {
        version.version_code.as_str()
    };
    let package_name = if version.package_name.is_empty() {
        "-"
    } else {
        version.package_name.as_str()
    };
    format!(
        "Version: {version_name}\nVersion code: {version_code}\nPackage: {package_name}\nABI: arm64-v8a\nAPK size: {apk_size}\nLibraries: {library_count}\nSplit APKs: {split_count}\nPlatform: {}/{}\nVersion ID: {}",
        std::env::consts::OS,
        std::env::consts::ARCH,
        version.id,
    )
}

fn parse_properties(path: &PathBuf) -> std::collections::BTreeMap<String, String> {
    let mut map = std::collections::BTreeMap::new();
    if let Ok(raw) = std::fs::read_to_string(path) {
        for line in raw.lines() {
            if let Some((k, v)) = line.split_once('=') {
                map.insert(k.trim().to_string(), v.trim().to_string());
            }
        }
    }
    map
}

fn apply_versions_to_ui(ui: &AppWindow, versions: &[store::VersionInfo], selected_id: &str) {
    let items: Vec<VersionItem> = versions
        .iter()
        .map(|v| VersionItem {
            id: SharedString::from(v.id.as_str()),
            title: SharedString::from(v.title.as_str()),
            subtitle: SharedString::from(v.subtitle.as_str()),
        })
        .collect();
    let model = std::rc::Rc::new(VecModel::from(items));
    ui.set_versions(ModelRc::from(model));
    let idx = versions
        .iter()
        .position(|v| v.id == selected_id)
        .map(|i| i as i32)
        .unwrap_or(-1);
    ui.set_selected_index(idx);
    if idx >= 0 {
        let v = &versions[idx as usize];
        ui.set_selected_id(SharedString::from(v.id.as_str()));
        ui.set_selected_title(SharedString::from(v.title.as_str()));
    } else {
        ui.set_selected_id(SharedString::default());
        ui.set_selected_title(SharedString::default());
    }
}

fn account_avatar(id: &str, name: &str) -> (String, Color) {
    const PALETTE: [(u8, u8, u8); 8] = [
        (0, 168, 107),
        (0, 122, 255),
        (175, 82, 222),
        (255, 149, 0),
        (255, 59, 48),
        (0, 199, 190),
        (88, 86, 214),
        (255, 45, 85),
    ];

    let mut initials = String::new();
    for ch in name.chars().filter(|c| c.is_alphanumeric()) {
        initials.extend(ch.to_uppercase());
        if initials.chars().count() >= 2 {
            break;
        }
    }

    let seed = if id.is_empty() { name } else { id };
    let mut hash: u32 = 2166136261;
    for byte in seed.bytes() {
        hash ^= byte as u32;
        hash = hash.wrapping_mul(16777619);
    }
    let (red, green, blue) = PALETTE[(hash as usize) % PALETTE.len()];
    (initials, Color::from_rgb_u8(red, green, blue))
}

fn refresh_accounts(ui: &AppWindow) {
    let json = platform::host_list_accounts_json().unwrap_or_else(|_| "[]".to_string());
    let parsed: Vec<serde_json::Value> = serde_json::from_str(&json).unwrap_or_default();
    let mut active_name = String::new();
    let mut active_initials = String::new();
    let mut active_color = Color::from_rgb_u8(0, 122, 255);
    let items: Vec<AccountItem> = parsed
        .iter()
        .map(|value| {
            let id = value
                .get("id")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .to_string();
            let name = value
                .get("name")
                .and_then(|v| v.as_str())
                .unwrap_or("Account")
                .to_string();
            let active = value
                .get("active")
                .and_then(|v| v.as_bool())
                .unwrap_or(false);
            let (initials, avatar_color) = account_avatar(&id, &name);
            if active {
                active_name = name.clone();
                active_initials = initials.clone();
                active_color = avatar_color;
            }
            AccountItem {
                id: SharedString::from(id.as_str()),
                name: SharedString::from(name.as_str()),
                initials: SharedString::from(initials.as_str()),
                avatar_color,
                active,
            }
        })
        .collect();
    let accounts_empty = items.is_empty();
    let model = std::rc::Rc::new(VecModel::from(items));
    ui.set_accounts(ModelRc::from(model));
    if accounts_empty {
        ui.set_accounts_open(false);
    }
    ui.set_active_account_name(SharedString::from(active_name.as_str()));
    ui.set_active_account_initials(SharedString::from(active_initials.as_str()));
    ui.set_active_account_color(active_color);
}

fn refresh_versions(ui: &AppWindow, preferred_selected: Option<&str>) {
    let Some(st) = state() else { return };
    let mut guard = match st.lock() {
        Ok(g) => g,
        Err(_) => return,
    };
    guard.versions = store::load_versions(&guard.files_root);
    if let Some(id) = preferred_selected {
        if guard.versions.iter().any(|v| v.id == id) {
            guard.selected_id = id.to_string();
        }
    }
    if !guard.versions.iter().any(|v| v.id == guard.selected_id) {
        guard.selected_id = guard
            .versions
            .first()
            .map(|v| v.id.clone())
            .unwrap_or_default();
    }
    if let Some(v) = guard.versions.iter().find(|v| v.id == guard.selected_id) {
        guard.selected_title = v.title.clone();
    } else {
        guard.selected_title.clear();
    }
    apply_versions_to_ui(ui, &guard.versions, &guard.selected_id);
}

fn parse_pack_items(json: &str) -> Vec<PackItem> {
    parse_pack_items_with_sort(json, true)
}

fn parse_option_items(json: &str) -> Vec<PackItem> {
    parse_pack_items_with_sort(json, false)
}

fn parse_pack_items_with_sort(json: &str, sort: bool) -> Vec<PackItem> {
    let parsed: Vec<serde_json::Value> = serde_json::from_str(json).unwrap_or_default();
    let mut items: Vec<PackItem> = parsed
        .iter()
        .map(|value| {
            let id = value
                .get("id")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .to_string();
            let path = value
                .get("path")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .to_string();
            let name = value
                .get("name")
                .and_then(|v| v.as_str())
                .unwrap_or("Pack")
                .to_string();
            let version = value
                .get("version")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .to_string();
            let description = value
                .get("description")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .to_string();
            let icon_path = value
                .get("icon")
                .and_then(|v| v.as_str())
                .unwrap_or("");
            let loaded_icon = if !icon_path.is_empty() {
                slint::Image::load_from_path(Path::new(icon_path)).ok()
            } else {
                None
            };
            let has_icon = loaded_icon.is_some();
            let default_value = value
                .get("default_value")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .to_string();
            let has_default = value
                .get("has_default")
                .and_then(|v| v.as_bool())
                .unwrap_or(false);
            PackItem {
                id: SharedString::from(id.as_str()),
                path: SharedString::from(path.as_str()),
                name: SharedString::from(name.as_str()),
                version: SharedString::from(version.as_str()),
                description: SharedString::from(description.as_str()),
                has_icon,
                icon: loaded_icon.unwrap_or_default(),
                default_value: SharedString::from(default_value.as_str()),
                has_default,
            }
        })
        .collect();
    if sort {
        items.sort_by(|a, b| {
            a.name
                .to_lowercase()
                .cmp(&b.name.to_lowercase())
                .then_with(|| a.version.cmp(&b.version))
        });
    }
    items
}

fn refresh_packs(ui: &AppWindow) {
    let Some(st) = state() else { return };
    let version_id = match st.lock() {
        Ok(guard) => guard.selected_id.clone(),
        Err(_) => return,
    };
    if version_id.is_empty() {
        if let Ok(mut guard) = st.lock() {
            guard.resource_json.clear();
            guard.behavior_json.clear();
            guard.skin_json.clear();
            guard.worlds_json.clear();
            guard.servers_json.clear();
        }
        let empty = std::rc::Rc::new(VecModel::<PackItem>::from(Vec::<PackItem>::new()));
        ui.set_resource_packs(ModelRc::from(empty.clone()));
        ui.set_behavior_packs(ModelRc::from(empty.clone()));
        ui.set_skin_packs(ModelRc::from(empty.clone()));
        ui.set_worlds(ModelRc::from(empty.clone()));
        ui.set_servers(ModelRc::from(empty.clone()));
        ui.set_game_options(ModelRc::from(empty));
        apply_library_search(ui, ui.get_library_search().as_str());
        return;
    }
    let resource_json = platform::host_list_packs_json(&version_id, "resource")
        .unwrap_or_else(|_| "[]".to_string());
    let behavior_json = platform::host_list_packs_json(&version_id, "behavior")
        .unwrap_or_else(|_| "[]".to_string());
    let skin_json = platform::host_list_packs_json(&version_id, "skin")
        .unwrap_or_else(|_| "[]".to_string());
    let worlds_json = platform::host_list_worlds_json(&version_id)
        .unwrap_or_else(|_| "[]".to_string());
    let servers_json = platform::host_list_servers_json(&version_id)
        .unwrap_or_else(|_| "[]".to_string());
    let resource_items = parse_pack_items(&resource_json);
    let behavior_items = parse_pack_items(&behavior_json);
    let skin_items = parse_pack_items(&skin_json);
    let world_items = parse_pack_items(&worlds_json);
    let server_items = parse_pack_items(&servers_json);
    if let Ok(mut guard) = st.lock() {
        guard.resource_json = resource_json;
        guard.behavior_json = behavior_json;
        guard.skin_json = skin_json;
        guard.worlds_json = worlds_json;
        guard.servers_json = servers_json;
    }
    ui.set_resource_packs(ModelRc::from(std::rc::Rc::new(VecModel::from(
        resource_items,
    ))));
    ui.set_behavior_packs(ModelRc::from(std::rc::Rc::new(VecModel::from(
        behavior_items,
    ))));
    ui.set_skin_packs(ModelRc::from(std::rc::Rc::new(VecModel::from(
        skin_items,
    ))));
    ui.set_worlds(ModelRc::from(std::rc::Rc::new(VecModel::from(
        world_items,
    ))));
    ui.set_servers(ModelRc::from(std::rc::Rc::new(VecModel::from(
        server_items,
    ))));
    refresh_options(ui);
    apply_library_search(ui, ui.get_library_search().as_str());
}

fn apply_library_search(ui: &AppWindow, query: &str) {
    let tab = ui.get_library_tab();
    let needle = query.trim();
    if needle.is_empty() || !(0..=4).contains(&tab) {
        let empty = std::rc::Rc::new(VecModel::<PackItem>::from(Vec::<PackItem>::new()));
        ui.set_library_search_results(ModelRc::from(empty));
        return;
    }
    let source = state()
        .and_then(|st| match st.lock() {
            Ok(guard) => Some(match tab {
                0 => guard.resource_json.clone(),
                1 => guard.behavior_json.clone(),
                2 => guard.worlds_json.clone(),
                3 => guard.skin_json.clone(),
                _ => guard.servers_json.clone(),
            }),
            Err(_) => None,
        })
        .unwrap_or_default();
    let items = filter_option_items(parse_pack_items(&source), needle);
    ui.set_library_search_results(ModelRc::from(std::rc::Rc::new(VecModel::from(
        items,
    ))));
}

fn filter_option_items(items: Vec<PackItem>, query: &str) -> Vec<PackItem> {
    let needle = query.trim().to_lowercase();
    if needle.is_empty() {
        return items;
    }
    items
        .into_iter()
        .filter(|item| {
            item.name.as_str().to_lowercase().contains(&needle)
                || item.description.as_str().to_lowercase().contains(&needle)
                || item.version.as_str().to_lowercase().contains(&needle)
        })
        .collect()
}

fn apply_options_json(ui: &AppWindow, options_json: &str, query: &str) {
    let option_items = filter_option_items(parse_option_items(options_json), query);
    ui.set_game_options(ModelRc::from(std::rc::Rc::new(VecModel::from(
        option_items,
    ))));
}

fn refresh_options(ui: &AppWindow) {
    let Some(st) = state() else { return };
    let version_id = match st.lock() {
        Ok(guard) => guard.selected_id.clone(),
        Err(_) => return,
    };
    if version_id.is_empty() {
        if let Ok(mut guard) = st.lock() {
            guard.options_json.clear();
        }
        ui.set_game_options(ModelRc::from(std::rc::Rc::new(VecModel::from(
            Vec::<PackItem>::new(),
        ))));
        return;
    }
    let options_json = platform::host_list_options_json(&version_id)
        .unwrap_or_else(|_| "[]".to_string());
    if let Ok(mut guard) = st.lock() {
        guard.options_json = options_json.clone();
    }
    apply_options_json(ui, &options_json, ui.get_options_search().as_str());
}

fn refresh_plugins(ui: &AppWindow) {
    let Some(st) = state() else { return };
    let files_root = match st.lock() {
        Ok(guard) => guard.files_root.clone(),
        Err(_) => return,
    };
    let items: Vec<PluginItem> = plugins::load_plugins(&files_root)
        .into_iter()
        .map(|plugin| PluginItem {
            id: SharedString::from(plugin.id.as_str()),
            name: SharedString::from(plugin.name.as_str()),
            version: SharedString::from(plugin.version.as_str()),
            description: SharedString::from(plugin.description.as_str()),
            features: SharedString::from(plugin.features.join(", ").as_str()),
            feature_count: plugin.features.len() as i32,
            enabled: plugin.enabled,
        })
        .collect();
    ui.set_plugins(ModelRc::from(std::rc::Rc::new(VecModel::from(items))));
}

fn stop_polling() {
    POLL_GENERATION.fetch_add(1, Ordering::SeqCst);
}

fn start_status_polling(ui: slint::Weak<AppWindow>, status_file: PathBuf) {
    let generation = POLL_GENERATION.fetch_add(1, Ordering::SeqCst) + 1;
    std::thread::spawn(move || {
        let log_file = launch_log_path(&status_file);
        let mut last_status = String::new();
        let mut last_progress = -1.0f32;
        let mut last_log = String::new();
        for _ in 0..4000 {
            if POLL_GENERATION.load(Ordering::SeqCst) != generation {
                return;
            }
            let props = parse_properties(&status_file);
            let state_val = props.get("state").cloned().unwrap_or_default();
            let status = props.get("status").cloned().unwrap_or_default();
            let message = props.get("message").cloned().unwrap_or_default();
            let progress = props
                .get("progress")
                .and_then(|s| s.parse::<i32>().ok())
                .map(|p| (p as f32 / 100.0).clamp(0.0, 1.0))
                .unwrap_or(0.0);
            let log_text = fs::read_to_string(&log_file).unwrap_or_default();

            if POLL_GENERATION.load(Ordering::SeqCst) != generation {
                return;
            }

            if state_val == "error" {
                let text = if !message.is_empty() {
                    message
                } else if !status.is_empty() {
                    status
                } else {
                    "Minecraft failed to start".to_string()
                };
                let final_log = if log_text.trim().is_empty() {
                    format!("{text}\n")
                } else {
                    log_text
                };
                let _ = ui.upgrade_in_event_loop(move |ui| {
                    ui.set_launch_failed(true);
                    ui.set_status_text(SharedString::from(text.as_str()));
                    ui.set_launch_log(SharedString::from(final_log.as_str()));
                    ui.set_progress(0.0);
                });
                return;
            }
            if state_val == "running" {
                let final_log = if log_text.trim().is_empty() {
                    "Minecraft is running\n".to_string()
                } else {
                    log_text
                };
                let _ = ui.upgrade_in_event_loop(move |ui| {
                    ui.set_progress(1.0);
                    ui.set_status_text(SharedString::from("Minecraft is running"));
                    ui.set_launch_log(SharedString::from(final_log.as_str()));
                });
                return;
            }

            if log_text != last_log {
                last_log = log_text.clone();
                let log_c = log_text;
                let _ = ui.upgrade_in_event_loop(move |ui| {
                    if ui.get_screen() == "launching" {
                        ui.set_launch_log(SharedString::from(log_c.as_str()));
                    }
                });
            }

            let status_changed = !status.is_empty() && status != last_status;
            let progress_changed = (progress - last_progress).abs() > 0.001;

            if status_changed || progress_changed {
                if status_changed {
                    last_status = status.clone();
                }
                last_progress = progress;
                let status_c = status.clone();
                let _ = ui.upgrade_in_event_loop(move |ui| {
                    if ui.get_screen() != "launching" {
                        return;
                    }
                    if !status_c.is_empty() {
                        ui.set_status_text(SharedString::from(status_c.as_str()));
                    }
                    ui.set_progress(progress);
                });
            }
            std::thread::sleep(Duration::from_millis(150));
        }
        if POLL_GENERATION.load(Ordering::SeqCst) == generation {
            let _ = ui.upgrade_in_event_loop(|ui| {
                if ui.get_screen() == "launching" && !ui.get_launch_failed() {
                    ui.set_launch_failed(true);
                    ui.set_status_text(SharedString::from(
                        "Minecraft did not start in time",
                    ));
                    ui.set_progress(0.0);
                }
            });
        }
    });
}

pub fn handle_host_event(kind: i32, message: String) {
    let Some(ui_weak) = ui_weak() else { return };
    match kind {
        1 => {
            // Import succeeded
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                if let Some(st) = state() {
                    if let Ok(mut guard) = st.lock() {
                        guard.versions = store::load_versions(&guard.files_root);
                        if let Some((id, title)) = guard
                            .versions
                            .first()
                            .map(|v| (v.id.clone(), v.title.clone()))
                        {
                            guard.selected_id = id;
                            guard.selected_title = title;
                        }
                        apply_versions_to_ui(&ui, &guard.versions, &guard.selected_id);
                    }
                }
                ui.set_busy(false);
                ui.set_import_running(false);
                ui.set_import_progress(1.0);
                ui.set_import_status(SharedString::from(""));
                ui.set_import_background(false);
                ui.set_message(SharedString::from(if message.is_empty() {
                    "Import complete".to_string()
                } else {
                    message.clone()
                }
                .as_str()));
            });
        }
        2 => {
            // Import failed / cancelled
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                ui.set_busy(false);
                ui.set_import_running(false);
                ui.set_import_progress(0.0);
                ui.set_import_status(SharedString::from(""));
                ui.set_import_background(false);
                ui.set_message(SharedString::from(message.as_str()));
            });
        }
        11 => {
            // Import progress: "percent|status"
            let (percent_text, status) = message
                .split_once('|')
                .map(|(p, s)| (p, s.to_string()))
                .unwrap_or((message.as_str(), String::new()));
            let percent = percent_text
                .trim()
                .parse::<f32>()
                .unwrap_or(0.0)
                .clamp(0.0, 100.0)
                / 100.0;
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                if !ui.get_import_running() {
                    return;
                }
                ui.set_busy(true);
                ui.set_import_progress(percent);
                ui.set_import_status(SharedString::from(status.as_str()));
            });
        }
        12 => {
            // Pack import status: "state|message"
            let (state_part, detail) = message
                .split_once('|')
                .map(|(s, m)| (s.to_string(), m.to_string()))
                .unwrap_or((message.clone(), String::new()));
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                match state_part.as_str() {
                    "busy" => {
                        ui.set_pack_importing(true);
                        ui.set_pack_progress(0.0);
                        ui.set_pack_status(SharedString::from(detail.as_str()));
                    }
                    "progress" => {
                        let (percent_text, status) = detail
                            .split_once('|')
                            .map(|(p, s)| (p.to_string(), s.to_string()))
                            .unwrap_or((detail.clone(), String::new()));
                        let percent = percent_text
                            .trim()
                            .parse::<f32>()
                            .unwrap_or(0.0)
                            .clamp(0.0, 100.0)
                            / 100.0;
                        ui.set_pack_importing(true);
                        ui.set_pack_progress(percent);
                        if !status.is_empty() {
                            ui.set_pack_status(SharedString::from(status.as_str()));
                        }
                    }
                    "cancel" => {
                        ui.set_pack_importing(false);
                        ui.set_pack_progress(0.0);
                        ui.set_pack_status(SharedString::default());
                    }
                    "done" => {
                        ui.set_pack_importing(false);
                        ui.set_pack_progress(1.0);
                        ui.set_pack_status(SharedString::from(detail.as_str()));
                        refresh_packs(&ui);
                    }
                    "error" => {
                        ui.set_pack_importing(false);
                        ui.set_pack_progress(0.0);
                        ui.set_pack_status(SharedString::from(detail.as_str()));
                    }
                    _ => {}
                }
            });
        }
        3 => {
            // Info / progress message
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                ui.set_busy(true);
                ui.set_message(SharedString::from(message.as_str()));
            });
        }
        4 => {
            // Launcher resumed (e.g. returned from game or failed game start)
            stop_polling();
            let status = status_file_path().map(|p| parse_properties(&p));
            let installed = platform::host_is_installed().unwrap_or(false);
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                ui.set_installed_available(installed);
                refresh_accounts(&ui);
                refresh_packs(&ui);
                if ui.get_screen() == "launching" {
                    let mut show_error = false;
                    let mut err_text = String::new();
                    if let Some(props) = status {
                        let state = props.get("state").map(|s| s.as_str()).unwrap_or("");
                        if state == "error" {
                            show_error = true;
                            err_text = props
                                .get("message")
                                .filter(|s| !s.is_empty())
                                .or_else(|| props.get("status").filter(|s| !s.is_empty()))
                                .cloned()
                                .unwrap_or_else(|| "Minecraft failed to start".to_string());
                        } else if state.is_empty() || state == "launching" {
                            show_error = true;
                            err_text = match props.get("status").filter(|s| !s.is_empty()) {
                                Some(stage) => format!(
                                    "Minecraft closed unexpectedly while: {stage}"
                                ),
                                None => "Minecraft closed unexpectedly before it finished starting".to_string(),
                            };
                        }
                    }
                    if show_error {
                        ui.set_launch_failed(true);
                        ui.set_status_text(SharedString::from(err_text.as_str()));
                        ui.set_progress(0.0);
                    } else {
                        ui.set_launch_failed(false);
                        refresh_versions(&ui, None);
                        ui.set_screen(SharedString::from("home"));
                        ui.set_message(SharedString::from("Minecraft closed"));
                    }
                }
            });
        }
        5 => {
            // Account added
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                refresh_accounts(&ui);
                ui.set_accounts_open(true);
            });
        }
        14 => {
            // Plugin import: "import|path", "error|message", or "cancelled".
            let Some(files_root) = current_files_root() else { return };
            let (action, payload) = message
                .split_once('|')
                .map(|(a, p)| (a.to_string(), p.to_string()))
                .unwrap_or_else(|| (message.clone(), String::new()));
            let result_text = match action.as_str() {
                "import" => {
                    let source = PathBuf::from(&payload);
                    let result = plugins::install_from_file(&files_root, &source);
                    let _ = fs::remove_file(&source);
                    match result {
                        Ok(plugin) => format!(
                            "Imported {} ({} feature{})",
                            plugin.name,
                            plugin.features.len(),
                            if plugin.features.len() == 1 { "" } else { "s" }
                        ),
                        Err(error) => format!("Plugin import failed: {error}"),
                    }
                }
                "error" => format!("Plugin import failed: {payload}"),
                _ => "Plugin import cancelled".to_string(),
            };
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                refresh_plugins(&ui);
                ui.set_plugin_message(SharedString::from(result_text.as_str()));
            });
        }
        15 => {
            // Options file imported or exported.
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                refresh_options(&ui);
                ui.set_pack_status(SharedString::from(message.as_str()));
            });
        }
        6 => {
            // Account sign-in could not be opened
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                ui.set_message(SharedString::from(message.as_str()));
            });
        }
        7 => {
            // Custom skin file copied by Android; render the animation sheet off the UI thread.
            let Some(files_root) = current_files_root() else { return };
            let skin_path = PathBuf::from(message);
            let ui_weak = ui_weak.clone();
            std::thread::spawn(move || {
                let stamp = std::time::SystemTime::now()
                    .duration_since(std::time::UNIX_EPOCH)
                    .map(|d| d.as_millis())
                    .unwrap_or(0);
                let out_path = skins_dir(&files_root).join(format!("custom_sheet_{stamp}.png"));
                let result = skin::render_sheet(&skin_path, &out_path);
                match result {
                    Ok(()) => {
                        // Remove older generated sheets after the new one is ready.
                        if let Ok(entries) = fs::read_dir(skins_dir(&files_root)) {
                            for entry in entries.flatten() {
                                let path = entry.path();
                                if path != out_path {
                                    let name = entry.file_name().to_string_lossy().to_string();
                                    if name.starts_with("custom_sheet") && name.ends_with(".png") {
                                        let _ = fs::remove_file(path);
                                    }
                                }
                            }
                        }
                        let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                            match slint::Image::load_from_path(&out_path) {
                                Ok(image) => {
                                    ui.set_custom_skin_sheet(image);
                                    let preview_path = skins_dir(&files_root).join("custom_preview.png");
                                    if let Ok(preview) = slint::Image::load_from_path(&preview_path) {
                                        ui.set_custom_skin_preview(preview);
                                    }
                                    ui.set_custom_skin_available(true);
                                    ui.set_player_skin(2);
                                    ui.set_skin_status(SharedString::from(""));
                                    ui.set_skin_menu_open(true);
                                }
                                Err(_) => {
                                    ui.set_skin_status(SharedString::from("Could not load imported skin"));
                                    ui.set_skin_menu_open(true);
                                }
                            }
                        });
                    }
                    Err(error) => {
                        let _ = out_path.exists();
                        let _ = fs::remove_file(&out_path);
                        let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                            ui.set_skin_status(SharedString::from(error.as_str()));
                            ui.set_skin_menu_open(true);
                        });
                    }
                }
            });
        }
        8 => {
            // Skin import cancelled or failed
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                if message == "Skin import cancelled" {
                    ui.set_skin_status(SharedString::from(""));
                    ui.set_skin_menu_open(false);
                } else {
                    ui.set_skin_status(SharedString::from(message.as_str()));
                    ui.set_skin_menu_open(true);
                }
            });
        }
        9 => {
            // Background image imported and encoded to PNG by Android.
            let Some(files_root) = current_files_root() else { return };
            let _ = files_root;
            let path = PathBuf::from(message);
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                match slint::Image::load_from_path(&path) {
                    Ok(image) => {
                        ui.set_custom_background(image);
                        ui.set_custom_background_available(true);
                        ui.set_background_status(SharedString::from(""));
                    }
                    Err(_) => {
                        ui.set_background_status(SharedString::from("Could not load imported background"));
                    }
                }
            });
        }
        10 => {
            // Background import cancelled or failed
            let _ = ui_weak.upgrade_in_event_loop(move |ui| {
                if message == "Background import cancelled" {
                    ui.set_background_status(SharedString::from(""));
                } else {
                    ui.set_background_status(SharedString::from(message.as_str()));
                }
            });
        }
        _ => {}
    }
}

fn skins_dir(files_root: &Path) -> PathBuf {
    files_root.join("ksmcl").join("skins")
}

fn find_custom_sheet(files_root: &Path) -> Option<PathBuf> {
    let entries = fs::read_dir(skins_dir(files_root)).ok()?;
    let mut best: Option<(std::time::SystemTime, PathBuf)> = None;
    for entry in entries.flatten() {
        let path = entry.path();
        let name = entry.file_name().to_string_lossy().to_string();
        if !name.starts_with("custom_sheet") || !name.ends_with(".png") {
            continue;
        }
        if !path.is_file() {
            continue;
        }
        let modified = entry
            .metadata()
            .ok()
            .and_then(|m| m.modified().ok())
            .unwrap_or(std::time::SystemTime::UNIX_EPOCH);
        if best.as_ref().map_or(true, |(current, _)| modified > *current) {
            best = Some((modified, path));
        }
    }
    best.map(|(_, path)| path)
}

fn load_custom_skin(ui: &AppWindow, files_root: &Path) {
    if let Some(path) = find_custom_sheet(files_root) {
        if let Ok(image) = slint::Image::load_from_path(&path) {
            ui.set_custom_skin_sheet(image);
            let preview_path = skins_dir(files_root).join("custom_preview.png");
            if let Ok(preview) = slint::Image::load_from_path(&preview_path) {
                ui.set_custom_skin_preview(preview);
            }
            ui.set_custom_skin_available(true);
            return;
        }
    }
    ui.set_custom_skin_available(false);
}

fn background_dir(files_root: &Path) -> PathBuf {
    files_root.join("ksmcl").join("backgrounds")
}

fn load_custom_background(ui: &AppWindow, files_root: &Path) {
    let path = background_dir(files_root).join("custom_background.png");
    if path.is_file() {
        if let Ok(image) = slint::Image::load_from_path(&path) {
            ui.set_custom_background(image);
            ui.set_custom_background_available(true);
            return;
        }
    }
    ui.set_custom_background_available(false);
}

fn theme_settings_path(files_root: &Path) -> PathBuf {
    files_root.join("ksmcl").join("theme.properties")
}

fn load_theme_settings(ui: &AppWindow, files_root: &Path) {
    let props = parse_properties(&theme_settings_path(files_root));
    if let Some(index) = props.get("theme_index").and_then(|v| v.parse::<i32>().ok()) {
        ui.set_theme_index(index);
    }
    if let Some(color) = props.get("theme_color").and_then(|v| parse_hex_color(v)) {
        ui.set_theme_color(color);
    }
    if let Some(hex) = props.get("custom_hex") {
        ui.set_custom_hex(SharedString::from(hex.as_str()));
    }
    if let Some(index) = props
        .get("menu_theme_index")
        .and_then(|v| v.parse::<i32>().ok())
    {
        ui.set_menu_theme_index(index);
    }
    if let Some(color) = props
        .get("menu_theme_color")
        .and_then(|v| parse_hex_color(v))
    {
        ui.set_menu_theme_color(color);
    } else {
        ui.set_menu_theme_color(ui.get_theme_color());
    }
    if let Some(hex) = props.get("menu_custom_hex") {
        ui.set_menu_custom_hex(SharedString::from(hex.as_str()));
    } else {
        ui.set_menu_custom_hex(SharedString::from(ui.get_custom_hex().as_str()));
    }
    if let Some(blur) = props.get("card_blur").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_card_blur(blur.clamp(0.0, 40.0));
    }
    if let Some(blur) = props
        .get("background_blur")
        .and_then(|v| v.parse::<f32>().ok())
    {
        ui.set_background_blur(blur.clamp(0.0, 40.0));
    }
    if let Some(blur) = props
        .get("button_bar_blur")
        .and_then(|v| v.parse::<f32>().ok())
    {
        ui.set_button_bar_blur(blur.clamp(0.0, 40.0));
    }
    if let Some(blur) = props.get("menu_blur").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_menu_blur(blur.clamp(0.0, 40.0));
    }
    if let Some(opacity) = props.get("menu_opacity").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_menu_opacity(opacity.clamp(0.0, 100.0));
    }
    if let Some(blur) = props.get("menu_card_blur").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_menu_card_blur(blur.clamp(0.0, 40.0));
    }
    if let Some(opacity) = props
        .get("menu_card_opacity")
        .and_then(|v| v.parse::<f32>().ok())
    {
        ui.set_menu_card_opacity(opacity.clamp(0.0, 100.0));
    }
    let theme_schema_2 = props
        .get("theme_schema")
        .map(|value| value == "2")
        .unwrap_or(false);
    if theme_schema_2 {
        if let Some(style) = props
            .get("menu_surface_style")
            .and_then(|v| v.parse::<i32>().ok())
        {
            ui.set_menu_surface_style(style.clamp(0, 2));
        }
        if let Some(style) = props
            .get("menu_button_style")
            .and_then(|v| v.parse::<i32>().ok())
        {
            ui.set_menu_button_style(style.clamp(0, 2));
        }
        if let Some(style) = props
            .get("menu_dropdown_style")
            .and_then(|v| v.parse::<i32>().ok())
        {
            ui.set_menu_dropdown_style(style.clamp(0, 2));
        }
        if let Some(style) = props
            .get("menu_toggle_style")
            .and_then(|v| v.parse::<i32>().ok())
        {
            ui.set_menu_toggle_style(style.clamp(0, 2));
        }
        if let Some(style) = props
            .get("menu_slider_style")
            .and_then(|v| v.parse::<i32>().ok())
        {
            ui.set_menu_slider_style(style.clamp(0, 2));
        }
        if let Some(style) = props
            .get("menu_card_style")
            .and_then(|v| v.parse::<i32>().ok())
        {
            ui.set_menu_card_style(style.clamp(0, 2));
        }
    }
    if let Some(radius) = props.get("card_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_card_radius(radius.clamp(0.0, 30.0));
    }
    if let Some(radius) = props.get("button_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_button_radius(radius.clamp(0.0, 30.0));
    }
    if let Some(radius) = props.get("border_button_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_border_button_radius(radius.clamp(0.0, 30.0));
    } else if let Some(radius) = props.get("button_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_border_button_radius(radius.clamp(0.0, 30.0));
    }
    if let Some(radius) = props.get("transparent_button_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_transparent_button_radius(radius.clamp(0.0, 30.0));
    } else if let Some(radius) = props.get("button_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_transparent_button_radius(radius.clamp(0.0, 30.0));
    }
    if let Some(radius) = props.get("dropdown_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_dropdown_radius(radius.clamp(0.0, 30.0));
    }
    if let Some(radius) = props.get("input_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_input_radius(radius.clamp(0.0, 30.0));
    }
    if let Some(radius) = props.get("toggle_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_toggle_radius(radius.clamp(0.0, 20.0));
    }
    if let Some(radius) = props.get("slider_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_slider_radius(radius.clamp(0.0, 20.0));
    }
    if let Some(radius) = props.get("swatch_radius").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_swatch_radius(radius.clamp(0.0, 16.0));
    }
    let load_theme_color = |key: &str| {
        props
            .get(key)
            .and_then(|value| parse_hex_color(value))
    };
    if let Some(color) = load_theme_color("theme_border_color") {
        ui.set_theme_border_color(color);
        ui.set_theme_border_hex(SharedString::from(color_to_hex(color).as_str()));
    }
    if let Some(color) = load_theme_color("heading1_color") {
        ui.set_heading1_color(color);
        ui.set_heading1_hex(SharedString::from(color_to_hex(color).as_str()));
    }
    if let Some(color) = load_theme_color("heading2_color") {
        ui.set_heading2_color(color);
        ui.set_heading2_hex(SharedString::from(color_to_hex(color).as_str()));
    }
    if let Some(color) = load_theme_color("heading3_color") {
        ui.set_heading3_color(color);
        ui.set_heading3_hex(SharedString::from(color_to_hex(color).as_str()));
    }
    if let Some(color) = load_theme_color("body_color") {
        ui.set_body_color(color);
        ui.set_body_hex(SharedString::from(color_to_hex(color).as_str()));
    }
    if let Some(color) = load_theme_color("caption_color") {
        ui.set_caption_color(color);
        ui.set_caption_hex(SharedString::from(color_to_hex(color).as_str()));
    }
    if let Some(size) = props.get("text_heading1_size").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_text_heading1_size(size.clamp(16.0, 40.0));
    }
    if let Some(size) = props.get("text_heading2_size").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_text_heading2_size(size.clamp(14.0, 34.0));
    }
    if let Some(size) = props.get("text_heading3_size").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_text_heading3_size(size.clamp(12.0, 28.0));
    }
    if let Some(size) = props.get("text_body_size").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_text_body_size(size.clamp(10.0, 22.0));
    }
    if let Some(size) = props.get("text_caption_size").and_then(|v| v.parse::<f32>().ok()) {
        ui.set_text_caption_size(size.clamp(8.0, 18.0));
    }
    if let Some(skin) = props.get("player_skin").and_then(|v| v.parse::<i32>().ok()) {
        if skin == 0 || (skin == 2 && ui.get_custom_skin_available()) {
            ui.set_player_skin(skin);
        }
    }
    if let Some(emote) = props.get("selected_emote").and_then(|v| v.parse::<i32>().ok()) {
        if (0..=4).contains(&emote) {
            ui.set_selected_emote(emote);
        }
    }
}

fn save_theme_settings(ui: &AppWindow, files_root: &Path) {
    let path = theme_settings_path(files_root);
    if let Some(parent) = path.parent() {
        let _ = fs::create_dir_all(parent);
    }
    let color = ui.get_theme_color();
    let custom_hex = ui
        .get_custom_hex()
        .replace('\n', "")
        .replace('\r', "");
    let menu_color = ui.get_menu_theme_color();
    let menu_custom_hex = ui
        .get_menu_custom_hex()
        .replace('\n', "")
        .replace('\r', "");
    let border_hex = color_to_hex(ui.get_theme_border_color());
    let heading1_hex = color_to_hex(ui.get_heading1_color());
    let heading2_hex = color_to_hex(ui.get_heading2_color());
    let heading3_hex = color_to_hex(ui.get_heading3_color());
    let body_hex = color_to_hex(ui.get_body_color());
    let caption_hex = color_to_hex(ui.get_caption_color());
    let content = format!(
        "theme_schema=2\ntheme_color=#{:02x}{:02x}{:02x}\ntheme_index={}\ncustom_hex={}\nmenu_theme_color=#{:02x}{:02x}{:02x}\nmenu_theme_index={}\nmenu_custom_hex={}\ncard_blur={}\nbackground_blur={}\nbutton_bar_blur={}\nmenu_blur={}\nmenu_opacity={}\nmenu_card_blur={}\nmenu_card_opacity={}\nmenu_surface_style={}\nmenu_button_style={}\nmenu_dropdown_style={}\nmenu_toggle_style={}\nmenu_slider_style={}\nmenu_card_style={}\ncard_radius={}\nbutton_radius={}\nborder_button_radius={}\ntransparent_button_radius={}\ndropdown_radius={}\ninput_radius={}\ntoggle_radius={}\nslider_radius={}\nswatch_radius={}\ntheme_border_color={}\nheading1_color={}\nheading2_color={}\nheading3_color={}\nbody_color={}\ncaption_color={}\ntext_heading1_size={}\ntext_heading2_size={}\ntext_heading3_size={}\ntext_body_size={}\ntext_caption_size={}\nplayer_skin={}\nselected_emote={}\n",
        color.red(),
        color.green(),
        color.blue(),
        ui.get_theme_index(),
        custom_hex,
        menu_color.red(),
        menu_color.green(),
        menu_color.blue(),
        ui.get_menu_theme_index(),
        menu_custom_hex,
        ui.get_card_blur(),
        ui.get_background_blur(),
        ui.get_button_bar_blur(),
        ui.get_menu_blur(),
        ui.get_menu_opacity(),
        ui.get_menu_card_blur(),
        ui.get_menu_card_opacity(),
        ui.get_menu_surface_style(),
        ui.get_menu_button_style(),
        ui.get_menu_dropdown_style(),
        ui.get_menu_toggle_style(),
        ui.get_menu_slider_style(),
        ui.get_menu_card_style(),
        ui.get_card_radius(),
        ui.get_button_radius(),
        ui.get_border_button_radius(),
        ui.get_transparent_button_radius(),
        ui.get_dropdown_radius(),
        ui.get_input_radius(),
        ui.get_toggle_radius(),
        ui.get_slider_radius(),
        ui.get_swatch_radius(),
        border_hex,
        heading1_hex,
        heading2_hex,
        heading3_hex,
        body_hex,
        caption_hex,
        ui.get_text_heading1_size(),
        ui.get_text_heading2_size(),
        ui.get_text_heading3_size(),
        ui.get_text_body_size(),
        ui.get_text_caption_size(),
        ui.get_player_skin(),
        ui.get_selected_emote(),
    );
    let _ = fs::write(path, content);
}

fn current_files_root() -> Option<PathBuf> {
    state().and_then(|st| match st.lock() {
        Ok(guard) => Some(guard.files_root.clone()),
        Err(_) => None,
    })
}

fn parse_hex_color(input: &str) -> Option<slint::Color> {
    let hex = input.trim().trim_start_matches('#');
    if !hex.bytes().all(|b| b.is_ascii_hexdigit()) {
        return None;
    }
    let expanded = match hex.len() {
        3 | 4 => {
            let mut value = String::with_capacity(hex.len() * 2);
            for ch in hex.chars() {
                value.push(ch);
                value.push(ch);
            }
            value
        }
        6 | 8 => hex.to_string(),
        _ => return None,
    };
    let value = u32::from_str_radix(&expanded, 16).ok()?;
    if expanded.len() == 8 {
        Some(slint::Color::from_argb_u8(
            (value & 0xff) as u8,
            ((value >> 24) & 0xff) as u8,
            ((value >> 16) & 0xff) as u8,
            ((value >> 8) & 0xff) as u8,
        ))
    } else {
        Some(slint::Color::from_rgb_u8(
            ((value >> 16) & 0xff) as u8,
            ((value >> 8) & 0xff) as u8,
            (value & 0xff) as u8,
        ))
    }
}

fn color_to_hex(color: slint::Color) -> String {
    let alpha = color.alpha();
    if alpha == 255 {
        format!("#{:02x}{:02x}{:02x}", color.red(), color.green(), color.blue())
    } else {
        format!(
            "#{:02x}{:02x}{:02x}{:02x}",
            color.red(),
            color.green(),
            color.blue(),
            alpha
        )
    }
}

fn configure_ui(ui: &AppWindow, files_root: PathBuf) {
    *UI.get_or_init(|| Mutex::new(None)).lock().unwrap() = Some(ui.as_weak());
    let versions = store::load_versions(&files_root);
    let selected_id = versions.first().map(|v| v.id.clone()).unwrap_or_default();
    let selected_title = versions
        .first()
        .map(|v| v.title.clone())
        .unwrap_or_default();
    let state_arc = Arc::new(Mutex::new(AppState {
        versions,
        selected_id,
        selected_title,
        files_root: files_root.clone(),
        options_json: String::new(),
        resource_json: String::new(),
        behavior_json: String::new(),
        skin_json: String::new(),
        worlds_json: String::new(),
        servers_json: String::new(),
    }));
    let _ = STATE.set(state_arc.clone());
    {
        let st = state_arc.lock().unwrap();
        apply_versions_to_ui(ui, &st.versions, &st.selected_id);
    }
    ui.set_screen(SharedString::from("loading"));
    ui.set_loading_progress(0.0);
    ui.set_busy(false);
    let installed = platform::host_is_installed().unwrap_or(false);
    ui.set_installed_available(installed);
    refresh_accounts(ui);
    ui.set_accounts_open(false);
    load_custom_skin(ui, &files_root);
    load_custom_background(ui, &files_root);
    load_theme_settings(ui, &files_root);
    refresh_plugins(ui);

    {
        let weak = ui.as_weak();
        ui.on_save_theme_settings(move || {
            let Some(ui) = weak.upgrade() else { return };
            if let Some(root) = current_files_root() {
                save_theme_settings(&ui, &root);
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_apply_theme_color(move |kind, hex| {
            let Some(ui) = weak.upgrade() else { return };
            let Some(color) = parse_hex_color(hex.as_str()) else { return };
            let canonical = SharedString::from(color_to_hex(color).as_str());
            match kind {
                0 => {
                    ui.set_theme_border_color(color);
                    ui.set_theme_border_hex(canonical);
                }
                1 => {
                    ui.set_heading1_color(color);
                    ui.set_heading1_hex(canonical);
                }
                2 => {
                    ui.set_heading2_color(color);
                    ui.set_heading2_hex(canonical);
                }
                3 => {
                    ui.set_heading3_color(color);
                    ui.set_heading3_hex(canonical);
                }
                4 => {
                    ui.set_body_color(color);
                    ui.set_body_hex(canonical);
                }
                5 => {
                    ui.set_caption_color(color);
                    ui.set_caption_hex(canonical);
                }
                _ => return,
            }
            if let Some(root) = current_files_root() {
                save_theme_settings(&ui, &root);
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_accounts_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            let open = !ui.get_accounts_open();
            ui.set_accounts_open(open);
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_accounts_refresh_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            refresh_accounts(&ui);
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_account_selected(move |idx| {
            let Some(ui) = weak.upgrade() else { return };
            let account_id = ui
                .get_accounts()
                .row_data(idx as usize)
                .map(|item| item.id.to_string())
                .unwrap_or_default();
            if account_id.is_empty() {
                return;
            }
            if let Err(error) = platform::host_select_account(&account_id) {
                ui.set_message(SharedString::from(error.as_str()));
            }
            refresh_accounts(&ui);
            ui.set_accounts_open(false);
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_add_account_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_accounts_open(false);
            if let Err(error) = platform::host_open_account_login() {
                ui.set_message(SharedString::from(error.as_str()));
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_version_selected(move |idx| {
            let Some(ui) = weak.upgrade() else { return };
            if let Some(st) = state() {
                if let Ok(mut guard) = st.lock() {
                    if idx >= 0 && (idx as usize) < guard.versions.len() {
                        let v = guard.versions[idx as usize].clone();
                        guard.selected_id = v.id.clone();
                        guard.selected_title = v.title.clone();
                        ui.set_selected_index(idx);
                        ui.set_selected_id(SharedString::from(v.id.as_str()));
                        ui.set_selected_title(SharedString::from(v.title.as_str()));
                    }
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_versions_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_accounts_open(false);
            refresh_versions(&ui, None);
            ui.set_screen(SharedString::from("version"));
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_settings_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_accounts_open(false);
            ui.set_settings_tab(1);
            ui.set_screen(SharedString::from("settings"));
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_library_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_accounts_open(false);
            ui.set_library_search(SharedString::default());
            ui.set_library_search_open(false);
            ui.set_library_tab(0);
            refresh_packs(&ui);
            ui.set_screen(SharedString::from("library"));
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_refresh_options_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            refresh_options(&ui);
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_options_search_changed(move |query| {
            let Some(ui) = weak.upgrade() else { return };
            let options_json = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.options_json.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            apply_options_json(&ui, &options_json, query.as_str());
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_library_search_changed(move |query| {
            let Some(ui) = weak.upgrade() else { return };
            apply_library_search(&ui, query.as_str());
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_option_changed(move |id, value| {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                return;
            }
            match platform::host_set_game_option(&version_id, id.as_str(), value.as_str()) {
                Ok(()) => ui.set_pack_status(SharedString::default()),
                Err(error) => ui.set_pack_status(SharedString::from(error.as_str())),
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_option_reset_requested(move |id| {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                return;
            }
            match platform::host_restore_default_game_option(&version_id, id.as_str()) {
                Ok(()) => {
                    refresh_options(&ui);
                    ui.set_pack_status(SharedString::from("Restored default value"));
                }
                Err(error) => ui.set_pack_status(SharedString::from(error.as_str())),
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_options_reset_all_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                ui.set_pack_status(SharedString::from("Select a Minecraft version first"));
                return;
            }
            match platform::host_reset_all_game_options(&version_id) {
                Ok(()) => {
                    refresh_options(&ui);
                    ui.set_pack_status(SharedString::from("Restored all defaults"));
                }
                Err(error) => ui.set_pack_status(SharedString::from(error.as_str())),
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_options_import_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                ui.set_pack_status(SharedString::from("Select a Minecraft version first"));
                return;
            }
            ui.set_pack_status(SharedString::from("Choose an options.txt file..."));
            if let Err(error) = platform::host_open_options_import_picker(&version_id) {
                ui.set_pack_status(SharedString::from(error.as_str()));
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_options_export_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                ui.set_pack_status(SharedString::from("Select a Minecraft version first"));
                return;
            }
            ui.set_pack_status(SharedString::from("Choose where to save options.txt..."));
            if let Err(error) = platform::host_open_options_export_picker(&version_id) {
                ui.set_pack_status(SharedString::from(error.as_str()));
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_plugins_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_accounts_open(false);
            refresh_plugins(&ui);
            ui.set_plugin_message(SharedString::default());
            ui.set_screen(SharedString::from("plugins"));
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_plugin_import_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_plugin_message(SharedString::from("Choose a plugin JSON, .zip, .levipack or .mcmod file..."));
            if let Err(error) = platform::host_open_plugin_picker() {
                ui.set_plugin_message(SharedString::from(
                    format!("Plugin import failed: {error}").as_str(),
                ));
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_plugin_toggle_requested(move |id| {
            let Some(ui) = weak.upgrade() else { return };
            let Some(files_root) = current_files_root() else { return };
            match plugins::toggle_plugin(&files_root, id.as_str()) {
                Ok(enabled) => {
                    ui.set_plugin_message(SharedString::from(
                        if enabled {
                            "Plugin enabled - its features are now in Mode Menu"
                        } else {
                            "Plugin disabled - its features are hidden from Mode Menu"
                        },
                    ));
                }
                Err(error) => {
                    ui.set_plugin_message(SharedString::from(error.as_str()));
                }
            }
            refresh_plugins(&ui);
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_plugin_delete_requested(move |id| {
            let Some(ui) = weak.upgrade() else { return };
            let Some(files_root) = current_files_root() else { return };
            match plugins::delete_plugin(&files_root, id.as_str()) {
                Ok(()) => {
                    ui.set_plugin_message(SharedString::from("Plugin removed"));
                }
                Err(error) => {
                    ui.set_plugin_message(SharedString::from(error.as_str()));
                }
            }
            refresh_plugins(&ui);
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_apply_custom_color(move || {
            let Some(ui) = weak.upgrade() else { return };
            let value = ui.get_custom_hex().to_string();
            if let Some(color) = parse_hex_color(&value) {
                ui.set_theme_color(color);
                ui.set_theme_index(100);
                if let Some(root) = current_files_root() {
                    save_theme_settings(&ui, &root);
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_apply_menu_custom_color(move || {
            let Some(ui) = weak.upgrade() else { return };
            let value = ui.get_menu_custom_hex().to_string();
            if let Some(color) = parse_hex_color(&value) {
                ui.set_menu_theme_color(color);
                ui.set_menu_theme_index(100);
                if let Some(root) = current_files_root() {
                    save_theme_settings(&ui, &root);
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_import_pack_requested(move |kind| {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                ui.set_pack_status(SharedString::from("Select a Minecraft version first"));
                return;
            }
            let kind_name = match kind {
                1 => "behavior",
                2 => "world",
                3 => "skin",
                _ => "resource",
            };
            let prompt = if kind == 2 {
                "Choose a world file..."
            } else if kind == 3 {
                "Choose a skin pack file..."
            } else {
                "Choose a pack file..."
            };
            ui.set_pack_importing(true);
            ui.set_pack_progress(0.0);
            ui.set_pack_status(SharedString::from(prompt));
            if let Err(error) = platform::host_open_pack_picker(&version_id, kind_name) {
                ui.set_pack_importing(false);
                ui.set_pack_progress(0.0);
                ui.set_pack_status(SharedString::from(format!("Pack import failed: {error}").as_str()));
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_add_server_requested(move |name, address, port| {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                ui.set_pack_status(SharedString::from("Select a Minecraft version first"));
                return;
            }
            match platform::host_add_server(
                &version_id,
                name.as_str(),
                address.as_str(),
                port.as_str(),
            ) {
                Ok(()) => {
                    ui.set_server_form_open(false);
                    ui.set_server_name_input(SharedString::default());
                    ui.set_server_address_input(SharedString::default());
                    ui.set_server_port_input(SharedString::from("19132"));
                    ui.set_server_edit_key(SharedString::default());
                    ui.set_pack_status(SharedString::from("Server added"));
                    refresh_packs(&ui);
                }
                Err(error) => {
                    ui.set_pack_status(SharedString::from(format!("Could not add server: {error}").as_str()));
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_update_server_requested(move |key, name, address, port| {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                ui.set_pack_status(SharedString::from("Select a Minecraft version first"));
                return;
            }
            match platform::host_update_server(
                &version_id,
                key.as_str(),
                name.as_str(),
                address.as_str(),
                port.as_str(),
            ) {
                Ok(()) => {
                    ui.set_server_form_open(false);
                    ui.set_server_name_input(SharedString::default());
                    ui.set_server_address_input(SharedString::default());
                    ui.set_server_port_input(SharedString::from("19132"));
                    ui.set_server_edit_key(SharedString::default());
                    ui.set_pack_status(SharedString::from("Server updated"));
                    refresh_packs(&ui);
                }
                Err(error) => {
                    ui.set_pack_status(SharedString::from(format!("Could not update server: {error}").as_str()));
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_delete_server_requested(move |key| {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                ui.set_pack_status(SharedString::from("Select a Minecraft version first"));
                return;
            }
            match platform::host_delete_server(&version_id, key.as_str()) {
                Ok(()) => {
                    ui.set_pack_status(SharedString::from("Server removed"));
                    refresh_packs(&ui);
                }
                Err(error) => {
                    ui.set_pack_status(SharedString::from(format!("Could not remove server: {error}").as_str()));
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_delete_pack_requested(move |kind, path| {
            let Some(ui) = weak.upgrade() else { return };
            let version_id = state()
                .and_then(|st| match st.lock() {
                    Ok(guard) => Some(guard.selected_id.clone()),
                    Err(_) => None,
                })
                .unwrap_or_default();
            if version_id.is_empty() {
                ui.set_pack_status(SharedString::from("Select a Minecraft version first"));
                return;
            }
            let kind_name = match kind {
                1 => "behavior",
                2 => "world",
                3 => "skin",
                _ => "resource",
            };
            let label = match kind {
                1 => "Behavior pack",
                2 => "World",
                3 => "Skin pack",
                _ => "Resource pack",
            };
            match platform::host_delete_library_item(&version_id, kind_name, path.as_str()) {
                Ok(()) => {
                    ui.set_pack_status(SharedString::from(format!("{label} removed").as_str()));
                    refresh_packs(&ui);
                }
                Err(error) => {
                    ui.set_pack_status(SharedString::from(format!("Could not remove {label}: {error}").as_str()));
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_import_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_busy(true);
            ui.set_import_running(true);
            ui.set_import_progress(0.0);
            ui.set_import_status(SharedString::from("Choose a Minecraft APK"));
            ui.set_import_background(false);
            ui.set_message(SharedString::from("Choose a Minecraft APK"));
            if let Err(e) = platform::host_open_picker() {
                ui.set_busy(false);
                ui.set_import_running(false);
                ui.set_import_progress(0.0);
                ui.set_import_status(SharedString::from(""));
                ui.set_message(SharedString::from(format!("Import failed: {e}").as_str()));
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_import_installed_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_busy(true);
            ui.set_import_running(true);
            ui.set_import_progress(0.0);
            ui.set_import_status(SharedString::from("Preparing installed Minecraft..."));
            ui.set_import_background(false);
            ui.set_message(SharedString::from("Importing installed Minecraft..."));
            if let Err(e) = platform::host_import_installed() {
                ui.set_busy(false);
                ui.set_import_running(false);
                ui.set_import_progress(0.0);
                ui.set_import_status(SharedString::from(""));
                ui.set_message(SharedString::from(format!("Import failed: {e}").as_str()));
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_import_cancel_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            let _ = platform::host_cancel_import();
            ui.set_busy(false);
            ui.set_import_running(false);
            ui.set_import_progress(0.0);
            ui.set_import_status(SharedString::from(""));
            ui.set_import_background(false);
            ui.set_message(SharedString::from("Import cancelled"));
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_import_background_toggle(move || {
            let Some(ui) = weak.upgrade() else { return };
            ui.set_import_background(!ui.get_import_background());
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_delete_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            let selected = state().and_then(|st| {
                st.lock()
                    .ok()
                    .map(|g| (g.selected_id.clone(), g.files_root.clone()))
            });
            let Some((id, root)) = selected else { return };
            if id.is_empty() {
                return;
            }
            match store::delete_version(&root, &id) {
                Ok(()) => {
                    let title = ui.get_selected_title().to_string();
                    refresh_versions(&ui, None);
                    ui.set_message(SharedString::from(format!("Deleted {title}").as_str()));
                }
                Err(e) => {
                    ui.set_message(SharedString::from(e.as_str()));
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_launch_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            stop_polling();
            let chosen = state().and_then(|st| {
                st.lock().ok().and_then(|g| {
                    g.versions
                        .iter()
                        .find(|v| v.id == g.selected_id)
                        .cloned()
                })
            });
            let Some(version) = chosen else {
                ui.set_message(SharedString::from("Select a Minecraft version first"));
                return;
            };
            let Some(status_path) = status_file_path() else {
                ui.set_message(SharedString::from("Storage path unavailable"));
                return;
            };
            if let Some(parent) = status_path.parent() {
                let _ = std::fs::create_dir_all(parent);
            }
            let log_path = launch_log_path(&status_path);
            let _ = std::fs::remove_file(&status_path);
            let _ = std::fs::remove_file(&log_path);

            ui.set_accounts_open(false);
            if let Err(error) = platform::host_prepare_account() {
                ui.set_message(SharedString::from(error.as_str()));
                return;
            }

            let launch_info = build_launch_info(&version);
            ui.set_screen(SharedString::from("launching"));
            ui.set_launch_failed(false);
            ui.set_progress(0.0);
            ui.set_status_text(SharedString::from("Starting game process..."));
            ui.set_launch_info(SharedString::from(launch_info.as_str()));
            ui.set_launch_log(SharedString::from("Preparing launch...\n"));
            ui.set_selected_id(SharedString::from(version.id.as_str()));
            ui.set_selected_title(SharedString::from(version.version_name.as_str()));

            match platform::host_start_game(
                &version.id,
                &version.version_name,
                &version.version_code,
                &status_path.to_string_lossy(),
            ) {
                Ok(()) => {
                    start_status_polling(ui.as_weak(), status_path);
                }
                Err(e) => {
                    ui.set_launch_failed(true);
                    ui.set_status_text(SharedString::from(e.as_str()));
                    ui.set_launch_log(SharedString::from(format!("{e}\n").as_str()));
                }
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_back_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            if ui.get_import_running() && !ui.get_import_background() {
                let _ = platform::host_cancel_import();
                ui.set_busy(false);
                ui.set_import_running(false);
                ui.set_import_progress(0.0);
                ui.set_import_status(SharedString::from(""));
                ui.set_import_background(false);
                ui.set_message(SharedString::from("Import cancelled"));
            }
            stop_polling();
            ui.set_launch_failed(false);
            refresh_versions(&ui, None);
            ui.set_screen(SharedString::from("home"));
        });
    }

    {
        let weak = ui.as_weak();
        ui.on_import_skin_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            if let Err(error) = platform::host_open_skin_picker() {
                ui.set_skin_status(SharedString::from(error.as_str()));
                ui.set_skin_menu_open(true);
            }
        });
    }

    {
        let weak = ui.as_weak();
        ui.on_import_background_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            if let Err(error) = platform::host_open_background_picker() {
                ui.set_background_status(SharedString::from(error.as_str()));
            }
        });
    }
    {
        let weak = ui.as_weak();
        ui.on_reset_background_requested(move || {
            let Some(ui) = weak.upgrade() else { return };
            if let Some(root) = current_files_root() {
                let path = background_dir(&root).join("custom_background.png");
                let _ = fs::remove_file(path);
            }
            ui.set_custom_background_available(false);
            ui.set_background_status(SharedString::from(""));
        });
    }

    // Animate the interactive Minecraft player doll on the Home screen.
    {
        let weak = ui.as_weak();
        let timer = slint::Timer::default();
        let emote_request = Arc::new(Mutex::new(-1i32));
        let request_for_timer = emote_request.clone();
        let mut current_kind = ui.get_selected_emote().clamp(0, 4);
        let mut anim_start = Instant::now();
        let mut active = false;
        let mut applied_frame: i32 = -1;
        let mut applied_emote: i32 = -2;
        let mut loading_start = Instant::now();
        let mut last_loading_progress: f32 = -1.0;
        timer.start(
            slint::TimerMode::Repeated,
            Duration::from_millis(16),
            move || {
                let Some(ui) = weak.upgrade() else { return };
                if ui.get_screen() == "loading" {
                    active = false;
                    let progress = (loading_start.elapsed().as_secs_f32() / 3.25)
                        .clamp(0.0, 1.0);
                    if (progress - last_loading_progress).abs() > 0.004 || progress >= 1.0 {
                        last_loading_progress = progress;
                        ui.set_loading_progress(progress);
                    }
                    return;
                }
                if ui.get_screen() != "home" {
                    active = false;
                    return;
                }
                if !active {
                    active = true;
                    anim_start = Instant::now();
                }
                let requested = {
                    let mut request = request_for_timer.lock().unwrap();
                    let value = *request;
                    *request = -1;
                    value
                };
                if requested >= 0 {
                    current_kind = requested.clamp(0, 4);
                    anim_start = Instant::now();
                }

                // Derive frames from elapsed time instead of accumulating a
                // fixed tick so the animation keeps a steady speed and never
                // drifts or stutters when frames are delayed.
                let elapsed_ms = anim_start.elapsed().as_millis() as i64;
                let (frame, emote) = match current_kind {
                    0 => (0, -1),
                    1 => (((elapsed_ms / 65) % 10) as i32, -1),
                    2 => (applied_frame.max(0), 10 + ((elapsed_ms / 75) % 8) as i32),
                    3 => (applied_frame.max(0), 18 + ((elapsed_ms / 75) % 8) as i32),
                    _ => (applied_frame.max(0), 26 + ((elapsed_ms / 55) % 8) as i32),
                };
                if frame != applied_frame {
                    applied_frame = frame;
                    ui.set_player_frame(frame);
                }
                if emote != applied_emote {
                    applied_emote = emote;
                    ui.set_player_emote_frame(emote);
                }
            },
        );
        // Keep the UI timer alive for the lifetime of the app.
        Box::leak(Box::new(timer));

        let weak = ui.as_weak();
        ui.on_emote_selected(move |index| {
            let Some(ui) = weak.upgrade() else { return };
            let kind = index.clamp(0, 4);
            *emote_request.lock().unwrap() = kind;
            // Refresh immediately for responsive feedback; the timer takes over
            // on its next tick and resets the animation phase.
            if kind == 0 {
                ui.set_player_frame(0);
                ui.set_player_emote_frame(-1);
            }
        });
    }

    // Leave the loading screen only after the initial registry load and at
    // least one complete CubeLoader animation cycle (187.5 ticks * 16 ms =
    // 3000 ms), with a small buffer for timer scheduling drift.
    const MIN_LOADING_DURATION: Duration = Duration::from_millis(3250);
    let weak = ui.as_weak();
    std::thread::spawn(move || {
        std::thread::sleep(MIN_LOADING_DURATION);
        let _ = weak.upgrade_in_event_loop(|ui| {
            if ui.get_screen() == "loading" {
                ui.set_screen(SharedString::from("home"));
            }
        });
    });
}

#[export_name = "Java_com_ks_android_minecrft_launcher_KsHost_nativeOnHostEvent"]
pub extern "system" fn java_native_on_host_event(
    mut env: JNIEnv,
    class: jni::objects::JClass,
    kind: jni::sys::jint,
    message: jni::objects::JString,
) {
    platform::export_on_host_event(&mut env, class, kind, message);
}

#[cfg(target_os = "android")]
#[no_mangle]
#[allow(improper_ctypes_definitions)]
pub extern "C" fn android_main(app: slint::android::AndroidApp) {
    if let Err(e) = platform::init(&app) {
        eprintln!("KS MCL platform init failed: {e}");
        return;
    }
    if let Err(e) = slint::android::init(app) {
        eprintln!("KS MCL Slint init failed: {e}");
        return;
    }
    let ui = match AppWindow::new() {
        Ok(ui) => ui,
        Err(e) => {
            eprintln!("KS MCL UI create failed: {e}");
            return;
        }
    };
    let files_root = platform::files_root().unwrap_or_else(|| PathBuf::from("/data/data/com.ks.android.minecrft.launcher/files"));
    configure_ui(&ui, files_root);
    if let Err(e) = ui.run() {
        eprintln!("KS MCL UI run failed: {e}");
    }
}
