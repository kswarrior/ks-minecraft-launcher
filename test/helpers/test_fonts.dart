import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';

/// Loads the bundled Sora and Inter fonts into the test engine so widget
/// layout measurements match the real app instead of the Ahem fallback.
Future<void> loadAppFonts() async {
  Future<ByteData> load(String path) => rootBundle.load(path);

  Future<void> register(String family, List<String> weights) async {
    final FontLoader loader = FontLoader(family);
    for (final String weight in weights) {
      loader.addFont(load('assets/fonts/$family-$weight.ttf'));
    }
    await loader.load();
  }

  await register('Sora', <String>['400', '600', '700', '800']);
  await register('Inter', <String>['400', '500', '600', '700']);
}
