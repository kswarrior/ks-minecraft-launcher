use serde_json::{json, Value};
use std::collections::HashSet;
use std::fs;
use std::path::{Path, PathBuf};

const MAX_PLUGIN_BYTES: u64 = 256 * 1024;
const MAX_FEATURES: usize = 64;
const MAX_SCRIPT_CHARS: usize = 200_000;

#[derive(Clone, Debug)]
pub struct PluginInfo {
    pub id: String,
    pub name: String,
    pub version: String,
    pub description: String,
    /// Human readable feature labels for the launcher card.
    pub features: Vec<String>,
    pub enabled: bool,
    /// Full plugin document, including actions/scripts/custom fields.
    raw: Value,
}

pub fn plugins_root(files_root: &Path) -> PathBuf {
    files_root.join("ksmcl").join("plugins")
}

fn text_field(value: Option<&Value>, max_chars: usize) -> String {
    value
        .and_then(Value::as_str)
        .unwrap_or("")
        .trim()
        .chars()
        .take(max_chars)
        .collect()
}

fn parse_features(value: &Value) -> Result<Vec<String>, String> {
    let items = value
        .get("features")
        .and_then(Value::as_array)
        .ok_or_else(|| "Plugin JSON needs a \"features\" array".to_string())?;
    let mut features = Vec::new();
    let mut seen = HashSet::new();
    for item in items {
        let raw = match item {
            Value::String(text) => text.as_str(),
            Value::Object(object) => object
                .get("name")
                .or_else(|| object.get("label"))
                .or_else(|| object.get("title"))
                .or_else(|| object.get("id"))
                .and_then(Value::as_str)
                .unwrap_or(""),
            _ => "",
        };
        let label: String = raw.trim().chars().take(48).collect();
        if label.is_empty() {
            continue;
        }
        if seen.insert(label.to_lowercase()) {
            features.push(label);
            if features.len() >= MAX_FEATURES {
                break;
            }
        }
    }
    if features.is_empty() {
        return Err("Plugin must define at least one feature".to_string());
    }
    Ok(features)
}

fn check_script_length(value: &Value, field: &str) -> Result<(), String> {
    if let Some(script) = value.get(field).and_then(Value::as_str) {
        if script.chars().count() > MAX_SCRIPT_CHARS {
            return Err(format!("{field} is too long"));
        }
    }
    Ok(())
}

fn parse_plugin(value: &Value, id_override: Option<String>) -> Result<PluginInfo, String> {
    if !value.is_object() {
        return Err("Plugin file must contain a JSON object".to_string());
    }
    let name = text_field(value.get("name"), 60);
    if name.is_empty() {
        return Err("Plugin JSON needs a \"name\"".to_string());
    }
    let mut version = text_field(value.get("version"), 24);
    if version.is_empty() {
        version = "1.0.0".to_string();
    }
    let description = text_field(value.get("description"), 160);
    let features = parse_features(value)?;
    check_script_length(value, "script")?;
    check_script_length(value, "handler")?;
    if let Some(items) = value.get("features").and_then(Value::as_array) {
        for item in items {
            if let Some(object) = item.as_object() {
                check_script_length(item, "script")?;
                check_script_length(item, "code")?;
                check_script_length(item, "js")?;
                check_script_length(item, "handler")?;
                check_script_length(item, "function")?;
                check_script_length(item, "callback")?;
                if let Some(on) = object.get("on") {
                    check_script_length(on, "script")?;
                }
                if let Some(off) = object.get("off") {
                    check_script_length(off, "script")?;
                }
                if let Some(action) = object.get("action") {
                    check_script_length(action, "code")?;
                    check_script_length(action, "script")?;
                }
            }
        }
    }
    let enabled = value
        .get("enabled")
        .and_then(Value::as_bool)
        .unwrap_or(true);
    let id = id_override.unwrap_or_else(|| plugin_id(&name));

    let mut raw = value.clone();
    if let Some(object) = raw.as_object_mut() {
        object.insert("id".to_string(), json!(id));
        object.insert("name".to_string(), json!(name));
        object.insert("version".to_string(), json!(version));
        object.insert("description".to_string(), json!(description));
        object.insert("enabled".to_string(), json!(enabled));
    }

    Ok(PluginInfo {
        id,
        name,
        version,
        description,
        features,
        enabled,
        raw,
    })
}

