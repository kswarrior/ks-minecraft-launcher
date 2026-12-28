import 'dart:math' as math;
import 'dart:ui' as ui;

import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

/// Colors for the six faces of the KS MCL voxel cube.
class VoxelCubePalette {
  const VoxelCubePalette({
    this.top = const Color(0xFFCFFF9F),
    this.front = const Color(0xFF6CF0A5),
    this.right = const Color(0xFF34D59A),
    this.left = const Color(0xFF18AF83),
    this.back = const Color(0xFF0E8164),
    this.bottom = const Color(0xFF085442),
  });

  final Color top;
  final Color front;
  final Color right;
  final Color left;
  final Color back;
  final Color bottom;

  static const VoxelCubePalette emerald = VoxelCubePalette();

  static const VoxelCubePalette mist = VoxelCubePalette(
    top: Color(0xFFE5FFD0),
    front: Color(0xFFB7F5D2),
    right: Color(0xFF8DE6C2),
    left: Color(0xFF69D3B2),
    back: Color(0xFF4EB89C),
    bottom: Color(0xFF369786),
  );
}

class _Vec3 {
  const _Vec3(this.x, this.y, this.z);

  final double x;
  final double y;
  final double z;
}

class _FaceDef {
  const _FaceDef(this.name, this.indices, this.normal, this.patchIndices);

  final String name;
  final List<int> indices;
  final _Vec3 normal;
  final List<int> patchIndices;
}

// Vertices are ordered: bottom/back-left ... top/front-right.
const List<_Vec3> _cubeVertices = <_Vec3>[
  _Vec3(-1, -1, -1), // 0
  _Vec3(1, -1, -1), // 1
  _Vec3(1, 1, -1), // 2
  _Vec3(-1, 1, -1), // 3
  _Vec3(-1, -1, 1), // 4
  _Vec3(1, -1, 1), // 5
  _Vec3(1, 1, 1), // 6
  _Vec3(-1, 1, 1), // 7
];

const List<_FaceDef> _faces = <_FaceDef>[
  _FaceDef('top', <int>[3, 2, 6, 7], _Vec3(0, 1, 0), <int>[]),
  _FaceDef('front', <int>[4, 5, 6, 7], _Vec3(0, 0, 1), <int>[1, 2, 3]),
  _FaceDef('right', <int>[5, 1, 2, 6], _Vec3(1, 0, 0), <int>[0, 2]),
  _FaceDef('left', <int>[0, 4, 7, 3], _Vec3(-1, 0, 0), <int>[1, 3]),
  _FaceDef('back', <int>[1, 0, 3, 2], _Vec3(0, 0, -1), <int>[]),
  _FaceDef('bottom', <int>[0, 1, 5, 4], _Vec3(0, -1, 0), <int>[]),
];

const List<List<double>> _pixelPatches = <List<double>>[
  // u, v, size
  <double>[0.16, 0.20, 0.17],
  <double>[0.57, 0.37, 0.13],
  <double>[0.34, 0.64, 0.16],
  <double>[0.74, 0.68, 0.12],
];

_Vec3 _rotate(_Vec3 v, double yaw, double pitch) {
  final double cosY = math.cos(yaw);
  final double sinY = math.sin(yaw);
  final double x1 = v.x * cosY + v.z * sinY;
  final double z1 = -v.x * sinY + v.z * cosY;

  final double cosP = math.cos(pitch);
  final double sinP = math.sin(pitch);
  final double y2 = v.y * cosP - z1 * sinP;
  final double z2 = v.y * sinP + z1 * cosP;
  return _Vec3(x1, y2, z2);
}

double _dot(_Vec3 a, _Vec3 b) => a.x * b.x + a.y * b.y + a.z * b.z;

Color _faceColor(String name, VoxelCubePalette palette) {
  return switch (name) {
    'top' => palette.top,
    'front' => palette.front,
    'right' => palette.right,
    'left' => palette.left,
    'back' => palette.back,
    _ => palette.bottom,
  };
}

Offset _lerp(Offset a, Offset b, double t) => Offset(
  a.dx + (b.dx - a.dx) * t,
  a.dy + (b.dy - a.dy) * t,
);

Offset _bilerp(List<Offset> quad, double u, double v) {
  final Offset top = _lerp(quad[0], quad[1], u);
  final Offset bottom = _lerp(quad[3], quad[2], u);
  return _lerp(top, bottom, v);
}

