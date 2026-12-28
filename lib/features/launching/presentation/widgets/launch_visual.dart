import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../../../../core/art/voxel_cube.dart';
import '../../../../core/theme/app_colors.dart';

/// The launching screen's animated Minecraft-style visual: a rotating voxel
/// cube surrounded by orbital rings, satellites, and drifting light motes.
class LaunchVisual extends StatefulWidget {
  const LaunchVisual({super.key});

  @override
  State<LaunchVisual> createState() => _LaunchVisualState();
}

class _LaunchVisualState extends State<LaunchVisual>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 4800),
  )..repeat();

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return RepaintBoundary(
      child: CustomPaint(
        painter: _LaunchVisualPainter(_controller),
        child: const SizedBox.expand(),
      ),
    );
  }
}

double _hash(int i, double salt) {
  final double value = math.sin(i * 91.7 + salt * 237.3) * 43758.5453;
  return value - value.floorToDouble();
}

class _LaunchVisualPainter extends CustomPainter {
  _LaunchVisualPainter(this.animation) : super(repaint: animation);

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

    // Ambient halos.
    _drawGlow(
      canvas,
      center,
      s * 0.52,
      AppColors.emerald.withValues(alpha: 0.16 + 0.05 * beat),
    );
    _drawGlow(
      canvas,
      center - Offset(0, s * 0.04),
      s * 0.30,
      AppColors.mint.withValues(alpha: 0.11 + 0.04 * beat),
    );

    // Outer breathing ring.
    canvas.drawCircle(
      center,
      s * 0.465,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1.2
        ..color = Colors.white.withValues(alpha: 0.06),
    );

    _drawRotatingArcs(canvas, center, s, t);
    _drawDottedRing(canvas, center, s, t);
    _drawTiltedOrbit(canvas, center, s, t);
    _drawMotes(canvas, center, s, t);
    _drawSatelliteCubes(canvas, center, s, t);

    // Central rotating voxel cube.
    final double bob = math.sin(t * 2) * s * 0.016;
    final double radius = s * 0.19 * (1 + 0.02 * math.sin(t * 2 + 0.5));
    paintVoxelCube(
      canvas,
      center: center + Offset(0, bob),
      radius: radius,
      yaw: 0.55 + t * 2,
      pitch: 0.42 + 0.035 * math.sin(t),
      showDetails: true,
      showGlow: true,
      showShadow: true,
      glowColor: AppColors.emerald,
    );

