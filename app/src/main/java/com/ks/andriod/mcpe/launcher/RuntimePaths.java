package com.ks.andriod.mcpe.launcher;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure path normalization helpers shared by the in-process runtime host.
 */
final class RuntimePaths {

    private RuntimePaths() {
    }

    static List<String> collectApkPaths(String sourceDir,
                                        String[] splitSourceDirs,
                                        String[] splitPublicSourceDirs) {
        Set<String> paths = new LinkedHashSet<>();
        addIfPresent(paths, sourceDir);
        addAllIfPresent(paths, splitSourceDirs);
        addAllIfPresent(paths, splitPublicSourceDirs);
        if (paths.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(paths));
    }

    static String joinDexPaths(String sourceDir,
                               String[] splitSourceDirs,
                               String[] splitPublicSourceDirs) {
        List<String> paths = collectApkPaths(sourceDir, splitSourceDirs, splitPublicSourceDirs);
        if (paths.isEmpty()) {
            return "";
        }
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < paths.size(); i++) {
            if (i > 0) {
                joined.append(File.pathSeparatorChar);
            }
            joined.append(paths.get(i));
        }
        return joined.toString();
    }

    static String buildLibrarySearchPath(String installedNativeLibraryDir,
                                         String extractedNativeLibraryDir) {
        Set<String> paths = new LinkedHashSet<>();
        addIfPresent(paths, installedNativeLibraryDir);
        addIfPresent(paths, extractedNativeLibraryDir);
        if (paths.isEmpty()) {
            return "";
        }
        StringBuilder joined = new StringBuilder();
        int index = 0;
        for (String path : paths) {
            if (index++ > 0) {
                joined.append(File.pathSeparatorChar);
            }
            joined.append(path);
        }
        return joined.toString();
    }

    private static void addAllIfPresent(Set<String> paths, String[] candidates) {
        if (candidates == null) {
            return;
        }
        for (String candidate : candidates) {
            addIfPresent(paths, candidate);
        }
    }

    private static void addIfPresent(Set<String> paths, String candidate) {
        if (candidate != null && !candidate.isEmpty()) {
            paths.add(candidate);
        }
    }
}
