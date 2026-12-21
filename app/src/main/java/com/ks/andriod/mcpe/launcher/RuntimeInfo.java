package com.ks.andriod.mcpe.launcher;

import java.util.Collections;
import java.util.List;

/**
 * Immutable snapshot of the installed Minecraft Bedrock runtime, as detected by
 * {@link NativeRuntimeManager} through Android's {@code PackageManager}. KS MPL never
 * reads or copies the game's code; this only records public package metadata and
 * filesystem locations so the launcher can validate readiness and report diagnostics.
 */
final class RuntimeInfo {

    /** Whether {@code com.mojang.minecraftpe} is installed at all. */
    final boolean installed;
    final String packageName;
    final String applicationLabel;
    final String versionName;
    final long versionCode;

    /** Base APK location ({@code ApplicationInfo.sourceDir}). */
    final String sourceDir;
    final String publicSourceDir;
    /** Directory the system extracted the game's native libraries into. */
    final String nativeLibraryDir;
    /** The game's private data directory (reported, not read by KS MPL). */
    final String dataDir;

    /** Base APK plus every split APK path reported by the package manager. */
    final List<String> apkPaths;
    /** Only the split APK paths (subset of {@link #apkPaths}). */
    final List<String> splitApkPaths;
    /** Native library file names found in {@link #nativeLibraryDir}, if listable. */
    final List<String> nativeLibraries;
    /**
     * ABI of the extracted native libraries, derived from the {@link #nativeLibraryDir}
     * path (which is ABI-specific, e.g. {@code .../lib/arm64-v8a}). {@code null} when it
     * cannot be determined from supported APIs. The package's declared
     * {@code primaryCpuAbi} is a hidden field, so KS MPL does not read it.
     */
    final String nativeLibraryAbi;
    /** ABIs this device supports ({@code Build.SUPPORTED_ABIS}). */
    final List<String> deviceAbis;

    /** Whether the base APK file exists and is readable by KS MPL. */
    final boolean apkReadable;
    /** Component name of the game's launcher activity, when one resolves. */
    final String launchActivityName;
    final boolean hasLaunchActivity;

    private RuntimeInfo(Builder b) {
        installed = b.installed;
        packageName = b.packageName;
        applicationLabel = b.applicationLabel;
        versionName = b.versionName;
        versionCode = b.versionCode;
        sourceDir = b.sourceDir;
        publicSourceDir = b.publicSourceDir;
        nativeLibraryDir = b.nativeLibraryDir;
        dataDir = b.dataDir;
        apkPaths = immutable(b.apkPaths);
        splitApkPaths = immutable(b.splitApkPaths);
        nativeLibraries = immutable(b.nativeLibraries);
        nativeLibraryAbi = b.nativeLibraryAbi;
        deviceAbis = immutable(b.deviceAbis);
        apkReadable = b.apkReadable;
        launchActivityName = b.launchActivityName;
        hasLaunchActivity = b.hasLaunchActivity;
    }

    static RuntimeInfo notInstalled(String packageName) {
        return new Builder().installed(false).packageName(packageName).build();
    }

    static Builder builder() {
        return new Builder();
    }

    /** KS MPL can hand this runtime to Android's launcher when it is installed and has an entry activity. */
    boolean launchReady() {
        return installed && hasLaunchActivity;
    }

    private static List<String> immutable(List<String> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new java.util.ArrayList<>(source));
    }

    static final class Builder {
        boolean installed;
        String packageName;
        String applicationLabel;
        String versionName;
        long versionCode;
        String sourceDir;
        String publicSourceDir;
        String nativeLibraryDir;
        String dataDir;
        List<String> apkPaths;
        List<String> splitApkPaths;
        List<String> nativeLibraries;
        String primaryCpuAbi;
        List<String> deviceAbis;
        boolean abiCompatible;
        boolean apkReadable;
        String launchActivityName;
        boolean hasLaunchActivity;

        Builder installed(boolean value) { installed = value; return this; }
        Builder packageName(String value) { packageName = value; return this; }
        Builder applicationLabel(String value) { applicationLabel = value; return this; }
        Builder versionName(String value) { versionName = value; return this; }
        Builder versionCode(long value) { versionCode = value; return this; }
        Builder sourceDir(String value) { sourceDir = value; return this; }
        Builder publicSourceDir(String value) { publicSourceDir = value; return this; }
        Builder nativeLibraryDir(String value) { nativeLibraryDir = value; return this; }
        Builder dataDir(String value) { dataDir = value; return this; }
        Builder apkPaths(List<String> value) { apkPaths = value; return this; }
        Builder splitApkPaths(List<String> value) { splitApkPaths = value; return this; }
        Builder nativeLibraries(List<String> value) { nativeLibraries = value; return this; }
        Builder primaryCpuAbi(String value) { primaryCpuAbi = value; return this; }
        Builder deviceAbis(List<String> value) { deviceAbis = value; return this; }
        Builder abiCompatible(boolean value) { abiCompatible = value; return this; }
        Builder apkReadable(boolean value) { apkReadable = value; return this; }
        Builder launchActivityName(String value) { launchActivityName = value; return this; }
        Builder hasLaunchActivity(boolean value) { hasLaunchActivity = value; return this; }

        RuntimeInfo build() {
            return new RuntimeInfo(this);
        }
    }
}