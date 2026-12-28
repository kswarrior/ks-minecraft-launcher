import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

/// A small status dot with an optional expanding pulse halo.
class PulseDot extends StatefulWidget {
  const PulseDot({
    super.key,
    this.color = AppColors.emerald,
    this.size = 7,
    this.active = true,
  });

  final Color color;
  final double size;
  final bool active;

  @override
  State<PulseDot> createState() => _PulseDotState();
}

class _PulseDotState extends State<PulseDot>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1900),
  );

  @override
  void initState() {
    super.initState();
    if (widget.active) {
      _controller.repeat();
    }
  }

  @override
  void didUpdateWidget(covariant PulseDot oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.active != oldWidget.active) {
      if (widget.active) {
        _controller.repeat();
      } else {
        _controller
          ..stop()
          ..value = 0;
      }
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final double box = widget.size * 2.8;
    return SizedBox(
      width: box,
      height: box,
      child: CustomPaint(
        painter: _PulseDotPainter(
          animation: _controller,
          color: widget.color,
          dotRadius: widget.size * 0.5,
          active: widget.active,
        ),
      ),
    );
  }
}

class _PulseDotPainter extends CustomPainter {
  _PulseDotPainter({
    required this.animation,
    required this.color,
    required this.dotRadius,
    required this.active,
  }) : super(repaint: animation);

  final Animation<double> animation;
  final Color color;
  final double dotRadius;
  final bool active;

  @override
  void paint(Canvas canvas, Size size) {
    final Offset center = size.center(Offset.zero);

    if (active) {
      final double t = Curves.easeOutCubic.transform(animation.value);
      final double haloRadius = dotRadius + (dotRadius * 2.1) * t;
      canvas.drawCircle(
        center,
        haloRadius,
        Paint()..color = color.withValues(alpha: 0.38 * (1 - t)),
      );
    }

    canvas.drawCircle(
      center,
      dotRadius + 2.2,
      Paint()..color = color.withValues(alpha: 0.16),
    );
    canvas.drawCircle(center, dotRadius, Paint()..color = color);
    canvas.drawCircle(
      center - Offset(dotRadius * 0.25, dotRadius * 0.25),
      dotRadius * 0.32,
      Paint()..color = Colors.white.withValues(alpha: 0.55),
    );
  }

  @override
  bool shouldRepaint(_PulseDotPainter oldDelegate) {
    return oldDelegate.color != color ||
        oldDelegate.dotRadius != dotRadius ||
        oldDelegate.active != active;
  }
}