fn plugin_id(name: &str) -> String {
    let mut slug = String::new();
    for ch in name.chars() {
        if ch.is_ascii_alphanumeric() {
            slug.push(ch.to_ascii_lowercase());
        } else if !slug.is_empty() && !slug.ends_with('-') {
            slug.push('-');
        }
    }
    let slug: String = slug
        .trim_matches('-')
        .chars()
        .take(32)
        .collect::<String>();
    let slug = if slug.is_empty() {
        "plugin".to_string()
    } else {
        slug
    };
    let mut hash: u32 = 2166136261;
    for byte in name.trim().as_bytes() {
        hash ^= *byte as u32;
        hash = hash.wrapping_mul(16777619);
    }
    format!("{slug}-{hash:08x}")
}

fn plugin_path(files_root: &Path, id: &str) -> Result<PathBuf, String> {
    if id.is_empty()
        || id.starts_with('.')
        || id.contains('/')
        || id.contains('\\')
        || id.contains("..")
    {
        return Err("Invalid plugin id".to_string());
    }
    Ok(plugins_root(files_root).join(format!("{id}.json")))
}

fn plugin_json(plugin: &PluginInfo) -> Value {
    plugin.raw.clone()
}

fn write_plugin(files_root: &Path, plugin: &PluginInfo) -> Result<(), String> {
    let root = plugins_root(files_root);
    fs::create_dir_all(&root).map_err(|e| format!("Could not create plugins folder: {e}"))?;
    let path = plugin_path(files_root, &plugin.id)?;
    let temp = root.join(format!(".{}.tmp", plugin.id));
    let encoded = serde_json::to_string_pretty(&plugin_json(plugin))
        .map_err(|e| format!("Could not encode plugin: {e}"))?;
    fs::write(&temp, encoded).map_err(|e| format!("Could not save plugin: {e}"))?;
    if let Err(error) = fs::rename(&temp, &path) {
        let _ = fs::remove_file(&temp);
        return Err(format!("Could not save plugin: {error}"));
    }
    Ok(())
}

pub fn load_plugins(files_root: &Path) -> Vec<PluginInfo> {
    let root = plugins_root(files_root);
    let mut plugins = Vec::new();
    let Ok(entries) = fs::read_dir(&root) else {
        return plugins;
    };
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_file() {
            continue;
        }
        let file_name = entry.file_name().to_string_lossy().to_string();
        if file_name.starts_with('.') || !file_name.ends_with(".json") {
            continue;
        }
        let Some(id) = file_name.strip_suffix(".json") else {
            continue;
        };
        let Ok(raw) = fs::read_to_string(&path) else {
            continue;
        };
        let Ok(value) = serde_json::from_str::<Value>(&raw) else {
            continue;
        };
        if let Ok(plugin) = parse_plugin(&value, Some(id.to_string())) {
            plugins.push(plugin);
        }
    }
    plugins.sort_by(|a, b| {
        a.name
            .to_lowercase()
            .cmp(&b.name.to_lowercase())
            .then_with(|| a.id.cmp(&b.id))
    });
    plugins
}

pub fn install_from_file(files_root: &Path, source: &Path) -> Result<PluginInfo, String> {
    let metadata = fs::metadata(source)
        .map_err(|e| format!("Could not read selected plugin: {e}"))?;
    if metadata.len() == 0 {
        return Err("Selected plugin file is empty".to_string());
    }
    if metadata.len() > MAX_PLUGIN_BYTES {
        return Err("Plugin file is too large (maximum 256 KB)".to_string());
    }
    let raw = fs::read_to_string(source)
        .map_err(|e| format!("Plugin file must be UTF-8 JSON: {e}"))?;
    let value: Value = serde_json::from_str(&raw)
        .map_err(|e| format!("Invalid plugin JSON: {e}"))?;
    let mut plugin = parse_plugin(&value, None)?;
    let id = plugin_id(&plugin.name);
    if let Ok(existing_raw) =
        fs::read_to_string(plugins_root(files_root).join(format!("{id}.json")))
    {
        if let Ok(existing_value) = serde_json::from_str::<Value>(&existing_raw) {
            if let Ok(existing) = parse_plugin(&existing_value, Some(id.clone())) {
                plugin.enabled = existing.enabled;
                if let Some(object) = plugin.raw.as_object_mut() {
                    object.insert("enabled".to_string(), json!(plugin.enabled));
                }
            }
        }
    }
    plugin.id = id;
    if let Some(object) = plugin.raw.as_object_mut() {
        object.insert("id".to_string(), json!(plugin.id));
    }
    write_plugin(files_root, &plugin)?;
    Ok(plugin)
}

