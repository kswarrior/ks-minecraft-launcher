package com.ks.andriod.mcpe.launcher;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import dalvik.system.DexClassLoader;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Hosts the installed Minecraft Bedrock APK inside KS MPL's own Android process.
 *
 * <p>The APK is never copied into or shipped with KS MPL. At launch time this class:
 * loads the installed package's dex code with a {@link DexClassLoader}, points the
 * loader at the installed native library directory (or extracts missing libraries
 * from the installed APK into app-private cache), obtains the game's own resources
 * through {@link PackageManager#getResourcesForApplication(ApplicationInfo)}, creates
 * the game's {@link Application} against a game-scoped {@link Context}, instantiates
 * its {@code MainActivity} with the platform {@link Instrumentation}, and drives the
 * activity lifecycle while attaching its decor view inside the KS MPL window.
 *
 * <p>The class loader, game {@code Application}, and game resources are cached for
 * the lifetime of the KS MPL process (keyed by the installed APK identity). Relaunching
 * therefore reuses the already-loaded runtime instead of opening the game's native
 * libraries a second time, which Android forbids within one process.
 */
final class MinecraftRuntimeHost {

    static final String MINECRAFT_PACKAGE = "com.mojang.minecraftpe";
    static final String MINECRAFT_MAIN_ACTIVITY = "com.mojang.minecraftpe.MainActivity";

    private static final String TAG = "KSMplRuntime";
    private static final long FINISH_POLL_MS = 400L;
    private static final int COPY_BUFFER_SIZE = 64 * 1024;
    private static final String NATIVE_CACHE_VERSION = "ks-mpl-native-v1";

    /** Process-wide cache so relaunches reuse one class loader and one Application. */
    private static final Object RUNTIME_LOCK = new Object();
    private static CachedGameRuntime cachedGameRuntime;

    interface Listener {
        /** Called on the main thread just before the hosted activity is shown and resumed. */
        void onRuntimeAttached();

        /** Called on the main thread with a user-readable error message. */
        void onRuntimeFailed(String message);

        /** Called on the main thread after the hosted activity finishes and is released. */
        void onRuntimeReturned();
    }

    /**
     * Everything that must survive between launches inside one process: the game's
     * code, native libraries, resources, and Application instance.
     */
    private static final class CachedGameRuntime {
        final String fingerprint;
        final ApplicationInfo appInfo;
        final ActivityInfo activityInfo;
        final DexClassLoader classLoader;
        final Class<?> activityClass;
        final Class<?> applicationClass;
        final Resources resources;
        final HostedGameContext context;
        Application application;
        boolean applicationCreated;

        CachedGameRuntime(String fingerprint,
                          ApplicationInfo appInfo,
                          ActivityInfo activityInfo,
                          DexClassLoader classLoader,
                          Class<?> activityClass,
                          Class<?> applicationClass,
                          Resources resources,
                          HostedGameContext context) {
            this.fingerprint = fingerprint;
            this.appInfo = appInfo;
            this.activityInfo = activityInfo;
            this.classLoader = classLoader;
            this.activityClass = activityClass;
            this.applicationClass = applicationClass;
            this.resources = resources;
            this.context = context;
        }
    }

    private final Activity host;
    private final FrameLayout container;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Instrumentation instrumentation = new Instrumentation();
    private final Runnable finishWatcher = new Runnable() {
        @Override
        public void run() {
            if (!active) {
                return;
            }
            Activity activity = gameActivity;
            if (activity == null) {
                return;
            }
            boolean finished;
            try {
                finished = activity.isFinishing() || activity.isDestroyed();
            } catch (Throwable ignored) {
                finished = true;
            }
            if (finished) {
                finishAndRelease(true);
            } else {
                mainHandler.postDelayed(this, FINISH_POLL_MS);
            }
        }
    };

    private boolean preparing;
    private boolean active;
    private boolean hostStarted;
    private boolean hostResumed;
    private boolean gameStarted;
    private boolean gameResumed;
    private int generation;

    /** The cached runtime this session is driving; null when nothing is attached. */
    private CachedGameRuntime runtime;
    private Activity gameActivity;

    MinecraftRuntimeHost(Activity host, FrameLayout container, Listener listener) {
        this.host = host;
        this.container = container;
        this.listener = listener;
    }

    boolean isActive() {
        return active;
    }

    boolean isPreparing() {
        return preparing;
    }

    static ApplicationInfo getApplicationInfo(PackageManager packageManager, String packageName)
            throws PackageManager.NameNotFoundException {
        if (Build.VERSION.SDK_INT >= 33) {
            return Api33Impl.getApplicationInfo(packageManager, packageName);
        }
        return packageManager.getApplicationInfo(packageName, 0);
    }

    static ActivityInfo getActivityInfo(PackageManager packageManager, ComponentName component)
            throws PackageManager.NameNotFoundException {
        if (Build.VERSION.SDK_INT >= 33) {
            return Api33Impl.getActivityInfo(packageManager, component);
        }
        return packageManager.getActivityInfo(component, 0);
    }

    void start() {
        if (active || preparing) {
            return;
        }
        preparing = true;
        final int requestGeneration = ++generation;
        Thread preparer = new Thread(() -> {
            CachedGameRuntime prepared;
            try {
                prepared = prepareRuntime();
            } catch (Throwable error) {
                mainHandler.post(() -> {
                    if (requestGeneration != generation || !preparing) {
                        return;
                    }
                    failRuntime(error);
                });
                return;
            }
            mainHandler.post(() -> {
                if (requestGeneration != generation || !preparing) {
                    return;
                }
                try {
                    attachRuntime(prepared);
                } catch (Throwable error) {
                    failRuntime(error);
                }
            });
        }, "ks-mpl-runtime-prepare");
        preparer.setDaemon(true);
        preparer.start();
    }

    /**
     * Resolves the installed game and returns the process-cached runtime, building the
     * class loader/resources/context once per installed APK identity. Runs off the main
     * thread because dex and native-library preparation can be slow.
     */
    private CachedGameRuntime prepareRuntime() throws Exception {
        Context appContext = host.getApplicationContext();
        PackageManager packageManager = appContext.getPackageManager();
        ApplicationInfo appInfo = getApplicationInfo(packageManager, MINECRAFT_PACKAGE);

        String sourceDir = appInfo.sourceDir;
        if (sourceDir == null || sourceDir.isEmpty()) {
            throw new IOException("Minecraft APK path is unavailable");
        }
        File baseApk = new File(sourceDir);
        if (!baseApk.isFile() || !baseApk.canRead()) {
            throw new IOException("Installed Minecraft APK is not readable");
        }

        ActivityInfo activityInfo = getActivityInfo(
                packageManager, new ComponentName(MINECRAFT_PACKAGE, MINECRAFT_MAIN_ACTIVITY));
        if (activityInfo == null || !MINECRAFT_PACKAGE.equals(activityInfo.packageName)) {
            throw new PackageManager.NameNotFoundException("Minecraft MainActivity is not declared");
        }

        List<String> apkPaths = RuntimePaths.collectApkPaths(
                appInfo.sourceDir, appInfo.splitSourceDirs, appInfo.splitPublicSourceDirs);
        if (apkPaths.isEmpty()) {
            throw new IOException("Installed Minecraft APK paths are unavailable");
        }
        String fingerprint = runtimeFingerprint(appInfo, apkPaths);

        synchronized (RUNTIME_LOCK) {
            if (cachedGameRuntime != null && cachedGameRuntime.fingerprint.equals(fingerprint)) {
                Log.i(TAG, "Reusing cached Minecraft runtime for relaunch");
                return cachedGameRuntime;
            }
        }

        String dexPath = RuntimePaths.joinDexPaths(
                appInfo.sourceDir, appInfo.splitSourceDirs, appInfo.splitPublicSourceDirs);
        File optimizedDir = ensureDirectory(new File(appContext.getCodeCacheDir(),
                "minecraft-dex-" + Integer.toHexString(fingerprint.hashCode())));
        String libraryPath = resolveNativeLibraryPath(appContext, appInfo, apkPaths);

        DexClassLoader classLoader = new DexClassLoader(
                dexPath,
                optimizedDir.getAbsolutePath(),
                libraryPath,
                appContext.getClassLoader());
        Class<?> activityClass = Class.forName(MINECRAFT_MAIN_ACTIVITY, false, classLoader);
        if (!Activity.class.isAssignableFrom(activityClass)) {
            throw new IllegalStateException("Minecraft MainActivity is not an Android Activity");
        }

        String applicationClassName = appInfo.className;
        if (applicationClassName == null || applicationClassName.isEmpty()) {
            applicationClassName = Application.class.getName();
        }
        Class<?> applicationClass = Class.forName(applicationClassName, false, classLoader);
        if (!Application.class.isAssignableFrom(applicationClass)) {
            throw new IllegalStateException("Minecraft application class is not an Android Application");
        }

        Resources resources = packageManager.getResourcesForApplication(appInfo);
        HostedGameContext context = new HostedGameContext(appContext, appInfo, classLoader, resources);
        CachedGameRuntime built = new CachedGameRuntime(
                fingerprint, appInfo, activityInfo, classLoader,
                activityClass, applicationClass, resources, context);

        synchronized (RUNTIME_LOCK) {
            cachedGameRuntime = built;
        }
        Log.i(TAG, "Prepared Minecraft runtime: " + sourceDir);
        return built;
    }

    private void attachRuntime(CachedGameRuntime prepared) throws Exception {
        if (host.isFinishing() || host.isDestroyed()) {
            preparing = false;
            return;
        }
        IBinder token = host.getWindow().getDecorView().getWindowToken();
        if (token == null) {
            throw new IllegalStateException("KS MPL window is not attached yet");
        }

        runtime = prepared;
        HostedGameContext context = prepared.context;

        if (!prepared.applicationCreated) {
            Application application = Instrumentation.newApplication(
                    prepared.applicationClass, context);
            context.setApplication(application);
            application.onCreate();
            prepared.application = application;
            prepared.applicationCreated = true;
        }
        Application application = prepared.application;

        Intent launchIntent = new Intent(Intent.ACTION_MAIN);
        launchIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        launchIntent.setComponent(new ComponentName(MINECRAFT_PACKAGE, MINECRAFT_MAIN_ACTIVITY));

        Activity activity = instrumentation.newActivity(
                prepared.activityClass,
                context,
                token,
                application,
                launchIntent,
                prepared.activityInfo,
                "Minecraft",
                null,
                null,
                null);
        int theme = prepared.activityInfo.getThemeResource();
        if (theme != 0) {
            activity.setTheme(theme);
        }
        gameActivity = activity;
        active = true;
        preparing = false;

        instrumentation.callActivityOnCreate(activity, null);
        if (activity.isFinishing()) {
            throw new IllegalStateException("Minecraft closed during startup");
        }

        View decorView = activity.getWindow().getDecorView();
        ViewParent parent = decorView.getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(decorView);
        }
        container.removeAllViews();
        container.addView(decorView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        listener.onRuntimeAttached();

        if (hostStarted) {
            instrumentation.callActivityOnStart(activity);
            gameStarted = true;
        }
        if (hostResumed) {
            instrumentation.callActivityOnResume(activity);
            gameResumed = true;
        }
        if (activity.isFinishing()) {
            finishAndRelease(true);
            return;
        }
        Log.i(TAG, "Minecraft runtime attached in-process: " + prepared.appInfo.sourceDir);
        mainHandler.postDelayed(finishWatcher, FINISH_POLL_MS);
    }

    private void failRuntime(Throwable error) {
        preparing = false;
        cleanupRuntime();
        Log.e(TAG, "Failed to host Minecraft in-process", error);
        if (host.isFinishing() || host.isDestroyed()) {
            return;
        }
        listener.onRuntimeFailed(describeFailure(error));
    }

    private void finishAndRelease(boolean notifyListener) {
        cleanupRuntime();
        if (notifyListener && !host.isFinishing() && !host.isDestroyed()) {
            listener.onRuntimeReturned();
        }
    }

    /**
     * Tears down the hosted activity. The cached class loader, resources, and game
     * Application intentionally survive so a relaunch reuses them.
     */
    private void cleanupRuntime() {
        mainHandler.removeCallbacks(finishWatcher);
        final Activity activity = gameActivity;
        if (activity != null) {
            if (gameResumed) {
                safeCall(() -> instrumentation.callActivityOnPause(activity),
                        "pause hosted activity");
                gameResumed = false;
            }
            if (gameStarted) {
                safeCall(() -> instrumentation.callActivityOnStop(activity),
                        "stop hosted activity");
                gameStarted = false;
            }
            safeCall(() -> instrumentation.callActivityOnDestroy(activity),
                    "destroy hosted activity");
        }
        gameActivity = null;
        runtime = null;
        gameStarted = false;
        gameResumed = false;
        active = false;
        if (container != null) {
            container.removeAllViews();
        }
    }

    private interface ThrowingRunnable {
        void run() throws Throwable;
    }

    private static void safeCall(ThrowingRunnable action, String label) {
        try {
            action.run();
        } catch (Throwable error) {
            Log.w(TAG, "Could not " + label, error);
        }
    }

    private String describeFailure(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String detail = root.getMessage();
        if (detail == null) {
            detail = "";
        }
        detail = detail.replace('\n', ' ').replace('\r', ' ').trim();
        if (detail.isEmpty()) {
            detail = root.getClass().getSimpleName();
        }
        if (detail.length() > 180) {
            detail = detail.substring(0, 180) + "...";
        }
        return host.getString(R.string.dialog_message_launch_error, detail);
    }

    void onHostStart() {
        hostStarted = true;
        if (active && !gameStarted && gameActivity != null) {
            final Activity activity = gameActivity;
            try {
                instrumentation.callActivityOnStart(activity);
                gameStarted = true;
            } catch (Throwable error) {
                failActiveRuntime(error);
            }
        }
    }

    void onHostResume() {
        hostResumed = true;
        if (active && !gameResumed && gameActivity != null) {
            final Activity activity = gameActivity;
            try {
                instrumentation.callActivityOnResume(activity);
                gameResumed = true;
            } catch (Throwable error) {
                failActiveRuntime(error);
            }
        }
    }

    void onHostPause() {
        hostResumed = false;
        if (active && gameResumed && gameActivity != null) {
            final Activity activity = gameActivity;
            safeCall(() -> instrumentation.callActivityOnPause(activity),
                    "pause hosted activity");
            gameResumed = false;
        }
    }

    void onHostStop() {
        hostStarted = false;
        if (active && gameStarted && gameActivity != null) {
            final Activity activity = gameActivity;
            safeCall(() -> instrumentation.callActivityOnStop(activity),
                    "stop hosted activity");
            gameStarted = false;
        }
    }

    void onHostWindowFocusChanged(boolean hasFocus) {
        Activity activity = gameActivity;
        if (active && activity != null) {
            safeCall(() -> activity.onWindowFocusChanged(hasFocus),
                    "forward window focus");
        }
    }

    @SuppressWarnings("deprecation")
    void onHostConfigurationChanged(Configuration newConfig) {
        Activity activity = gameActivity;
        if (!active || activity == null || newConfig == null) {
            return;
        }
        final Resources resources = runtime != null ? runtime.resources : null;
        if (resources != null) {
            safeCall(() -> resources.updateConfiguration(
                    newConfig, host.getResources().getDisplayMetrics()),
                    "update hosted resources");
        }
        safeCall(() -> activity.onConfigurationChanged(newConfig),
                "forward configuration change");
    }

    boolean handleBackPressed() {
        if (!active) {
            return false;
        }
        Activity activity = gameActivity;
        if (activity == null) {
            return false;
        }
        try {
            activity.onBackPressed();
        } catch (Throwable error) {
            failActiveRuntime(error);
            return true;
        }
        if (activity.isFinishing() || activity.isDestroyed()) {
            finishAndRelease(true);
        }
        return true;
    }

    private void failActiveRuntime(Throwable error) {
        preparing = false;
        cleanupRuntime();
        Log.e(TAG, "Hosted Minecraft runtime failed", error);
        if (!host.isFinishing() && !host.isDestroyed()) {
            listener.onRuntimeFailed(describeFailure(error));
        }
    }

    void destroy() {
        generation++;
        preparing = false;
        cleanupRuntime();
    }

    private static String runtimeFingerprint(ApplicationInfo appInfo, List<String> apkPaths) {
        StringBuilder builder = new StringBuilder(NATIVE_CACHE_VERSION);
        builder.append('|').append(appInfo.sourceDir);
        if (appInfo.nativeLibraryDir != null) {
            builder.append('|').append(appInfo.nativeLibraryDir);
        }
        for (String path : apkPaths) {
            File file = new File(path);
            builder.append('|').append(path)
                    .append(':').append(file.length())
                    .append(':').append(file.lastModified());
        }
        return builder.toString();
    }

    private static String resolveNativeLibraryPath(Context appContext,
                                                   ApplicationInfo appInfo,
                                                   List<String> apkPaths)
            throws IOException {
        String installedDir = null;
        if (appInfo.nativeLibraryDir != null && !appInfo.nativeLibraryDir.isEmpty()) {
            File dir = new File(appInfo.nativeLibraryDir);
            if (hasNativeLibraries(dir)) {
                installedDir = dir.getAbsolutePath();
            }
        }
        if (installedDir != null) {
            return installedDir;
        }
        File extracted = extractNativeLibraries(appContext, apkPaths);
        if (extracted != null) {
            Log.i(TAG, "Using app-private extracted native libraries: " + extracted);
            return extracted.getAbsolutePath();
        }
        return appInfo.nativeLibraryDir;
    }

    private static File extractNativeLibraries(Context appContext, List<String> apkPaths)
            throws IOException {
        if (apkPaths.isEmpty()) {
            return null;
        }
        File cacheRoot = ensureDirectory(new File(appContext.getCodeCacheDir(), "minecraft-native"));
        String fingerprint = nativeFingerprint(apkPaths);
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis == null || abis.length == 0) {
            return null;
        }
        for (String abi : abis) {
            if (!isSafeAbi(abi)) {
                continue;
            }
            File abiDir = new File(cacheRoot, abi);
            File marker = new File(abiDir, ".complete");
            if (marker.isFile() && fingerprint.equals(readText(marker))
                    && hasNativeLibraries(abiDir)) {
                return abiDir;
            }
            deleteRecursively(abiDir);
            if (extractAbi(apkPaths, abi, abiDir)) {
                writeText(marker, fingerprint);
                return abiDir;
            }
        }
        return null;
    }

    private static boolean extractAbi(List<String> apkPaths, String abi, File abiDir)
            throws IOException {
        boolean extracted = false;
        String prefix = "lib/" + abi + "/";
        for (String apkPath : apkPaths) {
            try (ZipFile zip = new ZipFile(apkPath)) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (entry.isDirectory() || !name.startsWith(prefix) || !name.endsWith(".so")) {
                        continue;
                    }
                    String fileName = name.substring(prefix.length());
                    if (fileName.isEmpty() || fileName.indexOf('/') >= 0
                            || fileName.indexOf('\\') >= 0 || fileName.equals("..")) {
                        continue;
                    }
                    ensureDirectory(abiDir);
                    File target = new File(abiDir, fileName);
                    File temporary = new File(abiDir, fileName + ".tmp");
                    try (InputStream input = new BufferedInputStream(zip.getInputStream(entry));
                         OutputStream output = new BufferedOutputStream(
                                 new FileOutputStream(temporary))) {
                        copy(input, output);
                    }
                    if (target.exists() && !target.delete()) {
                        throw new IOException("Could not replace extracted library " + target);
                    }
                    if (!temporary.renameTo(target)) {
                        throw new IOException("Could not finalize extracted library " + target);
                    }
                    target.setReadable(true, false);
                    target.setExecutable(true, false);
                    extracted = true;
                }
            }
        }
        return extracted;
    }

    private static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[COPY_BUFFER_SIZE];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
    }

    private static boolean hasNativeLibraries(File directory) {
        if (!directory.isDirectory()) {
            return false;
        }
        File[] files = directory.listFiles();
        if (files == null) {
            return false;
        }
        for (File file : files) {
            if (file.isFile() && file.getName().endsWith(".so")) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSafeAbi(String abi) {
        return abi != null && !abi.isEmpty() && !abi.contains("/")
                && !abi.contains("\\") && !abi.contains("..");
    }

    private static File ensureDirectory(File directory) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Could not create directory " + directory);
        }
        return directory;
    }

    private static String nativeFingerprint(List<String> apkPaths) {
        StringBuilder builder = new StringBuilder(NATIVE_CACHE_VERSION);
        for (String path : apkPaths) {
            File file = new File(path);
            builder.append('|').append(path)
                    .append(':').append(file.length())
                    .append(':').append(file.lastModified());
        }
        return builder.toString();
    }

    private static String readText(File file) {
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] data = new byte[(int) Math.min(file.length(), 8192L)];
            int read = input.read(data);
            return read <= 0 ? "" : new String(data, 0, read, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            return "";
        }
    }

    private static void writeText(File file, String text) throws IOException {
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void deleteRecursively(File target) {
        if (target == null || !target.exists()) {
            return;
        }
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        target.delete();
    }

    /**
     * Game-scoped Context: package identity, resources, assets and class loader are
     * Minecraft's while Android system services and app-private storage belong to KS MPL.
     */
    static final class HostedGameContext extends ContextWrapper {
        private final ApplicationInfo appInfo;
        private final ClassLoader classLoader;
        private final Resources resources;
        private Application application;

        HostedGameContext(Context base,
                          ApplicationInfo appInfo,
                          ClassLoader classLoader,
                          Resources resources) {
            super(base);
            this.appInfo = appInfo;
            this.classLoader = classLoader;
            this.resources = resources;
        }

        void setApplication(Application application) {
            this.application = application;
        }

        @Override
        public ClassLoader getClassLoader() {
            return classLoader;
        }

        @Override
        public Resources getResources() {
            return resources;
        }

        @Override
        public android.content.res.AssetManager getAssets() {
            return resources.getAssets();
        }

        @Override
        public String getPackageName() {
            return MINECRAFT_PACKAGE;
        }

        @Override
        public ApplicationInfo getApplicationInfo() {
            return appInfo;
        }

        @Override
        public String getPackageResourcePath() {
            return appInfo.sourceDir;
        }

        @Override
        public String getPackageCodePath() {
            return appInfo.sourceDir;
        }

        @Override
        public Context getApplicationContext() {
            return application != null ? application : this;
        }
    }

    @TargetApi(33)
    private static final class Api33Impl {
        private Api33Impl() {
        }

        static ApplicationInfo getApplicationInfo(PackageManager packageManager,
                                                  String packageName)
                throws PackageManager.NameNotFoundException {
            return packageManager.getApplicationInfo(
                    packageName, PackageManager.ApplicationInfoFlags.of(0));
        }

        static ActivityInfo getActivityInfo(PackageManager packageManager,
                                            ComponentName component)
                throws PackageManager.NameNotFoundException {
            return packageManager.getActivityInfo(
                    component, PackageManager.ComponentInfoFlags.of(0));
        }
    }
}