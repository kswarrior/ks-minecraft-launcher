package com.ks.andriod.mcpe.launcher;

import android.annotation.TargetApi;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.util.Log;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * KS Native Runtime Manager.
 *
 * <p>This is the clean-room, LeviLauncher-inspired runtime layer for KS MPL. It uses only
 * supported {@link PackageManager} APIs and public platform surfaces to:</p>
 * <ul>
 *   <li>detect the installed Minecraft Bedrock package, its version, split APKs, native
 *       libraries, ABI, and storage locations;</li>
 *   <li>validate that the runtime is launchable and collect detailed diagnostics;</li>
 *   <li>launch the installed game reliably through Android's launcher mechanism.</li>
 * </ul>
 *
 * <p>It deliberately does <em>not</em> load, copy, subclass, or re-host the game's code.
 * Minecraft is a protected commercial title: running its classes inside a foreign process
 * (the previous {@code DexClassLoader} experiment) fails against its runtime/licensing and
 * would require redistributing Mojang's code to do reliably. KS MPL therefore manages the
 * runtime and hands launch control to Android, which starts the game in its own process with
 * its full native runtime — the reliable, redistribution-free path.</p>
 */
final class NativeRuntimeManager {

    static final String MINECRAFT_PACKAGE = "com.mojang.minecraftpe";

    private static final String TAG = "KSMplRuntime";

    private final Context context;
    private final PackageManager packageManager;

    NativeRuntimeManager(Context context) {
        this.context = context.getApplicationContext();
        this.packageManager = this.context.getPackageManager();
    }

    // ---------------------------------------------------------------------
    // Detection
    // ---------------------------------------------------------------------

    /**
     * Inspects the installed Minecraft package and returns a {@link RuntimeInfo} snapshot.
     * Never throws: a missing package yields {@link RuntimeInfo#notInstalled(String)}.
     */
    RuntimeInfo detect() {
        PackageInfo packageInfo;
        try {
            packageInfo = getPackageInfo(MINECRAFT_PACKAGE);
        } catch (PackageManager.NameNotFoundException exception) {
            Log.i(TAG, "Minecraft package not installed");
            return RuntimeInfo.notInstalled(MINECRAFT_PACKAGE);
        }

        ApplicationInfo appInfo = packageInfo.applicationInfo;
        if (appInfo == null) {
            Log.w(TAG, "Minecraft package reported no ApplicationInfo");
            return RuntimeInfo.notInstalled(MINECRAFT_PACKAGE);
        }

        RuntimeInfo.Builder builder = RuntimeInfo.builder()
                .installed(true)
                .packageName(MINECRAFT_PACKAGE)
                .applicationLabel(loadApplicationLabel(appInfo))
                .versionName(packageInfo.versionName)
                .versionCode(readVersionCode(packageInfo))
                .sourceDir(appInfo.sourceDir)
                .publicSourceDir(appInfo.publicSourceDir)
                .nativeLibraryDir(appInfo.nativeLibraryDir)
                .dataDir(appInfo.dataDir)
                .deviceAbis(deviceAbis());

        // APK paths: base + every split reported by the package manager.
        List<String> apkPaths = RuntimePaths.collectApkPaths(
                appInfo.sourceDir, appInfo.splitSourceDirs, appInfo.splitPublicSourceDirs);
        List<String> splitPaths = new ArrayList<>();
        if (appInfo.sourceDir != null) {
            for (String path : apkPaths) {
                if (!path.equals(appInfo.sourceDir)) {
                    splitPaths.add(path);
                }
            }
        } else {
            splitPaths.addAll(apkPaths);
        }
        builder.apkPaths(apkPaths).splitApkPaths(splitPaths);

        // Base APK readability (KS MPL can stat/open the installed APK).
        builder.apkReadable(isReadableFile(appInfo.sourceDir));

        // Native libraries + ABI (derived from the ABI-specific native-library path).
        List<String> deviceAbis = deviceAbis();
        List<String> nativeLibraries = listNativeLibraries(appInfo.nativeLibraryDir);
        builder.nativeLibraries(nativeLibraries);
        builder.nativeLibraryAbi(deriveNativeLibraryAbi(appInfo.nativeLibraryDir, deviceAbis));

        // Launcher activity.
        ComponentName launchComponent = resolveLaunchComponent();
        if (launchComponent != null) {
            builder.launchActivityName(launchComponent.getClassName())
                    .hasLaunchActivity(true);
        } else {
            builder.hasLaunchActivity(false);
        }

        RuntimeInfo info = builder.build();
        Log.i(TAG, "Detected Minecraft runtime: installed=" + info.installed
                + " version=" + info.versionName + "(" + info.versionCode + ")"
                + " splits=" + info.splitApkPaths.size()
                + " nativeLibs=" + info.nativeLibraries.size()
                + " nativeAbi=" + info.nativeLibraryAbi
                + " deviceAbis=" + info.deviceAbis
                + " launchActivity=" + info.launchActivityName);
        return info;
    }

