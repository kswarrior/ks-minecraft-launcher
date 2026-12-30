package org.levimc.launcher.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import com.ks.android.minecrft.launcher.KsApplication;

import org.json.JSONObject;

import java.lang.reflect.Method;

/**
 * Java bridge consumed by the bundled gxcore runtime.
 *
 * The class name, package, and public method descriptors must stay compatible
 * with LeviLauncher's NativeBridgeHelper because libgxcore.so looks them up by
 * name through JNI.
 */
public final class NativeBridgeHelper {
    private static final String TAG = "KsNativeBridge";
    private static volatile boolean gxcoreLoaded = false;
    private static volatile String lastLoadError = "";

    private NativeBridgeHelper() {
    }

    public static Context getAppContext() {
        Context context = KsApplication.getAppContext();
        if (context != null) {
            return context;
        }
        try {
            Class<?> activityThread = Class.forName("android.app.ActivityThread");
            Method currentApplication = activityThread.getMethod("currentApplication");
            Object value = currentApplication.invoke(null);
            if (value instanceof Context) {
                return (Context) value;
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to resolve ActivityThread.currentApplication", error);
        }
        throw new IllegalStateException("KS MCL application context is unavailable");
    }

    public static boolean ensureGxCoreLoaded() {
        if (gxcoreLoaded) {
            return true;
        }
        synchronized (NativeBridgeHelper.class) {
            if (gxcoreLoaded) {
                return true;
            }
            try {
                Context context = getAppContext();
                Log.i(TAG, "Loading bundled libgxcore.so for " + context.getPackageName()
                        + " pid=" + android.os.Process.myPid()
                        + " uid=" + android.os.Process.myUid());
                System.loadLibrary("gxcore");
                gxcoreLoaded = true;
                lastLoadError = "";
                Log.i(TAG, "Loaded bundled libgxcore.so");
                return true;
            } catch (Throwable error) {
                lastLoadError = error.getClass().getSimpleName() + ": " + safeMessage(error);
                Log.e(TAG, "Unable to load bundled libgxcore.so: " + lastLoadError, error);
                return false;
            }
        }
    }

    public static boolean scanImage(String inputPath) {
        if (!ensureGxCoreLoaded()) {
            return false;
        }
        return nativeScanImage(inputPath);
    }

    public static boolean rewriteImage(String inputPath, String outputPath) {
        if (!ensureGxCoreLoaded()) {
            return false;
        }
        return nativeRewriteImage(inputPath, outputPath);
    }

    public static boolean bootstrapGxCore() {
        if (!ensureGxCoreLoaded()) {
            return false;
        }
        try {
            Log.i(TAG, "Calling nativeBootstrapGxCore");
            nativeBootstrapGxCore();
            Log.i(TAG, "nativeBootstrapGxCore completed");
            return true;
        } catch (Throwable error) {
            lastLoadError = error.getClass().getSimpleName() + ": " + safeMessage(error);
            Log.e(TAG, "gxcore bootstrap failed: " + lastLoadError, error);
            return false;
        }
    }

    public static void loadMinecraftRuntime(String libraryPath, String telemetryPath) {
        if (!ensureGxCoreLoaded()) {
            throw new UnsatisfiedLinkError(
                    "Failed to load gxcore for the Minecraft runtime: " + lastLoadError);
        }
        Log.i(TAG, "Calling nativeLoadMinecraftRuntime path=" + libraryPath
                + " telemetry=" + telemetryPath);
        String error = nativeLoadMinecraftRuntime(libraryPath, telemetryPath);
        if (error != null) {
            lastLoadError = "nativeLoadMinecraftRuntime: " + error;
            Log.e(TAG, "nativeLoadMinecraftRuntime failed: " + error);
            throw new UnsatisfiedLinkError(error);
        }
        Log.i(TAG, "nativeLoadMinecraftRuntime completed");
    }

    public static SharedPreferences getPrefs(String name) {
        return getAppContext().getSharedPreferences(name, Context.MODE_PRIVATE);
    }

    public static boolean getBoolean(String prefsName, String key, boolean defaultValue) {
        try {
            return getPrefs(prefsName).getBoolean(key, defaultValue);
        } catch (Throwable error) {
            return defaultValue;
        }
    }

    public static boolean getBoolean$default(
            String prefsName,
            String key,
            boolean defaultValue,
            int mask,
            Object marker) {
        if ((mask & 4) != 0) {
            defaultValue = false;
        }
        return getBoolean(prefsName, key, defaultValue);
    }

    public static void putBoolean(String prefsName, String key, boolean value) {
        try {
            getPrefs(prefsName).edit().putBoolean(key, value).apply();
        } catch (Throwable ignored) {
        }
    }

    public static String getString(String prefsName, String key, String defaultValue) {
        try {
            return getPrefs(prefsName).getString(key, defaultValue);
        } catch (Throwable error) {
            return defaultValue;
        }
    }

    public static String getString$default(
            String prefsName,
            String key,
            String defaultValue,
            int mask,
            Object marker) {
        if ((mask & 4) != 0) {
            defaultValue = null;
        }
        return getString(prefsName, key, defaultValue);
    }

    public static void putString(String prefsName, String key, String value) {
        try {
            getPrefs(prefsName).edit().putString(key, value).apply();
        } catch (Throwable ignored) {
        }
    }

    public static boolean isLauncherManagedLoginEnabled() {
        try {
            String json = getString("feature_settings", "settings_json", null);
            if (json != null && !json.isEmpty()) {
                return new JSONObject(json).optBoolean("launcherManagedMcLoginEnabled", false);
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to read launcher login setting", error);
        }
        return false;
    }

    public static void showInvalidLicenseOverlay() {
        Context context = null;
        try {
            context = getAppContext();
            final Context toastContext = context;
            new Handler(Looper.getMainLooper()).post(() -> {
                try {
                    Toast.makeText(
                            toastContext,
                            "Non-genuine Minecraft detected. Ensure Minecraft is from Google Play Store",
                            Toast.LENGTH_LONG).show();
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable error) {
            Log.w(TAG, "Unable to show license warning", error);
        }
    }

    public static String getLastLoadError() {
        return lastLoadError;
    }

    private static String safeMessage(Throwable error) {
        Throwable current = error;
        String message = null;
        while (current != null) {
            if (current.getMessage() != null && !current.getMessage().trim().isEmpty()) {
                message = current.getMessage().trim();
            }
            current = current.getCause();
        }
        return message == null ? error.getClass().getSimpleName() : message;
    }

    private static native boolean nativeScanImage(String inputPath);

    private static native boolean nativeRewriteImage(String inputPath, String outputPath);

    private static native void nativeBootstrapGxCore();

    private static native String nativeLoadMinecraftRuntime(String libraryPath, String telemetryPath);
}
