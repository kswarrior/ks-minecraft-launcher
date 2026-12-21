package com.ks.andriod.mcpe.launcher;

/**
 * Pure decision table for how KS MPL hosts the installed Minecraft Bedrock runtime.
 * KS MPL loads Minecraft's activity in its own process instead of starting the
 * installed app's activity through an external intent.
 */
public final class LaunchStrategy {

    public enum Action {
        HOST_IN_PROCESS,
        NOT_INSTALLED,
        MAIN_ACTIVITY_MISSING,
        RUNTIME_UNREADABLE
    }

    private LaunchStrategy() {
    }

    public static Action decide(boolean minecraftInstalled,
                                boolean mainActivityDeclared,
                                boolean baseApkReadable) {
        if (!minecraftInstalled) {
            return Action.NOT_INSTALLED;
        }
        if (!baseApkReadable) {
            return Action.RUNTIME_UNREADABLE;
        }
        if (!mainActivityDeclared) {
            return Action.MAIN_ACTIVITY_MISSING;
        }
        return Action.HOST_IN_PROCESS;
    }
}