pub fn toggle_plugin(files_root: &Path, id: &str) -> Result<bool, String> {
    let path = plugin_path(files_root, id)?;
    let raw = fs::read_to_string(&path).map_err(|_| "Plugin not found".to_string())?;
    let value: Value =
        serde_json::from_str(&raw).map_err(|e| format!("Invalid plugin file: {e}"))?;
    let mut plugin = parse_plugin(&value, Some(id.to_string()))?;
    plugin.enabled = !plugin.enabled;
    if let Some(object) = plugin.raw.as_object_mut() {
        object.insert("enabled".to_string(), json!(plugin.enabled));
    }
    let enabled = plugin.enabled;
    write_plugin(files_root, &plugin)?;
    Ok(enabled)
}

pub fn delete_plugin(files_root: &Path, id: &str) -> Result<(), String> {
    let path = plugin_path(files_root, id)?;
    if !path.is_file() {
        return Err("Plugin not found".to_string());
    }
    fs::remove_file(&path).map_err(|e| format!("Could not remove plugin: {e}"))
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::{SystemTime, UNIX_EPOCH};

    fn temp_root(label: &str) -> PathBuf {
        let nanos = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .unwrap()
            .as_nanos();
        let dir = std::env::temp_dir().join(format!(
            "ksmcl-plugin-test-{}-{}-{}",
            label,
            std::process::id(),
            nanos
        ));
        fs::create_dir_all(&dir).unwrap();
        dir
    }

    #[test]
    fn installs_lists_toggles_and_preserves_actions() {
        let root = temp_root("lifecycle");
        let source = root.join("incoming.json");
        fs::write(
            &source,
            r#"{"name":"Test Plugin","version":"2.0","description":"Adds a feature","script":"ks.toast('loaded')","features":["Feature One",{"name":"Feature Two","action":{"type":"toast","text":"Hello"},"side":"left"}]}"#,
        )
        .unwrap();
        let installed = install_from_file(&root, &source).unwrap();
        assert_eq!(installed.name, "Test Plugin");
        assert_eq!(installed.features, vec!["Feature One", "Feature Two"]);
        assert!(installed.enabled);

        let loaded = load_plugins(&root);
        assert_eq!(loaded.len(), 1);
        assert_eq!(loaded[0].version, "2.0");
        let stored: Value = serde_json::from_str(
            &fs::read_to_string(root.join("ksmcl/plugins").join(format!("{}.json", loaded[0].id)))
                .unwrap(),
        )
        .unwrap();
        assert_eq!(stored["script"], "ks.toast('loaded')");
        assert_eq!(stored["features"][1]["action"]["type"], "toast");
        assert_eq!(stored["features"][1]["side"], "left");

        assert!(!toggle_plugin(&root, &loaded[0].id).unwrap());
        let stored: Value = serde_json::from_str(
            &fs::read_to_string(root.join("ksmcl/plugins").join(format!("{}.json", loaded[0].id)))
                .unwrap(),
        )
        .unwrap();
        assert_eq!(stored["enabled"], false);
        assert_eq!(stored["script"], "ks.toast('loaded')");
        assert!(toggle_plugin(&root, &loaded[0].id).unwrap());
        assert!(load_plugins(&root)[0].enabled);

        delete_plugin(&root, &loaded[0].id).unwrap();
        assert!(load_plugins(&root).is_empty());
        fs::remove_dir_all(&root).unwrap();
    }

    #[test]
    fn preserves_handlers_and_rejects_huge_scripts() {
        let root = temp_root("handlers");
        let source = root.join("incoming.json");
        fs::write(
            &source,
            r#"{"name":"Handler Plugin","features":[{"name":"Custom","handler":"myFeatureHandler","side":"right","action":{"type":"handler","name":"run"}}]}"#,
        )
        .unwrap();
        let installed = install_from_file(&root, &source).unwrap();
        let stored: Value = serde_json::from_str(
            &fs::read_to_string(root.join("ksmcl/plugins").join(format!("{}.json", installed.id)))
                .unwrap(),
        )
        .unwrap();
        assert_eq!(stored["features"][0]["handler"], "myFeatureHandler");
        assert_eq!(stored["features"][0]["action"]["type"], "handler");
        let huge = format!(
            r#"{{"name":"Huge","features":["One"],"script":"{}"}}"#,
            "x".repeat(MAX_SCRIPT_CHARS + 1)
        );
        fs::write(&source, huge).unwrap();
        assert!(install_from_file(&root, &source).is_err());
        fs::remove_dir_all(&root).unwrap();
    }

    #[test]
    fn rejects_invalid_plugins() {
        let root = temp_root("invalid");
        let source = root.join("bad.json");
        fs::write(&source, r#"{"name":"Broken","features":[]}"#).unwrap();
        assert!(install_from_file(&root, &source).is_err());
        fs::write(&source, "not json").unwrap();
        assert!(install_from_file(&root, &source).is_err());
        fs::remove_dir_all(&root).unwrap();
    }
}
