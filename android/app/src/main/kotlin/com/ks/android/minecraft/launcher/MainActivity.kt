package com.ks.android.minecraft.launcher

import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

/**
 * Android host for KS MCL.
 *
 * The Flutter UI talks to this activity through the launch MethodChannel.
 * Real Minecraft launching is intentionally not wired up in this foundation:
 * the channel reports an honest `notConfigured` outcome so the launching
 * screen never pretends the game started. Replace the `launchMinecraft`
 * branch with the real launch implementation when it is ready.
 */
class MainActivity : FlutterActivity() {
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, LAUNCH_CHANNEL)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    LAUNCH_METHOD -> result.success(
                        mapOf(
                            "status" to "notConfigured",
                            "message" to
                                "Minecraft launch integration is not connected yet.",
                        ),
                    )
                    else -> result.notImplemented()
                }
            }
    }

    private companion object {
        const val LAUNCH_CHANNEL = "com.ks.android.minecraft.launcher/launch"
        const val LAUNCH_METHOD = "launchMinecraft"
    }
}
