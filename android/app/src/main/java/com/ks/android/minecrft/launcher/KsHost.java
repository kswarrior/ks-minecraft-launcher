package com.ks.android.minecrft.launcher;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;
import org.levimc.launcher.core.auth.MsftAccountStore;
import org.levimc.launcher.core.auth.MsftAuthManager;
import org.levimc.launcher.util.NativeImageGuard;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * JNI entry points used by the Rust side for imports, game launching and
 * communication with the launcher UI.
 */
public final class KsHost {
    public static final String MC_PACKAGE_NAME = "com.mojang.minecraftpe";
    private static final String TAG = "KsHost";
    private static final String ABI = "arm64-v8a";
    private static final Object IMPORT_LOCK = new Object();
    private static volatile boolean IMPORT_CANCELLED = false;
    private static volatile int LAST_IMPORT_PROGRESS = -1;
    private static volatile String LAST_IMPORT_STATUS = "";
    private static final Object PACK_IMPORT_LOCK = new Object();
    private static volatile int PACK_PICKER_KIND = 0;
    private static volatile String PACK_PICKER_VERSION_ID = "";
    private static volatile int PACK_IMPORT_SEQUENCE = 0;
    private static final Object OPTIONS_LOCK = new Object();
    private static volatile String OPTIONS_PICKER_VERSION_ID = "";
    private static final int MAX_OPTIONS_FILE_BYTES = 2 * 1024 * 1024;
    private static final int MAX_PLUGIN_FILE_BYTES = 256 * 1024;
    private static final int MAX_PLUGIN_PACKAGE_BYTES = 64 * 1024 * 1024;

    private static final class ImportCancelledException extends IOException {
        ImportCancelledException() {
            super("Import cancelled");
        }
    }

    private static final class PackImportProgress {
        private int lastPercent = -1;
        private String lastMessage = "";

        void report(int percent, String message) {
            int clamped = Math.max(0, Math.min(100, percent));
            if (clamped < lastPercent) {
                clamped = lastPercent;
            }
            String text = message == null ? "" : message;
            if (clamped == lastPercent && text.equals(lastMessage)) {
                return;
            }
            lastPercent = clamped;
            lastMessage = text;
            emit(12, "progress|" + clamped + "|" + text);
        }
    }

    private KsHost() {
    }

    public static native void nativeOnHostEvent(int kind, String message);

    static void emit(int kind, String message) {
        try {
            nativeOnHostEvent(kind, message == null ? "" : message);
        } catch (Throwable error) {
            Log.e(TAG, "Unable to deliver host event " + kind, error);
        }
    }

    public static void openApkPicker(Context context) {
        if (!(context instanceof Activity)) {
            throw new IllegalArgumentException("APK picker requires an Activity context");
        }
        IMPORT_CANCELLED = false;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ((Activity) context).startActivityForResult(intent, KsNativeActivity.REQUEST_PICK_APK);
    }

