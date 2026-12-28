import 'package:flutter/animation.dart';
import 'package:flutter/foundation.dart';

import '../domain/launch_models.dart';
import '../domain/minecraft_launch_gateway.dart';

/// Presentation phase of the launching screen.
enum LaunchPhase { running, launched, notConfigured, failed }

/// Drives the launching screen's progress, stage copy, and honest outcome.
///
/// The visual preflight progress is intentionally deterministic and runs while
/// [MinecraftLaunchGateway.launch] completes. The outcome is only shown after
/// the preflight animation finishes so the launch screen never flashes or
/// claims the game started when it did not.
class LaunchController extends ChangeNotifier {
  LaunchController({
    required this.gateway,
    required TickerProvider vsync,
    this.preflightDuration = const Duration(milliseconds: 3200),
  }) : _progress = AnimationController(
         vsync: vsync,
         duration: preflightDuration,
       ) {
    _progress
      ..addListener(_handleTick)
      ..addStatusListener(_handleStatus);
  }

  final MinecraftLaunchGateway gateway;
  final Duration preflightDuration;
  final AnimationController _progress;

  LaunchPhase _phase = LaunchPhase.running;
  LaunchOutcome? _outcome;
  bool _outcomeReceived = false;
  bool _started = false;
  bool _disposed = false;

  LaunchPhase get phase => _phase;
  bool get isRunning => _phase == LaunchPhase.running;
  bool get hasStarted => _started;

  /// Eased visual progress in the range 0..1.
  double get progress =>
      Curves.easeInOutCubic.transform(_progress.value.clamp(0.0, 1.0));

  String get percentLabel => '${(progress * 100).round()}%';

  String get title => switch (_phase) {
    LaunchPhase.running => 'Launching Minecraft',
    LaunchPhase.launched => 'Minecraft is launching',
    LaunchPhase.notConfigured => 'Launch bridge not connected',
    LaunchPhase.failed => 'Launch did not start',
  };

  String get message => switch (_phase) {
    LaunchPhase.running =>
      'Hold tight while KS MCL prepares the launch bridge.',
    LaunchPhase.launched =>
      _outcome?.message ?? 'Minecraft is launching.',
    LaunchPhase.notConfigured =>
      _outcome?.message ??
          'Minecraft launch integration is not connected yet.',
    LaunchPhase.failed =>
      _outcome?.message ?? 'Minecraft launch could not be started.',
  };

  String get stageLabel {
    if (!isRunning) {
      return switch (_phase) {
        LaunchPhase.launched => 'Handshake complete',
        LaunchPhase.notConfigured => 'Integration pending',
        LaunchPhase.failed => 'Launch interrupted',
        LaunchPhase.running => '',
      };
    }
    final double value = _progress.value;
    if (value < 0.28) {
      return 'Initializing launcher core';
    }
    if (value < 0.62) {
      return 'Connecting launch bridge';
    }
    if (value < 0.88) {
      return 'Awaiting launcher handshake';
    }
    return 'Finalizing launch sequence';
  }

  String get eyebrow => switch (_phase) {
    LaunchPhase.running => 'LAUNCH SEQUENCE',
    LaunchPhase.launched => 'LAUNCH STARTED',
    LaunchPhase.notConfigured => 'LAUNCH PAUSED',
    LaunchPhase.failed => 'LAUNCH FAILED',
  };

  /// Starts (or restarts) the launch attempt.
  void start() {
    if (_disposed) {
      return;
    }
    _started = true;
    _phase = LaunchPhase.running;
    _outcome = null;
    _outcomeReceived = false;
    _progress.forward(from: 0);
    notifyListeners();
    _attemptLaunch();
  }

  Future<void> _attemptLaunch() async {
    LaunchOutcome outcome;
    try {
      outcome = await gateway.launch();
    } catch (_) {
      outcome = const LaunchOutcome.failed(
        'Minecraft launch could not be started.',
      );
    }
    if (_disposed) {
      return;
    }
    _outcome = outcome;
    _outcomeReceived = true;
    _finishIfReady();
  }

  void _handleTick() {
    if (_disposed) {
      return;
    }
    notifyListeners();
  }

  void _handleStatus(AnimationStatus status) {
    if (status == AnimationStatus.completed) {
      _finishIfReady();
    }
  }

  void _finishIfReady() {
    if (_disposed || !_outcomeReceived || _phase != LaunchPhase.running) {
      return;
    }
    if (!_progress.isCompleted) {
      return;
    }
    _phase = switch (_outcome!.status) {
      LaunchOutcomeStatus.launched => LaunchPhase.launched,
      LaunchOutcomeStatus.notConfigured => LaunchPhase.notConfigured,
      LaunchOutcomeStatus.failed => LaunchPhase.failed,
    };
    notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    _progress
      ..removeListener(_handleTick)
      ..removeStatusListener(_handleStatus)
      ..dispose();
    super.dispose();
  }
}
