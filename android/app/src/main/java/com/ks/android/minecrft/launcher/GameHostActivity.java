package com.ks.android.minecrft.launcher;

import android.content.res.AssetManager;
import android.os.Bundle;
import android.util.Log;

import com.mojang.minecraftpe.MainActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Per-version game process activity.
 *
 * Minecraft's own MainActivity is reused from the vendored compat module. The
 * process is isolated and every storage directory, the AssetManager serving
 * Minecraft's resources, and the native library cache are redirected to the
 * selected imported version before Minecraft's onCreate runs.
 */
public class GameHostActivity extends MainActivity {
    private static final String TAG = "KsGameHost";
    private static final Pattern VERSION_NUMBER = Pattern.compile("\\d+(?:\\.\\d+)*");

    static final String EXTRA_VERSION_ID = "ks.version_id";
    static final String EXTRA_VERSION_NAME = "ks.version_name";
    static final String EXTRA_VERSION_CODE = "ks.version_code";
    static final String EXTRA_BASE_APK = "ks.base_apk";
    static final String EXTRA_SPLIT_APKS = "ks.split_apks";
    static final String EXTRA_LIB_DIR = "ks.lib_dir";
    static final String EXTRA_FILES_DIR = "ks.files_dir";
    static final String EXTRA_DATA_DIR = "ks.data_dir";
    static final String EXTRA_CACHE_DIR = "ks.cache_dir";
    static final String EXTRA_EXTERNAL_FILES_DIR = "ks.external_files_dir";
    static final String EXTRA_OBB_DIR = "ks.obb_dir";
    static final String EXTRA_STATUS_FILE = "ks.status_file";

