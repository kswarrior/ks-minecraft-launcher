package com.ks.andriod.mcpe.launcher;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public final class RuntimePathsTest {

    @Test
    public void dexPathsKeepBaseFirstAndDropDuplicates() {
        String joined = RuntimePaths.joinDexPaths(
                "/base.apk",
                new String[]{"/split-a.apk", "/base.apk", ""},
                new String[]{"/split-b.apk", "/split-a.apk"});

        assertEquals(
                "/base.apk" + File.pathSeparator + "/split-a.apk"
                        + File.pathSeparator + "/split-b.apk",
                joined);
    }

    @Test
    public void dexPathsIgnoreEmptyInputs() {
        assertEquals("", RuntimePaths.joinDexPaths(null, null, new String[]{""}));
        assertEquals(
                Collections.emptyList(),
                RuntimePaths.collectApkPaths("", new String[0], null));
    }

    @Test
    public void librarySearchPathPrefersInstalledLibrariesThenExtractedFallback() {
        String joined = RuntimePaths.buildLibrarySearchPath("/installed/lib", "/cache/lib");
        assertEquals(
                "/installed/lib" + File.pathSeparator + "/cache/lib",
                joined);
        assertEquals("", RuntimePaths.buildLibrarySearchPath(null, ""));
    }

    @Test
    public void collectedApkPathsPreserveStableOrder() {
        assertEquals(
                Arrays.asList("/base.apk", "/split-a.apk", "/split-b.apk"),
                RuntimePaths.collectApkPaths(
                        "/base.apk",
                        new String[]{"/split-a.apk"},
                        new String[]{"/split-b.apk", "/split-a.apk"}));
    }
}