/// Draws a shaded, perspective-projected voxel cube with subtle pixel facets.
///
/// [center] is the cube centre in canvas coordinates and [radius] is the half
/// edge length before projection. [yaw] and [pitch] are expressed in radians.
void paintVoxelCube(
  Canvas canvas, {
  required Offset center,
  required double radius,
  required double yaw,
  double pitch = 0.42,
  double perspective = 5.6,
  VoxelCubePalette palette = VoxelCubePalette.emerald,
  double opacity = 1.0,
  bool showDetails = true,
  bool showGlow = false,
  bool showShadow = false,
  Color glowColor = AppColors.emerald,
}) {
  if (radius <= 0 || opacity <= 0) {
    return;
  }

  if (showGlow) {
    final Rect glowRect = Rect.fromCircle(
      center: center,
      radius: radius * 2.5,
    );
    final Paint glowPaint = Paint()
      ..shader = RadialGradient(
        colors: <Color>[
          glowColor.withValues(alpha: 0.30 * opacity),
          glowColor.withValues(alpha: 0.10 * opacity),
          Colors.transparent,
        ],
        stops: const <double>[0.0, 0.46, 1.0],
      ).createShader(glowRect);
    canvas.drawCircle(center, radius * 2.5, glowPaint);
  }

  if (showShadow) {
    final Rect shadowRect = Rect.fromCenter(
      center: Offset(center.dx, center.dy + radius * 1.16),
      width: radius * 1.9,
      height: radius * 0.44,
    );
    final Paint shadowPaint = Paint()
      ..shader = RadialGradient(
        colors: <Color>[
          Colors.black.withValues(alpha: 0.42 * opacity),
          Colors.black.withValues(alpha: 0.16 * opacity),
          Colors.transparent,
        ],
        stops: const <double>[0.0, 0.55, 1.0],
      ).createShader(shadowRect);
    canvas.drawOval(shadowRect, shadowPaint);
  }

  final List<_Vec3> rotated = _cubeVertices
      .map((_Vec3 v) => _rotate(v, yaw, pitch))
      .toList(growable: false);

  final List<Offset> projected = rotated.map((_Vec3 v) {
    final double factor = perspective / (perspective - v.z);
    return Offset(
      center.dx + v.x * radius * factor,
      center.dy - v.y * radius * factor,
    );
  }).toList(growable: false);

  final _Vec3 camera = _Vec3(0, 0, perspective);

  final List<_FaceDef> visible = <_FaceDef>[];
  for (final _FaceDef face in _faces) {
    final _Vec3 normal = _rotate(face.normal, yaw, pitch);
    final _Vec3 centerPoint = _Vec3(
      face.indices
              .map((int i) => rotated[i].x)
              .reduce((double a, double b) => a + b) /
          4,
      face.indices
              .map((int i) => rotated[i].y)
              .reduce((double a, double b) => a + b) /
          4,
      face.indices
              .map((int i) => rotated[i].z)
              .reduce((double a, double b) => a + b) /
          4,
    );
    final _Vec3 view = _Vec3(
      camera.x - centerPoint.x,
      camera.y - centerPoint.y,
      camera.z - centerPoint.z,
    );
    if (_dot(normal, view) > 0) {
      visible.add(face);
    }
  }

  visible.sort((_FaceDef a, _FaceDef b) {
    double depth(_FaceDef face) {
      return face.indices
              .map((int i) => rotated[i].z)
              .reduce((double x, double y) => x + y) /
          4;
    }

    return depth(a).compareTo(depth(b));
  });

  for (final _FaceDef face in visible) {
    final List<Offset> quad = face.indices
        .map((int i) => projected[i])
        .toList(growable: false);
    final Color base = _faceColor(face.name, palette);
    final Color fill = base.withValues(alpha: base.a * opacity);

    final Path path = Path()
      ..moveTo(quad[0].dx, quad[0].dy)
      ..lineTo(quad[1].dx, quad[1].dy)
      ..lineTo(quad[2].dx, quad[2].dy)
      ..lineTo(quad[3].dx, quad[3].dy)
      ..close();

    final Offset gradientStart = quad[0];
    final Offset gradientEnd = quad[2];
    final Paint fillPaint = Paint()
      ..shader = ui.Gradient.linear(gradientStart, gradientEnd, <Color>[
        Color.lerp(fill, Colors.white, 0.10)!.withValues(alpha: fill.a),
        fill,
      ]);
    canvas.drawPath(path, fillPaint);

    if (showDetails) {
      for (final int patchIndex in face.patchIndices) {
        final List<double> patch = _pixelPatches[patchIndex];
        final double u = patch[0];
        final double v = patch[1];
        final double s = patch[2];
        final Offset a = _bilerp(quad, u, v);
        final Offset b = _bilerp(quad, u + s, v);
        final Offset c = _bilerp(quad, u + s, v + s);
        final Offset d = _bilerp(quad, u, v + s);
        final bool lightPatch = patchIndex.isEven;
        final Paint patchPaint = Paint()
          ..color = (lightPatch ? Colors.white : Colors.black).withValues(
            alpha: (lightPatch ? 0.16 : 0.12) * opacity,
          );
        canvas.drawPath(
          Path()
            ..moveTo(a.dx, a.dy)
            ..lineTo(b.dx, b.dy)
            ..lineTo(c.dx, c.dy)
            ..lineTo(d.dx, d.dy)
            ..close(),
          patchPaint,
        );
      }
    }

    final Paint edgePaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = math.max(0.8, radius * 0.018)
      ..strokeJoin = StrokeJoin.round
      ..color = Colors.white.withValues(alpha: 0.20 * opacity);
    canvas.drawPath(path, edgePaint);
  }
}

