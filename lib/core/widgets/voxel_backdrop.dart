import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../art/voxel_cube.dart';
import '../theme/app_colors.dart';

/// Animated dark voxel backdrop shared by the home and launching screens.
class VoxelBackdrop extends StatefulWidget {
  const VoxelBackdrop({
    super.key,
    this.accent = AppColors.emerald,
    this.intensity = 1.0,
    this.showGrid = true,
    this.showCubes = true,
  });

  final Color accent;
  final double intensity;
  final bool showGrid;
  final bool showCubes;

  @override
  State<VoxelBackdrop> createState() => _VoxelBackdropState();
}

class _VoxelBackdropState extends State<VoxelBackdrop>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(seconds: 28),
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
        painter: _VoxelBackdropPainter(
          animation: _controller,
          accent: widget.accent,
          intensity: widget.intensity,
          showGrid: widget.showGrid,
          showCubes: widget.showCubes,
        ),
        child: const SizedBox.expand(),
      ),
    );
  }
}

class _FloatingCubeSpec {
  const _FloatingCubeSpec({
    required this.x,
    required this.y,
    required this.radiusFactor,
    required this.phase,
    required this.speed,
    required this.opacity,
    required this.yawOffset,
    required this.yawSway,
    required this.palette,
  });

  final double x;
  final double y;
  final double radiusFactor;
  final double phase;
  final double speed;
  final double opacity;
  final double yawOffset;
  final double yawSway;
  final VoxelCubePalette palette;
}

const List<_FloatingCubeSpec> _floatingCubes = <_FloatingCubeSpec>[
  _FloatingCubeSpec(
    x: 0.055,
    y: 0.86,
    radiusFactor: 0.075,
    phase: 0.4,
    speed: 0.5,
    opacity: 0.12,
    yawOffset: -0.72,
    yawSway: 0.22,
    palette: VoxelCubePalette.emerald,
  ),
  _FloatingCubeSpec(
    x: 0.82,
    y: 0.90,
    radiusFactor: 0.085,
    phase: 2.2,
    speed: 0.42,
    opacity: 0.09,
    yawOffset: -0.64,
    yawSway: 0.26,
    palette: VoxelCubePalette.emerald,
  ),
  _FloatingCubeSpec(
    x: 0.945,
    y: 0.17,
    radiusFactor: 0.042,
    phase: 4.1,
    speed: 0.64,
    opacity: 0.14,
    yawOffset: -0.78,
    yawSway: 0.24,
    palette: VoxelCubePalette.mist,
  ),
  _FloatingCubeSpec(
    x: 0.56,
    y: 0.055,
    radiusFactor: 0.036,
    phase: 5.2,
    speed: 0.58,
    opacity: 0.10,
    yawOffset: -0.68,
    yawSway: 0.2,
    palette: VoxelCubePalette.mist,
  ),
];

double _hash(int i, double salt) {
  final double value = math.sin(i * 127.1 + salt * 311.7) * 43758.5453;
  return value - value.floorToDouble();
}

class _VoxelBackdropPainter extends CustomPainter {
  _VoxelBackdropPainter({
    required this.animation,
    required this.accent,
    required this.intensity,
    required this.showGrid,
    required this.showCubes,
  }) : super(repaint: animation);

  final Animation<double> animation;
  final Color accent;
  final double intensity;
  final bool showGrid;
  final bool showCubes;

  @override
  void paint(Canvas canvas, Size size) {
    final Rect rect = Offset.zero & size;
    final double t = animation.value * math.pi * 2;
    final double shortest = size.shortestSide;

    // Base gradient.
    canvas.drawRect(
      rect,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[
            Color(0xFF08130F),
            Color(0xFF050C0A),
            Color(0xFF030706),
          ],
          stops: <double>[0.0, 0.52, 1.0],
        ).createShader(rect),
    );

    // Large ambient glows that breathe slowly.
    _drawGlow(
      canvas,
      Offset(
        size.width * (0.84 + 0.02 * math.sin(t * 0.6)),
        size.height * (0.08 + 0.03 * math.cos(t * 0.5)),
      ),
      shortest * 0.95,
      accent.withValues(alpha: 0.20 * intensity),
    );
    _drawGlow(
      canvas,
      Offset(
        size.width * (0.06 + 0.02 * math.cos(t * 0.45)),
        size.height * (0.94 + 0.02 * math.sin(t * 0.55)),
      ),
      shortest * 0.85,
      AppColors.teal.withValues(alpha: 0.13 * intensity),
    );
    _drawGlow(
      canvas,
      Offset(
        size.width * 0.56,
        size.height * (0.48 + 0.05 * math.sin(t * 0.35)),
      ),
      shortest * 0.6,
      const Color(0xFF3DFFAD).withValues(alpha: 0.055 * intensity),
    );

    if (showGrid) {
      _drawGrid(canvas, size);
    }

