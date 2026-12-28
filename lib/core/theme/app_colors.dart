import 'package:material_ui/material_ui.dart';

/// Central KS MCL color palette.
abstract final class AppColors {
  static const Color background = Color(0xFF050B09);
  static const Color backgroundDeep = Color(0xFF030706);
  static const Color surface = Color(0xFF0B1713);
  static const Color surfaceHigh = Color(0xFF12251E);
  static const Color ink = Color(0xFF04130C);

  static const Color mint = Color(0xFFCBFF9D);
  static const Color emerald = Color(0xFF57E59A);
  static const Color emeraldDeep = Color(0xFF19A97C);
  static const Color teal = Color(0xFF22C7B1);
  static const Color amber = Color(0xFFFFC66B);
  static const Color coral = Color(0xFFFF8474);

  static const Color textPrimary = Color(0xFFF2FAF5);
  static const Color textSecondary = Color(0xFF9EB6A9);
  static const Color textTertiary = Color(0xFF6E877A);

  static const Color outline = Color(0x1FFFFFFF);
  static const Color outlineStrong = Color(0x33FFFFFF);

  static const LinearGradient accentGradient = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [mint, emerald, emeraldDeep],
  );

  static const LinearGradient headlineGradient = LinearGradient(
    begin: Alignment.centerLeft,
    end: Alignment.centerRight,
    colors: [mint, emerald, teal],
  );
}
