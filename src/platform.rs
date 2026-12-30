use jni::objects::{GlobalRef, JClass, JString, JValue, JValueOwned};
#[cfg(target_os = "android")]
use jni::objects::JObject;
use jni::sys::jint;
use jni::{JNIEnv, JavaVM};
use std::path::PathBuf;
use std::sync::OnceLock;

static VM: OnceLock<JavaVM> = OnceLock::new();
static ACTIVITY: OnceLock<GlobalRef> = OnceLock::new();
static FILES_ROOT: OnceLock<PathBuf> = OnceLock::new();

pub const HOST_CLASS: &str = "com/ks/android/minecrft/launcher/KsHost";

#[cfg(target_os = "android")]
pub fn init(app: &slint::android::AndroidApp) -> Result<(), String> {
    let vm_ptr = app.vm_as_ptr() as *mut jni::sys::JavaVM;
    let vm = unsafe { JavaVM::from_raw(vm_ptr) }.map_err(|e| format!("JavaVM init failed: {e}"))?;
    let activity_ptr = app.activity_as_ptr() as jni::sys::jobject;
    let activity = unsafe { JObject::from_raw(activity_ptr) };
    let activity_ref = {
        let env = vm
            .attach_current_thread()
            .map_err(|e| format!("JNI attach failed: {e}"))?;
        env.new_global_ref(activity)
            .map_err(|e| format!("Activity global ref failed: {e}"))?
    };
    let files_root = app
        .internal_data_path()
        .ok_or_else(|| "Android internal data path unavailable".to_string())?;
    let _ = VM.set(vm);
    let _ = ACTIVITY.set(activity_ref);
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

pub fn host_open_picker() -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let res = env.call_static_method(
        HOST_CLASS,
        "openApkPicker",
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
    let res = env.call_static_method(
        HOST_CLASS,
        "importInstalled",
        "(Landroid/content/Context;)V",
        &[JValue::Object(activity.as_obj())],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    Ok(())
}

pub fn host_is_installed() -> Result<bool, String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
    let res = env.call_static_method(
        HOST_CLASS,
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

pub fn host_start_game(
    version_id: &str,
    version_name: &str,
    version_code: &str,
    status_file: &str,
) -> Result<(), String> {
    let vm = vm()?;
    let (mut guard, activity) = activity_and_env(vm)?;
    let env: &mut JNIEnv = &mut guard;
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
        HOST_CLASS,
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
