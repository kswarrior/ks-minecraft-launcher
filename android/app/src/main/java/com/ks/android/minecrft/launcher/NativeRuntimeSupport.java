package com.ks.android.minecrft.launcher;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared version rules and bundled-runtime helpers for Minecraft native startup.
 */
final class NativeRuntimeSupport {
    static final String HTTP_CLIENT = "libHttpClient.Android.so";
    static final String MEDIA_DECODER = "libMediaDecoders_Android.so";
    static final String MAE_SDK = "libmaesdk.so";
    static final String GXCORE = "libgxcore.so";
    static final String PLAYFAB = "libPlayFabMultiplayer.so";
    static final String DISCORD = "libdiscord_partner_sdk.so";
    static final String CPP_SHARED = "libc++_shared.so";
    static final String FMOD = "libfmod.so";
    static final String MALLOC_REDIRECT = "libMallocRedirect.so";
    static final String MINECRAFTPE = "libminecraftpe.so";

    static final Set<String> BUNDLED_LIBRARIES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(PLAYFAB, MAE_SDK, GXCORE)));

    private NativeRuntimeSupport() {
    }

    static boolean isBundledLibrary(String fileName) {
        return BUNDLED_LIBRARIES.contains(fileName);
    }

    /**
     * Libraries that must be extracted from the Minecraft APK for this version.
     * Mirrors LeviLauncher's extractedRequiredLibraries(); for >=1.27 the media
     * decoder is supplied by the bundled gxcore runtime instead.
     */
    static List<String> extractedRequiredLibraries(String version) {
        ArrayList<String> libraries = new ArrayList<>();
        libraries.add(CPP_SHARED);
        libraries.add(FMOD);
        if (!usesBundledMediaDecoder(version)) {
            libraries.add(MEDIA_DECODER);
        }
        if (needsMallocRedirect(version)) {
            libraries.add(MALLOC_REDIRECT);
        }
        libraries.add(MINECRAFTPE);
        return libraries;
    }

    static Set<String> extractableLibraries(String version) {
        LinkedHashSet<String> libraries = new LinkedHashSet<>(extractedRequiredLibraries(version));
        libraries.add(HTTP_CLIENT);
        return libraries;
    }

    static List<String> cacheRequiredLibraries(String version) {
        ArrayList<String> libraries = new ArrayList<>(extractedRequiredLibraries(version));
        if (requiresHttpClient(version)) {
            libraries.add(HTTP_CLIENT);
        }
        return libraries;
    }

    static boolean requiresHttpClient(String version) {
        String target = version != null && version.toLowerCase().contains("beta")
                ? "1.21.130.20"
                : "1.21.130";
        return isVersionAtLeast(version, target);
    }

    static boolean usesBundledMediaDecoder(String version) {
        return isVersionAtLeast(version, "1.27.0");
    }

    static boolean hasBundledTelemetryLibrary(String version) {
        return !usesBundledMediaDecoder(version);
    }

    static boolean needsMallocRedirect(String version) {
        return isVersionAtLeast(version, "1.26.70");
    }

    static boolean usesNativeLibraryBundle(String version) {
        String target = version != null && version.toLowerCase().contains("beta")
                ? "1.21.110.22"
                : "1.21.110";
        return isVersionAtLeast(version, target);
    }

    static File bundledLibrary(Context context, String fileName) {
        File nativeDir = new File(context.getApplicationInfo().nativeLibraryDir);
        return new File(nativeDir, fileName);
    }

    static File nativeDir(Context context) {
        return new File(context.getApplicationInfo().nativeLibraryDir);
    }

    static String gxcoreLibraryPath(Context context, String fileName) throws IOException {
        File directory = new File(context.getCodeCacheDir(), "gxcore-runtime");
        File target = new File(directory, fileName);
        if (target.isFile() && target.length() > 0 && !target.canWrite()) {
            return target.getAbsolutePath();
        }
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Unable to create the gxcore library cache");
        }

        File bundle = bundledLibrary(context, GXCORE);
        if (!bundle.isFile() || bundle.length() == 0) {
            throw new IOException("Bundled libgxcore.so is missing from KS MCL");
        }
        File staged = File.createTempFile(fileName + ".", ".tmp", directory);
        try {
            GxCoreLibraryBundle.extract(bundle, fileName, staged);
            if (staged.length() == 0) {
                throw new IOException("Extracted " + fileName + " from libgxcore.so is empty");
            }
            if (!staged.setReadOnly()) {
                throw new IOException("Unable to make " + fileName + " from libgxcore.so read-only");
            }
            try {
                Files.move(staged.toPath(), target.toPath(),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(staged.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            if (staged.exists()) {
                staged.delete();
            }
        }
        return target.getAbsolutePath();
    }

    static String bundledTelemetryPath(Context context, String version) throws IOException {
        return hasBundledTelemetryLibrary(version) ? gxcoreLibraryPath(context, MAE_SDK) : null;
    }

    static boolean isVersionAtLeast(String current, String minimum) {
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
        java.util.regex.Matcher match =
                java.util.regex.Pattern.compile("\\d+(?:\\.\\d+)*").matcher(value);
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
