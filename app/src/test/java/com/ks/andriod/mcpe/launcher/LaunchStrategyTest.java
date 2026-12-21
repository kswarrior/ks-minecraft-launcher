package com.ks.andriod.mcpe.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class LaunchStrategyTest {

    @Test
    public void packageLaunchIntentWinsWhenItResolves() {
        assertEquals(
                LaunchStrategy.Action.LAUNCH_VIA_PACKAGE_INTENT,
                LaunchStrategy.decide(true, true, false));
    }

    @Test
    public void explicitMainActivityIsUsedAsFallback() {
        assertEquals(
                LaunchStrategy.Action.LAUNCH_VIA_COMPONENT,
                LaunchStrategy.decide(false, true, true));
    }

    @Test
    public void missingPackageIsReportedHonestly() {
        assertEquals(
                LaunchStrategy.Action.NOT_INSTALLED,
                LaunchStrategy.decide(false, false, false));
    }

    @Test
    public void installedPackageWithoutLaunchableActivityIsReported() {
        assertEquals(
                LaunchStrategy.Action.NO_LAUNCH_ACTIVITY,
                LaunchStrategy.decide(false, true, false));
    }

    @Test
    public void missingPackageWinsOverStaleExplicitResolution() {
        assertEquals(
                LaunchStrategy.Action.NOT_INSTALLED,
                LaunchStrategy.decide(false, false, true));
    }
}
