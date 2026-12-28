import 'dart:math' as math;
import 'dart:ui' show BlurStyle, MaskFilter;

import 'package:flutter/material.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/widgets/glass_button.dart';
import '../../../../core/widgets/pulse_dot.dart';
import '../launch_controller.dart';

/// Status, progress, and outcome controls for the launching screen.
class LaunchStatusPanel extends StatelessWidget {
  const LaunchStatusPanel({
    super.key,
    required this.controller,
    this.compact = false,
  });

  final LaunchController controller;
  final bool compact;

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: controller,
      builder: (BuildContext context, _) {
        final LaunchPhase phase = controller.phase;
        final bool running = controller.isRunning;
        final Color accent = _accentFor(phase);
        final double titleSize = compact ? 29 : 34;
        final double bodySize = compact ? 12.8 : 14;

        return Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            _StatusChip(label: controller.eyebrow, accent: accent, active: running),
            SizedBox(height: compact ? 12 : 16),
            AnimatedSwitcher(
              duration: const Duration(milliseconds: 280),
              switchInCurve: Curves.easeOutCubic,
              switchOutCurve: Curves.easeInCubic,
              layoutBuilder: (
                Widget? currentChild,
                List<Widget> previousChildren,
              ) {
                return Stack(
                  alignment: Alignment.centerLeft,
                  children: <Widget>[
                    ...previousChildren,
                    if (currentChild != null) currentChild,
                  ],
                );
              },
              child: SizedBox(
                key: ValueKey<String>(controller.title),
                width: double.infinity,
                child: Text(
                  controller.title,
                  style: TextStyle(
                    fontFamily: AppFonts.display,
                    fontWeight: FontWeight.w700,
                    fontSize: titleSize,
                    height: 1.14,
                    letterSpacing: -0.8,
                    color: AppColors.textPrimary,
                  ),
                ),
              ),
            ),
            SizedBox(height: compact ? 8 : 10),
            AnimatedSize(
              duration: const Duration(milliseconds: 240),
              curve: Curves.easeOutCubic,
              alignment: Alignment.topLeft,
              child: SizedBox(
                key: ValueKey<String>(controller.message),
                width: double.infinity,
                child: Text(
                  controller.message,
                  style: TextStyle(
                    fontFamily: AppFonts.body,
                    fontSize: bodySize,
                    height: 1.5,
                    color: AppColors.textSecondary,
                  ),
                ),
              ),
            ),
            SizedBox(height: compact ? 18 : 24),
            Row(
              children: <Widget>[
                Expanded(
                  child: AnimatedSwitcher(
                    duration: const Duration(milliseconds: 200),
                    layoutBuilder: (
                      Widget? currentChild,
                      List<Widget> previousChildren,
                    ) {
                      return Stack(
                        alignment: Alignment.centerLeft,
                        children: <Widget>[
                          ...previousChildren,
                          if (currentChild != null) currentChild,
                        ],
                      );
                    },
                    child: Text(
                      controller.stageLabel,
                      key: ValueKey<String>(controller.stageLabel),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(
                        fontFamily: AppFonts.body,
                        fontWeight: FontWeight.w500,
                        fontSize: compact ? 12 : 12.8,
                        color: AppColors.textPrimary.withValues(alpha: 0.86),
                      ),
                    ),
                  ),
                ),
                const SizedBox(width: 12),
                Text(
                  controller.percentLabel,
                  style: TextStyle(
                    fontFamily: AppFonts.display,
                    fontWeight: FontWeight.w600,
                    fontSize: compact ? 13 : 14,
                    color: accent,
                    fontFeatures: const <FontFeature>[
                      FontFeature.tabularFigures(),
                    ],
                  ),
                ),
              ],
            ),
            SizedBox(height: compact ? 8 : 10),
            _LaunchProgressBar(value: controller.progress, accent: accent),
            SizedBox(height: compact ? 18 : 24),
            AnimatedSwitcher(
              duration: const Duration(milliseconds: 260),
              switchInCurve: Curves.easeOutCubic,
              switchOutCurve: Curves.easeInCubic,
              child: SizedBox(
                key: ValueKey<LaunchPhase>(phase),
                width: double.infinity,
                height: 50,
                child: _buildAction(context, phase),
              ),
            ),
          ],
        );
      },
    );
  }

  Color _accentFor(LaunchPhase phase) {
    return switch (phase) {
      LaunchPhase.notConfigured => AppColors.amber,
      LaunchPhase.failed => AppColors.coral,
      LaunchPhase.running || LaunchPhase.launched => AppColors.emerald,
    };
  }

  Widget _buildAction(BuildContext context, LaunchPhase phase) {
    void goBack() => Navigator.of(context).maybePop();

    return switch (phase) {
      LaunchPhase.running => const SizedBox.shrink(),
      LaunchPhase.launched || LaunchPhase.notConfigured => GlassButton(
        key: const Key('back_home_button'),
        label: 'Back to Home',
        icon: Icons.arrow_back_rounded,
        accent: _accentFor(phase),
        onPressed: goBack,
      ),
      LaunchPhase.failed => Row(
        children: <Widget>[
          Expanded(
            child: GlassButton(
              key: const Key('retry_launch_button'),
              label: 'Try Again',
              icon: Icons.refresh_rounded,
              accent: AppColors.emerald,
              onPressed: controller.start,
            ),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: GlassButton(
              key: const Key('back_home_button'),
              label: 'Home',
              icon: Icons.arrow_back_rounded,
              accent: AppColors.amber,
              onPressed: goBack,
            ),
          ),
        ],
      ),
    };
  }
}

