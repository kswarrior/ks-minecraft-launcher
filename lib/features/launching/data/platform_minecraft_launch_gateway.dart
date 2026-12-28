import 'package:flutter/services.dart';

import '../domain/launch_models.dart';
import '../domain/minecraft_launch_gateway.dart';

/// Default [MinecraftLaunchGateway] backed by the Android host activity.
///
/// The Android side of the bridge lives in `MainActivity.kt` and currently
/// answers `NOT_CONFIGURED`. When real launching is implemented there, this
/// gateway forwards either:
///   - `{"status": "launched", "message": "..."}`,
///   - `{"status": "notConfigured", "message": "..."}`, or
///   - `{"status": "failed", "message": "..."}`.
class PlatformMinecraftLaunchGateway implements MinecraftLaunchGateway {
  PlatformMinecraftLaunchGateway({MethodChannel? channel})
    : _channel = channel ?? const MethodChannel(channelName);

  static const String channelName =
      'com.ks.android.minecraft.launcher/launch';
  static const String launchMethod = 'launchMinecraft';

  static const String _defaultPendingMessage =
      'Minecraft launch integration is not connected yet.';

  final MethodChannel _channel;

  @override
  Future<LaunchOutcome> launch() async {
    try {
      final Map<Object?, Object?>? result = await _channel
          .invokeMethod<Map<Object?, Object?>>(launchMethod);
      final Object? status = result?['status'];
      final String? message = result?['message'] as String?;

      return switch (status) {
        'launched' => LaunchOutcome.launched(
          message ?? 'Minecraft is launching.',
        ),
        'notConfigured' => LaunchOutcome.notConfigured(
          message ?? _defaultPendingMessage,
        ),
        'failed' => LaunchOutcome.failed(
          message ?? 'Minecraft launch could not be started.',
        ),
        _ => const LaunchOutcome.failed(
          'The launch bridge returned an unexpected response.',
        ),
      };
    } on MissingPluginException {
      return const LaunchOutcome.notConfigured(_defaultPendingMessage);
    } on PlatformException catch (error) {
      if (error.code == 'NOT_CONFIGURED') {
        return LaunchOutcome.notConfigured(
          error.message ?? _defaultPendingMessage,
        );
      }
      return LaunchOutcome.failed(
        error.message ?? 'Minecraft launch failed (${error.code}).',
      );
    } catch (_) {
      return const LaunchOutcome.failed(
        'Minecraft launch could not be started.',
      );
    }
  }
}
