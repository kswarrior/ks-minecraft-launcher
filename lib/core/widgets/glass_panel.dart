import 'dart:ui' as ui;

import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

/// Frosted, softly lit surface used for the main launch card and pills.
class GlassPanel extends StatelessWidget {
  const GlassPanel({
    super.key,
    required this.child,
    this.borderRadius = 28,
    this.padding = EdgeInsets.zero,
    this.blur = 18,
    this.glowColor = AppColors.emerald,
    this.glowOpacity = 0.10,
    this.fillOpacity = 1.0,
  });

  final Widget child;
  final double borderRadius;
  final EdgeInsetsGeometry padding;
  final double blur;
  final Color glowColor;
  final double glowOpacity;
  final double fillOpacity;

  @override
  Widget build(BuildContext context) {
    final BorderRadius radius = BorderRadius.circular(borderRadius);
    return DecoratedBox(
      decoration: BoxDecoration(
        borderRadius: radius,
        boxShadow: <BoxShadow>[
          BoxShadow(
            color: glowColor.withValues(alpha: glowOpacity * fillOpacity),
            blurRadius: 46,
            spreadRadius: -8,
            offset: const Offset(0, 18),
          ),
          BoxShadow(
            color: Colors.black.withValues(alpha: 0.36 * fillOpacity),
            blurRadius: 32,
            offset: const Offset(0, 16),
          ),
        ],
      ),
      child: ClipRRect(
        borderRadius: radius,
        child: BackdropFilter(
          filter: ui.ImageFilter.blur(sigmaX: blur, sigmaY: blur),
          child: DecoratedBox(
            decoration: BoxDecoration(
              borderRadius: radius,
              gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: <Color>[
                  Colors.white.withValues(alpha: 0.095 * fillOpacity),
                  const Color(0xFF0B1915).withValues(alpha: 0.72 * fillOpacity),
                  Colors.white.withValues(alpha: 0.025 * fillOpacity),
                ],
                stops: const <double>[0.0, 0.55, 1.0],
              ),
              border: Border.all(
                color: Colors.white.withValues(alpha: 0.12 * fillOpacity),
              ),
            ),
            child: Stack(
              children: <Widget>[
                Padding(padding: padding, child: child),
                Positioned(
                  top: 0,
                  left: borderRadius * 0.9,
                  right: borderRadius * 0.9,
                  child: IgnorePointer(
                    child: Container(
                      height: 1,
                      decoration: BoxDecoration(
                        gradient: LinearGradient(
                          colors: <Color>[
                            Colors.transparent,
                            Colors.white.withValues(
                              alpha: 0.36 * fillOpacity,
                            ),
                            Colors.transparent,
                          ],
                        ),
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