    _drawSparkles(canvas, center, s, t);
  }

  void _drawGlow(Canvas canvas, Offset center, double radius, Color color) {
    final Rect rect = Rect.fromCircle(center: center, radius: radius);
    canvas.drawCircle(
      center,
      radius,
      Paint()
        ..shader = RadialGradient(
          colors: <Color>[
            color,
            color.withValues(alpha: color.a * 0.38),
            color.withValues(alpha: 0),
          ],
          stops: const <double>[0.0, 0.5, 1.0],
        ).createShader(rect),
    );
  }

  void _drawRotatingArcs(Canvas canvas, Offset center, double s, double t) {
    void ring({
      required double radiusFactor,
      required double rotation,
      required double sweep,
      required double width,
      required Color color,
    }) {
      final double radius = s * radiusFactor;
      final Paint paint = Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = width
        ..strokeCap = StrokeCap.round
        ..color = color;
      final Rect rect = Rect.fromCircle(center: center, radius: radius);
      canvas.drawArc(rect, rotation, sweep, false, paint);
      canvas.drawArc(
        rect,
        rotation + math.pi,
        sweep * 0.62,
        false,
        paint..color = color.withValues(alpha: color.a * 0.55),
      );
    }

    ring(
      radiusFactor: 0.34,
      rotation: t * 0.7,
      sweep: 0.95,
      width: 2.4,
      color: AppColors.emerald.withValues(alpha: 0.72),
    );
    ring(
      radiusFactor: 0.44,
      rotation: -t * 0.48 + 0.8,
      sweep: 0.55,
      width: 1.6,
      color: AppColors.teal.withValues(alpha: 0.42),
    );
  }

  void _drawDottedRing(Canvas canvas, Offset center, double s, double t) {
    const int count = 44;
    final double radius = s * 0.395;
    for (int i = 0; i < count; i++) {
      final double angle = i / count * math.pi * 2 + t * 0.22;
      final double wave =
          math.pow(
            0.5 + 0.5 * math.sin(t * 2.2 - i * 0.52),
            2,
          ).toDouble();
      final double alpha = 0.08 + 0.42 * wave;
      final double dot = 1.0 + 1.4 * wave;
      final Offset point =
          center + Offset(math.cos(angle), math.sin(angle)) * radius;
      canvas.drawCircle(
        point,
        dot,
        Paint()..color = AppColors.mint.withValues(alpha: alpha),
      );
    }
  }

  void _drawTiltedOrbit(Canvas canvas, Offset center, double s, double t) {
    final double tilt = -0.38;
    final double rx = s * 0.42;
    final double ry = s * 0.165;

    canvas.save();
    canvas.translate(center.dx, center.dy);
    canvas.rotate(tilt);

    final Rect orbitRect = Rect.fromCenter(
      center: Offset.zero,
      width: rx * 2,
      height: ry * 2,
    );
    canvas.drawOval(
      orbitRect,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1.1
        ..color = Colors.white.withValues(alpha: 0.08),
    );

    // Bright comet segment travelling around the orbit.
    final double cometAngle = t * 1.15;
    final Path comet = Path()
      ..addArc(orbitRect, cometAngle, 0.55);
    canvas.drawPath(
      comet,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.2
        ..strokeCap = StrokeCap.round
        ..color = AppColors.mint.withValues(alpha: 0.60),
    );
    canvas.restore();
  }

  void _drawMotes(Canvas canvas, Offset center, double s, double t) {
    for (int i = 0; i < 14; i++) {
      final double phase = _hash(i, 1.7) * math.pi * 2;
      final double radius =
          s * (0.24 + 0.20 * _hash(i, 4.3)) +
          math.sin(t * 1.2 + phase) * s * 0.012;
      final double angle = phase + t * (0.18 + 0.2 * _hash(i, 9.1));
      final Offset point =
          center + Offset(math.cos(angle), math.sin(angle)) * radius;
      final double twinkle = 0.5 + 0.5 * math.sin(t * 2 + phase * 1.7);
      final double alpha = (0.12 + 0.42 * _hash(i, 6.8)) * (0.35 + 0.65 * twinkle);
      final double dotSize = 0.9 + 1.5 * _hash(i, 3.1);
      canvas.drawCircle(
        point,
        dotSize * 2.6,
        Paint()..color = AppColors.emerald.withValues(alpha: alpha * 0.18),
      );
      canvas.drawCircle(
        point,
        dotSize,
        Paint()..color = AppColors.mint.withValues(alpha: alpha),
      );
    }
  }

  void _drawSatelliteCubes(
    Canvas canvas,
    Offset center,
    double s,
    double t,
  ) {
    const List<Map<String, double>> satellites = <Map<String, double>>[
      <String, double>{'phase': 0.4, 'speed': 1.0, 'orbit': 0.40, 'size': 0.036},
      <String, double>{'phase': 2.5, 'speed': -0.72, 'orbit': 0.355, 'size': 0.027},
      <String, double>{'phase': 4.5, 'speed': 0.56, 'orbit': 0.44, 'size': 0.022},
    ];

    for (int i = 0; i < satellites.length; i++) {
      final Map<String, double> spec = satellites[i];
      final double angle = spec['phase']! + t * spec['speed']!;
      final double orbit = s * spec['orbit']!;
      final double x = math.cos(angle) * orbit;
      final double y = math.sin(angle) * orbit * 0.62;
      const double tilt = -0.30;
      final double dx = x * math.cos(tilt) - y * math.sin(tilt);
      final double dy = x * math.sin(tilt) + y * math.cos(tilt);
      final double depth = 0.78 + 0.22 * (0.5 + 0.5 * math.sin(angle));
      final double radius = s * spec['size']! * depth;

      paintVoxelCube(
        canvas,
        center: center + Offset(dx, dy),
        radius: radius,
        yaw: t * (i.isEven ? 1.4 : -1.1) + i,
        pitch: 0.42,
        palette: i == 1 ? VoxelCubePalette.mist : VoxelCubePalette.emerald,
        opacity: 0.65 + 0.3 * depth,
        showDetails: false,
      );
    }
  }

  void _drawSparkles(Canvas canvas, Offset center, double s, double t) {
    for (int i = 0; i < 4; i++) {
      final double angle = t * 0.35 + i * math.pi * 0.5 + 0.4;
      final double radius = s * 0.29;
      final Offset point =
          center + Offset(math.cos(angle), math.sin(angle)) * radius;
      final double pulse = 0.5 + 0.5 * math.sin(t * 2.4 + i * 1.7);
      final double size = s * (0.008 + 0.008 * pulse);
      final Path sparkle = Path()
        ..moveTo(point.dx, point.dy - size)
        ..quadraticBezierTo(
          point.dx + size * 0.2,
          point.dy - size * 0.2,
          point.dx + size,
          point.dy,
        )
        ..quadraticBezierTo(
          point.dx + size * 0.2,
          point.dy + size * 0.2,
          point.dx,
          point.dy + size,
        )
        ..quadraticBezierTo(
          point.dx - size * 0.2,
          point.dy + size * 0.2,
          point.dx - size,
          point.dy,
        )
        ..quadraticBezierTo(
          point.dx - size * 0.2,
          point.dy - size * 0.2,
          point.dx,
          point.dy - size,
        )
        ..close();
      canvas.drawPath(
        sparkle,
        Paint()..color = Colors.white.withValues(alpha: 0.30 + 0.55 * pulse),
      );
    }
  }

  @override
  bool shouldRepaint(_LaunchVisualPainter oldDelegate) {
    return oldDelegate.animation != animation;
  }
}
