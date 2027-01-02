use jni::objects::{GlobalRef, JClass, JString, JValue, JValueOwned};
#[cfg(target_os = "android")]
use jni::objects::JObject;
use jni::sys::jint;
use jni::{JNIEnv, JavaVM};
use std::path::PathBuf;
use std::sync::OnceLock;

static VM: OnceLock<JavaVM> = OnceLock::new();
static ACTIVITY: OnceLock<GlobalRef> = OnceLock::new();
static HOST_CLASS: OnceLock<GlobalRef> = OnceLock::new();
static FILES_ROOT: OnceLock<PathBuf> = OnceLock::new();

const HOST_CLASS_NAME: &str = "com.ks.android.minecrft.launcher.KsHost";

#[cfg(target_os = "android")]
pub fn init(app: &slint::android::AndroidApp) -> Result<(), String> {
    let vm_ptr = app.vm_as_ptr() as *mut jni::sys::JavaVM;
    let vm = unsafe { JavaVM::from_raw(vm_ptr) }.map_err(|e| format!("JavaVM init failed: {e}"))?;
    let activity_ptr = app.activity_as_ptr() as jni::sys::jobject;
    let activity = unsafe { JObject::from_raw(activity_ptr) };
    let (activity_ref, host_class_ref) = {
        let mut env = vm
            .attach_current_thread()
            .map_err(|e| format!("JNI attach failed: {e}"))?;
        let activity_ref = env
            .new_global_ref(&activity)
            .map_err(|e| format!("Activity global ref failed: {e}"))?;
        let loader = env
            .call_method(
                activity,
                "getClassLoader",
                "()Ljava/lang/ClassLoader;",
                &[],
            )
            .and_then(|value| value.l())
            .map_err(|e| format!("Activity class loader lookup failed: {e}"))?;
        let class_name = env
            .new_string(HOST_CLASS_NAME)
            .map_err(|e| format!("Host class name allocation failed: {e}"))?;
        let class_obj = env
            .call_method(
                &loader,
                "loadClass",
                "(Ljava/lang/String;)Ljava/lang/Class;",
                &[JValue::Object(&class_name)],
            )
            .and_then(|value| value.l())
            .map_err(|e| format!("KsHost class lookup failed: {e}"))?;
        if env.exception_check().unwrap_or(false) {
            return Err(java_exception_text(&mut env));
        }
        let host_class_ref = env
            .new_global_ref(class_obj)
            .map_err(|e| format!("KsHost class global ref failed: {e}"))?;
        (activity_ref, host_class_ref)
    };
    let files_root = app
        .internal_data_path()
        .ok_or_else(|| "Android internal data path unavailable".to_string())?;
    let _ = VM.set(vm);
    let _ = ACTIVITY.set(activity_ref);
    let _ = HOST_CLASS.set(host_class_ref);
    let _ = FILES_ROOT.set(files_root);
    Ok(())
}

pub fn files_root() -> Option<PathBuf> {
    FILES_ROOT.get().cloned()
}

fn java_exception_text(env: &mut JNIEnv) -> String {
    match env.exception_occurred() {
        Ok(throwable) => {
            let _ = env.exception_clear();
            let text = env
                .call_method(&throwable, "toString", "()Ljava/lang/String;", &[])
                .ok()
                .and_then(|v| match v {
                    JValueOwned::Object(o) if !o.is_null() => {
                        let s = JString::from(o);
                        env.get_string(&s).ok().map(|v| v.to_string_lossy().into_owned())
                    }
                    _ => None,
                })
                .unwrap_or_else(|| "Java exception".to_string());
            text
        }
        Err(_) => "JNI exception check failed".to_string(),
    }
}

fn activity_and_env<'a>(
    vm: &'a JavaVM,
) -> Result<(jni::AttachGuard<'a>, GlobalRef), String> {
    let activity = ACTIVITY
        .get()
        .ok_or_else(|| "Activity not initialized".to_string())?
        .clone();
    let guard = vm
        .attach_current_thread()
        .map_err(|e| format!("JNI attach failed: {e}"))?;
    Ok((guard, activity))
}

fn vm() -> Result<&'static JavaVM, String> {
    VM.get().ok_or_else(|| "Platform not initialized".to_string())
}

fn host_class() -> Result<&'static GlobalRef, String> {
    HOST_CLASS
        .get()
        .ok_or_else(|| "Host class not initialized".to_string())
}

pub fn host_open_picker() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "openApkPicker",
        "(Landroid/content/Context;)V",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_open_pack_picker(version_id: &str, kind: &str) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let kind_value = env
        .new_string(kind)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "openPackPicker",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;)V",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
            JValue::Object(&kind_value),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_list_packs_json(version_id: &str, kind: &str) -> Result<String, String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let kind_value = env
        .new_string(kind)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "listPacksJson",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
            JValue::Object(&kind_value),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("listPacksJson failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            Ok(env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_else(|_| "[]".to_string()))
        }
        _ => Ok("[]".to_string()),
    }
}

pub fn host_list_worlds_json(version_id: &str) -> Result<String, String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "listWorldsJson",
        "(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("listWorldsJson failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            Ok(env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_else(|_| "[]".to_string()))
        }
        _ => Ok("[]".to_string()),
    }
}

