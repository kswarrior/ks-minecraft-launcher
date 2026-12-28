import 'launch_models.dart';

/// Clean integration boundary between the KS MCL UI and the real Minecraft
/// launch implementation.
///
/// The foundation app ships [PlatformMinecraftLaunchGateway], which talks to
/// the Android host over a `MethodChannel`. To wire up real launching later,
/// implement the native method handler in `MainActivity.kt` (or provide a
/// different implementation of this interface) without touching the UI.
abstract interface class MinecraftLaunchGateway {
  /// Attempts to start Minecraft and reports an honest [LaunchOutcome].
  Future<LaunchOutcome> launch();
}
