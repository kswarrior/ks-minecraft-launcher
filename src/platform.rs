use jni::objects::{GlobalRef, JClass, JObject, JString, JValue};
use jni::sys::{jboolean, jint, JNI_TRUE};
use jni::{JNIEnv, JavaVM};
use std::path::PathBuf;
use std::sync::OnceLock;

static VM: OnceLock<JavaVM> = OnceLock::new();
static ACTIVITY: OnceLock<GlobalRef> = OnceLock::new();
static FILES_ROOT: OnceLock<PathBuf> = OnceLock::new();

pub const HOST_CLASS: &str = "com/ks/android/minecrft/launcher/KsHost";

pub fn init(app: &slint::android::AndroidApp) -> Result<(), String> {
    let vm_ptr = app.vm_as_ptr() as *mut jni::sys::JavaVM;
    let vm = unsafe { JavaVM::from_raw(vm_ptr) }.map_err(|e| format!("JavaVM init failed: {e}"))?;
    let activity_ptr = app.activity_as_ptr() as jni::sys::jobject;
    let activity = unsafe { JObject::from_raw(activity_ptr) };
    let mut env = vm
        .attach_current_thread()
        .map_err(|e| format!("JNI attach failed: {e}"))?;
    let activity_ref = env
        .new_global_ref(activity)
        .map_err(|e| format!("Activity global ref failed: {e}"))?;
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
                .and_then(|v| v.l().ok())
                .and_then(|o| env.get_string(&JString::from(o)).ok())
                .map(|s| s.to_string_lossy().into_owned())
                .unwrap_or_else(|| "Java exception".to_string());
            text
        }
        Err(_) => "JNI exception check failed".to_string(),
    }
}

fn host_call_string(method: &str, sig: &str, args: &[JValue]) -> Result<String, String> {
    let vm = VM.get().ok_or_else(|| "Platform not initialized".to_string())?;
    let activity = ACTIVITY
        .get()
        .ok_or_else(|| "Activity not initialized".to_string())?;
    let mut guard = vm
        .attach_current_thread()
        .map_err(|e| format!("JNI attach failed: {e}"))?;
    let env: &mut JNIEnv = &mut guard;
    let jstr = |env: &mut JNIEnv, s: &str| -> Result<JString<'static>, String> {
        env.new_string(s)
            .map_err(|e| format!("new_string failed: {e}"))
    };
    let result = match args.len() {
        0 => env.call_static_method(HOST_CLASS, method, sig, &[JValue::Object(activity.as_obj())]),
        1 => {
            let a0 = jstr(env, args[0].l().map(|_| "").unwrap_or(""))?;
            Err::<(), String>("unreachable".to_string()).ok();
            let _ = a0;
            return Err("unsupported".to_string());
        }
        _ => return Err("unsupported args".to_string()),
    };
    let value = match result {
        Ok(v) => v,
        Err(e) => {
            let msg = java_exception_text(env);
            return Err(format!("{method} failed: {msg} ({e})"));
        }
    };
    if env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    match value {
        JValue::Object(o) if !o.is_null() => {
            let s = JString::from(o);
            env.get_string(&s)
                .map(|v| v.to_string_lossy().into_owned())
                .map_err(|e| format!("get_string failed: {e}"))
        }
        _ => Ok(String::new()),
    }
}

pub fn host_open_picker() -> Result<(), String> {
    let vm = VM.get().ok_or_else(|| "Platform not initialized".to_string())?;
    let activity = ACTIVITY
        .get()
        .ok_or_else(|| "Activity not initialized".to_string())?;
    let mut guard = vm
        .attach_current_thread()
        .map_err(|e| format!("JNI attach failed: {e}"))?;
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
    let vm = VM.get().ok_or_else(|| "Platform not initialized".to_string())?;
    let activity = ACTIVITY
        .get()
        .ok_or_else(|| "Activity not initialized".to_string())?;
    let mut guard = vm
        .attach_current_thread()
        .map_err(|e| format!("JNI attach failed: {e}"))?;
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
    let vm = VM.get().ok_or_else(|| "Platform not initialized".to_string())?;
    let activity = ACTIVITY
        .get()
        .ok_or_else(|| "Activity not initialized".to_string())?;
    let mut guard = vm
        .attach_current_thread()
        .map_err(|e| format!("JNI attach failed: {e}"))?;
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
    match res.ok().and_then(|v| v.z().ok()) {
        Some(v) => Ok(v),
        None => Ok(false),
    }
}

pub fn host_start_game(
    version_id: &str,
    version_name: &str,
    version_code: &str,
    status_file: &str,
) -> Result<(), String> {
    let vm = VM.get().ok_or_else(|| "Platform not initialized".to_string())?;
    let activity = ACTIVITY
        .get()
        .ok_or_else(|| "Activity not initialized".to_string())?;
    let mut guard = vm
        .attach_current_thread()
        .map_err(|e| format!("JNI attach failed: {e}"))?;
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
            JValue::Object(&JObject::from(s1)),
            JValue::Object(&JObject::from(s2)),
            JValue::Object(&JObject::from(s3)),
            JValue::Object(&JObject::from(s4)),
        ],
    );
    if res.is_err() || env.exception_check().unwrap_or(false) {
        return Err(java_exception_text(env));
    }
    let value = res.map_err(|e| format!("startGame failed: {e}"))?;
    match value {
        JValue::Object(o) if !o.is_null() => {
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

#[allow(dead_code)]
fn _keep_jni_types(_: jboolean, _: jint) -> jboolean {
    JNI_TRUE
}

pub fn export_on_host_event(_env: &mut JNIEnv, _class: JClass, kind: jint, message: JString) {
    let message = _env
        .get_string(&message)
        .map(|s| s.to_string_lossy().into_owned())
        .unwrap_or_default();
    crate::handle_host_event(kind as i32, message);
}

// Avoid unused warnings for helper referenced only on some cfg paths.
#[allow(dead_code)]
fn _unused() {
    let _ = host_call_string;
}
