import 'dart:async';

import 'package:flutter/animation.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ks_mcl/features/launching/domain/launch_models.dart';
import 'package:ks_mcl/features/launching/domain/minecraft_launch_gateway.dart';
import 'package:ks_mcl/features/launching/presentation/launch_controller.dart';

class _ControllableGateway implements MinecraftLaunchGateway {
  final List<Completer<LaunchOutcome>> calls = <Completer<LaunchOutcome>>[];

  @override
  Future<LaunchOutcome> launch() {
    final Completer<LaunchOutcome> completer = Completer<LaunchOutcome>();
    calls.add(completer);
    return completer.future;
  }
}

class _ThrowingGateway implements MinecraftLaunchGateway {
  @override
  Future<LaunchOutcome> launch() async => throw StateError('boom');
}

LaunchController _createController(
  MinecraftLaunchGateway gateway, {
  Duration preflightDuration = const Duration(milliseconds: 1000),
}) {
  return LaunchController(
    gateway: gateway,
    vsync: const TestVSync(),
    preflightDuration: preflightDuration,
  );
}

void main() {
  testWidgets('moves through preflight stages before showing the outcome', (
    WidgetTester tester,
  ) async {
    final _ControllableGateway gateway = _ControllableGateway();
    final LaunchController controller = _createController(gateway);
    addTearDown(controller.dispose);

    expect(controller.phase, LaunchPhase.running);
    expect(controller.hasStarted, isFalse);
    expect(controller.progress, 0);
    expect(controller.eyebrow, 'LAUNCH SEQUENCE');
    expect(controller.title, 'Launching Minecraft');

    controller.start();
    expect(controller.hasStarted, isTrue);
    expect(gateway.calls, hasLength(1));
    expect(controller.stageLabel, 'Initializing launcher core');
    expect(controller.percentLabel, '0%');

    gateway.calls.single.complete(const LaunchOutcome.notConfigured());
    await tester.pump(); // Establish the ticker's start time.
    await tester.pump(const Duration(milliseconds: 300));

    expect(controller.phase, LaunchPhase.running);
    expect(controller.stageLabel, 'Connecting launch bridge');
    expect(
      controller.progress,
      closeTo(Curves.easeInOutCubic.transform(0.3), 0.0001),
    );
    expect(controller.title, 'Launching Minecraft');
    expect(controller.message, contains('prepares the launch bridge'));

    await tester.pump(const Duration(milliseconds: 400));
    expect(controller.stageLabel, 'Awaiting launcher handshake');
    expect(controller.phase, LaunchPhase.running);

    await tester.pump(const Duration(milliseconds: 200));
    expect(controller.stageLabel, 'Finalizing launch sequence');
    expect(controller.phase, LaunchPhase.running);

    // The animation reports completion on the first frame past its duration.
    await tester.pump(const Duration(milliseconds: 150));
    expect(controller.phase, LaunchPhase.notConfigured);
    expect(controller.progress, 1);
    expect(controller.percentLabel, '100%');
    expect(controller.eyebrow, 'LAUNCH PAUSED');
    expect(controller.title, 'Launch bridge not connected');
    expect(controller.stageLabel, 'Integration pending');
    expect(
      controller.message,
      'Minecraft launch integration is not connected yet.',
    );
  });

  testWidgets('reports a launched outcome only after preflight completes', (
    WidgetTester tester,
  ) async {
    final _ControllableGateway gateway = _ControllableGateway();
    final LaunchController controller = _createController(gateway);
    addTearDown(controller.dispose);

    controller.start();
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 1000));
    await tester.pump(const Duration(milliseconds: 16));

    // Preflight finished, but the platform has not answered yet.
    expect(controller.phase, LaunchPhase.running);
    expect(controller.progress, 1);

    gateway.calls.single.complete(
      const LaunchOutcome.launched('Minecraft started.'),
    );
    await tester.pump();
    await tester.idle();

    expect(controller.phase, LaunchPhase.launched);
    expect(controller.eyebrow, 'LAUNCH STARTED');
    expect(controller.title, 'Minecraft is launching');
    expect(controller.message, 'Minecraft started.');
    expect(controller.stageLabel, 'Handshake complete');
  });

  testWidgets('reports failed outcomes and supports retrying', (
    WidgetTester tester,
  ) async {
    final _ControllableGateway gateway = _ControllableGateway();
    final LaunchController controller = _createController(gateway);
    addTearDown(controller.dispose);

    controller.start();
    gateway.calls.single.complete(
      const LaunchOutcome.failed('Minecraft is not installed.'),
    );
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 1000));
    await tester.pump(const Duration(milliseconds: 16));

    expect(controller.phase, LaunchPhase.failed);
    expect(controller.eyebrow, 'LAUNCH FAILED');
    expect(controller.title, 'Launch did not start');
    expect(controller.message, 'Minecraft is not installed.');
    expect(controller.stageLabel, 'Launch interrupted');

    controller.start();
    expect(controller.phase, LaunchPhase.running);
    expect(controller.progress, 0);
    expect(controller.title, 'Launching Minecraft');
    expect(gateway.calls, hasLength(2));

    gateway.calls.last.complete(const LaunchOutcome.launched());
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 1000));
    await tester.pump(const Duration(milliseconds: 16));

    expect(controller.phase, LaunchPhase.launched);
    expect(controller.title, 'Minecraft is launching');
    expect(controller.message, 'Minecraft is launching.');
  });

  testWidgets('turns a thrown gateway error into a failed outcome', (
    WidgetTester tester,
  ) async {
    final LaunchController controller = _createController(
      _ThrowingGateway(),
    );
    addTearDown(controller.dispose);

    controller.start();
    await tester.pump();
    await tester.idle();
    await tester.pump(const Duration(milliseconds: 1000));
    await tester.pump(const Duration(milliseconds: 16));

    expect(controller.phase, LaunchPhase.failed);
    expect(controller.title, 'Launch did not start');
    expect(controller.message, 'Minecraft launch could not be started.');
  });

  testWidgets('ignores late gateway responses after disposal', (
    WidgetTester tester,
  ) async {
    final _ControllableGateway gateway = _ControllableGateway();
    final LaunchController controller = _createController(gateway);
    int notifications = 0;
    controller.addListener(() => notifications++);

    controller.start();
    await tester.pump();
    final int notificationsBeforeDispose = notifications;
    controller.dispose();

    gateway.calls.single.complete(const LaunchOutcome.launched());
    await tester.pump();
    await tester.idle();
    await tester.pump(const Duration(milliseconds: 1000));

    expect(notifications, notificationsBeforeDispose);
  });
}
