package com.ks.andriod.mcpe.launcher;

/**
 * Outcome of {@link NativeRuntimeManager#launch()}. The manager stays free of Android
 * resource IDs; {@code MainActivity} maps each {@link Status} to the right dialog/toast.
 */
final class LaunchResult {

    enum Status {
        /** The installed game was handed to Android's launcher successfully. */
        LAUNCHED,
        /** {@code com.mojang.minecraftpe} is not installed. */
        NOT_INSTALLED,
        /** Installed, but no launcher activity could be resolved. */
        NO_LAUNCH_ACTIVITY,
        /** A launcher activity resolved but {@code startActivity} was rejected. */
        START_FAILED
    }

    final Status status;
    /** Technical detail (exception message, resolved component) for logs and error dialogs. */
    final String detail;

    private LaunchResult(Status status, String detail) {
        this.status = status;
        this.detail = detail;
    }

    static LaunchResult launched() {
        return new LaunchResult(Status.LAUNCHED, null);
    }

    static LaunchResult notInstalled() {
        return new LaunchResult(Status.NOT_INSTALLED, null);
    }

    static LaunchResult noLaunchActivity() {
        return new LaunchResult(Status.NO_LAUNCH_ACTIVITY, null);
    }

    static LaunchResult startFailed(String detail) {
        return new LaunchResult(Status.START_FAILED, detail);
    }

    boolean isSuccess() {
        return status == Status.LAUNCHED;
    }
}