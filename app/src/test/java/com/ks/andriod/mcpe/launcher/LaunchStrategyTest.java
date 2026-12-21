package com.ks.andriod.mcpe.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class LaunchStrategyTest {

    @Test
    public void installedPackageWithLaunchActivityIsReady() {
        assertEquals(
                LaunchStrategy.Action.LAUNCH_READY,
                LaunchStrategy.decide(true, true));
    }

    @Test
    public void missingPackageIsReportedHonestly() {
        assertEquals(
                LaunchStrategy.Action.NOT_INSTALLED,
                LaunchStrategy.decide(false, false));
    }

    @Test
    public void missingPackageWinsOverStaleLaunchFlag() {
        assertEquals(
                LaunchStrategy.Action.NOT_INSTALLED,
                LaunchStrategy.decide(false, true));
    }

    @Test
    public void installedPackageWithoutLaunchActivityIsReported() {
        assertEquals(
                LaunchStrategy.Action.NO_LAUNCH_ACTIVITY,
                LaunchStrategy.decide(true, false));
    }
}