/// A continuously animated voxel cube that fills its parent's bounds.
class VoxelCubeView extends StatelessWidget {
  const VoxelCubeView({
    super.key,
    required this.animation,
    this.turnsPerCycle = 1,
    this.yawOscillation = 0,
    this.yawOffset = -0.62,
    this.pitch = 0.42,
    this.bobFraction = 0.025,
    this.scaleFraction = 0.68,
    this.showDetails = true,
    this.showGlow = true,
    this.showShadow = true,
    this.palette = VoxelCubePalette.emerald,
    this.glowColor = AppColors.emerald,
  });

  /// Normalised looping animation (0..1).
  final Animation<double> animation;

  /// Full yaw rotations per animation cycle.
  final double turnsPerCycle;

  /// Sinusoidal yaw sway (radians) layered on top of the rotation.
  final double yawOscillation;
  final double yawOffset;
  final double pitch;
  final double bobFraction;
  final double scaleFraction;
  final bool showDetails;
  final bool showGlow;
  final bool showShadow;
  final VoxelCubePalette palette;
  final Color glowColor;

  @override
  Widget build(BuildContext context) {
    return CustomPaint(
      painter: _VoxelCubePainter(
        animation: animation,
        turnsPerCycle: turnsPerCycle,
        yawOscillation: yawOscillation,
        yawOffset: yawOffset,
        pitch: pitch,
        bobFraction: bobFraction,
        scaleFraction: scaleFraction,
        showDetails: showDetails,
        showGlow: showGlow,
        showShadow: showShadow,
        palette: palette,
        glowColor: glowColor,
      ),
      child: const SizedBox.expand(),
    );
  }
}

class _VoxelCubePainter extends CustomPainter {
  _VoxelCubePainter({
    required this.animation,
    required this.turnsPerCycle,
    required this.yawOscillation,
    required this.yawOffset,
    required this.pitch,
    required this.bobFraction,
    required this.scaleFraction,
    required this.showDetails,
    required this.showGlow,
    required this.showShadow,
    required this.palette,
    required this.glowColor,
  }) : super(repaint: animation);

  final Animation<double> animation;
  final double turnsPerCycle;
  final double yawOscillation;
  final double yawOffset;
  final double pitch;
  final double bobFraction;
  final double scaleFraction;
  final bool showDetails;
  final bool showGlow;
  final bool showShadow;
  final VoxelCubePalette palette;
  final Color glowColor;

  @override
  void paint(Canvas canvas, Size size) {
    final double phase = animation.value * math.pi * 2;
    final double minSide = math.min(size.width, size.height);
    final double bob = math.sin(phase * 2) * minSide * bobFraction;
    final double pulse = 1 + 0.022 * math.sin(phase * 2 + 0.7);
    final double radius = minSide * scaleFraction * 0.5 * pulse;

    paintVoxelCube(
      canvas,
      center: Offset(size.width / 2, size.height / 2 + bob),
      radius: radius,
      yaw:
          yawOffset +
          phase * turnsPerCycle +
          yawOscillation * math.sin(phase),
      pitch: pitch + 0.03 * math.sin(phase),
      palette: palette,
      showDetails: showDetails,
      showGlow: showGlow,
      showShadow: showShadow,
      glowColor: glowColor,
    );
  }

  @override
  bool shouldRepaint(_VoxelCubePainter oldDelegate) {
    return oldDelegate.animation != animation ||
        oldDelegate.turnsPerCycle != turnsPerCycle ||
        oldDelegate.yawOscillation != yawOscillation ||
        oldDelegate.yawOffset != yawOffset ||
        oldDelegate.pitch != pitch ||
        oldDelegate.bobFraction != bobFraction ||
        oldDelegate.scaleFraction != scaleFraction ||
        oldDelegate.showDetails != showDetails ||
        oldDelegate.showGlow != showGlow ||
        oldDelegate.showShadow != showShadow ||
        oldDelegate.palette != palette ||
        oldDelegate.glowColor != glowColor;
  }
}