    private String statusFile;
    private String versionName = "";
    private File gameFilesDir;
    private File gameDataDir;
    private File gameCacheDir;
    private File gameExternalDir;
    private File gameObbDir;
    private AssetManager gameAssets;
    private boolean superEntered;
    private boolean superCreated;
    private boolean runtimeStarted;
    private boolean failed;
    private final Object statusLock = new Object();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        statusFile = intent != null ? intent.getStringExtra(EXTRA_STATUS_FILE) : null;
        versionName = intent != null && intent.getStringExtra(EXTRA_VERSION_NAME) != null
                ? intent.getStringExtra(EXTRA_VERSION_NAME)
                : "";
        writeStatus("launching", "Preparing game files...", 5);
        try {
            if (intent == null) {
                throw new IOException("Missing launch intent");
            }
            String baseApkPath = intent.getStringExtra(EXTRA_BASE_APK);
            String libDirPath = intent.getStringExtra(EXTRA_LIB_DIR);
            if (baseApkPath == null || libDirPath == null) {
                throw new IOException("Incomplete Minecraft launch configuration");
            }
            File baseApk = new File(baseApkPath);
            if (!baseApk.isFile()) {
                throw new IOException("Minecraft base APK not found: " + baseApkPath);
            }
            gameFilesDir = requireDir(intent.getStringExtra(EXTRA_FILES_DIR), "game files");
            gameDataDir = requireDir(intent.getStringExtra(EXTRA_DATA_DIR), "game data");
            gameCacheDir = requireDir(intent.getStringExtra(EXTRA_CACHE_DIR), "game cache");
            gameExternalDir = requireDir(
                    intent.getStringExtra(EXTRA_EXTERNAL_FILES_DIR), "external files");
            gameObbDir = requireDir(intent.getStringExtra(EXTRA_OBB_DIR), "obb");
            ArrayList<String> splitApks = intent.getStringArrayListExtra(EXTRA_SPLIT_APKS);

            writeStatus("launching", "Loading game resources...", 15);
            gameAssets = createGameAssets(baseApk, splitApks);
            KsApplication.installGameEnvironment(
                    gameAssets,
                    gameFilesDir,
                    gameDataDir,
                    gameCacheDir,
                    gameExternalDir,
                    gameObbDir);

            loadMinecraftLibraries(new File(libDirPath), versionName);

            writeStatus("launching", "Starting Minecraft...", 78);
            superEntered = true;
            super.onCreate(savedInstanceState);
            superCreated = true;
            runtimeStarted = true;
            writeStatus("running", "Minecraft is running", 100);
        } catch (Throwable error) {
            failed = true;
            Log.e(TAG, "Failed to start Minecraft", error);
            writeStatus("error", describeFailure(error, versionName), 0);
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (superCreated) {
                try {
                    super.onDestroy();
                } catch (Throwable error) {
                    Log.e(TAG, "Minecraft onDestroy failed", error);
                }
            } else if (superEntered) {
                try {
                    super.onDestroy();
                } catch (Throwable ignored) {
                }
            }
        } finally {
            if (!failed && statusFile != null) {
                if (runtimeStarted) {
                    writeStatus("closed", "Minecraft closed", 100);
                } else {
                    writeStatus("error", "Minecraft closed before it finished starting", 0);
                }
            }
            KsApplication.clearGameEnvironment();
        }
    }

    @Override
    public AssetManager getAssets() {
        return gameAssets != null ? gameAssets : super.getAssets();
    }

    @Override
    public File getFilesDir() {
        return gameFilesDir != null ? gameFilesDir : super.getFilesDir();
    }

    @Override
    public File getDataDir() {
        return gameDataDir != null ? gameDataDir : super.getDataDir();
    }

    @Override
    public File getCacheDir() {
        return gameCacheDir != null ? gameCacheDir : super.getCacheDir();
    }

    @Override
    public File getExternalFilesDir(String type) {
        if (gameExternalDir == null) {
            return super.getExternalFilesDir(type);
        }
        if (type == null || type.isEmpty()) {
            return gameExternalDir;
        }
        File dir = new File(gameExternalDir, type);
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public File[] getExternalFilesDirs(String type) {
        if (gameExternalDir == null) {
            return super.getExternalFilesDirs(type);
        }
        return new File[] { getExternalFilesDir(type) };
    }

    @Override
    public File getExternalCacheDir() {
        if (gameExternalDir == null) {
            return super.getExternalCacheDir();
        }
        File dir = new File(gameExternalDir, "cache");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public File getObbDir() {
        return gameObbDir != null ? gameObbDir : super.getObbDir();
    }

    @Override
    public File getDatabasePath(String name) {
        if (gameDataDir == null) {
            return super.getDatabasePath(name);
        }
        File dir = new File(gameDataDir, "databases");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return new File(dir, name);
    }

    @Override
    public File getDir(String name, int mode) {
        if (gameDataDir == null) {
            return super.getDir(name, mode);
        }
        File dir = new File(gameDataDir, "app_" + name);
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public String getInternalStoragePath() {
        return getFilesDir().getAbsolutePath();
    }

    private static File requireDir(String path, String label) throws IOException {
        if (path == null || path.isEmpty()) {
            throw new IOException("Missing " + label + " directory");
        }
        File dir = new File(path);
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("Could not create " + label + " directory: " + path);
        }
        return dir;
    }

    private AssetManager createGameAssets(File baseApk, ArrayList<String> splitApks)
            throws IOException {
        try {
            AssetManager assets = AssetManager.class.getDeclaredConstructor().newInstance();
            Method addAssetPath = AssetManager.class.getMethod("addAssetPath", String.class);
            Set<String> paths = new LinkedHashSet<>();
            paths.add(baseApk.getAbsolutePath());
            if (splitApks != null) {
                for (String split : splitApks) {
                    if (split != null && new File(split).isFile()) {
                        paths.add(split);
                    }
                }
            }
            String launcherPath = getPackageResourcePath();
            if (launcherPath != null && !launcherPath.isEmpty()) {
                paths.add(launcherPath);
            }
            for (String path : paths) {
                Object cookie = addAssetPath.invoke(assets, path);
                if (cookie instanceof Integer && ((Integer) cookie) == 0) {
                    throw new IOException("Android rejected asset path: " + path);
                }
            }
            return assets;
        } catch (IOException error) {
            throw error;
        } catch (Throwable error) {
            throw new IOException("Could not prepare Minecraft assets: " + describe(error));
        }
    }

    private void loadMinecraftLibraries(File libDir, String version) throws IOException {
        if (!libDir.isDirectory()) {
            throw new IOException("Minecraft library directory is missing");
        }
        File minecraft = new File(libDir, "libminecraftpe.so");
        if (!minecraft.isFile() || minecraft.length() == 0) {
            throw new IOException("libminecraftpe.so is missing from the imported version");
        }
        if (isVersionAtLeast(version, "1.27.0")
                && !new File(libDir, "libMediaDecoders_Android.so").isFile()) {
            throw new IOException("Minecraft " + version
                    + " requires libMediaDecoders_Android.so, which is not in the imported APK");
        }
        if (isVersionAtLeast(version, "1.26.70")
                && !new File(libDir, "libMallocRedirect.so").isFile()) {
            throw new IOException("Minecraft " + version
                    + " requires libMallocRedirect.so, which is not in the imported APK");
        }

        String[] dependencyOrder = new String[] {
                "libc++_shared.so",
                "libHttpClient.Android.so",
                "libPlayFabMultiplayer.so",
                "libmaesdk.so",
                "libfmod.so",
                "libMediaDecoders_Android.so",
                "libMallocRedirect.so",
        };
        for (int i = 0; i < dependencyOrder.length; i++) {
            File lib = new File(libDir, dependencyOrder[i]);
            if (lib.isFile() && lib.length() > 0) {
                writeStatus("launching", "Loading " + lib.getName(), 25 + i * 6);
                loadNativeLibrary(lib);
            }
        }
        writeStatus("launching", "Loading libminecraftpe.so", 70);
        loadNativeLibrary(minecraft);
        writeStatus("launching", "Minecraft libraries loaded", 74);
    }

    private static void loadNativeLibrary(File lib) throws IOException {
        try {
            ensureReadOnly(lib);
            System.load(lib.getAbsolutePath());
        } catch (UnsatisfiedLinkError error) {
            throw new IOException("loadLibrary failed: " + lib.getName() + " (" + safeMessage(error) + ")", error);
        } catch (SecurityException error) {
            throw new IOException("loadLibrary denied: " + lib.getName() + " (" + safeMessage(error) + ")", error);
        }
    }

    private static void ensureReadOnly(File lib) throws IOException {
        if (!lib.isFile() || lib.length() == 0) {
            throw new IOException("Native library is missing or empty: " + lib.getName());
        }
        if (!lib.canRead() && !lib.setReadable(true, false)) {
            throw new IOException("Native library is not readable: " + lib.getName());
        }
        if (lib.canWrite() && !lib.setReadOnly()) {
            throw new IOException("Could not make native library read-only: " + lib.getName());
        }
    }

    private void writeStatus(String state, String status, int progress) {
        if (statusFile == null || statusFile.isEmpty()) {
            return;
        }
        synchronized (statusLock) {
            String content = "state=" + clean(state) + "\n"
                    + "status=" + clean(status) + "\n"
                    + "progress=" + progress + "\n";
            File target = new File(statusFile);
            File parent = target.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                Log.w(TAG, "Could not create status directory: " + parent);
                return;
            }
            File temp = new File(statusFile + ".tmp");
            try {
                try (FileOutputStream output = new FileOutputStream(temp)) {
                    output.write(content.getBytes(StandardCharsets.UTF_8));
                    output.flush();
                    try {
                        output.getFD().sync();
                    } catch (IOException ignored) {
                    }
                }
                if (!temp.renameTo(target)) {
                    // Some filesystems do not replace an existing target on rename.
                    if (target.exists()) {
                        target.delete();
                    }
                    if (!temp.renameTo(target)) {
                        Log.w(TAG, "Could not publish launch status");
                    }
                }
            } catch (IOException error) {
                Log.w(TAG, "Could not write launch status", error);
                temp.delete();
            } finally {
                if (temp.exists()) {
                    temp.delete();
                }
            }
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static String safeMessage(Throwable error) {
        String message = describe(error);
        return message.length() > 400 ? message.substring(0, 400) + "..." : message;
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
        return clean(message);
    }

    private static String describeFailure(Throwable error, String version) {
        String message = describe(error);
        String lower = message.toLowerCase();
        if (error instanceof UnsatisfiedLinkError
                || error.getClass().getName().contains("UnsatisfiedLinkError")
                || lower.contains("dlopen failed")
                || lower.contains("loadlibrary failed")) {
            message += " | Minecraft " + (version.isEmpty() ? "version" : version)
                    + " needs native libraries that are not available in the imported APK or KS MCL runtime.";
        }
        if (message.length() > 1400) {
            message = message.substring(0, 1400) + "...";
        }
        return message;
    }

    private static boolean isVersionAtLeast(String current, String minimum) {
        int[] left = versionComponents(current);
        int[] right = versionComponents(minimum);
        if (left.length == 0 || right.length == 0) {
            return false;
        }
        int count = Math.max(left.length, right.length);
        for (int i = 0; i < count; i++) {
            int a = i < left.length ? left[i] : 0;
            int b = i < right.length ? right[i] : 0;
            if (a != b) {
                return a > b;
            }
        }
        return true;
    }

    private static int[] versionComponents(String value) {
        if (value == null) {
            return new int[0];
        }
        Matcher match = VERSION_NUMBER.matcher(value);
        if (!match.find()) {
            return new int[0];
        }
        String[] parts = match.group().split("\\.");
        try {
            int prefix = Integer.parseInt(parts[0]) >= 26 ? 1 : 0;
            int[] result = new int[parts.length + prefix];
            if (prefix != 0) {
                result[0] = 1;
            }
            for (int i = 0; i < parts.length; i++) {
                result[i + prefix] = Integer.parseInt(parts[i]);
            }
            return result;
        } catch (NumberFormatException ignored) {
            return new int[0];
        }
    }
}
