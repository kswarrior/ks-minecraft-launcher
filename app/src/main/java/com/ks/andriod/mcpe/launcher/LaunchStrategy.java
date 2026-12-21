package com.ks.andriod.mcpe.launcher;

/**
 * Chooses how KS MPL should start Minecraft Bedrock. Pure Java so the decision table
 * can be covered by regular JVM unit tests.
 */
public final class LaunchStrategy {

    public enum Action {
        LAUNCH_VIA_PACKAGE_INTENT,
        LAUNCH_VIA_COMPONENT,
        NOT_INSTALLED,
        NO_LAUNCH_ACTIVITY
    }

    private LaunchStrategy() {
    }

    public static Action decide(boolean packageLaunchIntentResolves,
                                boolean minecraftInstalled,
                                boolean explicitActivityResolves) {
        if (packageLaunchIntentResolves) {
            return Action.LAUNCH_VIA_PACKAGE_INTENT;
        }
        if (!minecraftInstalled) {
            return Action.NOT_INSTALLED;
        }
        if (explicitActivityResolves) {
            return Action.LAUNCH_VIA_COMPONENT;
        }
        return Action.NO_LAUNCH_ACTIVITY;
    }
}