    // ---------------------------------------------------------------------
    // Diagnostics
    // ---------------------------------------------------------------------

    /**
     * Detects the runtime and builds a {@link RuntimeDiagnostics} report. Every line is
     * derived from the detection snapshot; warnings flag non-fatal problems.
     */
    RuntimeDiagnostics diagnose() {
        RuntimeInfo info = detect();
        RuntimeDiagnostics.Builder builder = RuntimeDiagnostics.builder()
                .info(info)
                .launchReady(info.launchReady());

        if (!info.installed) {
            builder.addLine("Package: " + MINECRAFT_PACKAGE + " — not installed");
            builder.addWarning("Minecraft Bedrock is not installed on this device.");
            return builder.build();
        }

        builder.addLine("Package: " + info.packageName);
        if (info.applicationLabel != null && !info.applicationLabel.isEmpty()) {
            builder.addLine("Label: " + info.applicationLabel);
        }
        builder.addLine("Version: " + safe(info.versionName) + " (code " + info.versionCode + ")");

        builder.addLine("Base APK: " + safe(info.sourceDir));
        builder.addLine("Base APK readable: " + (info.apkReadable ? "yes" : "no"));
        if (!info.apkReadable) {
            builder.addWarning("The installed Minecraft APK could not be read. Reinstall or repair Minecraft.");
        }

        builder.addLine("Split APKs: " + info.splitApkPaths.size());
        for (String split : info.splitApkPaths) {
            builder.addLine("  split: " + split);
        }

        builder.addLine("Native library dir: " + safe(info.nativeLibraryDir));
        builder.addLine("Native libraries: " + info.nativeLibraries.size());
        if (info.nativeLibraries.isEmpty()) {
            builder.addWarning("No native libraries were listed for this runtime; the game may still load them at launch.");
        } else {
            int shown = Math.min(info.nativeLibraries.size(), 6);
            for (int i = 0; i < shown; i++) {
                builder.addLine("  lib: " + info.nativeLibraries.get(i));
            }
            if (info.nativeLibraries.size() > shown) {
                builder.addLine("  … +" + (info.nativeLibraries.size() - shown) + " more");
            }
        }

        builder.addLine("Native library ABI: " + safe(info.nativeLibraryAbi));
        builder.addLine("Device ABIs: " + join(info.deviceAbis));
        if (info.nativeLibraryAbi != null && !info.deviceAbis.contains(info.nativeLibraryAbi)) {
            builder.addWarning("The game's native libraries target ABI '" + info.nativeLibraryAbi
                    + "', which this device does not list as supported.");
        }

        builder.addLine("Data dir: " + safe(info.dataDir));
        builder.addLine("Launcher activity: " + safe(info.launchActivityName));
        builder.addLine("Launchable: " + (info.launchReady() ? "yes" : "no"));
        if (!info.hasLaunchActivity) {
            builder.addWarning("No launcher activity resolved for Minecraft; it cannot be started.");
        }

        return builder.build();
    }

    // ---------------------------------------------------------------------
    // Launch
    // ---------------------------------------------------------------------

    /**
     * Reliably starts the installed Minecraft through Android's launcher mechanism. The game
     * runs in its own process with its full native runtime; KS MPL only validates readiness
     * and dispatches the launch.
     */
    LaunchResult launch() {
        RuntimeInfo info = detect();
        LaunchStrategy.Action action = LaunchStrategy.decide(info.installed, info.hasLaunchActivity);
        if (action == LaunchStrategy.Action.NOT_INSTALLED) {
            Log.w(TAG, "Launch requested but Minecraft is not installed");
            return LaunchResult.notInstalled();
        }
        if (action == LaunchStrategy.Action.NO_LAUNCH_ACTIVITY) {
            Log.w(TAG, "Launch requested but no launcher activity resolved");
            return LaunchResult.noLaunchActivity();
        }

        Intent launchIntent = packageManager.getLaunchIntentForPackage(MINECRAFT_PACKAGE);
        if (launchIntent == null && info.launchActivityName != null) {
            launchIntent = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(new ComponentName(MINECRAFT_PACKAGE, info.launchActivityName));
        }
        if (launchIntent == null) {
            Log.w(TAG, "Could not build a launch intent for Minecraft");
            return LaunchResult.noLaunchActivity();
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);

        try {
            context.startActivity(launchIntent);
            Log.i(TAG, "Launched Minecraft via component " + launchIntent.getComponent());
            return LaunchResult.launched();
        } catch (ActivityNotFoundException | SecurityException exception) {
            String detail = exception.getMessage();
            Log.e(TAG, "startActivity failed for Minecraft", exception);
            return LaunchResult.startFailed(detail == null ? exception.getClass().getSimpleName() : detail);
        }
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private PackageInfo getPackageInfo(String packageName) throws PackageManager.NameNotFoundException {
        if (Build.VERSION.SDK_INT >= 33) {
            return Api33Impl.getPackageInfo(packageManager, packageName);
        }
        return packageManager.getPackageInfo(packageName, 0);
    }

    private String loadApplicationLabel(ApplicationInfo appInfo) {
        try {
            CharSequence label = appInfo.loadLabel(packageManager);
            return label == null ? null : label.toString();
        } catch (Exception exception) {
            return null;
        }
    }

    private static long readVersionCode(PackageInfo packageInfo) {
        if (Build.VERSION.SDK_INT >= 28) {
            return Api28Impl.readVersionCode(packageInfo);
        }
        return packageInfo.versionCode;
    }

    private static List<String> deviceAbis() {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis == null || abis.length == 0) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(Arrays.asList(abis));
    }