    public static void onApkPickerResult(Context context, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            emit(2, "Import cancelled");
            return;
        }
        final Uri uri = data.getData();
        final Context appContext = context.getApplicationContext();
        Thread thread = new Thread(() -> {
            synchronized (IMPORT_LOCK) {
                if (IMPORT_CANCELLED) {
                    emit(2, "Import cancelled");
                    return;
                }
                importFromUri(appContext, uri);
            }
        }, "ks-import-apk");
        thread.start();
    }

    public static void openSkinPicker(Context context) {
        if (!(context instanceof Activity)) {
            throw new IllegalArgumentException("Skin picker requires an Activity context");
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ((Activity) context).startActivityForResult(intent, KsNativeActivity.REQUEST_PICK_SKIN);
    }

    public static void onSkinPickerResult(Context context, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            emit(8, "Skin import cancelled");
            return;
        }
        final Uri uri = data.getData();
        final Context appContext = context.getApplicationContext();
        Thread thread = new Thread(() -> {
            try {
                File dir = new File(new File(appContext.getFilesDir(), "ksmcl"), "skins");
                if (!dir.isDirectory() && !dir.mkdirs()) {
                    throw new IOException("Could not create skin folder");
                }
                File dest = new File(dir, "custom_skin.png");
                File temp = new File(dir, ".custom_skin.tmp");
                try (InputStream input = appContext.getContentResolver().openInputStream(uri);
                     OutputStream output = new FileOutputStream(temp)) {
                    if (input == null) {
                        throw new IOException("Could not open selected skin");
                    }
                    long copied = copyStream(input, output);
                    if (copied <= 0) {
                        throw new IOException("Selected skin is empty");
                    }
                }
                if (dest.exists()) {
                    dest.delete();
                }
                if (!temp.renameTo(dest)) {
                    try (InputStream in = new FileInputStream(temp);
                         OutputStream out = new FileOutputStream(dest)) {
                        copyStream(in, out);
                    }
                    temp.delete();
                }
                emit(7, dest.getAbsolutePath());
            } catch (Throwable error) {
                emit(8, "Skin import failed: " + describe(error));
            }
        }, "ks-import-skin");
        thread.start();
    }

    public static void openBackgroundPicker(Context context) {
        if (!(context instanceof Activity)) {
            throw new IllegalArgumentException("Background picker requires an Activity context");
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ((Activity) context).startActivityForResult(intent, KsNativeActivity.REQUEST_PICK_BACKGROUND);
    }

    public static void onBackgroundPickerResult(Context context, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            emit(10, "Background import cancelled");
            return;
        }
        final Uri uri = data.getData();
        final Context appContext = context.getApplicationContext();
        Thread thread = new Thread(() -> {
            try {
                File dir = new File(new File(appContext.getFilesDir(), "ksmcl"), "backgrounds");
                if (!dir.isDirectory() && !dir.mkdirs()) {
                    throw new IOException("Could not create background folder");
                }
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
                    if (in == null) {
                        throw new IOException("Could not open selected image");
                    }
                    BitmapFactory.decodeStream(in, null, bounds);
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    throw new IOException("Selected file is not a valid image");
                }
                int sample = 1;
                int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
                while (maxDim / sample > 2048) {
                    sample *= 2;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                Bitmap bitmap;
                try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
                    if (in == null) {
                        throw new IOException("Could not open selected image");
                    }
                    bitmap = BitmapFactory.decodeStream(in, null, opts);
                }
                if (bitmap == null) {
                    throw new IOException("Selected file is not a valid image");
                }
                File dest = new File(dir, "custom_background.png");
                File temp = new File(dir, ".custom_background.tmp");
                try (OutputStream output = new BufferedOutputStream(new FileOutputStream(temp))) {
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                        bitmap.recycle();
                        throw new IOException("Could not encode background image");
                    }
                    output.flush();
                } finally {
                    bitmap.recycle();
                }
                if (dest.exists() && !dest.delete()) {
                    temp.delete();
                    throw new IOException("Could not replace background image");
                }
                if (!temp.renameTo(dest)) {
                    try (InputStream in = new FileInputStream(temp);
                         OutputStream out = new BufferedOutputStream(new FileOutputStream(dest))) {
                        copyStream(in, out);
                        out.flush();
                    }
                    temp.delete();
                }
                emit(9, dest.getAbsolutePath());
            } catch (Throwable error) {
                emit(10, "Background import failed: " + describe(error));
            }
        }, "ks-import-background");
        thread.start();
    }

    public static void openPluginPicker(Context context) {
        if (!(context instanceof Activity)) {
            throw new IllegalArgumentException("Plugin picker requires an Activity context");
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ((Activity) context).startActivityForResult(intent, KsNativeActivity.REQUEST_PICK_PLUGIN);
    }

    public static void onPluginPickerResult(Context context, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            emit(14, "cancelled");
            return;
        }
        final Uri uri = data.getData();
        final Context appContext = context.getApplicationContext();
        Thread thread = new Thread(() -> {
            File raw = null;
            File temp = null;
            try {
                File dir = new File(new File(appContext.getFilesDir(), "ksmcl"), "plugins");
                ensureDir(dir, "plugin");
                raw = new File(dir, ".import-" + UUID.randomUUID() + ".pkg");
                long copied = 0;
                try (InputStream input = appContext.getContentResolver().openInputStream(uri);
                     OutputStream output = new BufferedOutputStream(new FileOutputStream(raw))) {
                    if (input == null) {
                        throw new IOException("Could not open selected plugin");
                    }
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        copied += count;
                        if (copied > MAX_PLUGIN_PACKAGE_BYTES) {
                            throw new IOException("Plugin package is too large (maximum 64 MB)");
                        }
                        output.write(buffer, 0, count);
                    }
                }
                if (copied <= 0) {
                    throw new IOException("Selected plugin file is empty");
                }
                if (isZipPluginPackage(raw)) {
                    temp = new File(dir, ".import-" + UUID.randomUUID() + ".json");
                    extractPluginJsonFromPackage(raw, temp);
                } else {
                    if (copied > MAX_PLUGIN_FILE_BYTES) {
                        throw new IOException("Plugin file is too large (maximum 256 KB)");
                    }
                    temp = new File(dir, ".import-" + UUID.randomUUID() + ".json");
                    if (!raw.renameTo(temp)) {
                        try (InputStream in = new FileInputStream(raw);
                             OutputStream out = new BufferedOutputStream(new FileOutputStream(temp))) {
                            copyStream(in, out);
                        }
                    }
                    raw = null;
                }
                emit(14, "import|" + temp.getAbsolutePath());
                temp = null;
            } catch (Throwable error) {
                emit(14, "error|" + describe(error));
            } finally {
                if (raw != null && raw.exists()) {
                    raw.delete();
                }
                if (temp != null && temp.exists()) {
                    temp.delete();
                }
            }
        }, "ks-import-plugin");
        thread.start();
    }

    private static boolean isZipPluginPackage(File file) {
        try (InputStream in = new FileInputStream(file)) {
            byte[] header = new byte[4];
            int read = in.read(header);
            return read >= 2 && header[0] == 'P' && header[1] == 'K';
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void extractPluginJsonFromPackage(File packageFile, File destination)
            throws IOException {
        try (ZipFile zip = new ZipFile(packageFile)) {
            ZipEntry chosen = null;
            ZipEntry fallback = null;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry == null || entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if (name == null || name.startsWith("__MACOSX/")
                        || name.endsWith("/.DS_Store")) {
                    continue;
                }
                String normalized = name.replace('\\', '/');
                String base = normalized.contains("/")
                        ? normalized.substring(normalized.lastIndexOf('/') + 1)
                        : normalized;
                if (base.equalsIgnoreCase("plugin.json")) {
                    chosen = entry;
                    break;
                }
                if (base.equalsIgnoreCase("manifest.json") && fallback == null) {
                    fallback = entry;
                } else if (base.toLowerCase(Locale.ROOT).endsWith(".json")
                        && fallback == null) {
                    fallback = entry;
                }
            }
            if (chosen == null) {
                chosen = fallback;
            }
            if (chosen == null) {
                throw new IOException(
                        "Plugin package must contain plugin.json or manifest.json");
            }
            long total = 0;
            try (InputStream in = zip.getInputStream(chosen);
                 OutputStream out = new BufferedOutputStream(new FileOutputStream(destination))) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    total += count;
                    if (total > MAX_PLUGIN_FILE_BYTES) {
                        throw new IOException("Plugin JSON is too large (maximum 256 KB)");
                    }
                    out.write(buffer, 0, count);
                }
            }
            if (total <= 0) {
                throw new IOException("Plugin JSON inside package is empty");
            }
        } catch (IOException error) {
            if (destination.exists()) {
                destination.delete();
            }
            throw error;
        } catch (Throwable error) {
            if (destination.exists()) {
                destination.delete();
            }
            throw new IOException("Invalid plugin package: " + describe(error));
        }
    }

    public static void importInstalled(Context context) {
        final Context appContext = context.getApplicationContext();
        IMPORT_CANCELLED = false;
        Thread thread = new Thread(() -> {
            synchronized (IMPORT_LOCK) {
                importInstalledInternal(appContext);
            }
        }, "ks-import-installed");
        thread.start();
    }

    public static boolean isMinecraftInstalled(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            pm.getPackageInfo(MC_PACKAGE_NAME, 0);
            return true;
        } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {
            return false;
        }
    }

    public static void notifyResumed() {
        emit(4, "");
    }

    public static String listAccountsJson(Context context) {
        JSONArray array = new JSONArray();
        try {
            for (MsftAccountStore.MsftAccount account
                    : MsftAccountStore.list(context.getApplicationContext())) {
                JSONObject item = new JSONObject();
                item.put("id", account.id == null ? "" : account.id);
                String name = account.minecraftUsername;
                if (name == null || name.trim().isEmpty()) {
                    name = account.xboxGamertag;
                }
                if (name == null || name.trim().isEmpty()) {
                    name = "Account";
                }
                item.put("name", name);
                item.put("active", account.active);
                array.put(item);
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to read saved accounts", error);
        }
        return array.toString();
    }

    public static String selectAccount(Context context, String id) {
        try {
            MsftAuthManager.ensureLauncherManagedLoginEnabled(context.getApplicationContext());
            MsftAccountStore.selectSavedAccount(context.getApplicationContext(), id);
            return "";
        } catch (Throwable error) {
            Log.e(TAG, "Unable to select account", error);
            return MsftAuthManager.describeError(error);
        }
    }

    public static void openAccountLogin(final Context context) {
        final Context hostContext = context instanceof Activity
                ? context
                : context.getApplicationContext();
        final boolean needsNewTask = !(hostContext instanceof Activity);
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                Intent intent = new Intent(hostContext, AccountLoginActivity.class);
                if (needsNewTask) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                }
                hostContext.startActivity(intent);
            } catch (Throwable error) {
                Log.e(TAG, "Unable to open Microsoft sign-in", error);
                emit(6, "Could not open Microsoft sign-in: " + describe(error));
            }
        });
    }

    public static String prepareAccountForLaunch(Context context) {
        try {
            MsftAuthManager.prepareAccountForLaunch(context.getApplicationContext());
            return "";
        } catch (Throwable error) {
            Log.e(TAG, "Unable to prepare Microsoft account for launch", error);
            return MsftAuthManager.describeError(error);
        }
    }

    /**
     * Starts the Minecraft host activity. Returns null on success, or a
     * human-readable error string to display on the launching screen.
     */
    public static String startGame(
            Context context,
            String versionId,
            String versionName,
            String versionCode,
            String statusFile) {
        try {
            File filesRoot = context.getFilesDir();
            File versionsRoot = new File(new File(filesRoot, "ksmcl"), "versions");
            File versionDir = resolveVersionDir(versionsRoot, versionId);
            if (versionDir == null || !versionDir.isDirectory()) {
                return "Imported Minecraft version was not found";
            }
            File baseApk = new File(versionDir, "base.apk");
            File libDir = new File(new File(versionDir, "libs"), ABI);
            if (!baseApk.isFile()) {
                return "Minecraft base APK is missing from " + versionDir.getName();
            }
            if (!new File(libDir, "libminecraftpe.so").isFile()) {
                return "Minecraft arm64-v8a libraries are missing from " + versionDir.getName();
            }

            File dataDir = new File(versionDir, "game_data");
            File gameFilesDir = new File(versionDir, "game_files");
            File cacheDir = new File(versionDir, "game_cache");
            File externalRoot = context.getExternalFilesDir(null);
            if (externalRoot == null) {
                externalRoot = new File(context.getFilesDir(), "external_fallback");
            }
            File externalDir = new File(new File(externalRoot, "ksmcl"), versionId);
            ensureDir(dataDir, "game data");
            ensureDir(gameFilesDir, "game files");
            ensureDir(cacheDir, "game cache");
            ensureDir(externalDir, "game external files");
            File obbDir = null;
            File obbRoot = context.getObbDir();
            if (obbRoot != null) {
                File candidate = new File(new File(obbRoot, "ksmcl"), versionId);
                try {
                    ensureDir(candidate, "game obb");
                    obbDir = candidate;
                } catch (IOException ignored) {
                }
            }
            if (obbDir == null) {
                obbDir = new File(new File(new File(externalRoot, "obb"), "ksmcl"), versionId);
                ensureDir(obbDir, "game obb");
            }

            ArrayList<String> splitApks = new ArrayList<>();
            File splitsDir = new File(versionDir, "splits");
            File[] splits = splitsDir.listFiles();
            if (splits != null) {
                List<File> sorted = new ArrayList<>();
                for (File split : splits) {
                    if (split.isFile() && split.getName().endsWith(".apk")) {
                        sorted.add(split);
                    }
                }
                Collections.sort(sorted, (a, b) -> a.getName().compareTo(b.getName()));
                for (File split : sorted) {
                    splitApks.add(split.getAbsolutePath());
                }
            }

            Intent intent = new Intent(context, GameHostActivity.class);
            if (!(context instanceof Activity)) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            intent.putExtra(GameHostActivity.EXTRA_VERSION_ID, versionId);
            intent.putExtra(GameHostActivity.EXTRA_VERSION_NAME,
                    versionName == null ? "" : versionName);
            intent.putExtra(GameHostActivity.EXTRA_VERSION_CODE,
                    versionCode == null ? "" : versionCode);
            intent.putExtra(GameHostActivity.EXTRA_BASE_APK, baseApk.getAbsolutePath());
            intent.putStringArrayListExtra(GameHostActivity.EXTRA_SPLIT_APKS, splitApks);
            intent.putExtra(GameHostActivity.EXTRA_LIB_DIR, libDir.getAbsolutePath());
            intent.putExtra(GameHostActivity.EXTRA_FILES_DIR, gameFilesDir.getAbsolutePath());
            intent.putExtra(GameHostActivity.EXTRA_DATA_DIR, dataDir.getAbsolutePath());
            intent.putExtra(GameHostActivity.EXTRA_CACHE_DIR, cacheDir.getAbsolutePath());
            intent.putExtra(GameHostActivity.EXTRA_EXTERNAL_FILES_DIR, externalDir.getAbsolutePath());
            intent.putExtra(GameHostActivity.EXTRA_OBB_DIR, obbDir.getAbsolutePath());
            intent.putExtra(GameHostActivity.EXTRA_STATUS_FILE,
                    statusFile == null ? "" : statusFile);
            int appTheme = readThemeColor(filesRoot, "theme_color", 0xFF006400);
            int menuTheme = readThemeColor(filesRoot, "menu_theme_color", appTheme);
            intent.putExtra(GameHostActivity.EXTRA_THEME_COLOR, menuTheme);
            intent.putExtra(GameHostActivity.EXTRA_MENU_BLUR,
                    readThemeFloat(filesRoot, "menu_blur", 18f));
            intent.putExtra(GameHostActivity.EXTRA_MENU_OPACITY,
                    readThemeFloat(filesRoot, "menu_opacity", 78f));
            intent.putExtra(GameHostActivity.EXTRA_MENU_CARD_BLUR,
                    readThemeFloat(filesRoot, "menu_card_blur", 18f));
            intent.putExtra(GameHostActivity.EXTRA_MENU_CARD_OPACITY,
                    readThemeFloat(filesRoot, "menu_card_opacity", 78f));
            intent.putExtra(GameHostActivity.EXTRA_MENU_SURFACE_STYLE,
                    readThemeInt(filesRoot, "menu_surface_style", 1));
            intent.putExtra(GameHostActivity.EXTRA_MENU_BUTTON_STYLE,
                    readThemeInt(filesRoot, "menu_button_style", 1));
            intent.putExtra(GameHostActivity.EXTRA_MENU_DROPDOWN_STYLE,
                    readThemeInt(filesRoot, "menu_dropdown_style", 1));
            intent.putExtra(GameHostActivity.EXTRA_MENU_TOGGLE_STYLE,
                    readThemeInt(filesRoot, "menu_toggle_style", 1));
            intent.putExtra(GameHostActivity.EXTRA_MENU_SLIDER_STYLE,
                    readThemeInt(filesRoot, "menu_slider_style", 1));
            intent.putExtra(GameHostActivity.EXTRA_MENU_CARD_STYLE,
                    readThemeInt(filesRoot, "menu_card_style", 1));
            intent.putExtra(GameHostActivity.EXTRA_PLUGINS,
                    readEnabledPluginsJson(filesRoot));
            context.startActivity(intent);
            return null;
        } catch (Throwable error) {
            Log.e(TAG, "Could not start game activity", error);
            return "Could not start Minecraft: " + describe(error);
        }
    }

    private static int readThemeColor(File filesRoot, String key, int fallback) {
        try {
            File file = new File(new File(filesRoot, "ksmcl"), "theme.properties");
            if (!file.isFile()) {
                return fallback;
            }
            String raw = new String(readAllBytes(file), StandardCharsets.UTF_8);
            String prefix = key + "=";
            for (String line : raw.split("\r?\n")) {
                String trimmed = line.trim();
                if (trimmed.startsWith(prefix)) {
                    String hex = trimmed.substring(prefix.length()).trim();
                    if (hex.startsWith("#")) {
                        hex = hex.substring(1);
                    }
                    if (hex.length() == 6) {
                        return 0xFF000000 | Integer.parseInt(hex, 16);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static int readThemeInt(File filesRoot, String key, int fallback) {
        try {
            File file = new File(new File(filesRoot, "ksmcl"), "theme.properties");
            if (!file.isFile()) {
                return fallback;
            }
            String raw = new String(readAllBytes(file), StandardCharsets.UTF_8);
            String prefix = key + "=";
            for (String line : raw.split("\r?\n")) {
                String trimmed = line.trim();
                if (trimmed.startsWith(prefix)) {
                    return Integer.parseInt(trimmed.substring(prefix.length()).trim());
                }
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static float readThemeFloat(File filesRoot, String key, float fallback) {
        try {
            File file = new File(new File(filesRoot, "ksmcl"), "theme.properties");
            if (!file.isFile()) {
                return fallback;
            }
            String raw = new String(readAllBytes(file), StandardCharsets.UTF_8);
            String prefix = key + "=";
            for (String line : raw.split("\r?\n")) {
                String trimmed = line.trim();
                if (trimmed.startsWith(prefix)) {
                    return Float.parseFloat(trimmed.substring(prefix.length()).trim());
                }
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static String readEnabledPluginsJson(File filesRoot) {
        JSONArray plugins = new JSONArray();
        try {
            File dir = new File(new File(filesRoot, "ksmcl"), "plugins");
            File[] files = dir.listFiles();
            if (files == null) {
                return plugins.toString();
            }
            Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
            for (File file : files) {
                if (file == null || !file.isFile() || file.getName().startsWith(".")
                        || !file.getName().endsWith(".json")) {
                    continue;
                }
                try {
                    JSONObject source = new JSONObject(
                            new String(readAllBytes(file), StandardCharsets.UTF_8));
                    if (!source.optBoolean("enabled", true)) {
                        continue;
                    }
                    JSONArray sourceFeatures = source.optJSONArray("features");
                    if (sourceFeatures == null) {
                        continue;
                    }
                    String id = file.getName().substring(0, file.getName().length() - 5);
                    JSONArray features = new JSONArray();
                    for (int i = 0; i < sourceFeatures.length(); i++) {
                        Object entry = sourceFeatures.opt(i);
                        JSONObject feature;
                        if (entry instanceof String) {
                            feature = new JSONObject();
                            feature.put("name", ((String) entry).trim());
                        } else if (entry instanceof JSONObject) {
                            feature = new JSONObject(entry.toString());
                        } else {
                            continue;
                        }
                        String name = feature.optString("name",
                                feature.optString("label",
                                        feature.optString("title",
                                                feature.optString("id", "")))).trim();
                        if (name.isEmpty()) {
                            continue;
                        }
                        feature.put("name", name);
                        if (feature.optString("id", "").trim().isEmpty()) {
                            feature.put("id", "feature-" + (i + 1));
                        }
                        features.put(feature);
                    }
                    if (features.length() == 0) {
                        continue;
                    }
                    JSONObject entry = new JSONObject();
                    entry.put("id", id);
                    entry.put("name", source.optString("name", "Plugin").trim());
                    entry.put("version", source.optString("version", "1.0.0").trim());
                    entry.put("script", source.optString("script", ""));
                    entry.put("features", features);
                    if (source.has("config")) {
                        entry.put("config", source.opt("config"));
                    }
                    plugins.put(entry);
                } catch (Throwable error) {
                    Log.w(TAG, "Skipping invalid plugin file " + file.getName(), error);
                }
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to read plugins", error);
        }
        return plugins.toString();
    }

    public static void cancelImport() {
        IMPORT_CANCELLED = true;
    }

    private static void beginImportProgress() {
        LAST_IMPORT_PROGRESS = -1;
        LAST_IMPORT_STATUS = "";
        emitImportProgress(0, "Starting import...");
    }

    private static void emitImportProgress(int percent, String status) {
        int clamped = Math.max(0, Math.min(100, percent));
        String text = status == null ? "" : status;
        if (clamped == LAST_IMPORT_PROGRESS && text.equals(LAST_IMPORT_STATUS)) {
            return;
        }
        LAST_IMPORT_PROGRESS = clamped;
        LAST_IMPORT_STATUS = text;
        emit(11, clamped + "|" + text);
    }

    private static void checkImportCancelled() throws ImportCancelledException {
        if (IMPORT_CANCELLED) {
            throw new ImportCancelledException();
        }
    }

    private static long queryOpenableSize(Context context, Uri uri) {
        try (Cursor cursor = context.getContentResolver().query(
                uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (index >= 0 && !cursor.isNull(index)) {
                    return cursor.getLong(index);
                }
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private static void importFromUri(Context context, Uri uri) {
        beginImportProgress();
        File versionsRoot = versionsRoot(context);
        if (versionsRoot == null) {
            emit(2, "Import failed: storage is unavailable");
            return;
        }
        File staging = new File(versionsRoot, ".staging-" + UUID.randomUUID());
        if (!staging.mkdirs()) {
            emit(2, "Import failed: could not create staging directory");
            return;
        }
        try {
            checkImportCancelled();
            File baseApk = new File(staging, "base.apk");
            long totalBytes = queryOpenableSize(context, uri);
            InputStream raw = context.getContentResolver().openInputStream(uri);
            if (raw == null) {
                throw new IOException("Selected file could not be opened");
            }
            try (InputStream input = new BufferedInputStream(raw);
                 OutputStream output = new BufferedOutputStream(new FileOutputStream(baseApk), 256 * 1024)) {
                copyStreamProgress(input, output, totalBytes, 2, 55, "Copying APK...");
            }
            emitImportProgress(58, "Validating APK...");
            publishImport(context, staging, baseApk, Collections.emptyList(), "apk");
        } catch (ImportCancelledException cancelled) {
            deleteRecursively(staging);
            emit(2, "Import cancelled");
        } catch (Throwable error) {
            deleteRecursively(staging);
            emit(2, "Import failed: " + describe(error));
        }
    }

    private static void importInstalledInternal(Context context) {
        beginImportProgress();
        emitImportProgress(0, "Preparing installed Minecraft...");
        PackageManager pm = context.getPackageManager();
        File versionsRoot = versionsRoot(context);
        if (versionsRoot == null) {
            emit(2, "Import failed: storage is unavailable");
            return;
        }
        File staging = new File(versionsRoot, ".staging-" + UUID.randomUUID());
        try {
            checkImportCancelled();
            ApplicationInfo info = pm.getApplicationInfo(MC_PACKAGE_NAME, 0);
            String sourceDir = info.sourceDir;
            if (sourceDir == null || sourceDir.isEmpty()) {
                throw new IOException("Installed Minecraft has no base APK");
            }
            if (!staging.mkdirs()) {
                throw new IOException("Could not create staging directory");
            }
            File sourceBase = new File(sourceDir);
            String[] splitPaths = info.splitSourceDirs != null
                    ? info.splitSourceDirs
                    : info.splitPublicSourceDirs;
            long totalBytes = Math.max(0L, sourceBase.length());
            if (splitPaths != null) {
                for (String splitPath : splitPaths) {
                    if (splitPath == null || splitPath.isEmpty()) {
                        continue;
                    }
                    File source = new File(splitPath);
                    if (source.isFile()) {
                        totalBytes += Math.max(0L, source.length());
                    }
                }
            }
            File baseApk = new File(staging, "base.apk");
            long copiedBytes = copyFileWithProgress(
                    sourceBase, baseApk, 0L, totalBytes, 2, 55, "Copying installed Minecraft...");

            List<File> splits = new ArrayList<>();
            if (splitPaths != null) {
                File splitsDir = new File(staging, "splits");
                Set<String> usedNames = new HashSet<>();
                int index = 0;
                for (String splitPath : splitPaths) {
                    if (splitPath == null || splitPath.isEmpty()) {
                        continue;
                    }
                    File source = new File(splitPath);
                    if (!source.isFile()) {
                        continue;
                    }
                    String name = sanitizeFileName(source.getName());
                    if (!name.endsWith(".apk")) {
                        name = "split_" + (index++) + ".apk";
                    }
                    while (!usedNames.add(name)) {
                        name = "split_" + (index++) + ".apk";
                    }
                    if (!splitsDir.isDirectory() && !splitsDir.mkdirs()) {
                        throw new IOException("Could not create splits directory");
                    }
                    File dest = new File(splitsDir, name);
                    copiedBytes = copyFileWithProgress(
                            source, dest, copiedBytes, totalBytes, 2, 55,
                            "Copying installed Minecraft...");
                    splits.add(dest);
                }
            }
            emitImportProgress(58, "Validating APK...");
            publishImport(context, staging, baseApk, splits, "installed");
        } catch (ImportCancelledException cancelled) {
            deleteRecursively(staging);
            emit(2, "Import cancelled");
        } catch (PackageManager.NameNotFoundException error) {
            deleteRecursively(staging);
            emit(2, "Minecraft is not installed on this device");
        } catch (Throwable error) {
            deleteRecursively(staging);
            emit(2, "Import failed: " + describe(error));
        }
    }

    private static void publishImport(
            Context context,
            File staging,
            File baseApk,
            List<File> splits,
            String sourceKind) throws IOException {
        PackageManager pm = context.getPackageManager();
        PackageInfo packageInfo = pm.getPackageArchiveInfo(baseApk.getAbsolutePath(), 0);
        if (packageInfo == null || packageInfo.packageName == null) {
            throw new IOException("Selected file is not a valid Android APK");
        }
        if (!MC_PACKAGE_NAME.equals(packageInfo.packageName)) {
            throw new IOException("APK is not Minecraft (" + packageInfo.packageName + ")");
        }
        long versionCode = packageInfo.getLongVersionCode();
        String versionName = packageInfo.versionName;
        if (versionName == null || versionName.trim().isEmpty()) {
            versionName = Long.toString(versionCode);
        }
        versionName = cleanValue(versionName);
        emitImportProgress(60, "Preparing native libraries...");

        File libDir = new File(new File(staging, "libs"), ABI);
        if (!libDir.isDirectory() && !libDir.mkdirs()) {
            throw new IOException("Could not create library directory");
        }

        List<File> apks = new ArrayList<>();
        apks.add(baseApk);
        apks.addAll(splits);
        Set<String> extractable = NativeRuntimeSupport.extractableLibraries(versionName);
        Set<String> extracted = new LinkedHashSet<>();
        int totalLibraries = countExtractableLibraries(apks, extractable, versionName);
        int extractedProgress = 0;
        for (File apk : apks) {
            if (!apk.isFile()) {
                continue;
            }
            try (ZipFile zip = new ZipFile(apk)) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    checkImportCancelled();
                    ZipEntry entry = entries.nextElement();
                    if (entry.isDirectory()) {
                        continue;
                    }
                    String name = entry.getName();
                    String prefix = "lib/" + ABI + "/";
                    if (!name.startsWith(prefix) || !name.endsWith(".so")) {
                        continue;
                    }
                    String fileName = name.substring(prefix.length());
                    if (fileName.isEmpty()
                            || fileName.indexOf('/') >= 0
                            || fileName.indexOf('\\') >= 0
                            || fileName.equals(".")
                            || fileName.equals("..")) {
                        continue;
                    }
                    // Only extract libraries the selected Minecraft version
                    // actually needs, matching LeviLauncher's package
                    // manager. Bundled runtime libraries are supplied by
                    // KS MCL and unrelated APK libraries (for example
                    // integrity helpers) are intentionally ignored.
                    if (!extractable.contains(fileName)) {
                        continue;
                    }
                    if (!extracted.add(fileName)) {
                        continue;
                    }
                    File destination = new File(libDir, fileName);
                    File staged = new File(libDir, fileName + ".tmp");
                    if (staged.exists() && !staged.delete()) {
                        throw new IOException("Could not replace temporary native library: " + fileName);
                    }
                    long expected = entry.getSize();
                    try {
                        try (InputStream input = new BufferedInputStream(zip.getInputStream(entry));
                             OutputStream output = new BufferedOutputStream(
                                     new FileOutputStream(staged), 256 * 1024)) {
                            long copied = copyStreamCancellable(input, output);
                            if (expected >= 0 && copied != expected) {
                                throw new IOException("Incomplete native library: " + fileName
                                        + " (" + copied + "/" + expected + " bytes)");
                            }
                        }
                        if (staged.length() == 0) {
                            throw new IOException("Native library is empty: " + fileName);
                        }
                        NativeImageGuard.publishStagedImage(staged, destination);
                        extractedProgress++;
                        int progress = 60 + (int) Math.round(
                                Math.min(1.0, (double) extractedProgress
                                        / Math.max(1, totalLibraries)) * 30.0);
                        emitImportProgress(progress, "Extracting native libraries...");
                    } catch (IOException error) {
                        throw new IOException("Failed to prepare " + fileName + ": " + describe(error),
                                error);
                    } finally {
                        if (staged.exists()) {
                            staged.delete();
                        }
                    }
                }
            }
        }
        emitImportProgress(92, "Verifying native libraries...");
        List<String> missing = new ArrayList<>();
        for (String name : NativeRuntimeSupport.cacheRequiredLibraries(versionName)) {
            File lib = new File(libDir, name);
            if (!lib.isFile() || lib.length() == 0) {
                missing.add(name);
            }
        }
        if (!missing.isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (String name : missing) {
                if (names.length() > 0) {
                    names.append(", ");
                }
                names.append(name);
            }
            throw new IOException("Minecraft " + versionName
                    + " is missing arm64-v8a libraries: " + names);
        }
        int libCount = 0;
        File[] libFiles = libDir.listFiles();
        if (libFiles != null) {
            for (File lib : libFiles) {
                if (lib.isFile() && lib.getName().endsWith(".so")) {
                    lib.setReadable(true, false);
                    lib.setReadOnly();
                    libCount++;
                }
            }
        }

        emitImportProgress(95, "Finalizing import...");
        String id = makeVersionId(versionName, versionCode);
        long importedAt = System.currentTimeMillis();
        String metadata = "id=" + id + "\n"
                + "version_name=" + versionName + "\n"
                + "version_code=" + versionCode + "\n"
                + "package_name=" + MC_PACKAGE_NAME + "\n"
                + "source=" + sourceKind + "\n"
                + "abi=" + ABI + "\n"
                + "imported_at=" + importedAt + "\n"
                + "lib_count=" + libCount + "\n";
        writeText(new File(staging, "metadata.properties"), metadata);

        File versionsRoot = staging.getParentFile();
        if (versionsRoot == null) {
            throw new IOException("Invalid staging directory");
        }
        File target = new File(versionsRoot, id);
        if (target.getCanonicalPath().equals(versionsRoot.getCanonicalPath())) {
            throw new IOException("Invalid version identifier");
        }
        File backup = null;
        if (target.exists()) {
            backup = new File(versionsRoot, ".old-" + UUID.randomUUID());
            if (!target.renameTo(backup)) {
                throw new IOException("Could not replace existing version " + versionName);
            }
        }
        if (!staging.renameTo(target)) {
            if (backup != null && backup.exists()) {
                backup.renameTo(target);
            }
            throw new IOException("Could not finalize import of " + versionName);
        }
        if (backup != null) {
            deleteRecursively(backup);
        }
        checkImportCancelled();
        emitImportProgress(100, "Import complete");
        emit(1, "Imported Minecraft " + versionName);
    }

    private static File versionsRoot(Context context) {
        File filesRoot = context.getFilesDir();
        if (filesRoot == null) {
            return null;
        }
        File root = new File(new File(filesRoot, "ksmcl"), "versions");
        if (!root.isDirectory() && !root.mkdirs() && !root.isDirectory()) {
            return null;
        }
        return root;
    }

    private static File resolveVersionDir(File versionsRoot, String id) {
        if (id == null || id.isEmpty() || id.startsWith(".") || id.indexOf('/') >= 0
                || id.indexOf('\\') >= 0 || id.contains("..")) {
            return null;
        }
        try {
            File root = versionsRoot.getCanonicalFile();
            File candidate = new File(root, id).getCanonicalFile();
            String rootPath = root.getPath();
            String candidatePath = candidate.getPath();
            if (!candidatePath.startsWith(rootPath + File.separator)) {
                return null;
            }
            return candidate;
        } catch (IOException ignored) {
            return null;
        }
    }

    private static String makeVersionId(String versionName, long versionCode) {
        StringBuilder builder = new StringBuilder();
        String base = versionName + "-" + versionCode;
        for (int i = 0; i < base.length() && builder.length() < 120; i++) {
            char c = base.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '.' || c == '_' || c == '-';
            builder.append(allowed ? c : '_');
        }
        while (builder.length() > 0 && builder.charAt(builder.length() - 1) == '.') {
            builder.setLength(builder.length() - 1);
        }
        String result = builder.toString();
        if (result.isEmpty()) {
            result = "version-" + versionCode;
        }
        if (result.startsWith(".")) {
            result = "v" + result;
        }
        return result;
    }

    private static String sanitizeFileName(String name) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '.' || c == '_' || c == '-';
            builder.append(allowed ? c : '_');
        }
        return builder.toString();
    }

    private static String cleanValue(String value) {
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static String describe(Throwable error) {
        Throwable current = error;
        String message = null;
        while (current != null) {
            if (current.getMessage() != null && !current.getMessage().trim().isEmpty()) {
                message = current.getMessage().trim();
            }
            current = current.getCause();
        }
        if (message == null) {
            message = error.getClass().getSimpleName();
        }
        return cleanValue(message);
    }

    private static void ensureDir(File dir, String label) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("Could not create " + label + " directory: " + dir);
        }
    }

    private static int countExtractableLibraries(
            List<File> apks, Set<String> extractable, String versionName) {
        Set<String> unique = new HashSet<>();
        for (File apk : apks) {
            if (!apk.isFile()) {
                continue;
            }
            try (ZipFile zip = new ZipFile(apk)) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (entry.isDirectory()) {
                        continue;
                    }
                    String name = entry.getName();
                    String prefix = "lib/" + ABI + "/";
                    if (!name.startsWith(prefix) || !name.endsWith(".so")) {
                        continue;
                    }
                    String fileName = name.substring(prefix.length());
                    if (fileName.isEmpty()
                            || fileName.indexOf('/') >= 0
                            || fileName.indexOf('\\') >= 0
                            || fileName.equals(".")
                            || fileName.equals("..")) {
                        continue;
                    }
                    if (extractable.contains(fileName)) {
                        unique.add(fileName);
                    }
                }
            } catch (IOException ignored) {
            }
        }
        return unique.size();
    }

    private static long copyStreamProgress(
            InputStream input,
            OutputStream output,
            long totalBytes,
            int startPercent,
            int endPercent,
            String label) throws IOException {
        emitImportProgress(startPercent, label);
        byte[] buffer = new byte[256 * 1024];
        long total = 0;
        int lastPercent = -1;
        int count;
        while ((count = input.read(buffer)) != -1) {
            checkImportCancelled();
            output.write(buffer, 0, count);
            total += count;
            if (totalBytes > 0) {
                double ratio = Math.min(1.0, (double) total / (double) totalBytes);
                int percent = startPercent
                        + (int) Math.round(ratio * (endPercent - startPercent));
                if (percent != lastPercent) {
                    lastPercent = percent;
                    emitImportProgress(percent, label);
                }
            }
        }
        return total;
    }

    private static long copyFileWithProgress(
            File source,
            File destination,
            long copiedBefore,
            long totalBytes,
            int startPercent,
            int endPercent,
            String label) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create directory: " + parent);
        }
        long copyTotal = 0;
        int lastPercent = -1;
        try (InputStream input = new BufferedInputStream(new FileInputStream(source));
             OutputStream output = new BufferedOutputStream(
                     new FileOutputStream(destination), 256 * 1024)) {
            byte[] buffer = new byte[256 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                checkImportCancelled();
                output.write(buffer, 0, count);
                copyTotal += count;
                if (totalBytes > 0) {
                    double ratio = Math.min(
                            1.0, (double) (copiedBefore + copyTotal) / (double) totalBytes);
                    int percent = startPercent
                            + (int) Math.round(ratio * (endPercent - startPercent));
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        emitImportProgress(percent, label);
                    }
                }
            }
        }
        if (destination.length() == 0) {
            throw new IOException("Copied file is empty: " + source.getName());
        }
        return copyTotal;
    }

    private static long copyStreamCancellable(InputStream input, OutputStream output)
            throws IOException {
        byte[] buffer = new byte[256 * 1024];
        long total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            checkImportCancelled();
            output.write(buffer, 0, count);
            total += count;
        }
        return total;
    }

    public static void openPackPicker(Context context, String versionId, String kind) {
        if (!(context instanceof Activity)) {
            throw new IllegalArgumentException("Pack picker requires an Activity context");
        }
        PACK_PICKER_VERSION_ID = versionId == null ? "" : versionId;
        if ("behavior".equals(kind)) {
            PACK_PICKER_KIND = 1;
        } else if ("world".equals(kind)) {
            PACK_PICKER_KIND = 2;
        } else if ("skin".equals(kind)) {
            PACK_PICKER_KIND = 3;
        } else {
            PACK_PICKER_KIND = 0;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ((Activity) context).startActivityForResult(intent, KsNativeActivity.REQUEST_PICK_PACK);
    }

    public static void onPackPickerResult(Context context, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            emit(12, "cancel|");
            return;
        }
        final Uri uri = data.getData();
        final Context appContext = context.getApplicationContext();
        final String versionId = PACK_PICKER_VERSION_ID;
        final int defaultKind = PACK_PICKER_KIND;
        Thread thread = new Thread(() -> {
            synchronized (PACK_IMPORT_LOCK) {
                importPackFromUri(appContext, uri, versionId, defaultKind);
            }
        }, "ks-import-pack");
        thread.start();
    }

    public static String listPacksJson(Context context, String versionId, String kind) {
        JSONArray array = new JSONArray();
        try {
            String packKind;
            if ("behavior".equals(kind)) {
                packKind = "behavior";
            } else if ("skin".equals(kind)) {
                packKind = "skin";
            } else {
                packKind = "resource";
            }
            if (versionId == null || versionId.trim().isEmpty()) {
                return array.toString();
            }
            Set<String> seenPaths = new HashSet<>();
            for (File root : candidatePackRoots(context, versionId, packKind)) {
                File[] children = root.listFiles();
                if (children == null) {
                    continue;
                }
                for (File child : children) {
                    if (child == null || !child.isDirectory()
                            || child.getName().startsWith(".")) {
                        continue;
                    }
                    String canonical;
                    try {
                        canonical = child.getCanonicalPath();
                    } catch (IOException ignored) {
                        canonical = child.getAbsolutePath();
                    }
                    if (!seenPaths.add(canonical)) {
                        continue;
                    }
                    JSONObject manifest = readPackManifest(child);
                    if (manifest == null) {
                        continue;
                    }
                    JSONObject header = manifest.optJSONObject("header");
                    if (header == null) {
                        header = new JSONObject();
                    }
                    String name = header.optString("name", "").trim();
                    if (name.isEmpty()) {
                        name = child.getName();
                    }
                    String description = header.optString("description", "");
                    String version = formatPackVersion(header.opt("version"));
                    String icon = findPackIcon(child);
                    String uuid = header.optString("uuid", "");
                    JSONObject item = new JSONObject();
                    item.put("id", uuid.isEmpty() ? child.getName() : uuid);
                    item.put("name", name);
                    item.put("version", version);
                    item.put("description", description);
                    item.put("icon", icon);
                    item.put("path", child.getAbsolutePath());
                    array.put(item);
                }
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to list packs", error);
        }
        return array.toString();
    }

    private static File externalRootForVersion(Context context, String versionId) {
        File externalRoot = context.getExternalFilesDir(null);
        if (externalRoot == null) {
            externalRoot = new File(context.getFilesDir(), "external_fallback");
        }
        return new File(new File(externalRoot, "ksmcl"), versionId);
    }

    private static File versionDirForId(Context context, String versionId) {
        return new File(new File(new File(context.getFilesDir(), "ksmcl"), "versions"),
                versionId);
    }

    private static String packFolderForKind(String kind) {
        if ("behavior".equals(kind)) {
            return "behavior_packs";
        }
        if ("skin".equals(kind)) {
            return "skin_packs";
        }
        return "resource_packs";
    }

    private static List<File> candidatePackRoots(
            Context context, String versionId, String kind) {
        String folder = packFolderForKind(kind);
        List<File> roots = new ArrayList<>();
        File externalDir = externalRootForVersion(context, versionId);
        File versionDir = versionDirForId(context, versionId);
        roots.add(new File(new File(new File(externalDir, "games"), "com.mojang"), folder));
        roots.add(new File(externalDir, folder));
        roots.add(new File(new File(new File(new File(versionDir, "game_files"), "games"),
                "com.mojang"), folder));
        roots.add(new File(new File(versionDir, "game_files"), folder));
        roots.add(new File(versionDir, folder));
        return roots;
    }

    private static List<File> candidateWorldRoots(Context context, String versionId) {
        List<File> roots = new ArrayList<>();
        File externalDir = externalRootForVersion(context, versionId);
        File versionDir = versionDirForId(context, versionId);
        File externalMojang = new File(new File(externalDir, "games"), "com.mojang");
        File internalMojang = new File(new File(new File(versionDir, "game_files"),
                "games"), "com.mojang");
        for (String folder : new String[] { "minecraftWorlds", "worlds" }) {
            roots.add(new File(externalMojang, folder));
            roots.add(new File(externalDir, folder));
            roots.add(new File(internalMojang, folder));
            roots.add(new File(new File(versionDir, "game_files"), folder));
            roots.add(new File(versionDir, folder));
        }
        return roots;
    }

    private static File chooseExistingRoot(List<File> roots) {
        File existingEmpty = null;
        for (File root : roots) {
            if (!root.isDirectory()) {
                continue;
            }
            if (existingEmpty == null) {
                existingEmpty = root;
            }
            File[] children = root.listFiles();
            if (children != null && children.length > 0) {
                return root;
            }
        }
        return existingEmpty != null ? existingEmpty : roots.get(0);
    }

    private static File primaryPackRoot(
            Context context, String versionId, int kind) {
        String kindName;
        if (kind == 1) {
            kindName = "behavior";
        } else if (kind == 3) {
            kindName = "skin";
        } else {
            kindName = "resource";
        }
        return chooseExistingRoot(candidatePackRoots(context, versionId, kindName));
    }

    private static File primaryWorldRoot(Context context, String versionId) {
        return chooseExistingRoot(candidateWorldRoots(context, versionId));
    }

    private static List<File> candidateServerFiles(Context context, String versionId) {
        List<File> files = new ArrayList<>();
        File externalDir = externalRootForVersion(context, versionId);
        File versionDir = versionDirForId(context, versionId);
        files.add(new File(new File(new File(new File(externalDir, "games"), "com.mojang"),
                "minecraftpe"), "external_servers.txt"));
        files.add(new File(new File(externalDir, "minecraftpe"), "external_servers.txt"));
        files.add(new File(new File(new File(new File(new File(versionDir, "game_files"),
                "games"), "com.mojang"), "minecraftpe"), "external_servers.txt"));
        files.add(new File(new File(new File(versionDir, "game_files"), "minecraftpe"),
                "external_servers.txt"));
        files.add(new File(new File(versionDir, "minecraftpe"), "external_servers.txt"));
        return files;
    }

    private static File serverListFile(Context context, String versionId) {
        List<File> candidates = candidateServerFiles(context, versionId);
        File fallback = candidates.get(0);
        for (File candidate : candidates) {
            if (candidate.isFile()) {
                return candidate;
            }
        }
        return fallback;
    }

    public static LinkedHashMap<String, String> defaultGameOptions() {
        LinkedHashMap<String, String> defaults = new LinkedHashMap<>();
        defaults.put("gfx_ui_profile", "0"); // Classic UI profile
        defaults.put("gfx_gamma", "1"); // Brightness 100%
        defaults.put("gfx_hidepaperdoll", "0"); // Paper doll visible
        defaults.put("camera_shake", "0"); // Camera shake off
        defaults.put("gfx_classic_box_selection", "1"); // Block outline on
        return defaults;
    }

    private static List<File> candidateOptionsFiles(Context context, String versionId) {
        List<File> files = new ArrayList<>();
        File externalDir = externalRootForVersion(context, versionId);
        File versionDir = versionDirForId(context, versionId);
        for (File base : new File[] { externalDir, new File(versionDir, "game_files") }) {
            files.add(new File(new File(new File(new File(base, "games"),
                    "com.mojang"), "minecraftpe"), "options.txt"));
            files.add(new File(new File(base, "minecraftpe"), "options.txt"));
            files.add(new File(new File(new File(base, "com.mojang"),
                    "minecraftpe"), "options.txt"));
        }
        return files;
    }

    private static String optionCategory(String key) {
        if (key.startsWith("gfx_")) {
            return "Graphics";
        }
        if (key.startsWith("audio_")) {
            return "Audio";
        }
        if (key.startsWith("ctrl_")) {
            return "Controls";
        }
        if (key.startsWith("keyboard_")) {
            return "Keyboard";
        }
        if (key.startsWith("mp_") || key.startsWith("crossplatform")
                || key.startsWith("last_")) {
            return "Multiplayer & Account";
        }
        if (key.startsWith("game_")) {
            return "Gameplay";
        }
        if (key.startsWith("realms_")) {
            return "Realms";
        }
        if (key.startsWith("store_")) {
            return "Store";
        }
        return "General";
    }

    private static File optionsFileForRead(Context context, String versionId) {
        for (File candidate : candidateOptionsFiles(context, versionId)) {
            if (candidate.isFile()) {
                return candidate;
            }
        }
        return null;
    }

    private static File optionsFileForWrite(Context context, String versionId) {
        File existing = optionsFileForRead(context, versionId);
        if (existing != null) {
            return existing;
        }
        return candidateOptionsFiles(context, versionId).get(0);
    }

    private static String readOptionsText(File source) throws IOException {
        if (source == null || !source.isFile()) {
            return "";
        }
        return new String(readAllBytes(source), StandardCharsets.UTF_8);
    }

    private static void writeOptionsText(File target, String content) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()
                && !parent.isDirectory()) {
            throw new IOException("Could not create options folder");
        }
        try (FileOutputStream stream = new FileOutputStream(target)) {
            stream.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static String updateOptionsContent(
            String content, LinkedHashMap<String, String> updates) {
        if (updates.isEmpty()) {
            return content;
        }
        boolean hadBom = !content.isEmpty() && content.charAt(0) == '\ufeff';
        String text = hadBom ? content.substring(1) : content;
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        ArrayList<String> lines = new ArrayList<>();
        HashSet<String> applied = new HashSet<>();
        for (String line : text.split("\\r?\\n", -1)) {
            int colon = line.indexOf(':');
            String key = colon > 0 ? line.substring(0, colon).trim() : "";
            if (!key.isEmpty() && updates.containsKey(key)) {
                if (applied.add(key)) {
                    lines.add(key + ":" + updates.get(key));
                }
                continue;
            }
            lines.add(line);
        }
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        for (String key : updates.keySet()) {
            if (!applied.contains(key)) {
                lines.add(key + ":" + updates.get(key));
            }
        }
        StringBuilder out = new StringBuilder();
        if (hadBom) {
            out.append('\ufeff');
        }
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out.append(newline);
            }
            out.append(lines.get(i));
        }
        out.append(newline);
        return out.toString();
    }

    public static String setGameOption(
            Context context, String versionId, String key, String value) {
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return "Select a Minecraft version first";
            }
            String cleanKey = key == null ? "" : key.trim();
            if (cleanKey.isEmpty() || cleanKey.indexOf(':') >= 0
                    || cleanKey.indexOf('\n') >= 0 || cleanKey.indexOf('\r') >= 0) {
                return "Invalid option name";
            }
            String cleanValue = value == null ? "" : value
                    .replace("\r", "")
                    .replace("\n", "")
                    .trim();
            synchronized (OPTIONS_LOCK) {
                File target = optionsFileForWrite(context, versionId);
                String content = readOptionsText(target);
                LinkedHashMap<String, String> updates = new LinkedHashMap<>();
                updates.put(cleanKey, cleanValue);
                writeOptionsText(target, updateOptionsContent(content, updates));
            }
            return "";
        } catch (Throwable error) {
            return "Could not save option: " + describe(error);
        }
    }

    public static String restoreDefaultGameOption(
            Context context, String versionId, String key) {
        LinkedHashMap<String, String> defaults = defaultGameOptions();
        String cleanKey = key == null ? "" : key.trim();
        if (!defaults.containsKey(cleanKey)) {
            return "No default value for " + cleanKey;
        }
        return setGameOption(context, versionId, cleanKey, defaults.get(cleanKey));
    }

    public static String resetAllGameOptions(Context context, String versionId) {
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return "Select a Minecraft version first";
            }
            synchronized (OPTIONS_LOCK) {
                File target = optionsFileForWrite(context, versionId);
                String content = readOptionsText(target);
                writeOptionsText(target, updateOptionsContent(content, defaultGameOptions()));
            }
            return "";
        } catch (Throwable error) {
            return "Could not reset options: " + describe(error);
        }
    }

    public static void openOptionsImportPicker(Context context, String versionId) {
        if (!(context instanceof Activity)) {
            throw new IllegalArgumentException("Options picker requires an Activity context");
        }
        OPTIONS_PICKER_VERSION_ID = versionId == null ? "" : versionId;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        ((Activity) context).startActivityForResult(intent, KsNativeActivity.REQUEST_IMPORT_OPTIONS);
    }

    public static void onOptionsImportResult(Context context, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            emit(15, "Options import cancelled");
            return;
        }
        final Uri uri = data.getData();
        final Context appContext = context.getApplicationContext();
        final String versionId = OPTIONS_PICKER_VERSION_ID;
        Thread thread = new Thread(() -> {
            synchronized (OPTIONS_LOCK) {
                try {
                    if (versionId == null || versionId.trim().isEmpty()) {
                        throw new IOException("Select a Minecraft version first");
                    }
                    byte[] bytes;
                    try (InputStream input = appContext.getContentResolver().openInputStream(uri);
                         ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                        if (input == null) {
                            throw new IOException("Could not open selected options file");
                        }
                        byte[] buffer = new byte[8192];
                        int count;
                        int total = 0;
                        while ((count = input.read(buffer)) != -1) {
                            total += count;
                            if (total > MAX_OPTIONS_FILE_BYTES) {
                                throw new IOException("Options file is too large");
                            }
                            output.write(buffer, 0, count);
                        }
                        bytes = output.toByteArray();
                    }
                    if (bytes.length == 0) {
                        throw new IOException("Selected options file is empty");
                    }
                    File target = optionsFileForWrite(appContext, versionId);
                    writeOptionsText(target, new String(bytes, StandardCharsets.UTF_8));
                    emit(15, "Imported options.txt");
                } catch (Throwable error) {
                    emit(15, "Options import failed: " + describe(error));
                }
            }
        }, "ks-import-options");
        thread.start();
    }

    public static void openOptionsExportPicker(Context context, String versionId) {
        if (!(context instanceof Activity)) {
            throw new IllegalArgumentException("Options picker requires an Activity context");
        }
        OPTIONS_PICKER_VERSION_ID = versionId == null ? "" : versionId;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, "options.txt");
        ((Activity) context).startActivityForResult(intent, KsNativeActivity.REQUEST_EXPORT_OPTIONS);
    }

    public static void onOptionsExportResult(Context context, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            emit(15, "Options download cancelled");
            return;
        }
        final Uri uri = data.getData();
        final Context appContext = context.getApplicationContext();
        final String versionId = OPTIONS_PICKER_VERSION_ID;
        Thread thread = new Thread(() -> {
            synchronized (OPTIONS_LOCK) {
                try {
                    if (versionId == null || versionId.trim().isEmpty()) {
                        throw new IOException("Select a Minecraft version first");
                    }
                    File source = optionsFileForRead(appContext, versionId);
                    String content = source != null
                            ? readOptionsText(source)
                            : updateOptionsContent("", defaultGameOptions());
                    try (OutputStream output = appContext.getContentResolver()
                            .openOutputStream(uri, "w")) {
                        if (output == null) {
                            throw new IOException("Could not open destination file");
                        }
                        output.write(content.getBytes(StandardCharsets.UTF_8));
                        output.flush();
                    }
                    emit(15, "Downloaded options.txt");
                } catch (Throwable error) {
                    emit(15, "Options download failed: " + describe(error));
                }
            }
        }, "ks-export-options");
        thread.start();
    }

    public static String listOptionsJson(Context context, String versionId) {
        JSONArray array = new JSONArray();
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return array.toString();
            }
            LinkedHashMap<String, String> defaults = defaultGameOptions();
            LinkedHashMap<String, String> options = new LinkedHashMap<>(defaults);
            String sourcePath = "";
            File source = optionsFileForRead(context, versionId);
            if (source != null) {
                sourcePath = source.getAbsolutePath();
                String raw = readOptionsText(source);
                if (!raw.isEmpty() && raw.charAt(0) == '\ufeff') {
                    raw = raw.substring(1);
                }
                for (String line : raw.split("\\r?\\n")) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }
                    int colon = line.indexOf(':');
                    if (colon <= 0) {
                        continue;
                    }
                    String key = line.substring(0, colon).trim();
                    if (key.isEmpty()) {
                        continue;
                    }
                    String value = line.substring(colon + 1).trim();
                    options.put(key, value);
                }
            }
            for (String key : options.keySet()) {
                JSONObject item = new JSONObject();
                boolean hasDefault = defaults.containsKey(key);
                item.put("id", key);
                item.put("name", key);
                item.put("version", options.get(key));
                item.put("description", optionCategory(key));
                item.put("icon", "");
                item.put("path", sourcePath);
                item.put("default_value", hasDefault ? defaults.get(key) : "");
                item.put("has_default", hasDefault);
                array.put(item);
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to list options", error);
        }
        return array.toString();
    }

    public static String listServersJson(Context context, String versionId) {
        JSONArray array = new JSONArray();
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return array.toString();
            }
            File file = serverListFile(context, versionId);
            if (!file.isFile()) {
                return array.toString();
            }
            String raw = new String(readAllBytes(file), StandardCharsets.UTF_8);
            if (!raw.isEmpty() && raw.charAt(0) == '\ufeff') {
                raw = raw.substring(1);
            }
            Set<String> seen = new HashSet<>();
            String[] lines = raw.split("\\r?\\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] parts = trimmed.split(":");
                if (parts.length < 5) {
                    continue;
                }
                String name = parts[1].trim();
                String ip = parts[2].trim();
                int port;
                try {
                    port = Integer.parseInt(parts[3].trim());
                } catch (NumberFormatException ignored) {
                    continue;
                }
                if (name.isEmpty() || ip.isEmpty() || port < 1 || port > 65535) {
                    continue;
                }
                String key = name + "\u001f" + ip + "\u001f" + port;
                if (!seen.add(key)) {
                    continue;
                }
                JSONObject item = new JSONObject();
                item.put("id", key);
                item.put("name", name);
                item.put("version", ip);
                item.put("description", String.valueOf(port));
                item.put("icon", "");
                item.put("path", file.getAbsolutePath());
                array.put(item);
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to list servers", error);
        }
        return array.toString();
    }

    private static String cleanServerField(String value) {
        return cleanValue(value == null ? "" : value)
                .replace(':', ' ')
                .replace('\u001f', ' ');
    }

    private static String[] parseServerEndpoint(String rawAddress, String rawPort) {
        String address = rawAddress == null ? "" : rawAddress.trim().replace(" ", "");
        String portInput = rawPort == null ? "" : rawPort.trim();
        if (address.isEmpty()) {
            throw new IllegalArgumentException("Server IP is required");
        }
        String host = address;
        int colon = address.lastIndexOf(':');
        if (colon > 0 && colon < address.length() - 1) {
            String suffix = address.substring(colon + 1);
            if (suffix.matches("[0-9]+")) {
                host = address.substring(0, colon);
                if (portInput.isEmpty()) {
                    portInput = suffix;
                }
            }
        }
        if (host.indexOf(':') >= 0) {
            throw new IllegalArgumentException("Server IP is invalid");
        }
        if (portInput.isEmpty()) {
            portInput = "19132";
        }
        int port;
        try {
            port = Integer.parseInt(portInput);
        } catch (NumberFormatException ignored) {
            throw new IllegalArgumentException("Invalid server port");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Server port must be between 1 and 65535");
        }
        host = cleanServerField(host);
        if (host.isEmpty()) {
            throw new IllegalArgumentException("Server IP is required");
        }
        return new String[] { host, String.valueOf(port) };
    }

    public static String addServer(
            Context context, String versionId, String rawName, String rawAddress, String rawPort) {
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return "Select a Minecraft version first";
            }
            String[] endpoint = parseServerEndpoint(rawAddress, rawPort);
            String host = endpoint[0];
            int port = Integer.parseInt(endpoint[1]);
            String name = cleanServerField(rawName);
            if (name.isEmpty()) {
                name = host;
            }
            if (name.isEmpty()) {
                return "Server name or IP is invalid";
            }

            File file = serverListFile(context, versionId);
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()
                    && !parent.isDirectory()) {
                return "Could not create Minecraft server folder";
            }
            List<String> lines = new ArrayList<>();
            int maxIndex = 0;
            if (file.isFile()) {
                String raw = new String(readAllBytes(file), StandardCharsets.UTF_8);
                if (!raw.isEmpty() && raw.charAt(0) == '\ufeff') {
                    raw = raw.substring(1);
                }
                for (String line : raw.split("\\r?\\n")) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty()) {
                        continue;
                    }
                    lines.add(trimmed);
                    String[] parts = trimmed.split(":");
                    if (parts.length >= 5) {
                        try {
                            maxIndex = Math.max(maxIndex, Integer.parseInt(parts[0].trim()));
                        } catch (NumberFormatException ignored) {
                        }
                        if (parts[1].trim().equals(name)
                                && parts[2].trim().equals(host)
                                && parts[3].trim().equals(String.valueOf(port))) {
                            return "Server already exists";
                        }
                    }
                }
            }
            long timestamp = System.currentTimeMillis() / 1000L;
            lines.add((maxIndex + 1) + ":" + name + ":" + host + ":" + port
                    + ":" + timestamp);
            StringBuilder content = new StringBuilder();
            for (String line : lines) {
                content.append(line).append('\n');
            }
            writeAtomicText(file, content.toString());
            return "";
        } catch (IllegalArgumentException validation) {
            return validation.getMessage();
        } catch (Throwable error) {
            return "Could not add server: " + describe(error);
        }
    }

    public static String updateServer(
            Context context,
            String versionId,
            String originalKey,
            String rawName,
            String rawAddress,
            String rawPort) {
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return "Select a Minecraft version first";
            }
            String[] keyParts = (originalKey == null ? "" : originalKey).split("\u001f", -1);
            if (keyParts.length < 3) {
                return "Server was not found";
            }
            String oldName = keyParts[0];
            String oldIp = keyParts[1];
            String oldPort = keyParts[2];
            File file = serverListFile(context, versionId);
            if (!file.isFile()) {
                return "Server was not found";
            }
            String[] endpoint = parseServerEndpoint(rawAddress, rawPort);
            String host = endpoint[0];
            int port = Integer.parseInt(endpoint[1]);
            String name = cleanServerField(rawName);
            if (name.isEmpty()) {
                name = host;
            }
            if (name.isEmpty()) {
                return "Server name or IP is invalid";
            }
            String raw = new String(readAllBytes(file), StandardCharsets.UTF_8);
            if (!raw.isEmpty() && raw.charAt(0) == '\ufeff') {
                raw = raw.substring(1);
            }
            List<String> lines = new ArrayList<>();
            int targetIndex = -1;
            for (String line : raw.split("\\r?\\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                lines.add(trimmed);
                String[] parts = trimmed.split(":");
                if (targetIndex < 0 && parts.length >= 5
                        && parts[1].trim().equals(oldName)
                        && parts[2].trim().equals(oldIp)
                        && parts[3].trim().equals(oldPort)) {
                    targetIndex = lines.size() - 1;
                }
            }
            if (targetIndex < 0) {
                return "Server was not found";
            }
            for (int i = 0; i < lines.size(); i++) {
                if (i == targetIndex) {
                    continue;
                }
                String[] parts = lines.get(i).split(":");
                if (parts.length >= 5
                        && parts[1].trim().equals(name)
                        && parts[2].trim().equals(host)
                        && parts[3].trim().equals(String.valueOf(port))) {
                    return "Server already exists";
                }
            }
            String[] targetParts = lines.get(targetIndex).split(":");
            int index = targetIndex + 1;
            try {
                index = Integer.parseInt(targetParts[0].trim());
            } catch (NumberFormatException ignored) {
            }
            String timestamp = targetParts.length > 4 && !targetParts[4].trim().isEmpty()
                    ? targetParts[4].trim()
                    : String.valueOf(System.currentTimeMillis() / 1000L);
            lines.set(targetIndex, index + ":" + name + ":" + host + ":" + port
                    + ":" + timestamp);
            StringBuilder content = new StringBuilder();
            for (String line : lines) {
                content.append(line).append('\n');
            }
            writeAtomicText(file, content.toString());
            return "";
        } catch (IllegalArgumentException validation) {
            return validation.getMessage();
        } catch (Throwable error) {
            return "Could not update server: " + describe(error);
        }
    }

    public static String deleteServer(Context context, String versionId, String key) {
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return "Select a Minecraft version first";
            }
            File file = serverListFile(context, versionId);
            if (!file.isFile()) {
                return "Server was not found";
            }
            String[] keyParts = (key == null ? "" : key).split("\u001f", -1);
            if (keyParts.length < 3) {
                return "Server was not found";
            }
            String targetName = keyParts[0];
            String targetIp = keyParts[1];
            String targetPort = keyParts[2];
            String raw = new String(readAllBytes(file), StandardCharsets.UTF_8);
            if (!raw.isEmpty() && raw.charAt(0) == '\ufeff') {
                raw = raw.substring(1);
            }
            List<String> kept = new ArrayList<>();
            boolean deleted = false;
            for (String line : raw.split("\\r?\\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String[] parts = trimmed.split(":");
                if (parts.length >= 5
                        && parts[1].trim().equals(targetName)
                        && parts[2].trim().equals(targetIp)
                        && parts[3].trim().equals(targetPort)) {
                    deleted = true;
                    continue;
                }
                kept.add(trimmed);
            }
            if (!deleted) {
                return "Server was not found";
            }
            StringBuilder content = new StringBuilder();
            for (String line : kept) {
                content.append(line).append('\n');
            }
            writeAtomicText(file, content.toString());
            return "";
        } catch (Throwable error) {
            return "Could not remove server: " + describe(error);
        }
    }

    public static String deleteLibraryItem(
            Context context, String versionId, String kind, String path) {
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return "Select a Minecraft version first";
            }
            if (path == null || path.trim().isEmpty()) {
                return "Item was not found";
            }
            boolean isWorld = "world".equals(kind);
            List<File> roots;
            if (isWorld) {
                roots = candidateWorldRoots(context, versionId);
            } else if ("resource".equals(kind) || "behavior".equals(kind)
                    || "skin".equals(kind)) {
                roots = candidatePackRoots(context, versionId, kind);
            } else {
                return "Invalid item type";
            }
            File target = new File(path);
            if (!target.exists() || !target.isDirectory()) {
                return "Item was not found";
            }
            File canonicalTarget = target.getCanonicalFile();
            File parent = canonicalTarget.getParentFile();
            if (parent == null || canonicalTarget.getName().startsWith(".")) {
                return "Invalid item path";
            }
            boolean allowed = false;
            String parentPath = parent.getCanonicalPath();
            for (File root : roots) {
                if (root == null || !root.isDirectory()) {
                    continue;
                }
                if (root.getCanonicalPath().equals(parentPath)) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                return "Invalid item path";
            }
            if (isWorld) {
                if (!new File(canonicalTarget, "level.dat").isFile()) {
                    return "World was not found";
                }
            } else if (readPackManifest(canonicalTarget) == null) {
                return "Pack was not found";
            }
            deleteRecursively(canonicalTarget);
            if (canonicalTarget.exists()) {
                return "Could not remove item";
            }
            return "";
        } catch (Throwable error) {
            return "Could not remove item: " + describe(error);
        }
    }

    private static void writeAtomicText(File file, String content) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create directory: " + parent);
        }
        File temp = new File(file.getParentFile(), file.getName() + ".tmp");
        try (OutputStream output = new BufferedOutputStream(new FileOutputStream(temp))) {
            output.write(content.getBytes(StandardCharsets.UTF_8));
        }
        if (file.exists() && !file.delete()) {
            deleteRecursively(temp);
            throw new IOException("Could not replace server list");
        }
        if (!temp.renameTo(file)) {
            try (InputStream in = new FileInputStream(temp);
                 OutputStream out = new BufferedOutputStream(new FileOutputStream(file))) {
                copyStream(in, out);
            }
            deleteRecursively(temp);
        }
    }

    public static String listWorldsJson(Context context, String versionId) {
        JSONArray array = new JSONArray();
        try {
            if (versionId == null || versionId.trim().isEmpty()) {
                return array.toString();
            }
            Set<String> seenPaths = new HashSet<>();
            for (File root : candidateWorldRoots(context, versionId)) {
                File[] children = root.listFiles();
                if (children == null) {
                    continue;
                }
                for (File child : children) {
                    if (child == null || !child.isDirectory()
                            || child.getName().startsWith(".")) {
                        continue;
                    }
                    if (!new File(child, "level.dat").isFile()) {
                        continue;
                    }
                    String canonical;
                    try {
                        canonical = child.getCanonicalPath();
                    } catch (IOException ignored) {
                        canonical = child.getAbsolutePath();
                    }
                    if (!seenPaths.add(canonical)) {
                        continue;
                    }
                    String name = readWorldName(child);
                    if (name.isEmpty()) {
                        name = child.getName();
                    }
                    String version = readWorldVersion(new File(child, "level.dat"));
                    String icon = findWorldIcon(child);
                    JSONObject item = new JSONObject();
                    item.put("id", child.getName());
                    item.put("name", name);
                    item.put("version", version);
                    item.put("description", "Minecraft Bedrock World");
                    item.put("icon", icon);
                    item.put("path", child.getAbsolutePath());
                    array.put(item);
                }
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to list worlds", error);
        }
        return array.toString();
    }

    private static String readWorldName(File worldDir) {
        File levelName = new File(worldDir, "levelname.txt");
        if (!levelName.isFile()) {
            return "";
        }
        try {
            String text = new String(readAllBytes(levelName), StandardCharsets.UTF_8);
            if (!text.isEmpty() && text.charAt(0) == '\ufeff') {
                text = text.substring(1);
            }
            return cleanValue(text);
        } catch (Throwable error) {
            return "";
        }
    }

    private static String findWorldIcon(File worldDir) {
        File[] files = worldDir.listFiles();
        if (files == null) {
            return "";
        }
        File fallback = null;
        for (File file : files) {
            if (file == null || !file.isFile()) {
                continue;
            }
            String lower = file.getName().toLowerCase(Locale.US);
            if (lower.equals("world_icon.jpeg")) {
                return file.getAbsolutePath();
            }
            if (fallback == null && lower.startsWith("world_icon")) {
                fallback = file;
            }
        }
        return fallback == null ? "" : fallback.getAbsolutePath();
    }

    private static String readWorldVersion(File levelDat) {
        if (!levelDat.isFile()) {
            return "";
        }
        try {
            byte[] raw = readAllBytes(levelDat);
            if (raw.length < 3) {
                return "";
            }
            InputStream source = new java.io.ByteArrayInputStream(raw);
            if ((raw[0] & 0xff) == 0x1f && (raw[1] & 0xff) == 0x8b) {
                source = new GZIPInputStream(source);
            }
            DataInputStream input = new DataInputStream(source);
            int rootType = input.readUnsignedByte();
            if (rootType != 10) {
                return "";
            }
            readNbtString(input);
            while (true) {
                int type = input.readUnsignedByte();
                if (type == 0) {
                    break;
                }
                String key = readNbtString(input);
                if ("lastOpenedWithVersion".equals(key) && type == 9) {
                    int elementType = input.readUnsignedByte();
                    int length = input.readInt();
                    if (elementType == 3 && length > 0 && length <= 16) {
                        StringBuilder builder = new StringBuilder();
                        for (int i = 0; i < length; i++) {
                            if (i > 0) {
                                builder.append('.');
                            }
                            builder.append(input.readInt());
                        }
                        return builder.toString();
                    }
                    skipNbtListBody(input, elementType, length, 1);
                } else {
                    skipNbtPayload(input, type, 1);
                }
            }
        } catch (Throwable error) {
            return "";
        }
        return "";
    }

    private static String readNbtString(DataInputStream input) throws IOException {
        int length = input.readUnsignedShort();
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void skipNbtPayload(DataInputStream input, int type, int depth)
            throws IOException {
        if (depth > 64) {
            throw new IOException("NBT data is too deeply nested");
        }
        switch (type) {
            case 1:
                input.readByte();
                break;
            case 2:
                input.readShort();
                break;
            case 3:
                input.readInt();
                break;
            case 4:
                input.readLong();
                break;
            case 5:
                input.readFloat();
                break;
            case 6:
                input.readDouble();
                break;
            case 7: {
                int length = input.readInt();
                if (length < 0 || length > 64 * 1024 * 1024) {
                    throw new IOException("Invalid NBT byte array");
                }
                skipFully(input, length);
                break;
            }
            case 8:
                readNbtString(input);
                break;
            case 9: {
                int elementType = input.readUnsignedByte();
                int length = input.readInt();
                skipNbtListBody(input, elementType, length, depth);
                break;
            }
            case 10:
                while (true) {
                    int childType = input.readUnsignedByte();
                    if (childType == 0) {
                        break;
                    }
                    readNbtString(input);
                    skipNbtPayload(input, childType, depth + 1);
                }
                break;
            case 11: {
                int length = input.readInt();
                if (length < 0 || length > 16 * 1024 * 1024) {
                    throw new IOException("Invalid NBT int array");
                }
                for (int i = 0; i < length; i++) {
                    input.readInt();
                }
                break;
            }
            case 12: {
                long length = input.readLong();
                if (length < 0 || length > 64L * 1024L * 1024L) {
                    throw new IOException("Invalid NBT long array");
                }
                for (long i = 0; i < length; i++) {
                    input.readLong();
                }
                break;
            }
            default:
                throw new IOException("Unknown NBT type " + type);
        }
    }

    private static void skipNbtListBody(
            DataInputStream input, int elementType, int length, int depth)
            throws IOException {
        if (length < 0 || length > 16 * 1024 * 1024) {
            throw new IOException("Invalid NBT list");
        }
        for (int i = 0; i < length; i++) {
            skipNbtPayload(input, elementType, depth + 1);
        }
    }

    private static void skipFully(DataInputStream input, int length) throws IOException {
        int remaining = length;
        while (remaining > 0) {
            int skipped = input.skipBytes(remaining);
            if (skipped <= 0) {
                input.readByte();
                skipped = 1;
            }
            remaining -= skipped;
        }
    }

    private static JSONObject readPackManifest(File packDir) {
        File manifestFile = new File(packDir, "manifest.json");
        if (!manifestFile.isFile()) {
            return null;
        }
        try {
            byte[] raw = readAllBytes(manifestFile);
            String text = new String(raw, StandardCharsets.UTF_8);
            if (!text.isEmpty() && text.charAt(0) == '\ufeff') {
                text = text.substring(1);
            }
            try {
                return new JSONObject(text);
            } catch (Throwable ignored) {
                String cleaned = text
                        .replaceAll("(?s)/\\*.*?\\*/", "")
                        .replaceAll("(?m)//.*$", "");
                return new JSONObject(cleaned);
            }
        } catch (Throwable error) {
            return null;
        }
    }

    private static byte[] readAllBytes(File file) throws IOException {
        try (InputStream input = new BufferedInputStream(new FileInputStream(file));
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    private static String formatPackVersion(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < array.length(); i++) {
                if (i > 0) {
                    builder.append('.');
                }
                builder.append(array.opt(i));
            }
            return builder.toString();
        }
        return String.valueOf(value);
    }

    private static String findPackIcon(File packDir) {
        File[] files = packDir.listFiles();
        if (files == null) {
            return "";
        }
        File fallback = null;
        for (File file : files) {
            if (file == null || !file.isFile()) {
                continue;
            }
            String lower = file.getName().toLowerCase(Locale.US);
            if (lower.equals("pack_icon.png")) {
                return file.getAbsolutePath();
            }
            if (fallback == null && lower.startsWith("pack_icon")) {
                fallback = file;
            }
        }
        return fallback == null ? "" : fallback.getAbsolutePath();
    }

    private static void importWorldFromUri(Context context, Uri uri, String versionId) {
        File workRoot = new File(new File(context.getFilesDir(), "ksmcl"),
                "world_import_" + UUID.randomUUID());
        PackImportProgress progress = new PackImportProgress();
        int imported = 0;
        try {
            progress.report(0, "Copying world...");
            if (!workRoot.mkdirs()) {
                throw new IOException("Could not create import folder");
            }
            File archive = new File(workRoot, "world.mcworld");
            long totalBytes = queryOpenableSize(context, uri);
            InputStream raw = context.getContentResolver().openInputStream(uri);
            if (raw == null) {
                throw new IOException("Selected file could not be opened");
            }
            try (InputStream input = new BufferedInputStream(raw);
                 OutputStream output = new BufferedOutputStream(
                         new FileOutputStream(archive), 256 * 1024)) {
                copyStreamWithPackProgress(
                        input, output, totalBytes, progress, 0, 15, "Copying world...");
            }
            if (archive.length() <= 0) {
                throw new IOException("Selected file is empty");
            }
            File unpackDir = new File(workRoot, "unpacked");
            if (!unpackDir.mkdirs()) {
                throw new IOException("Could not create extraction folder");
            }
            extractZip(archive, unpackDir, progress, 15, 45, "Extracting world...");
            List<File> worldRoots = new ArrayList<>();
            findWorldRoots(unpackDir, worldRoots, 0);
            if (worldRoots.isEmpty()) {
                throw new IOException("No Minecraft world found in this file");
            }
            for (File sourceRoot : worldRoots) {
                installWorldDirectory(context, versionId, sourceRoot, progress);
                imported++;
            }
            emitPackStatus("done", "Imported " + imported + " world"
                    + (imported == 1 ? "" : "s"));
        } catch (Throwable error) {
            emitPackStatus("error", "World import failed: " + describe(error));
        } finally {
            deleteRecursively(workRoot);
        }
    }

    private static void findWorldRoots(File dir, List<File> worldRoots, int depth) {
        if (dir == null || !dir.isDirectory() || depth > 4) {
            return;
        }
        if (new File(dir, "level.dat").isFile()) {
            worldRoots.add(dir);
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file != null && file.isDirectory()) {
                findWorldRoots(file, worldRoots, depth + 1);
            }
        }
    }

    private static void installWorldDirectory(
            Context context,
            String versionId,
            File sourceRoot,
            PackImportProgress progress) throws IOException {
        File worldsRoot = primaryWorldRoot(context, versionId);
        if (!worldsRoot.isDirectory() && !worldsRoot.mkdirs()
                && !worldsRoot.isDirectory()) {
            throw new IOException("Could not create Minecraft worlds folder");
        }
        File tempTarget = new File(worldsRoot, ".import-" + UUID.randomUUID());
        if (!tempTarget.mkdirs()) {
            throw new IOException("Could not create world staging folder");
        }
        try {
            if (progress != null) {
                progress.report(45, "Installing world...");
            }
            long totalBytes = directorySize(sourceRoot);
            long[] doneBytes = new long[] { 0L };
            copyDirectoryTracked(sourceRoot, tempTarget, progress, totalBytes, doneBytes,
                    45, 95, "Installing world...");
            String baseName = Long.toString(System.currentTimeMillis());
            File finalTarget = new File(worldsRoot, baseName);
            int suffix = 2;
            while (finalTarget.exists()) {
                finalTarget = new File(worldsRoot, baseName + "_" + suffix++);
            }
            if (!tempTarget.renameTo(finalTarget)) {
                copyDirectory(tempTarget, finalTarget);
            }
            deleteRecursively(tempTarget);
        } catch (Throwable error) {
            deleteRecursively(tempTarget);
            if (error instanceof IOException) {
                throw (IOException) error;
            }
            throw new IOException(describe(error));
        }
    }

    private static void emitPackStatus(String state, String message) {
        emit(12, state + "|" + (message == null ? "" : message));
    }

    private static void importPackFromUri(
            Context context, Uri uri, String versionId, int defaultKind) {
        if (versionId == null || versionId.trim().isEmpty()) {
            emitPackStatus("error", "Select a Minecraft version first");
            return;
        }
        if (defaultKind == 2) {
            importWorldFromUri(context, uri, versionId);
            return;
        }
        File workRoot = new File(new File(context.getFilesDir(), "ksmcl"),
                "pack_import_" + UUID.randomUUID());
        PackImportProgress progress = new PackImportProgress();
        int imported = 0;
        try {
            progress.report(0, "Copying pack...");
            if (!workRoot.mkdirs()) {
                throw new IOException("Could not create import folder");
            }
            File archive = new File(workRoot, "input.pack");
            long totalBytes = queryOpenableSize(context, uri);
            InputStream raw = context.getContentResolver().openInputStream(uri);
            if (raw == null) {
                throw new IOException("Selected file could not be opened");
            }
            try (InputStream input = new BufferedInputStream(raw);
                 OutputStream output = new BufferedOutputStream(
                         new FileOutputStream(archive), 256 * 1024)) {
                copyStreamWithPackProgress(
                        input, output, totalBytes, progress, 0, 15, "Copying pack...");
            }
            if (archive.length() <= 0) {
                throw new IOException("Selected file is empty");
            }
            imported = processPackArchive(
                    context, versionId, archive, defaultKind, workRoot, 0, progress);
            if (imported <= 0) {
                throw new IOException("No valid Minecraft pack found in this file");
            }
            emitPackStatus("done", "Imported " + imported + " pack"
                    + (imported == 1 ? "" : "s"));
        } catch (Throwable error) {
            emitPackStatus("error", "Pack import failed: " + describe(error));
        } finally {
            deleteRecursively(workRoot);
        }
    }

    private static int processPackArchive(
            Context context,
            String versionId,
            File archive,
            int defaultKind,
            File workRoot,
            int depth,
            PackImportProgress progress) throws IOException {
        if (depth > 4) {
            throw new IOException("Pack archive is nested too deeply");
        }
        File unpackDir = new File(workRoot, "unpack_" + (PACK_IMPORT_SEQUENCE++));
        if (!unpackDir.mkdirs()) {
            throw new IOException("Could not create extraction folder");
        }
        if (progress != null) {
            progress.report(15, "Extracting pack...");
        }
        extractZip(archive, unpackDir, progress, 15, 45, "Extracting pack...");
        List<File> packRoots = new ArrayList<>();
        List<File> nestedArchives = new ArrayList<>();
        findPackRoots(unpackDir, packRoots, nestedArchives);
        int imported = 0;
        IOException lastError = null;
        for (File packRoot : packRoots) {
            try {
                imported += installPackDirectory(
                        context, versionId, packRoot, defaultKind, progress);
            } catch (IOException error) {
                lastError = error;
            }
        }
        for (File nested : nestedArchives) {
            try {
                imported += processPackArchive(
                        context, versionId, nested, defaultKind, workRoot, depth + 1,
                        progress);
            } catch (IOException error) {
                lastError = error;
            }
        }
        if (imported == 0 && lastError != null) {
            throw lastError;
        }
        return imported;
    }

    private static void extractZip(File archive, File destDir) throws IOException {
        extractZip(archive, destDir, null, 0, 0, "");
    }

    private static void extractZip(
            File archive,
            File destDir,
            PackImportProgress progress,
            int startPercent,
            int endPercent,
            String label) throws IOException {
        String destPrefix = destDir.getCanonicalPath() + File.separator;
        try (ZipFile zip = new ZipFile(archive)) {
            long totalBytes = 0;
            int totalEntries = 0;
            Enumeration<? extends ZipEntry> countEntries = zip.entries();
            while (countEntries.hasMoreElements()) {
                ZipEntry entry = countEntries.nextElement();
                if (entry == null || entry.isDirectory()) {
                    continue;
                }
                totalEntries++;
                if (entry.getSize() > 0) {
                    totalBytes += entry.getSize();
                }
            }
            long doneBytes = 0;
            int doneEntries = 0;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            boolean any = false;
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name == null || name.isEmpty()) {
                    continue;
                }
                File target = new File(destDir, name);
                String canonical = target.getCanonicalPath();
                if (!canonical.startsWith(destPrefix)) {
                    throw new IOException("Unsafe path in pack archive");
                }
                if (entry.isDirectory()) {
                    if (!target.isDirectory() && !target.mkdirs()) {
                        throw new IOException("Could not create archive directory");
                    }
                    continue;
                }
                any = true;
                File parent = target.getParentFile();
                if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                    throw new IOException("Could not create archive directory");
                }
                try (InputStream input = new BufferedInputStream(zip.getInputStream(entry));
                     OutputStream output = new BufferedOutputStream(
                             new FileOutputStream(target), 256 * 1024)) {
                    byte[] buffer = new byte[256 * 1024];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                        doneBytes += count;
                        if (progress != null) {
                            double ratio;
                            if (totalBytes > 0) {
                                ratio = Math.min(1.0, (double) doneBytes / (double) totalBytes);
                            } else if (totalEntries > 0) {
                                ratio = Math.min(1.0,
                                        (double) doneEntries / (double) totalEntries);
                            } else {
                                ratio = 0.0;
                            }
                            int percent = startPercent
                                    + (int) Math.round(ratio * (endPercent - startPercent));
                            progress.report(percent, label);
                        }
                    }
                }
                doneEntries++;
                if (progress != null && totalBytes <= 0 && totalEntries > 0) {
                    int percent = startPercent
                            + (int) Math.round(((double) doneEntries / totalEntries)
                                    * (endPercent - startPercent));
                    progress.report(percent, label);
                }
            }
            if (!any) {
                throw new IOException("Pack archive is empty");
            }
            if (progress != null) {
                progress.report(endPercent, label);
            }
        }
    }

    private static void findPackRoots(
            File dir, List<File> packRoots, List<File> nestedArchives) {
        if (dir == null || !dir.isDirectory()) {
            return;
        }
        if (new File(dir, "manifest.json").isFile()) {
            packRoots.add(dir);
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file == null) {
                continue;
            }
            if (file.isDirectory()) {
                findPackRoots(file, packRoots, nestedArchives);
            } else {
                String lower = file.getName().toLowerCase(Locale.US);
                if (lower.endsWith(".mcpack") || lower.endsWith(".mcaddon")
                        || lower.endsWith(".zip")) {
                    nestedArchives.add(file);
                }
            }
        }
    }

    private static int installPackDirectory(
            Context context,
            String versionId,
            File packRoot,
            int defaultKind,
            PackImportProgress progress) throws IOException {
        JSONObject manifest = readPackManifest(packRoot);
        if (manifest == null) {
            throw new IOException("Pack manifest.json is missing or invalid");
        }
        JSONObject header = manifest.optJSONObject("header");
        if (header == null) {
            header = new JSONObject();
        }
        String uuid = header.optString("uuid", "").trim();
        String name = header.optString("name", "").trim();

        List<Integer> kinds = new ArrayList<>();
        boolean hasResource = false;
        boolean hasBehavior = false;
        boolean hasSkin = false;
        JSONArray modules = manifest.optJSONArray("modules");
        if (modules != null) {
            for (int i = 0; i < modules.length(); i++) {
                JSONObject module = modules.optJSONObject(i);
                if (module == null) {
                    continue;
                }
                String type = module.optString("type", "").toLowerCase(Locale.US);
                if (type.equals("resources")) {
                    hasResource = true;
                } else if (type.equals("data")) {
                    hasBehavior = true;
                } else if (type.equals("skin_pack")) {
                    hasSkin = true;
                }
            }
        }
        if (hasResource) {
            kinds.add(0);
        }
        if (hasBehavior) {
            kinds.add(1);
        }
        if (hasSkin) {
            kinds.add(3);
        }
        if (kinds.isEmpty()) {
            kinds.add(defaultKind == 1 ? 1 : (defaultKind == 3 ? 3 : 0));
        }

        int installed = 0;
        for (int kind : kinds) {
            File packRootDir = primaryPackRoot(context, versionId, kind);
            if (!packRootDir.isDirectory() && !packRootDir.mkdirs()
                    && !packRootDir.isDirectory()) {
                throw new IOException("Could not create Minecraft pack folder");
            }
            File existing = findPackByUuid(packRootDir, uuid, name, kind);
            File tempTarget = new File(packRootDir,
                    ".import-" + UUID.randomUUID());
            if (!tempTarget.mkdirs()) {
                throw new IOException("Could not create pack staging folder");
            }
            try {
                if (progress != null) {
                    progress.report(50, "Installing pack...");
                }
                long totalBytes = directorySize(packRoot);
                long[] doneBytes = new long[] { 0L };
                copyDirectoryTracked(packRoot, tempTarget, progress, totalBytes, doneBytes,
                        50, 95, "Installing pack...");
                File finalTarget;
                if (existing != null) {
                    finalTarget = existing;
                } else {
                    finalTarget = new File(packRootDir,
                            makePackFolderName(packRootDir, name, uuid, kind));
                }
                if (finalTarget.exists() && finalTarget.isDirectory()) {
                    deleteRecursively(finalTarget);
                }
                if (!tempTarget.renameTo(finalTarget)) {
                    copyDirectory(tempTarget, finalTarget);
                }
                deleteRecursively(tempTarget);
                installed++;
            } catch (Throwable error) {
                deleteRecursively(tempTarget);
                if (error instanceof IOException) {
                    throw (IOException) error;
                }
                throw new IOException(describe(error));
            }
        }
        return installed;
    }

    private static File findPackByUuid(
            File packRootDir, String uuid, String name, int kind) {
        if (uuid == null || uuid.trim().isEmpty()) {
            return null;
        }
        File[] children = packRootDir.listFiles();
        if (children == null) {
            return null;
        }
        for (File child : children) {
            if (child == null || !child.isDirectory() || child.getName().startsWith(".")) {
                continue;
            }
            JSONObject manifest = readPackManifest(child);
            if (manifest == null) {
                continue;
            }
            JSONObject header = manifest.optJSONObject("header");
            if (header != null && uuid.equals(header.optString("uuid", "").trim())) {
                return child;
            }
        }
        return null;
    }

    private static String makePackFolderName(
            File packRootDir, String name, String uuid, int kind) {
        String base = sanitizeFileName(name == null ? "" : name.trim());
        base = base.replaceAll("[^A-Za-z0-9._-]+", "_");
        base = base.replaceAll("_+", "_");
        while (base.startsWith(".") || base.startsWith("_")) {
            base = base.substring(1);
        }
        if (base.isEmpty()) {
            if (kind == 1) {
                base = "behavior_pack";
            } else if (kind == 3) {
                base = "skin_pack";
            } else {
                base = "resource_pack";
            }
        }
        if (base.length() > 40) {
            base = base.substring(0, 40);
        }
        String suffix = "";
        if (uuid != null && !uuid.trim().isEmpty()) {
            String cleanUuid = uuid.trim().replace("-", "");
            if (cleanUuid.length() > 8) {
                cleanUuid = cleanUuid.substring(0, 8);
            }
            suffix = "_" + cleanUuid;
        }
        String candidate = base + suffix;
        File target = new File(packRootDir, candidate);
        int counter = 2;
        while (target.exists()) {
            candidate = base + suffix + "_" + counter++;
            target = new File(packRootDir, candidate);
        }
        return candidate;
    }

    private static long copyStreamWithPackProgress(
            InputStream input,
            OutputStream output,
            long totalBytes,
            PackImportProgress progress,
            int startPercent,
            int endPercent,
            String label) throws IOException {
        byte[] buffer = new byte[256 * 1024];
        long total = 0;
        int lastReported = -1;
        int count;
        while ((count = input.read(buffer)) != -1) {
            output.write(buffer, 0, count);
            total += count;
            if (progress != null && totalBytes > 0) {
                double ratio = Math.min(1.0, (double) total / (double) totalBytes);
                int percent = startPercent
                        + (int) Math.round(ratio * (endPercent - startPercent));
                if (percent != lastReported) {
                    lastReported = percent;
                    progress.report(percent, label);
                }
            }
        }
        if (progress != null) {
            progress.report(endPercent, label);
        }
        return total;
    }

    private static long directorySize(File directory) {
        long total = 0;
        File[] files = directory.listFiles();
        if (files == null) {
            return 0;
        }
        for (File file : files) {
            if (file == null) {
                continue;
            }
            if (file.isDirectory()) {
                total += directorySize(file);
            } else if (file.isFile()) {
                total += Math.max(0L, file.length());
            }
        }
        return total;
    }

    private static void copyDirectoryTracked(
            File source,
            File destination,
            PackImportProgress progress,
            long totalBytes,
            long[] doneBytes,
            int startPercent,
            int endPercent,
            String label) throws IOException {
        if (!destination.isDirectory() && !destination.mkdirs()
                && !destination.isDirectory()) {
            throw new IOException("Could not create directory: " + destination);
        }
        File[] files = source.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file == null) {
                continue;
            }
            File target = new File(destination, file.getName());
            if (file.isDirectory()) {
                copyDirectoryTracked(file, target, progress, totalBytes, doneBytes,
                        startPercent, endPercent, label);
            } else if (file.isFile()) {
                copyFileTracked(file, target, progress, totalBytes, doneBytes,
                        startPercent, endPercent, label);
            }
        }
        if (progress != null && doneBytes[0] > 0 && totalBytes <= 0) {
            progress.report(endPercent, label);
        }
    }

    private static void copyFileTracked(
            File source,
            File destination,
            PackImportProgress progress,
            long totalBytes,
            long[] doneBytes,
            int startPercent,
            int endPercent,
            String label) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create directory: " + parent);
        }
        try (InputStream input = new BufferedInputStream(new FileInputStream(source));
             OutputStream output = new BufferedOutputStream(
                     new FileOutputStream(destination), 256 * 1024)) {
            byte[] buffer = new byte[256 * 1024];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                doneBytes[0] += count;
                if (progress != null && totalBytes > 0) {
                    double ratio = Math.min(1.0, (double) doneBytes[0] / (double) totalBytes);
                    int percent = startPercent
                            + (int) Math.round(ratio * (endPercent - startPercent));
                    progress.report(percent, label);
                }
            }
        }
    }

    private static void copyDirectory(File source, File destination) throws IOException {
        if (!destination.isDirectory() && !destination.mkdirs()
                && !destination.isDirectory()) {
            throw new IOException("Could not create directory: " + destination);
        }
        File[] files = source.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file == null) {
                continue;
            }
            File target = new File(destination, file.getName());
            if (file.isDirectory()) {
                copyDirectory(file, target);
            } else if (file.isFile()) {
                copyFileAllowEmpty(file, target);
            }
        }
    }

    private static void copyFileAllowEmpty(File source, File destination) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create directory: " + parent);
        }
        try (InputStream input = new BufferedInputStream(new FileInputStream(source));
             OutputStream output = new BufferedOutputStream(
                     new FileOutputStream(destination), 256 * 1024)) {
            copyStream(input, output);
        }
    }

    private static void copyFile(File source, File destination) throws IOException {
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create directory: " + parent);
        }
        try (InputStream input = new BufferedInputStream(new FileInputStream(source));
             OutputStream output = new BufferedOutputStream(
                     new FileOutputStream(destination), 256 * 1024)) {
            copyStream(input, output);
        }
        if (destination.length() == 0) {
            throw new IOException("Copied file is empty: " + source.getName());
        }
    }

    private static long copyStream(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[256 * 1024];
        long total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            output.write(buffer, 0, count);
            total += count;
        }
        return total;
    }

    private static void writeText(File file, String content) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create directory: " + parent);
        }
        try (OutputStream output = new FileOutputStream(file)) {
            output.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
