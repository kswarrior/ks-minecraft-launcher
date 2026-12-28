import 'package:flutter_test/flutter_test.dart';
import 'package:ks_mcl/app.dart';
import 'package:ks_mcl/core/theme/app_theme.dart';
import 'package:ks_mcl/features/launching/domain/launch_models.dart';
import 'package:ks_mcl/features/launching/presentation/launching_page.dart';
import 'package:material_ui/material_ui.dart';

import 'helpers/fakes.dart';
import 'helpers/test_fonts.dart';

void main() {
  setUpAll(loadAppFonts);

  const List<Size> sizes = <Size>[
    Size(320, 568),
    Size(360, 640),
    Size(411, 914),
    Size(891, 411),
    Size(1280, 800),
    Size(720, 400),
  ];

  for (final Size size in sizes) {
    testWidgets(
      'home and launching screens fit at ${size.width.toInt()}x${size.height.toInt()}',
      (WidgetTester tester) async {
        tester.view.physicalSize = size;
        tester.view.devicePixelRatio = 1.0;
        addTearDown(() {
          tester.view.resetPhysicalSize();
          tester.view.resetDevicePixelRatio();
        });

        final FakeMinecraftLaunchGateway gateway =
            FakeMinecraftLaunchGateway(
              outcomes: <LaunchOutcome>[const LaunchOutcome.notConfigured()],
            );

        await tester.pumpWidget(
          KsMclApp(
            gateway: gateway,
            preflightDuration: const Duration(milliseconds: 100),
          ),
        );
        await tester.pump(const Duration(milliseconds: 1200));
        expect(tester.takeException(), isNull);
        final Finder launchButton = find.byKey(const Key('launch_button'));
        expect(launchButton, findsOneWidget);

        await tester.ensureVisible(launchButton);
        await tester.pump(const Duration(milliseconds: 100));
        await tester.tap(launchButton);
        await tester.pump();
        await tester.pump(const Duration(milliseconds: 120));
        await tester.pump(const Duration(milliseconds: 800));
        await tester.pump(const Duration(milliseconds: 800));
        expect(tester.takeException(), isNull);
        expect(find.text('Launch bridge not connected'), findsOneWidget);
      },
    );

    testWidgets(
      'launching failure actions fit at ${size.width.toInt()}x${size.height.toInt()}',
      (WidgetTester tester) async {
        tester.view.physicalSize = size;
        tester.view.devicePixelRatio = 1.0;
        addTearDown(() {
          tester.view.resetPhysicalSize();
          tester.view.resetDevicePixelRatio();
        });

        await tester.pumpWidget(
          MaterialApp(
            debugShowCheckedModeBanner: false,
            theme: AppTheme.dark,
            home: LaunchingPage(
              gateway: FakeMinecraftLaunchGateway(
                outcomes: <LaunchOutcome>[
                  const LaunchOutcome.failed(
                    'Minecraft launch could not be started.',
                  ),
                ],
              ),
              preflightDuration: const Duration(milliseconds: 100),
            ),
          ),
        );
        await tester.pump();
        await tester.pump(const Duration(milliseconds: 100));
        await tester.pump(const Duration(milliseconds: 800));
        await tester.pump(const Duration(milliseconds: 800));

        expect(tester.takeException(), isNull);
        expect(find.text('Launch did not start'), findsOneWidget);
        expect(find.byKey(const Key('retry_launch_button')), findsOneWidget);
        expect(find.byKey(const Key('back_home_button')), findsOneWidget);
      },
    );
  }
}
