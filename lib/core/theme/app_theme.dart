import 'package:flutter/material.dart';

import 'app_colors.dart';

abstract final class AppFonts {
  static const String display = 'Sora';
  static const String body = 'Inter';
}

abstract final class AppTheme {
  static ThemeData get dark {
    const colorScheme = ColorScheme.dark(
      primary: AppColors.emerald,
      onPrimary: AppColors.ink,
      secondary: AppColors.teal,
      onSecondary: AppColors.ink,
      surface: AppColors.surface,
      onSurface: AppColors.textPrimary,
      error: AppColors.coral,
      onError: AppColors.ink,
      outline: AppColors.outlineStrong,
    );

    final base = ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      colorScheme: colorScheme,
      scaffoldBackgroundColor: AppColors.background,
      fontFamily: AppFonts.body,
      splashFactory: NoSplash.splashFactory,
      highlightColor: Colors.transparent,
      hoverColor: Colors.transparent,
      dividerColor: AppColors.outline,
      visualDensity: VisualDensity.standard,
    );

    return base.copyWith(
      textTheme: base.textTheme
          .apply(
            bodyColor: AppColors.textPrimary,
            displayColor: AppColors.textPrimary,
            fontFamily: AppFonts.body,
          )
          .copyWith(
            displayLarge: const TextStyle(
              fontFamily: AppFonts.display,
              fontWeight: FontWeight.w800,
              color: AppColors.textPrimary,
            ),
            displayMedium: const TextStyle(
              fontFamily: AppFonts.display,
              fontWeight: FontWeight.w800,
              color: AppColors.textPrimary,
            ),
            headlineLarge: const TextStyle(
              fontFamily: AppFonts.display,
              fontWeight: FontWeight.w700,
              color: AppColors.textPrimary,
            ),
            headlineMedium: const TextStyle(
              fontFamily: AppFonts.display,
              fontWeight: FontWeight.w700,
              color: AppColors.textPrimary,
            ),
            titleLarge: const TextStyle(
              fontFamily: AppFonts.display,
              fontWeight: FontWeight.w700,
              color: AppColors.textPrimary,
            ),
            titleMedium: const TextStyle(
              fontFamily: AppFonts.display,
              fontWeight: FontWeight.w600,
              color: AppColors.textPrimary,
            ),
            bodyLarge: const TextStyle(
              fontFamily: AppFonts.body,
              fontSize: 15,
              height: 1.5,
              color: AppColors.textPrimary,
            ),
            bodyMedium: const TextStyle(
              fontFamily: AppFonts.body,
              fontSize: 13.5,
              height: 1.5,
              color: AppColors.textSecondary,
            ),
            labelLarge: const TextStyle(
              fontFamily: AppFonts.body,
              fontWeight: FontWeight.w600,
              letterSpacing: 0.2,
              color: AppColors.textPrimary,
            ),
          ),
      iconTheme: const IconThemeData(color: AppColors.textPrimary),
      tooltipTheme: TooltipThemeData(
        decoration: BoxDecoration(
          color: AppColors.surfaceHigh,
          borderRadius: BorderRadius.circular(10),
          border: Border.all(color: AppColors.outline),
        ),
        textStyle: const TextStyle(
          fontFamily: AppFonts.body,
          fontSize: 12,
          color: AppColors.textPrimary,
        ),
      ),
      pageTransitionsTheme: const PageTransitionsTheme(
        builders: {
          TargetPlatform.android: CupertinoPageTransitionsBuilder(),
        },
      ),
    );
  }
}