    private static boolean isReadableFile(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        File file = new File(path);
        return file.isFile() && file.canRead();
    }

    /**
     * Lists {@code *.so} files for the runtime. {@code nativeLibraryDir} is ABI-specific on
     * modern Android ({@code .../lib/<abi>}); defensively, if it instead points at a directory
     * of ABI subdirectories, one level is descended. Returns an empty list when the directory
     * is missing or not listable by KS MPL (it is another app's directory, so this is
     * informational only).
     */
    private static List<String> listNativeLibraries(String nativeLibraryDir) {
        if (nativeLibraryDir == null || nativeLibraryDir.isEmpty()) {
            return Collections.emptyList();
        }
        File dir = new File(nativeLibraryDir);
        List<String> names = new ArrayList<>();
        collectSoFiles(dir, names);
        if (names.isEmpty()) {
            File[] subs = dir.listFiles();
            if (subs != null) {
                for (File sub : subs) {
                    if (sub.isDirectory()) {
                        collectSoFiles(sub, names);
                    }
                }
            }
        }
        Collections.sort(names);
        return names;
    }

    private static void collectSoFiles(File dir, List<String> out) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isFile() && file.getName().endsWith(".so")) {
                out.add(file.getName());
            }
        }
    }

    /**
     * Derives the native-library ABI from the ABI-specific {@code nativeLibraryDir} path
     * (e.g. {@code .../lib/arm64-v8a}), cross-checked against the device's supported ABIs.
     * The package's declared {@code primaryCpuAbi} is a hidden field, so KS MPL does not read
     * it; this path-derived value is the supported-API substitute. Returns {@code null} when
     * the ABI cannot be determined.
     */
    private static String deriveNativeLibraryAbi(String nativeLibraryDir, List<String> deviceAbis) {
        if (nativeLibraryDir == null || nativeLibraryDir.isEmpty() || deviceAbis == null) {
            return null;
        }
        File dir = new File(nativeLibraryDir);
        String name = dir.getName();
        if (deviceAbis.contains(name)) {
            return name;
        }
        File[] subs = dir.listFiles();
        if (subs != null) {
            for (File sub : subs) {
                if (sub.isDirectory() && deviceAbis.contains(sub.getName())) {
                    return sub.getName();
                }
            }
        }
        return null;
    }

    private ComponentName resolveLaunchComponent() {
        Intent launcherIntent = packageManager.getLaunchIntentForPackage(MINECRAFT_PACKAGE);
        if (launcherIntent != null && launcherIntent.getComponent() != null) {
            return launcherIntent.getComponent();
        }
        // Fallback: query MAIN/LAUNCHER activities owned by the package.
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        query.setPackage(MINECRAFT_PACKAGE);
        List<ResolveInfo> matches = packageManager.queryIntentActivities(query, 0);
        if (matches != null) {
            for (ResolveInfo resolveInfo : matches) {
                ActivityInfo activityInfo = resolveInfo.activityInfo;
                if (activityInfo != null && MINECRAFT_PACKAGE.equals(activityInfo.packageName)) {
                    return new ComponentName(activityInfo.packageName, activityInfo.name);
                }
            }
        }
        return null;
    }

    private static String safe(String value) {
        return (value == null || value.isEmpty()) ? "(unknown)" : value;
    }

    private static String join(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "(none)";
        }
        return String.join(", ", values);
    }

    @TargetApi(28)
    private static final class Api28Impl {
        private Api28Impl() {
        }

        static long readVersionCode(PackageInfo packageInfo) {
            return packageInfo.getLongVersionCode();
        }
    }

    @TargetApi(33)
    private static final class Api33Impl {
        private Api33Impl() {
        }

        static PackageInfo getPackageInfo(PackageManager packageManager, String packageName)
                throws PackageManager.NameNotFoundException {
            return packageManager.getPackageInfo(
                    packageName, PackageManager.PackageInfoFlags.of(0));
        }
    }
}