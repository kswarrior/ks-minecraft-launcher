/// High-level outcome of a launch attempt returned by a launch gateway.
enum LaunchOutcomeStatus { launched, notConfigured, failed }

/// Result of asking the platform launcher to start Minecraft.
class LaunchOutcome {
  const LaunchOutcome({required this.status, required this.message});

  const LaunchOutcome.launched([this.message = 'Minecraft is launching.'])
    : status = LaunchOutcomeStatus.launched;

  const LaunchOutcome.notConfigured([
    this.message = 'Minecraft launch integration is not connected yet.',
  ]) : status = LaunchOutcomeStatus.notConfigured;

  const LaunchOutcome.failed([
    this.message = 'Minecraft launch could not be started.',
  ]) : status = LaunchOutcomeStatus.failed;

  final LaunchOutcomeStatus status;
  final String message;
}