class _StatusChip extends StatelessWidget {
  const _StatusChip({
    required this.label,
    required this.accent,
    required this.active,
  });

  final String label;
  final Color accent;
  final bool active;

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(100),
        color: accent.withValues(alpha: 0.10),
        border: Border.all(color: accent.withValues(alpha: 0.28)),
      ),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(7, 4, 12, 4),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            PulseDot(color: accent, size: 5.5, active: active),
            const SizedBox(width: 2),
            Text(
              label,
              style: TextStyle(
                fontFamily: AppFonts.body,
                fontWeight: FontWeight.w700,
                fontSize: 9.5,
                letterSpacing: 1.7,
                color: accent,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _LaunchProgressBar extends StatelessWidget {
  const _LaunchProgressBar({required this.value, required this.accent});

  final double value;
  final Color accent;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 10,
      width: double.infinity,
      child: CustomPaint(
        painter: _LaunchProgressPainter(
          value: value.clamp(0.0, 1.0),
          accent: accent,
        ),
      ),
    );
  }
}

class _LaunchProgressPainter extends CustomPainter {
  _LaunchProgressPainter({required this.value, required this.accent});

  final double value;
  final Color accent;

  @override
  void paint(Canvas canvas, Size size) {
    final double height = math.min(size.height, 10);
    final Rect trackRect = Rect.fromLTWH(0, (size.height - height) / 2, size.width, height);
    final Radius radius = Radius.circular(height / 2);
    final RRect track = RRect.fromRectAndRadius(trackRect, radius);

    canvas.drawRRect(
      track,
      Paint()..color = Colors.white.withValues(alpha: 0.08),
    );
    canvas.drawRRect(
      track,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1
        ..color = Colors.white.withValues(alpha: 0.06),
    );

    if (value <= 0.001) {
      return;
    }

    final double visibleWidth = math.max(
      height,
      trackRect.width * value,
    );
    final Rect fillRect = Rect.fromLTWH(
      trackRect.left,
      trackRect.top,
      math.min(visibleWidth, trackRect.width),
      height,
    );
    final RRect fill = RRect.fromRectAndRadius(fillRect, radius);

    canvas.drawRRect(
      fill,
      Paint()
        ..color = accent.withValues(alpha: 0.50)
        ..maskFilter = const MaskFilter.blur(BlurStyle.normal, 8),
    );

    final Color start = Color.lerp(accent, Colors.white, 0.22)!;
    final Color end = Color.lerp(accent, AppColors.mint, 0.55)!;
    canvas.drawRRect(
      fill,
      Paint()
        ..shader = LinearGradient(
          colors: <Color>[start, accent, end],
          stops: const <double>[0.0, 0.55, 1.0],
        ).createShader(
          Rect.fromLTWH(trackRect.left, trackRect.top, trackRect.width, height),
        ),
    );

    canvas.save();
    canvas.clipRRect(fill);
    canvas.drawRect(
      Rect.fromLTWH(
        trackRect.left,
        trackRect.top + 1.2,
        fillRect.width,
        math.max(1, height * 0.26),
      ),
      Paint()..color = Colors.white.withValues(alpha: 0.34),
    );
    canvas.restore();
  }

  @override
  bool shouldRepaint(_LaunchProgressPainter oldDelegate) {
    return oldDelegate.value != value || oldDelegate.accent != accent;
  }
}
