import 'dart:io';
import 'dart:typed_data';
import 'dart:ui' as ui;

import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ks_mcl/app.dart';
import 'package:ks_mcl/core/theme/app_theme.dart';
import 'package:ks_mcl/features/launching/domain/launch_models.dart';
import 'package:ks_mcl/features/launching/domain/minecraft_launch_gateway.dart';
import 'package:material_ui/material_ui.dart';

class _FakeGateway implements MinecraftLaunchGateway {
  @override
  Future<LaunchOutcome> launch() async => const LaunchOutcome.notConfigured(
    'Minecraft launch integration is not connected yet.',
  );
}

Future<void> _loadFonts() async {
  Future<ByteData> load(String path) async {
    final bytes = await File(path).readAsBytes();
    return ByteData.sublistView(Uint8List.fromList(bytes));
  }

  final sora = FontLoader('Sora');
  for (final weight in <String>['400', '600', '700', '800']) {
    sora.addFont(load('assets/fonts/Sora-$weight.ttf'));
  }
  await sora.load();

  final inter = FontLoader('Inter');
  for (final weight in <String>['400', '500', '600', '700']) {
    inter.addFont(load('assets/fonts/Inter-$weight.ttf'));
  }
  await inter.load();

  final icons = FontLoader('MaterialIcons');
  icons.addFont(
    load('/opt/flutter/bin/cache/artifacts/material_fonts/MaterialIcons-Regular.otf'),
  );
  await icons.load();
}

Future<void> _capture(
  WidgetTester tester,
  GlobalKey boundaryKey,
  String name,
  double pixelRatio,
) async {
  await tester.runAsync(() async {
    final boundary =
        boundaryKey.currentContext!.findRenderObject()! as RenderRepaintBoundary;
    final image = await boundary.toImage(pixelRatio: pixelRatio);
    final data = await image.toByteData(format: ui.ImageByteFormat.png);
    await File('/tmp/opencode/$name.png').writeAsBytes(
      data!.buffer.asUint8List(),
    );
    image.dispose();
  });
}

void main() {
  final boundaryKey = GlobalKey();

  setUpAll(() async {
    await _loadFonts();
  });

  Future<void> setSurface(WidgetTester tester, Size size) async {
    tester.view.physicalSize = size;
    tester.view.devicePixelRatio = 1.0;
    addTearDown(() {
      tester.view.resetPhysicalSize();
      tester.view.resetDevicePixelRatio();
    });
  }

  testWidgets('capture home landscape', (tester) async {
    await setSurface(tester, const Size(891, 411));
    await tester.pumpWidget(
      RepaintBoundary(
        key: boundaryKey,
        child: KsMclApp(gateway: _FakeGateway()),
      ),
    );
    await tester.pump(const Duration(milliseconds: 1400));
    await _capture(tester, boundaryKey, 'home_landscape', 2.0);
  });

  testWidgets('capture home portrait', (tester) async {
    await setSurface(tester, const Size(411, 914));
    await tester.pumpWidget(
      RepaintBoundary(
        key: boundaryKey,
        child: KsMclApp(gateway: _FakeGateway()),
      ),
    );
    await tester.pump(const Duration(milliseconds: 1400));
    await _capture(tester, boundaryKey, 'home_portrait', 2.0);
  });

  testWidgets('capture home tablet', (tester) async {
    await setSurface(tester, const Size(1280, 800));
    await tester.pumpWidget(
      RepaintBoundary(
        key: boundaryKey,
        child: KsMclApp(gateway: _FakeGateway()),
      ),
    );
    await tester.pump(const Duration(milliseconds: 1400));
    await _capture(tester, boundaryKey, 'home_tablet', 1.5);
  });

  testWidgets('capture launching landscape running', (tester) async {
    await setSurface(tester, const Size(891, 411));
    await tester.pumpWidget(
      RepaintBoundary(
        key: boundaryKey,
        child: KsMclApp(
          gateway: _FakeGateway(),
          preflightDuration: const Duration(seconds: 8),
        ),
      ),
    );
    await tester.pump(const Duration(milliseconds: 1400));
    await tester.tap(find.byKey(const Key('launch_button')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 1600));
    await _capture(tester, boundaryKey, 'launching_landscape_running', 2.0);
  });

  testWidgets('capture launching landscape pending', (tester) async {
    await setSurface(tester, const Size(891, 411));
    await tester.pumpWidget(
      RepaintBoundary(
        key: boundaryKey,
        child: KsMclApp(
          gateway: _FakeGateway(),
          preflightDuration: const Duration(milliseconds: 600),
        ),
      ),
    );
    await tester.pump(const Duration(milliseconds: 1400));
    await tester.tap(find.byKey(const Key('launch_button')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 1400));
    await tester.pump(const Duration(milliseconds: 800));
    await _capture(tester, boundaryKey, 'launching_landscape_pending', 2.0);
  });

  testWidgets('capture launching portrait pending', (tester) async {
    await setSurface(tester, const Size(411, 914));
    await tester.pumpWidget(
      RepaintBoundary(
        key: boundaryKey,
        child: KsMclApp(
          gateway: _FakeGateway(),
          preflightDuration: const Duration(milliseconds: 600),
        ),
      ),
    );
    await tester.pump(const Duration(milliseconds: 1400));
    await tester.tap(find.byKey(const Key('launch_button')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 1400));
    await tester.pump(const Duration(milliseconds: 800));
    await _capture(tester, boundaryKey, 'launching_portrait_pending', 2.0);
  });
}
