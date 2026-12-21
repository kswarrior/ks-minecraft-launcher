package com.ks.andriod.mcpe.launcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Human-readable runtime report produced by {@link NativeRuntimeManager#diagnose()}.
 * It pairs the detected {@link RuntimeInfo} with ordered status lines and warnings so
 * the home screen can show the user exactly what KS MPL found and whether the game can
 * be launched. Nothing here is fabricated: every line is derived from real package
 * metadata or filesystem checks performed at detection time.
 */
final class RuntimeDiagnostics {

    final RuntimeInfo info;
    /** Ordered "label: value" lines describing the detected runtime. */
    final List<String> lines;
    /** Non-fatal problems worth surfacing (missing native libs, ABI mismatch, etc.). */
    final List<String> warnings;
    /** True when KS MPL can hand the game to Android's launcher. */
    final boolean launchReady;

    private RuntimeDiagnostics(Builder b) {
        info = b.info;
        lines = Collections.unmodifiableList(new ArrayList<>(b.lines));
        warnings = Collections.unmodifiableList(new ArrayList<>(b.warnings));
        launchReady = b.launchReady;
    }

    static Builder builder() {
        return new Builder();
    }

    static final class Builder {
        RuntimeInfo info;
        final List<String> lines = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        boolean launchReady;

        Builder info(RuntimeInfo value) { info = value; return this; }
        Builder launchReady(boolean value) { launchReady = value; return this; }
        Builder addLine(String line) {
            if (line != null && !line.isEmpty()) {
                lines.add(line);
            }
            return this;
        }
        Builder addWarning(String warning) {
            if (warning != null && !warning.isEmpty()) {
                warnings.add(warning);
            }
            return this;
        }

        RuntimeDiagnostics build() {
            return new RuntimeDiagnostics(this);
        }
    }
}