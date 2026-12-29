use std::collections::BTreeMap;
use std::fs;
use std::path::{Path, PathBuf};

#[derive(Clone, Debug)]
pub struct VersionInfo {
    pub id: String,
    pub title: String,
    pub subtitle: String,
    pub version_name: String,
    pub version_code: String,
    pub package_name: String,
    pub imported_at: u64,
    pub dir: PathBuf,
}

pub fn versions_root(files_root: &Path) -> PathBuf {
    files_root.join("ksmcl").join("versions")
}

pub fn load_versions(files_root: &Path) -> Vec<VersionInfo> {
    let root = versions_root(files_root);
    let mut out = Vec::new();
    let entries = match fs::read_dir(&root) {
        Ok(e) => e,
        Err(_) => return out,
    };
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_dir() {
            continue;
        }
        let name = entry.file_name().to_string_lossy().to_string();
        if name.starts_with('.') {
            continue;
        }
        let meta_path = path.join("metadata.properties");
        let raw = match fs::read_to_string(&meta_path) {
            Ok(s) => s,
            Err(_) => continue,
        };
        let mut map: BTreeMap<String, String> = BTreeMap::new();
        for line in raw.lines() {
            if let Some((k, v)) = line.split_once('=') {
                map.insert(k.trim().to_string(), v.trim().trim_start_matches('\\').to_string());
            }
        }
        let id = map.get("id").cloned().unwrap_or_else(|| name.clone());
        let version_name = map
            .get("version_name")
            .cloned()
            .unwrap_or_else(|| "Unknown".to_string());
        let version_code = map.get("version_code").cloned().unwrap_or_default();
        let package_name = map.get("package_name").cloned().unwrap_or_default();
        let source = map.get("source").cloned().unwrap_or_else(|| "apk".to_string());
        let abi = map.get("abi").cloned().unwrap_or_else(|| "arm64-v8a".to_string());
        let imported_at = map
            .get("imported_at")
            .and_then(|s| s.parse::<u64>().ok())
            .unwrap_or(0);
        let lib_count = map
            .get("lib_count")
            .and_then(|s| s.parse::<u32>().ok())
            .unwrap_or(0);
        let source_label = if source == "installed" {
            "Installed app"
        } else {
            "Imported APK"
        };
        let subtitle = format!(
            "{} · {} · {} libs · {}",
            source_label, abi, lib_count, package_name
        );
        if !path.join("base.apk").is_file() || !path.join("libs").join(&abi).join("libminecraftpe.so").is_file() {
            continue;
        }
        out.push(VersionInfo {
            id,
            title: version_name.clone(),
            subtitle,
            version_name,
            version_code,
            package_name,
            imported_at,
            dir: path,
        });
    }
    out.sort_by(|a, b| {
        b.imported_at
            .cmp(&a.imported_at)
            .then_with(|| b.version_name.cmp(&a.version_name))
    });
    out
}

pub fn delete_version(files_root: &Path, id: &str) -> Result<(), String> {
    if id.is_empty() || id.contains('/') || id.contains("..") {
        return Err("Invalid version id".to_string());
    }
    let dir = versions_root(files_root).join(id);
    let root = versions_root(files_root);
    if !dir.starts_with(&root) || !dir.is_dir() {
        return Err("Version not found".to_string());
    }
    fs::remove_dir_all(&dir).map_err(|e| format!("Could not delete version: {e}"))
}
