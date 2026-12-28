import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/widgets/glass_panel.dart';
import '../../../../core/widgets/pulse_dot.dart';
import 'launch_artwork.dart';
import 'launch_button.dart';

/// Main glass card holding the Minecraft artwork and the LAUNCH action.
class LaunchCard extends StatelessWidget {
  const LaunchCard({super.key, required this.onLaunch, this.height});

  final VoidCallback onLaunch;

  /// Explicit height for scrollable (portrait) layouts. When null the card
  /// fills the bounded height given by its parent.
  final double? height;

  @override
  Widget build(BuildContext context) {
    final Widget card = LayoutBuilder(
      builder: (BuildContext context, BoxConstraints constraints) {
        final bool tight =
            constraints.maxHeight.isFinite && constraints.maxHeight < 330;
        final double padding = tight ? 16 : 20;

        return GlassPanel(
          borderRadius: 28,
          padding: EdgeInsets.all(padding),
          glowOpacity: 0.12,
          child: Column(
            children: <Widget>[
              _CardHeader(compact: tight),
              Expanded(
                child: LayoutBuilder(
                  builder: (BuildContext context, BoxConstraints art) {
                    final double side = math.min(
                      art.maxWidth,
                      art.maxHeight,
                    );
                    final double dimension = (side * 0.96).clamp(
                      54.0,
                      220.0,
                    );
                    return Center(
                      child: SizedBox.square(
                        dimension: dimension,
                        child: const LaunchArtwork(),
                      ),
                    );
                  },
                ),
              ),
              _CardTitle(compact: tight),
              SizedBox(height: tight ? 9 : 14),
              LaunchButton(onPressed: onLaunch, compact: tight),
            ],
          ),
        );
      },
    );

    if (height != null) {
      return SizedBox(height: height, child: card);
    }
    return card;
  }
}

class _CardHeader extends StatelessWidget {
  const _CardHeader({required this.compact});

  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Row(
      children: <Widget>[
        Text(
          'FEATURED GAME',
          style: TextStyle(
            fontFamily: AppFonts.body,
            fontWeight: FontWeight.w600,
            fontSize: compact ? 8.2 : 9.2,
            letterSpacing: compact ? 1.4 : 1.75,
            color: AppColors.textSecondary.withValues(alpha: 0.86),
          ),
        ),
        const Spacer(),
        Container(
          padding: EdgeInsets.fromLTRB(5, compact ? 3 : 4, 9, compact ? 3 : 4),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(100),
            color: Colors.white.withValues(alpha: 0.05),
            border: Border.all(color: Colors.white.withValues(alpha: 0.10)),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              const PulseDot(size: 4, active: true),
              const SizedBox(width: 1),
              Text(
                'READY',
                style: TextStyle(
                  fontFamily: AppFonts.body,
                  fontWeight: FontWeight.w700,
                  fontSize: compact ? 8 : 8.8,
                  letterSpacing: 1.3,
                  color: AppColors.mint.withValues(alpha: 0.95),
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

class _CardTitle extends StatelessWidget {
  const _CardTitle({required this.compact});

  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: <Widget>[
        Text(
          'Minecraft',
          style: TextStyle(
            fontFamily: AppFonts.display,
            fontWeight: FontWeight.w700,
            fontSize: compact ? 20 : 24,
            height: 1.05,
            letterSpacing: -0.2,
            color: AppColors.textPrimary,
          ),
        ),
        SizedBox(height: compact ? 2 : 4),
        Text(
          'Bedrock Edition',
          style: TextStyle(
            fontFamily: AppFonts.body,
            fontWeight: FontWeight.w500,
            fontSize: compact ? 10.5 : 12,
            letterSpacing: 0.25,
            color: AppColors.textSecondary,
          ),
        ),
      ],
    );
  }
}
