package com.ks.andriod.mcpe.launcher;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class LaunchStrategyTest {

    @Test
    public void installedReadablePackageWithMainActivityIsHostedInProcess() {
        assertEquals(
                LaunchStrategy.Action.HOST_IN_PROCESS,
                LaunchStrategy.decide(true, true, true));
    }

    @Test
    public void missingPackageIsReportedHonestly() {
        assertEquals(
                LaunchStrategy.Action.NOT_INSTALLED,
                LaunchStrategy.decide(false, false, false));
    }

    @Test
    public void missingPackageWinsOverStaleCapabilityFlags() {
        assertEquals(
                LaunchStrategy.Action.NOT_INSTALLED,
                LaunchStrategy.decide(false, true, true));
    }

    @Test
    public void unreadableInstalledRuntimeIsReported() {
        assertEquals(
                LaunchStrategy.Action.RUNTIME_UNREADABLE,
                LaunchStrategy.decide(true, true, false));
    }

    @Test
    public void readablePackageWithoutMainActivityIsReported() {
        assertEquals(
                LaunchStrategy.Action.MAIN_ACTIVITY_MISSING,
                LaunchStrategy.decide(true, false, true));
    }

    @Test
    public void unreadableRuntimeWinsOverMissingActivity() {
        assertEquals(
                LaunchStrategy.Action.RUNTIME_UNREADABLE,
                LaunchStrategy.decide(true, false, false));
    }
}
