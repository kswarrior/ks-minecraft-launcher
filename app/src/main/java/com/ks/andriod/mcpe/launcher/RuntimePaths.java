package com.ks.andriod.mcpe.launcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure path-normalization helpers for the KS Native Runtime Manager. These operate only on
 * path strings reported by {@code PackageManager}; they never read or copy game content.
 */
final class RuntimePaths {

    private RuntimePaths() {
    }

    /**
     * Collects the base APK path plus every split APK path, de-duplicated while preserving
     * order (base first, then splits in reported order). Empty/null entries are dropped.
     */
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