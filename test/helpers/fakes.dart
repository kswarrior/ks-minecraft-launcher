import 'package:ks_mcl/features/launching/domain/launch_models.dart';
import 'package:ks_mcl/features/launching/domain/minecraft_launch_gateway.dart';

/// Scripted gateway for tests: each call returns the next queued outcome
/// (repeating the final outcome once the queue is exhausted).
class FakeMinecraftLaunchGateway implements MinecraftLaunchGateway {
  FakeMinecraftLaunchGateway({
    List<LaunchOutcome>? outcomes,
    this.delay = Duration.zero,
    this.throwOnLaunch = false,
  }) : _outcomes = outcomes ?? <LaunchOutcome>[const LaunchOutcome.notConfigured()];

  final List<LaunchOutcome> _outcomes;
  final Duration delay;
  final bool throwOnLaunch;

  int callCount = 0;

  @override
  Future<LaunchOutcome> launch() async {
    callCount++;
    if (delay > Duration.zero) {
      await Future<void>.delayed(delay);
    }
    if (throwOnLaunch) {
      throw StateError('Simulated gateway crash');
    }
    final int index = (callCount - 1).clamp(0, _outcomes.length - 1);
    return _outcomes[index];
  }
}
