use std::collections::BTreeMap;
use std::fs;
use std::path::{Path, PathBuf};

#[derive(Clone, Debug)]
#[allow(dead_code)]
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
            "ksmcl-test-{}-{}-{}",
            label,
            std::process::id(),
            nanos
        ));
        fs::create_dir_all(&dir).unwrap();
        dir
    }

    fn create_version(root: &Path, id: &str, version_name: &str, imported_at: u64) {
        let dir = versions_root(root).join(id);
        fs::create_dir_all(dir.join("libs/arm64-v8a")).unwrap();
        fs::write(dir.join("base.apk"), b"apk").unwrap();
        fs::write(dir.join("libs/arm64-v8a/libminecraftpe.so"), b"so").unwrap();
        let metadata = format!(
            "id={}\nversion_name={}\nversion_code=123\npackage_name=com.mojang.minecraftpe\nsource=apk\nabi=arm64-v8a\nimported_at={}\nlib_count=3\n",
            id, version_name, imported_at
        );
        fs::write(dir.join("metadata.properties"), metadata).unwrap();
    }

    #[test]
    fn loads_valid_versions_sorted_newest_first() {
        let root = temp_root("sort");
        create_version(&root, "old-1", "1.20.0", 100);
        create_version(&root, "new-2", "1.21.0", 300);
        create_version(&root, "mid-3", "1.20.10", 200);
        // Incomplete version directory without libs must be ignored.
        let broken = versions_root(&root).join("broken");
        fs::create_dir_all(&broken).unwrap();
        fs::write(
            broken.join("metadata.properties"),
            "id=broken\nversion_name=Broken\n",
        )
        .unwrap();
        // Hidden directories are ignored.
        create_version(&root, ".hidden", "Hidden", 999);

        let versions = load_versions(&root);
        let ids: Vec<&str> = versions.iter().map(|v| v.id.as_str()).collect();
        assert_eq!(ids, vec!["new-2", "mid-3", "old-1"]);
        assert_eq!(versions[0].title, "1.21.0");
        assert_eq!(versions[0].version_code, "123");
        assert_eq!(versions[0].package_name, "com.mojang.minecraftpe");
        assert!(versions[0].subtitle.contains("Imported APK"));
        assert!(versions[0].subtitle.contains("arm64-v8a"));
        assert!(versions[0].subtitle.contains("3 libs"));
        fs::remove_dir_all(&root).unwrap();
    }

    #[test]
    fn metadata_defaults_and_installed_source_label() {
        let root = temp_root("meta");
        let dir = versions_root(&root).join("installed-id");
        fs::create_dir_all(dir.join("libs/arm64-v8a")).unwrap();
        fs::write(dir.join("base.apk"), b"apk").unwrap();
        fs::write(dir.join("libs/arm64-v8a/libminecraftpe.so"), b"so").unwrap();
        fs::write(
            dir.join("metadata.properties"),
            "source=installed\nabi=arm64-v8a\nlib_count=5\nimported_at=42\n",
        )
        .unwrap();
        let versions = load_versions(&root);
        assert_eq!(versions.len(), 1);
        assert_eq!(versions[0].id, "installed-id");
        assert_eq!(versions[0].title, "Unknown");
        assert_eq!(versions[0].subtitle, "Installed app · arm64-v8a · 5 libs · ");
        fs::remove_dir_all(&root).unwrap();
    }

    #[test]
    fn delete_version_validates_id_and_removes_only_target() {
        let root = temp_root("delete");
        create_version(&root, "keep", "Keep", 10);
        create_version(&root, "remove", "Remove", 20);
        assert!(delete_version(&root, "").is_err());
        assert!(delete_version(&root, "..").is_err());
        assert!(delete_version(&root, "../keep").is_err());
        assert!(delete_version(&root, "missing").is_err());
        delete_version(&root, "remove").unwrap();
        assert!(!versions_root(&root).join("remove").exists());
        assert!(versions_root(&root).join("keep").is_dir());
        fs::remove_dir_all(&root).unwrap();
    }
}
