import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';

/// The single prominent call-to-action on the home screen.
class LaunchButton extends StatefulWidget {
  const LaunchButton({
    super.key,
    required this.onPressed,
    this.compact = false,
  });

  final VoidCallback onPressed;
  final bool compact;

  @override
  State<LaunchButton> createState() => _LaunchButtonState();
}

class _LaunchButtonState extends State<LaunchButton>
    with SingleTickerProviderStateMixin {
  late final AnimationController _shimmer = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 3400),
  )..repeat();

  bool _hovered = false;
  bool _pressed = false;

  @override
  void dispose() {
    _shimmer.dispose();
    super.dispose();
  }

  void _handleTap() {
    HapticFeedback.mediumImpact();
    widget.onPressed();
  }

  @override
  Widget build(BuildContext context) {
    final double height = widget.compact ? 50 : 60;
    final BorderRadius radius = BorderRadius.circular(widget.compact ? 16 : 18);

    return Semantics(
      button: true,
      enabled: true,
      label: 'Launch Minecraft',
      child: MouseRegion(
        cursor: SystemMouseCursors.click,
        onEnter: (_) => setState(() => _hovered = true),
        onExit: (_) => setState(() => _hovered = false),
        child: GestureDetector(
          key: const Key('launch_button'),
          behavior: HitTestBehavior.opaque,
          onTapDown: (_) => setState(() => _pressed = true),
          onTapCancel: () => setState(() => _pressed = false),
          onTapUp: (_) => setState(() => _pressed = false),
          onTap: _handleTap,
          child: AnimatedScale(
            scale: _pressed ? 0.972 : (_hovered ? 1.012 : 1.0),
            duration: const Duration(milliseconds: 140),
            curve: Curves.easeOut,
            child: AnimatedContainer(
              duration: const Duration(milliseconds: 220),
              curve: Curves.easeOut,
              height: height,
              width: double.infinity,
              decoration: BoxDecoration(
                borderRadius: radius,
                gradient: LinearGradient(
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                  colors: _hovered
                      ? const <Color>[
                          Color(0xFFD8FFAF),
                          Color(0xFF7FF1AC),
                          Color(0xFF3BDD9C),
                        ]
                      : const <Color>[
                          Color(0xFFC9FF99),
                          Color(0xFF5BE89E),
                          Color(0xFF26CF94),
                        ],
                ),
                border: Border.all(
                  color: Colors.white.withValues(alpha: 0.36),
                ),
                boxShadow: <BoxShadow>[
                  BoxShadow(
                    color: AppColors.emerald.withValues(
                      alpha: _pressed ? 0.22 : (_hovered ? 0.46 : 0.36),
                    ),
                    blurRadius: _hovered ? 34 : 26,
                    spreadRadius: -4,
                    offset: const Offset(0, 10),
                  ),
                  BoxShadow(
                    color: Colors.black.withValues(alpha: 0.26),
                    blurRadius: 12,
                    offset: const Offset(0, 4),
                  ),
                ],
              ),
              child: ClipRRect(
                borderRadius: radius,
                child: Stack(
                  fit: StackFit.expand,
                  children: <Widget>[
                    IgnorePointer(
                      child: RepaintBoundary(
                        child: CustomPaint(
                          painter: _ShimmerPainter(_shimmer),
                        ),
                      ),
                    ),
                    Center(
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          Container(
                            width: widget.compact ? 28 : 32,
                            height: widget.compact ? 28 : 32,
                            decoration: BoxDecoration(
                              shape: BoxShape.circle,
                              color: AppColors.ink.withValues(alpha: 0.14),
                            ),
                            child: Icon(
                              Icons.play_arrow_rounded,
                              size: widget.compact ? 21 : 24,
                              color: AppColors.ink,
                            ),
                          ),
                          SizedBox(width: widget.compact ? 10 : 12),
                          Text(
                            'LAUNCH',
                            style: TextStyle(
                              fontFamily: AppFonts.display,
                              fontWeight: FontWeight.w800,
                              fontSize: widget.compact ? 15 : 17,
                              letterSpacing: widget.compact ? 1.6 : 2.0,
                              color: AppColors.ink,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _ShimmerPainter extends CustomPainter {
  _ShimmerPainter(this.animation) : super(repaint: animation);

  final Animation<double> animation;

  @override
  void paint(Canvas canvas, Size size) {
    final double raw = animation.value;
    if (raw > 0.58) {
      return;
    }
    final double t = Curves.easeInOutCubic.transform(raw / 0.58);
    final double bandWidth = size.height * 1.05;
    final double slant = size.height * 0.62;
    final double x = -bandWidth - slant + (size.width + bandWidth * 2 + slant * 2) * t;

    final Path band = Path()
      ..moveTo(x + slant, 0)
      ..lineTo(x + slant + bandWidth, 0)
      ..lineTo(x + bandWidth, size.height)
      ..lineTo(x, size.height)
      ..close();

    canvas.drawPath(
      band,
      Paint()
        ..shader = LinearGradient(
          colors: <Color>[
            Colors.white.withValues(alpha: 0),
            Colors.white.withValues(alpha: 0.34),
            Colors.white.withValues(alpha: 0),
          ],
        ).createShader(
          Rect.fromLTWH(
            x,
            0,
            bandWidth + slant,
            size.height,
          ),
        ),
    );
  }

  @override
  bool shouldRepaint(_ShimmerPainter oldDelegate) {
    return oldDelegate.animation != animation;
  }
}
