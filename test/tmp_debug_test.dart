import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:ks_mcl/features/launching/domain/launch_models.dart';
import 'package:ks_mcl/features/launching/domain/minecraft_launch_gateway.dart';
import 'package:ks_mcl/features/launching/presentation/launch_controller.dart';

class _G implements MinecraftLaunchGateway {
  final calls = <Completer<LaunchOutcome>>[];
  @override
  Future<LaunchOutcome> launch() {
    final c = Completer<LaunchOutcome>();
    calls.add(c);
    return c.future;
  }
}

void main() {
  testWidgets('debug timing', (tester) async {
    final g = _G();
    final c = LaunchController(
      gateway: g,
      vsync: const TestVSync(),
      preflightDuration: const Duration(milliseconds: 1000),
    );
    addTearDown(c.dispose);
    c.start();
    g.calls.single.complete(const LaunchOutcome.notConfigured());
    print('after start: ${c.progress} ${c.stageLabel} ${c.phase}');
    await tester.pump();
    print('after pump: ${c.progress} ${c.stageLabel} ${c.phase}');
    for (final ms in [300, 400, 200, 100, 1, 100, 1000]) {
      await tester.pump(Duration(milliseconds: ms));
      print('after +${ms}ms: ${c.progress} ${c.stageLabel} ${c.phase} ${c.eyebrow}');
    }
  });
}
