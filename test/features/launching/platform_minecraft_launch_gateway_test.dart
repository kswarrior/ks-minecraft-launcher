import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ks_mcl/features/launching/data/platform_minecraft_launch_gateway.dart';
import 'package:ks_mcl/features/launching/domain/launch_models.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  const MethodChannel channel = MethodChannel(
    PlatformMinecraftLaunchGateway.channelName,
  );
  final messenger =
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;

  void mockResult(Object? result) {
    messenger.setMockMethodCallHandler(channel, (MethodCall call) async {
      return result;
    });
  }

  tearDown(() {
    messenger.setMockMethodCallHandler(channel, null);
  });

  group('PlatformMinecraftLaunchGateway', () {
    test('invokes launchMinecraft on the documented channel', () async {
      MethodCall? received;
      messenger.setMockMethodCallHandler(channel, (MethodCall call) async {
        received = call;
        return <String, Object?>{
          'status': 'notConfigured',
          'message': 'Not wired yet.',
        };
      });

      final LaunchOutcome outcome = await PlatformMinecraftLaunchGateway()
          .launch();

      expect(received?.method, 'launchMinecraft');
      expect(outcome.status, LaunchOutcomeStatus.notConfigured);
      expect(outcome.message, 'Not wired yet.');
    });

    test('maps a launched response', () async {
      mockResult(<String, Object?>{
        'status': 'launched',
        'message': 'Minecraft started.',
      });

      final LaunchOutcome outcome = await PlatformMinecraftLaunchGateway()
          .launch();

      expect(outcome.status, LaunchOutcomeStatus.launched);
      expect(outcome.message, 'Minecraft started.');
    });

    test('provides default messages for bare responses', () async {
      mockResult(<String, Object?>{'status': 'launched'});
      LaunchOutcome outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.launched);
      expect(outcome.message, 'Minecraft is launching.');

      mockResult(<String, Object?>{'status': 'notConfigured'});
      outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.notConfigured);
      expect(
        outcome.message,
        'Minecraft launch integration is not connected yet.',
      );

      mockResult(<String, Object?>{'status': 'failed'});
      outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.failed);
      expect(outcome.message, 'Minecraft launch could not be started.');
    });

    test('maps a failed response with its message', () async {
      mockResult(<String, Object?>{
        'status': 'failed',
        'message': 'Minecraft is not installed.',
      });

      final LaunchOutcome outcome = await PlatformMinecraftLaunchGateway()
          .launch();

      expect(outcome.status, LaunchOutcomeStatus.failed);
      expect(outcome.message, 'Minecraft is not installed.');
    });

    test('rejects unexpected or malformed responses honestly', () async {
      mockResult(<String, Object?>{'status': 'somethingElse'});
      LaunchOutcome outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.failed);
      expect(outcome.message, 'The launch bridge returned an unexpected response.');

      mockResult(null);
      outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.failed);
      expect(outcome.message, 'The launch bridge returned an unexpected response.');

      mockResult('not a map');
      outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.failed);
      expect(outcome.message, 'Minecraft launch could not be started.');
    });

    test('treats a missing native handler as not configured', () async {
      final LaunchOutcome outcome = await PlatformMinecraftLaunchGateway()
          .launch();

      expect(outcome.status, LaunchOutcomeStatus.notConfigured);
      expect(
        outcome.message,
        'Minecraft launch integration is not connected yet.',
      );
    });

    test('maps NOT_CONFIGURED platform errors to notConfigured', () async {
      messenger.setMockMethodCallHandler(channel, (MethodCall call) async {
        throw PlatformException(
          code: 'NOT_CONFIGURED',
          message: 'Launch bridge disabled in preview.',
        );
      });

      LaunchOutcome outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.notConfigured);
      expect(outcome.message, 'Launch bridge disabled in preview.');

      messenger.setMockMethodCallHandler(channel, (MethodCall call) async {
        throw PlatformException(code: 'NOT_CONFIGURED');
      });
      outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.notConfigured);
      expect(
        outcome.message,
        'Minecraft launch integration is not connected yet.',
      );
    });

    test('maps other platform errors to failed', () async {
      messenger.setMockMethodCallHandler(channel, (MethodCall call) async {
        throw PlatformException(code: 'BOOM', message: 'Engine unavailable.');
      });

      LaunchOutcome outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.failed);
      expect(outcome.message, 'Engine unavailable.');

      messenger.setMockMethodCallHandler(channel, (MethodCall call) async {
        throw PlatformException(code: 'BOOM');
      });
      outcome = await PlatformMinecraftLaunchGateway().launch();
      expect(outcome.status, LaunchOutcomeStatus.failed);
      expect(outcome.message, 'Minecraft launch failed (BOOM).');
    });
  });
}
