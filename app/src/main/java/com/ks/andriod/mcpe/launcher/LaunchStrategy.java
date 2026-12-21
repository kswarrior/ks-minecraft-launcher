package com.ks.andriod.mcpe.launcher;

/**
 * Pure decision table for whether KS MPL can hand the installed Minecraft runtime to
 * Android's launcher. KS MPL launches the game in its own process through supported
 * {@code PackageManager} APIs; it does not re-host the game's code. Pure Java so the
 * decision is covered by JVM unit tests.
 */
public final class LaunchStrategy {

    public enum Action {
        /** Installed with a resolvable launcher activity — safe to start. */
        LAUNCH_READY,
        /** {@code com.mojang.minecraftpe} is absent. */
        NOT_INSTALLED,
        /** Installed, but no launcher activity could be resolved. */
        NO_LAUNCH_ACTIVITY
    }

    private LaunchStrategy() {
    }

    public static Action decide(boolean minecraftInstalled, boolean hasLaunchActivity) {
        if (!minecraftInstalled) {
            return Action.NOT_INSTALLED;
        }
        if (!hasLaunchActivity) {
            return Action.NO_LAUNCH_ACTIVITY;
        }
        return Action.LAUNCH_READY;
    }
}