import 'package:flutter_test/flutter_test.dart';
import 'package:ks_mcl/app.dart';
import 'package:ks_mcl/features/launching/domain/launch_models.dart';
import 'package:material_ui/material_ui.dart';

import 'helpers/fakes.dart';
import 'helpers/test_fonts.dart';

void main() {
  setUpAll(loadAppFonts);

  Future<void> pumpHome(
    WidgetTester tester, {
    required FakeMinecraftLaunchGateway gateway,
    Duration preflightDuration = const Duration(milliseconds: 600),
  }) async {
    await tester.pumpWidget(
      KsMclApp(gateway: gateway, preflightDuration: preflightDuration),
    );
    await tester.pump(const Duration(milliseconds: 1200));
  }

  Future<void> tapLaunch(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('launch_button')));
    await tester.pump();
  }

  Future<void> pumpUntilLaunchOutcome(WidgetTester tester) async {
    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump(const Duration(milliseconds: 350));
    await tester.pump(const Duration(milliseconds: 800));
    await tester.pump(const Duration(milliseconds: 800));
  }

  testWidgets('home screen exposes the focused launch entry point', (
    WidgetTester tester,
  ) async {
    final FakeMinecraftLaunchGateway gateway = FakeMinecraftLaunchGateway();
    await pumpHome(tester, gateway: gateway);

    expect(find.text('KS MCL'), findsOneWidget);
    expect(find.text('MINECRAFT LAUNCHER'), findsOneWidget);
    expect(find.text('Your world.'), findsOneWidget);
    expect(find.text('One tap away.'), findsOneWidget);
    expect(find.text('Minecraft'), findsOneWidget);
    expect(find.text('Bedrock Edition'), findsOneWidget);
    expect(find.text('LAUNCH'), findsOneWidget);
    expect(find.byKey(const Key('launch_button')), findsOneWidget);
    expect(gateway.callCount, 0);
  });

  testWidgets(
    'launch button runs the preflight, shows the honest pending state, and returns home',
    (WidgetTester tester) async {
      final FakeMinecraftLaunchGateway gateway = FakeMinecraftLaunchGateway(
        outcomes: <LaunchOutcome>[const LaunchOutcome.notConfigured()],
      );
      await pumpHome(tester, gateway: gateway);

      await tapLaunch(tester);
      await tester.pump(const Duration(milliseconds: 300));

      expect(gateway.callCount, 1);
      expect(find.text('Launching Minecraft'), findsOneWidget);
      expect(find.text('LAUNCH SEQUENCE'), findsOneWidget);
      expect(find.byKey(const Key('launching_close_button')), findsOneWidget);

      await tester.pump(const Duration(milliseconds: 350));
      await tester.pump(const Duration(milliseconds: 800));
      await tester.pump(const Duration(milliseconds: 400));

      expect(find.text('Launch bridge not connected'), findsOneWidget);
      expect(
        find.text('Minecraft launch integration is not connected yet.'),
        findsOneWidget,
      );
      expect(find.text('LAUNCH PAUSED'), findsOneWidget);
      expect(find.text('Integration pending'), findsOneWidget);
      expect(find.text('100%'), findsOneWidget);
      expect(find.byKey(const Key('back_home_button')), findsOneWidget);

      await tester.tap(find.byKey(const Key('back_home_button')));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 600));

      expect(find.byKey(const Key('launch_button')), findsOneWidget);
      expect(find.text('Your world.'), findsOneWidget);
      expect(find.text('Launch bridge not connected'), findsNothing);
    },
  );

  testWidgets('failed launches can be retried and then complete', (
    WidgetTester tester,
  ) async {
    final FakeMinecraftLaunchGateway gateway = FakeMinecraftLaunchGateway(
      outcomes: <LaunchOutcome>[
        const LaunchOutcome.failed('Minecraft is not installed.'),
        const LaunchOutcome.launched('Minecraft is starting.'),
      ],
    );
    await pumpHome(
      tester,
      gateway: gateway,
      preflightDuration: const Duration(milliseconds: 400),
    );

    await tapLaunch(tester);
    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump(const Duration(milliseconds: 300));
    await tester.pump(const Duration(milliseconds: 800));
    await tester.pump(const Duration(milliseconds: 800));

    expect(gateway.callCount, 1);
    expect(find.text('Launch did not start'), findsOneWidget);
    expect(find.text('Minecraft is not installed.'), findsOneWidget);
    expect(find.text('LAUNCH FAILED'), findsOneWidget);
    expect(find.byKey(const Key('retry_launch_button')), findsOneWidget);
    expect(find.byKey(const Key('back_home_button')), findsOneWidget);

    await tester.tap(find.byKey(const Key('retry_launch_button')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 500));
    await tester.pump(const Duration(milliseconds: 800));

    expect(gateway.callCount, 2);
    expect(find.text('Minecraft is launching'), findsOneWidget);
    expect(find.text('Minecraft is starting.'), findsOneWidget);
    expect(find.text('LAUNCH STARTED'), findsOneWidget);
    expect(find.text('Handshake complete'), findsOneWidget);

    await tester.tap(find.byKey(const Key('back_home_button')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 600));
    expect(find.byKey(const Key('launch_button')), findsOneWidget);
  });

  testWidgets('close button leaves the launching screen while running', (
    WidgetTester tester,
  ) async {
    final FakeMinecraftLaunchGateway gateway = FakeMinecraftLaunchGateway();
    await pumpHome(
      tester,
      gateway: gateway,
      preflightDuration: const Duration(seconds: 5),
    );

    await tapLaunch(tester);
    await tester.pump(const Duration(milliseconds: 600));
    expect(find.text('Launching Minecraft'), findsOneWidget);

    await tester.tap(find.byKey(const Key('launching_close_button')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 600));

    expect(find.byKey(const Key('launch_button')), findsOneWidget);
    expect(find.text('Launching Minecraft'), findsNothing);
    expect(gateway.callCount, 1);
  });

  testWidgets('a hanging gateway keeps the launching screen honest', (
    WidgetTester tester,
  ) async {
    final FakeMinecraftLaunchGateway gateway = FakeMinecraftLaunchGateway(
      delay: const Duration(seconds: 3),
    );
    await pumpHome(
      tester,
      gateway: gateway,
      preflightDuration: const Duration(milliseconds: 400),
    );

    await tapLaunch(tester);
    await pumpUntilLaunchOutcome(tester);

    // The gateway has not answered yet, so the UI must stay in progress.
    expect(gateway.callCount, 1);
    expect(find.text('Launching Minecraft'), findsOneWidget);
    expect(find.text('100%'), findsOneWidget);

    await tester.pump(const Duration(seconds: 3));
    await tester.pump(const Duration(milliseconds: 800));

    expect(find.text('Launch bridge not connected'), findsOneWidget);
    expect(find.byKey(const Key('back_home_button')), findsOneWidget);
  });
}
