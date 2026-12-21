package com.ks.andriod.mcpe.launcher;

/**
 * Chooses whether KS MPL can host the installed Minecraft Bedrock runtime in its
 * own process. Pure Java so the decision table is covered by JVM unit tests.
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