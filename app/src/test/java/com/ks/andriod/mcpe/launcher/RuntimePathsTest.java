package com.ks.andriod.mcpe.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public final class RuntimePathsTest {

    @Test
    public void apkPathsKeepBaseFirstAndDropDuplicates() {
        assertEquals(
                Arrays.asList("/base.apk", "/split-a.apk", "/split-b.apk"),
                RuntimePaths.collectApkPaths(
                        "/base.apk",
                        new String[]{"/split-a.apk", "/base.apk"},
                        new String[]{"/split-b.apk", "/split-a.apk"}));
    }

    @Test
    public void apkPathsIgnoreEmptyAndNullInputs() {
        assertEquals(
                Collections.emptyList(),
                RuntimePaths.collectApkPaths("", new String[0], null));
        assertEquals(
                Collections.emptyList(),
                RuntimePaths.collectApkPaths(null, null, new String[]{""}));
    }

    @Test
    public void apkPathsHandleBaseOnlyInstall() {
        assertEquals(
                Collections.singletonList("/base.apk"),
                RuntimePaths.collectApkPaths("/base.apk", null, null));
    }

    @Test
    public void apkPathsAreUnmodifiable() {
        try {
            RuntimePaths.collectApkPaths("/base.apk", null, null).add("/x.apk");
            throw new AssertionError("expected UnsupportedOperationException");
        } catch (UnsupportedOperationException expected) {
            assertTrue(true);
        }
    }
}