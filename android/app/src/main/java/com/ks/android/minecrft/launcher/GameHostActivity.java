package com.ks.android.minecrft.launcher;

import android.content.res.AssetManager;
import android.os.Bundle;
import android.util.Log;

import com.mojang.minecraftpe.MainActivity;
import com.microsoft.xal.androidjava.XalInitTelemetry;

import org.levimc.launcher.util.NativeBridgeHelper;
import org.levimc.launcher.util.NativeImageGuard;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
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
    public void onCreate(Bundle savedInstanceState) {
        final Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            if (failed && error.getClass().getName().endsWith("SuperNotCalledException")) {
                // Failure happened before MainActivity.onCreate ran. The
                // specific error was already published to the launch status
                // file; terminate quietly instead of showing a crash dialog.
                Log.w(TAG, "Aborting game process after pre-super failure");
                android.os.Process.killProcess(android.os.Process.myPid());
                return;
            }
            if (thread == android.os.Looper.getMainLooper().getThread()
                    && !failed && statusFile != null) {
                writeStatus("error", "Minecraft crashed: " + safeMessage(error), 0);
            }
            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, error);
            } else {
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        });
        android.content.Intent launchIntent = getIntent();
        statusFile = launchIntent != null ? launchIntent.getStringExtra(EXTRA_STATUS_FILE) : null;
        versionName = launchIntent != null && launchIntent.getStringExtra(EXTRA_VERSION_NAME) != null
                ? launchIntent.getStringExtra(EXTRA_VERSION_NAME)
                : "";
        writeStatus("launching", "Preparing game files...", 5);
        try {
            if (launchIntent == null) {
                throw new IOException("Missing launch intent");
            }
            String baseApkPath = launchIntent.getStringExtra(EXTRA_BASE_APK);
            String libDirPath = launchIntent.getStringExtra(EXTRA_LIB_DIR);
            if (baseApkPath == null || libDirPath == null) {
                throw new IOException("Incomplete Minecraft launch configuration");
            }
            File baseApk = new File(baseApkPath);
            if (!baseApk.isFile()) {
                throw new IOException("Minecraft base APK not found: " + baseApkPath);
            }
            gameFilesDir = requireDir(launchIntent.getStringExtra(EXTRA_FILES_DIR), "game files");
            gameDataDir = requireDir(launchIntent.getStringExtra(EXTRA_DATA_DIR), "game data");
            gameCacheDir = requireDir(launchIntent.getStringExtra(EXTRA_CACHE_DIR), "game cache");
            gameExternalDir = requireDir(
                    launchIntent.getStringExtra(EXTRA_EXTERNAL_FILES_DIR), "external files");
            gameObbDir = requireDir(launchIntent.getStringExtra(EXTRA_OBB_DIR), "obb");
            ArrayList<String> splitApks = launchIntent.getStringArrayListExtra(EXTRA_SPLIT_APKS);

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
    public File getCodeCacheDir() {
        if (gameCacheDir == null) {
            return super.getCodeCacheDir();
        }
        File dir = new File(gameCacheDir, "code_cache");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public File getNoBackupFilesDir() {
        if (gameFilesDir == null) {
            return super.getNoBackupFilesDir();
        }
        File dir = new File(gameFilesDir, "no_backup");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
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
        File minecraft = new File(libDir, NativeRuntimeSupport.MINECRAFTPE);
        if (!minecraft.isFile() || minecraft.length() == 0) {
            throw new IOException("libminecraftpe.so is missing from the imported version");
        }

        boolean initializeBundledSdk = NativeRuntimeSupport.needsMallocRedirect(version);
        boolean modernRuntime = NativeRuntimeSupport.usesNativeLibraryBundle(version);
        boolean usesBundledMedia = NativeRuntimeSupport.usesBundledMediaDecoder(version);
        boolean hasTelemetry = NativeRuntimeSupport.hasBundledTelemetryLibrary(version);
        boolean loadHttpClient = NativeRuntimeSupport.requiresHttpClient(version);
        boolean loadPlayFab = loadHttpClient;

        validateRuntimeLibraries(
                libDir,
                version,
                initializeBundledSdk,
                modernRuntime,
                usesBundledMedia,
                loadHttpClient,
                loadPlayFab);

        writeStatus("launching", "Preparing native libraries...", 20);
        prepareImportedLibraries(libDir);

        final String providerVersion = version;
        XalInitTelemetry.setNativeLibraryPathProvider(() -> {
            try {
                return NativeRuntimeSupport.bundledTelemetryPath(
                        getApplicationContext(), providerVersion);
            } catch (Throwable error) {
                Log.w(TAG, "Unable to prepare libmaesdk.so", error);
                return null;
            }
        });

        String telemetryPath = null;
        if (initializeBundledSdk) {
            telemetryPath = NativeRuntimeSupport.bundledTelemetryPath(
                    getApplicationContext(), version);
            writeStatus("launching", "Linking Minecraft runtime...", 25);
            try {
                NativeBridgeHelper.loadMinecraftRuntime(
                        minecraft.getAbsolutePath(), telemetryPath);
            } catch (Throwable error) {
                throw new IOException("Failed to load the Minecraft runtime: "
                        + describe(error), error);
            }
        }

        if (loadHttpClient) {
            if (!initializeBundledSdk) {
                writeStatus("launching", "Loading " + NativeRuntimeSupport.CPP_SHARED, 27);
                loadCacheLibrary(libDir, NativeRuntimeSupport.CPP_SHARED);
            }
            writeStatus("launching", "Loading " + NativeRuntimeSupport.HTTP_CLIENT, 29);
            loadCacheLibrary(libDir, NativeRuntimeSupport.HTTP_CLIENT);
        }

        if (initializeBundledSdk) {
            writeStatus("launching", "Loading " + NativeRuntimeSupport.PLAYFAB, 31);
            loadBundledLibrary("PlayFabMultiplayer", NativeRuntimeSupport.PLAYFAB);
            if (hasTelemetry) {
                if (telemetryPath == null) {
                    telemetryPath = NativeRuntimeSupport.gxcoreLibraryPath(
                            getApplicationContext(), NativeRuntimeSupport.MAE_SDK);
                }
                writeStatus("launching", "Loading " + NativeRuntimeSupport.MAE_SDK, 33);
                loadAbsoluteLibrary(new File(telemetryPath), NativeRuntimeSupport.MAE_SDK);
            }
        }

        if (modernRuntime) {
            ArrayList<String> allLibs = new ArrayList<>();
            allLibs.add(NativeRuntimeSupport.CPP_SHARED);
            allLibs.add(NativeRuntimeSupport.FMOD);
            allLibs.add(NativeRuntimeSupport.MEDIA_DECODER);
            if (NativeRuntimeSupport.needsMallocRedirect(version)) {
                allLibs.add(NativeRuntimeSupport.MALLOC_REDIRECT);
            }
            allLibs.add(NativeRuntimeSupport.MINECRAFTPE);
            allLibs.add(NativeRuntimeSupport.PLAYFAB);
            allLibs.add(NativeRuntimeSupport.MAE_SDK);
            allLibs.add(NativeRuntimeSupport.GXCORE);

            Set<String> excludes = new HashSet<>();
            if (loadHttpClient) {
                excludes.add(NativeRuntimeSupport.CPP_SHARED);
                excludes.add(NativeRuntimeSupport.HTTP_CLIENT);
            }
            if (initializeBundledSdk) {
                excludes.add(NativeRuntimeSupport.PLAYFAB);
                excludes.add(NativeRuntimeSupport.MAE_SDK);
            }
            if (initializeBundledSdk || !hasTelemetry) {
                excludes.add(NativeRuntimeSupport.MAE_SDK);
            }
            if (!loadPlayFab) {
                excludes.add(NativeRuntimeSupport.PLAYFAB);
            }

            int index = 0;
            int total = 0;
            for (String name : allLibs) {
                if (!excludes.contains(name)) {
                    total++;
                }
            }
            for (String name : allLibs) {
                if (excludes.contains(name)) {
                    continue;
                }
                index++;
                int progress = 34 + (40 * (index - 1) / Math.max(total, 1));
                writeStatus("launching", "Loading " + name + "...", progress);
                loadRuntimeLibrary(libDir, name, usesBundledMedia, hasTelemetry);
            }
        } else {
            if (!loadHttpClient) {
                writeStatus("launching", "Loading " + NativeRuntimeSupport.CPP_SHARED, 28);
                loadCacheLibrary(libDir, NativeRuntimeSupport.CPP_SHARED);
            }
            writeStatus("launching", "Loading " + NativeRuntimeSupport.FMOD, 34);
            loadCacheLibrary(libDir, NativeRuntimeSupport.FMOD);
            writeStatus("launching", "Loading " + NativeRuntimeSupport.MEDIA_DECODER, 42);
            if (usesBundledMedia) {
                loadGxCoreLibrary(NativeRuntimeSupport.MEDIA_DECODER);
            } else {
                loadCacheLibrary(libDir, NativeRuntimeSupport.MEDIA_DECODER);
            }
            if (NativeRuntimeSupport.needsMallocRedirect(version)) {
                writeStatus("launching", "Loading " + NativeRuntimeSupport.MALLOC_REDIRECT, 52);
                loadCacheLibrary(libDir, NativeRuntimeSupport.MALLOC_REDIRECT);
            }
            preloadAuxiliaryLibraries(libDir);
            writeStatus("launching", "Loading " + NativeRuntimeSupport.MINECRAFTPE, 68);
            loadCacheLibrary(libDir, NativeRuntimeSupport.MINECRAFTPE);
            writeStatus("launching", "Starting native runtime...", 73);
            bootstrapGxCoreLibrary();
        }

        writeStatus("launching", "Minecraft libraries loaded", 76);
    }

    private void validateRuntimeLibraries(
            File libDir,
            String version,
            boolean initializeBundledSdk,
            boolean modernRuntime,
            boolean usesBundledMedia,
            boolean loadHttpClient,
            boolean loadPlayFab) throws IOException {
        requireCacheLibrary(libDir, NativeRuntimeSupport.CPP_SHARED, version);
        requireCacheLibrary(libDir, NativeRuntimeSupport.FMOD, version);
        if (!usesBundledMedia) {
            requireCacheLibrary(libDir, NativeRuntimeSupport.MEDIA_DECODER, version);
        }
        if (NativeRuntimeSupport.needsMallocRedirect(version)) {
            requireCacheLibrary(libDir, NativeRuntimeSupport.MALLOC_REDIRECT, version);
        }
        requireCacheLibrary(libDir, NativeRuntimeSupport.MINECRAFTPE, version);
        if (loadHttpClient) {
            requireCacheLibrary(libDir, NativeRuntimeSupport.HTTP_CLIENT, version);
        }

        requireBundledLibrary(NativeRuntimeSupport.GXCORE, version);
        requireBundledLibrary(NativeRuntimeSupport.DISCORD, version);
        if (loadPlayFab || initializeBundledSdk) {
            requireBundledLibrary(NativeRuntimeSupport.PLAYFAB, version);
        }
        if (modernRuntime || initializeBundledSdk) {
            File bundle = NativeRuntimeSupport.bundledLibrary(
                    getApplicationContext(), NativeRuntimeSupport.GXCORE);
            if (!bundle.isFile() || bundle.length() == 0) {
                throw new IOException("Bundled libgxcore.so is missing from KS MCL");
            }
        }
    }

    private void requireCacheLibrary(File libDir, String name, String version)
            throws IOException {
        File lib = new File(libDir, name);
        if (!lib.isFile() || lib.length() == 0) {
            throw new IOException("Minecraft " + (version == null || version.isEmpty()
                    ? "version" : version) + " is missing required library " + name
                    + " in the imported version");
        }
    }

    private void requireBundledLibrary(String fileName, String version) throws IOException {
        File lib = NativeRuntimeSupport.bundledLibrary(getApplicationContext(), fileName);
        if (!lib.isFile() || lib.length() == 0) {
            throw new IOException("KS MCL runtime is missing bundled library " + fileName
                    + " required by Minecraft " + (version == null || version.isEmpty()
                    ? "version" : version));
        }
    }

    private void prepareImportedLibraries(File libDir) throws IOException {
        File[] files = libDir.listFiles();
        if (files == null) {
            throw new IOException("Could not read Minecraft library directory");
        }
        Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
        int prepared = 0;
        for (File lib : files) {
            String name = lib.getName();
            if (!lib.isFile() || !name.endsWith(".so")
                    || NativeRuntimeSupport.isBundledLibrary(name)) {
                continue;
            }
            if (!NativeImageGuard.processIfNeeded(lib) || !NativeImageGuard.isPrepared(lib)) {
                String detail = NativeBridgeHelper.getLastLoadError();
                throw new IOException("Failed to prepare native library " + name
                        + (detail == null || detail.isEmpty() ? "" : " (" + detail + ")"));
            }
            ensureReadOnly(lib);
            prepared++;
        }
        if (prepared == 0) {
            throw new IOException("No arm64-v8a native libraries were found for this version");
        }
        Log.i(TAG, "Prepared " + prepared + " native libraries");
    }

    private void loadRuntimeLibrary(
            File libDir,
            String name,
            boolean usesBundledMedia,
            boolean hasTelemetry) throws IOException {
        if (NativeRuntimeSupport.CPP_SHARED.equals(name)
                || NativeRuntimeSupport.FMOD.equals(name)
                || NativeRuntimeSupport.MALLOC_REDIRECT.equals(name)
                || NativeRuntimeSupport.MINECRAFTPE.equals(name)) {
            loadCacheLibrary(libDir, name);
        } else if (NativeRuntimeSupport.MEDIA_DECODER.equals(name)) {
            if (usesBundledMedia) {
                loadGxCoreLibrary(name);
            } else {
                loadCacheLibrary(libDir, name);
            }
        } else if (NativeRuntimeSupport.PLAYFAB.equals(name)) {
            loadBundledLibrary("PlayFabMultiplayer", name);
        } else if (NativeRuntimeSupport.MAE_SDK.equals(name)) {
            if (!hasTelemetry) {
                return;
            }
            loadGxCoreLibrary(name);
        } else if (NativeRuntimeSupport.GXCORE.equals(name)) {
            bootstrapGxCoreLibrary();
        } else if (NativeRuntimeSupport.HTTP_CLIENT.equals(name)) {
            loadCacheLibrary(libDir, name);
        } else {
            throw new IOException("Unknown Minecraft runtime library: " + name);
        }
    }

    private void loadCacheLibrary(File libDir, String name) throws IOException {
        File lib = new File(libDir, name);
        if (!lib.isFile() || lib.length() == 0) {
            throw new IOException("Missing required native library: " + name);
        }
        loadAbsoluteLibrary(lib, name);
    }

    private void loadAbsoluteLibrary(File lib, String name) throws IOException {
        try {
            ensureReadOnly(lib);
            System.load(lib.getAbsolutePath());
        } catch (IOException error) {
            throw error;
        } catch (Throwable error) {
            throw new IOException("loadLibrary failed: " + name + " ("
                    + safeMessage(error) + ")", error);
        }
    }

    private void loadBundledLibrary(String simpleName, String fileName) throws IOException {
        try {
            System.loadLibrary(simpleName);
        } catch (Throwable error) {
            throw new IOException("loadLibrary failed: " + fileName + " ("
                    + safeMessage(error) + ")", error);
        }
    }

    private void loadGxCoreLibrary(String fileName) throws IOException {
        String path = NativeRuntimeSupport.gxcoreLibraryPath(
                getApplicationContext(), fileName);
        loadAbsoluteLibrary(new File(path), fileName);
    }

    private void bootstrapGxCoreLibrary() throws IOException {
        try {
            if (!NativeBridgeHelper.bootstrapGxCore()) {
                String detail = NativeBridgeHelper.getLastLoadError();
                throw new IOException("Failed to bootstrap libgxcore.so"
                        + (detail == null || detail.isEmpty() ? "" : ": " + detail));
            }
        } catch (IOException error) {
            throw error;
        } catch (Throwable error) {
            throw new IOException("Failed to bootstrap libgxcore.so: " + safeMessage(error), error);
        }
    }

    private void preloadAuxiliaryLibraries(File libDir) {
        File[] extraLibs = libDir.listFiles();
        if (extraLibs == null) {
            return;
        }
        Set<String> skip = new HashSet<>();
        skip.add(NativeRuntimeSupport.CPP_SHARED);
        skip.add(NativeRuntimeSupport.FMOD);
        skip.add(NativeRuntimeSupport.MEDIA_DECODER);
        skip.add(NativeRuntimeSupport.MALLOC_REDIRECT);
        skip.add(NativeRuntimeSupport.MINECRAFTPE);
        skip.add(NativeRuntimeSupport.HTTP_CLIENT);
        skip.addAll(NativeRuntimeSupport.BUNDLED_LIBRARIES);
        ArrayList<File> pending = new ArrayList<>();
        Arrays.sort(extraLibs, (a, b) -> a.getName().compareTo(b.getName()));
        for (File lib : extraLibs) {
            String name = lib.getName();
            if (lib.isFile() && name.endsWith(".so") && !skip.contains(name)) {
                pending.add(lib);
            }
        }
        if (!pending.isEmpty()) {
            writeStatus("launching", "Loading game dependencies...", 58);
            loadLibrariesWithRetry(pending);
        }
    }

    /**
     * Loads native libraries in dependency order. A library whose DT_NEEDED
     * entry refers to another library from the same directory is retried on
     * the next pass after that dependency has been loaded.
     */
    private void loadLibrariesWithRetry(ArrayList<File> libraries) {
        ArrayList<File> pending = new ArrayList<>(libraries);
        while (!pending.isEmpty()) {
            boolean progressed = false;
            ArrayList<File> deferred = new ArrayList<>();
            for (File lib : pending) {
                try {
                    loadNativeLibrary(lib);
                    progressed = true;
                } catch (IOException error) {
                    if (isMissingDependency(error)) {
                        deferred.add(lib);
                    } else {
                        Log.w(TAG, "Skipping unloadable auxiliary library " + lib.getName()
                                + ": " + safeMessage(error));
                    }
                }
            }
            if (!progressed) {
                for (File lib : deferred) {
                    Log.w(TAG, "Deferred library still missing a dependency: " + lib.getName());
                }
                break;
            }
            pending = deferred;
        }
    }

    private static boolean isMissingDependency(Throwable error) {
        String message = safeMessage(error).toLowerCase();
        return message.contains("library \"") && message.contains("not found");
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

    private static boolean requiresHttpClient(String version) {
        String target = version != null && version.toLowerCase().contains("beta")
                ? "1.21.130.20"
                : "1.21.130";
        return isVersionAtLeast(version, target);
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
