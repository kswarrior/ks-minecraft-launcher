import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../../../../core/art/voxel_cube.dart';
import '../../../../core/theme/app_colors.dart';

/// Slowly rotating voxel cube with a halo of orbital details for the home card.
class LaunchArtwork extends StatefulWidget {
  const LaunchArtwork({super.key});

  @override
  State<LaunchArtwork> createState() => _LaunchArtworkState();
}

class _LaunchArtworkState extends State<LaunchArtwork>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(seconds: 16),
  )..repeat();

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return RepaintBoundary(
      child: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          CustomPaint(painter: _ArtworkHaloPainter(_controller)),
          VoxelCubeView(
            animation: _controller,
            turnsPerCycle: 0,
            yawOscillation: 0.24,
            yawOffset: -0.74,
            pitch: 0.44,
            scaleFraction: 0.64,
            bobFraction: 0.02,
            showGlow: true,
            showShadow: true,
          ),
        ],
      ),
    );
  }
}

class _ArtworkHaloPainter extends CustomPainter {
  _ArtworkHaloPainter(this.animation) : super(repaint: animation);

  final Animation<double> animation;

  @override
  void paint(Canvas canvas, Size size) {
    final double s = size.shortestSide;
    if (s <= 0) {
      return;
    }
    final Offset center = size.center(Offset.zero);
    final double t = animation.value * math.pi * 2;
    final double beat = 0.5 + 0.5 * math.sin(t * 2);

    // Soft halo.
    final double haloRadius = s * 0.56;
    canvas.drawCircle(
      center,
      haloRadius,
      Paint()
        ..shader = RadialGradient(
          colors: <Color>[
            AppColors.emerald.withValues(alpha: 0.15 + 0.035 * beat),
            AppColors.emerald.withValues(alpha: 0.05),
            Colors.transparent,
          ],
          stops: const <double>[0.0, 0.5, 1.0],
        ).createShader(Rect.fromCircle(center: center, radius: haloRadius)),
    );

    // Outer ring.
    canvas.drawCircle(
      center,
      s * 0.455,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1.1
        ..color = Colors.white.withValues(alpha: 0.07),
    );

    // Two counter-rotating emerald arcs.
    final Rect arcRect = Rect.fromCircle(center: center, radius: s * 0.455);
    canvas.drawArc(
      arcRect,
      t * 0.7,
      0.85,
      false,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.2
        ..strokeCap = StrokeCap.round
        ..color = AppColors.emerald.withValues(alpha: 0.58),
    );
    canvas.drawArc(
      arcRect,
      -t * 0.5 + 2.4,
      0.5,
      false,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1.5
        ..strokeCap = StrokeCap.round
        ..color = AppColors.teal.withValues(alpha: 0.36),
    );

    // Tilted elliptical orbit.
    final double tilt = -0.36;
    canvas.save();
    canvas.translate(center.dx, center.dy);
    canvas.rotate(tilt);
    final Rect orbitRect = Rect.fromCenter(
      center: Offset.zero,
      width: s * 0.86,
      height: s * 0.30,
    );
    canvas.drawOval(
      orbitRect,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1
        ..color = Colors.white.withValues(alpha: 0.09),
    );
    final double angle = t * 1.1;
    final Offset dot = Offset(
      math.cos(angle) * orbitRect.width / 2,
      math.sin(angle) * orbitRect.height / 2,
    );
    canvas.drawCircle(
      dot,
      3.4,
      Paint()..color = AppColors.mint.withValues(alpha: 0.22),
    );
    canvas.drawCircle(
      dot,
      1.7,
      Paint()..color = AppColors.mint.withValues(alpha: 0.94),
    );
    canvas.restore();

    // Tiny twinkling pixels.
    const List<List<double>> stars = <List<double>>[
      <double>[0.15, 0.24, 0.0],
      <double>[0.86, 0.30, 1.7],
      <double>[0.78, 0.82, 3.1],
      <double>[0.20, 0.78, 4.4],
    ];
    for (final List<double> star in stars) {
      final double twinkle = 0.5 + 0.5 * math.sin(t * 1.6 + star[2]);
      final double radius = 1.1 + 1.2 * twinkle;
      final Offset point = Offset(star[0] * size.width, star[1] * size.height);
      canvas.drawCircle(
        point,
        radius * 2.6,
        Paint()
          ..color = AppColors.mint.withValues(alpha: 0.12 + 0.12 * twinkle),
      );
      canvas.drawCircle(
        point,
        radius,
        Paint()
          ..color = Colors.white.withValues(alpha: 0.30 + 0.55 * twinkle),
      );
    }
  }

  @override
  bool shouldRepaint(_ArtworkHaloPainter oldDelegate) {
    return oldDelegate.animation != animation;
  }
}