pub fn host_list_options_json(version_id: &str) -> Result<String, String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "listOptionsJson",
        "(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("listOptionsJson failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            Ok(env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_else(|_| "[]".to_string()))
        }
        _ => Ok("[]".to_string()),
    }
}

pub fn host_set_game_option(version_id: &str, key: &str, value: &str) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let key_value = env
        .new_string(key)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let value_text = env
        .new_string(value)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "setGameOption",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
            JValue::Object(&key_value),
            JValue::Object(&value_text),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("setGameOption failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_restore_default_game_option(version_id: &str, key: &str) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let key_value = env
        .new_string(key)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "restoreDefaultGameOption",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
            JValue::Object(&key_value),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("restoreDefaultGameOption failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_reset_all_game_options(version_id: &str) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "resetAllGameOptions",
        "(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("resetAllGameOptions failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_open_options_import_picker(version_id: &str) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "openOptionsImportPicker",
        "(Landroid/content/Context;Ljava/lang/String;)V",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_open_options_export_picker(version_id: &str) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "openOptionsExportPicker",
        "(Landroid/content/Context;Ljava/lang/String;)V",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_list_servers_json(version_id: &str) -> Result<String, String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "listServersJson",
        "(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("listServersJson failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            Ok(env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_else(|_| "[]".to_string()))
        }
        _ => Ok("[]".to_string()),
    }
}

pub fn host_add_server(
    version_id: &str,
    name: &str,
    address: &str,
    port: &str,
) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let name_value = env
        .new_string(name)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let address_value = env
        .new_string(address)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let port_value = env
        .new_string(port)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "addServer",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
            JValue::Object(&name_value),
            JValue::Object(&address_value),
            JValue::Object(&port_value),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("addServer failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_update_server(
    version_id: &str,
    key: &str,
    name: &str,
    address: &str,
    port: &str,
) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let key_value = env
        .new_string(key)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let name_value = env
        .new_string(name)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let address_value = env
        .new_string(address)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let port_value = env
        .new_string(port)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "updateServer",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
            JValue::Object(&key_value),
            JValue::Object(&name_value),
            JValue::Object(&address_value),
            JValue::Object(&port_value),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("updateServer failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_delete_server(version_id: &str, key: &str) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let key_value = env
        .new_string(key)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "deleteServer",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
            JValue::Object(&key_value),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("deleteServer failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_delete_library_item(
    version_id: &str,
    kind: &str,
    path: &str,
) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let version = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let kind_value = env
        .new_string(kind)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let path_value = env
        .new_string(path)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "deleteLibraryItem",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&version),
            JValue::Object(&kind_value),
            JValue::Object(&path_value),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("deleteLibraryItem failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_open_skin_picker() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "openSkinPicker",
        "(Landroid/content/Context;)V",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_open_background_picker() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "openBackgroundPicker",
        "(Landroid/content/Context;)V",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_open_plugin_picker() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "openPluginPicker",
        "(Landroid/content/Context;)V",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_import_installed() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "importInstalled",
        "(Landroid/content/Context;)V",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_cancel_import() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, _activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(host_class, "cancelImport", "()V", &[]);
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_is_installed() -> Result<bool, String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "isMinecraftInstalled",
        "(Landroid/content/Context;)Z",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.ok() {
        Some(JValueOwned::Bool(v)) => Ok(v != 0),
        _ => Ok(false),
    }
}

pub fn host_list_accounts_json() -> Result<String, String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "listAccountsJson",
        "(Landroid/content/Context;)Ljava/lang/String;",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("listAccountsJson failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            Ok(env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_else(|_| "[]".to_string()))
        }
        _ => Ok("[]".to_string()),
    }
}

pub fn host_select_account(account_id: &str) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let id = env
        .new_string(account_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "selectAccount",
        "(Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;",
        &[JValue::Object(activity.as_obj()), JValue::Object(&id)],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("selectAccount failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_open_account_login() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "openAccountLogin",
        "(Landroid/content/Context;)V",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_prepare_account() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let res = env.call_static_method(
        host_class,
        "prepareAccountForLaunch",
        "(Landroid/content/Context;)Ljava/lang/String;",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match res.map_err(|e| format!("prepareAccountForLaunch failed: {e}"))? {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn host_start_game(
    version_id: &str,
    version_name: &str,
    version_code: &str,
    status_file: &str,
) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let host_class = host_class()?;
    let s1 = env
        .new_string(version_id)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let s2 = env
        .new_string(version_name)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let s3 = env
        .new_string(version_code)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let s4 = env
        .new_string(status_file)
        .map_err(|e| format!("new_string failed: {e}"))?;
    let res = env.call_static_method(
        host_class,
        "startGame",
        "(Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
        &[
            JValue::Object(activity.as_obj()),
            JValue::Object(&s1),
            JValue::Object(&s2),
            JValue::Object(&s3),
            JValue::Object(&s4),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    let value = res.map_err(|e| format!("startGame failed: {e}"))?;
    match value {
        JValueOwned::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            let text = env
                .get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .unwrap_or_default();
            if text.is_empty() {
                Ok(())
            } else {
                Err(text)
            }
        }
        _ => Ok(()),
    }
}

pub fn export_on_host_event(env: &mut JNIEnv, _class: JClass, kind: jint, message: JString) {
    let message = env
        .get_string(&message)
        .map(|s| s.to_string_lossy().into_owned())
        .unwrap_or_default();
    crate::handle_host_event(kind as i32, message);
}