    if (showCubes) {
      _drawFloatingCubes(canvas, size, t, shortest);
    }

    _drawParticles(canvas, size, t);

    // Soft vignette keeps focus on the content.
    canvas.drawRect(
      rect,
      Paint()
        ..shader = RadialGradient(
          radius: 0.95,
          colors: <Color>[
            Colors.transparent,
            Colors.black.withValues(alpha: 0.42),
          ],
          stops: const <double>[0.55, 1.0],
        ).createShader(rect),
    );
  }

  void _drawGlow(Canvas canvas, Offset center, double radius, Color color) {
    final Rect glowRect = Rect.fromCircle(center: center, radius: radius);
    canvas.drawCircle(
      center,
      radius,
      Paint()
        ..shader = RadialGradient(
          colors: <Color>[
            color,
            color.withValues(alpha: color.a * 0.35),
            color.withValues(alpha: 0),
          ],
          stops: const <double>[0.0, 0.45, 1.0],
        ).createShader(glowRect),
    );
  }

  void _drawGrid(Canvas canvas, Size size) {
    const double spacing = 64;
    final Rect rect = Offset.zero & size;
    final Paint linePaint = Paint()
      ..strokeWidth = 1
      ..shader = LinearGradient(
        begin: Alignment.topCenter,
        end: Alignment.bottomCenter,
        colors: <Color>[
          Colors.transparent,
          Colors.white.withValues(alpha: 0.045 * intensity),
        ],
        stops: const <double>[0.22, 1.0],
      ).createShader(rect);

    for (double x = spacing; x < size.width; x += spacing) {
      canvas.drawLine(Offset(x, 0), Offset(x, size.height), linePaint);
    }
    for (double y = spacing; y < size.height; y += spacing) {
      canvas.drawLine(Offset(0, y), Offset(size.width, y), linePaint);
    }
  }

  void _drawFloatingCubes(
    Canvas canvas,
    Size size,
    double t,
    double shortest,
  ) {
    for (final _FloatingCubeSpec spec in _floatingCubes) {
      final double cx =
          spec.x * size.width + math.sin(t * spec.speed + spec.phase) * 12;
      final double cy =
          spec.y * size.height +
          math.cos(t * spec.speed * 0.8 + spec.phase) * 10;
      final double radius =
          shortest * spec.radiusFactor *
          (1 + 0.04 * math.sin(t * 0.7 + spec.phase));
      paintVoxelCube(
        canvas,
        center: Offset(cx, cy),
        radius: radius,
        yaw:
            spec.yawOffset +
            math.sin(t * spec.speed + spec.phase) * spec.yawSway,
        pitch: 0.44 + 0.04 * math.sin(t * 0.4 + spec.phase),
        palette: spec.palette,
        opacity: spec.opacity * intensity.clamp(0.0, 1.2),
        showDetails: false,
      );
    }
  }

  void _drawParticles(Canvas canvas, Size size, double t) {
    for (int i = 0; i < 22; i++) {
      final double baseX = _hash(i, 1.3);
      final double baseY = _hash(i, 4.7);
      final double cycles = 1 + (_hash(i, 6.1) * 2).floorToDouble();
      final double travel =
          (animation.value * cycles + _hash(i, 8.9)) % 1.0;
      final double x =
          baseX * size.width + math.sin(t * 0.45 + i * 0.9) * 20;
      final double y = (1 - travel) * (size.height + 40) - 20;
      final double twinkle = 0.5 + 0.5 * math.sin(t * 1.4 + i * 2.1 + baseY * 3);
      final double alpha =
          (0.10 + 0.36 * _hash(i, 2.2)) * (0.3 + 0.7 * twinkle) * intensity;
      final double particleSize = 1.1 + 2.2 * _hash(i, 7.4);
      final Color color = i % 4 == 0 ? AppColors.mint : AppColors.emerald;

      if (alpha <= 0.01) {
        continue;
      }

      canvas.drawCircle(
        Offset(x, y),
        particleSize * 3.4,
        Paint()..color = color.withValues(alpha: alpha * 0.16),
      );

      if (i.isEven) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(math.pi / 4);
        canvas.drawRect(
          Rect.fromCenter(
            center: Offset.zero,
            width: particleSize * 1.3,
            height: particleSize * 1.3,
          ),
          Paint()..color = color.withValues(alpha: alpha),
        );
        canvas.restore();
      } else {
        canvas.drawCircle(
          Offset(x, y),
          particleSize * 0.65,
          Paint()..color = color.withValues(alpha: alpha),
        );
      }
    }
  }

  @override
  bool shouldRepaint(_VoxelBackdropPainter oldDelegate) {
    return oldDelegate.animation != animation ||
        oldDelegate.accent != accent ||
        oldDelegate.intensity != intensity ||
        oldDelegate.showGrid != showGrid ||
        oldDelegate.showCubes != showCubes;
  }
}
