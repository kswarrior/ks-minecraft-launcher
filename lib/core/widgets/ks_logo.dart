import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

/// The original KS MCL brand mark: a glowing voxel cube inside a rounded tile.
class KsLogo extends StatelessWidget {
  const KsLogo({super.key, this.size = 40, this.showGlow = false});

  final double size;
  final bool showGlow;

  @override
  Widget build(BuildContext context) {
    final double radius = size * 0.29;
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(radius),
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[Color(0xFF1B4032), Color(0xFF0A1A15)],
        ),
        border: Border.all(
          color: Colors.white.withValues(alpha: 0.16),
          width: math.max(1, size * 0.022),
        ),
        boxShadow: showGlow
            ? <BoxShadow>[
                BoxShadow(
                  color: AppColors.emerald.withValues(alpha: 0.30),
                  blurRadius: size * 0.55,
                  spreadRadius: -size * 0.08,
                ),
              ]
            : null,
      ),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(radius - 1),
        child: CustomPaint(painter: const _KsLogoPainter()),
      ),
    );
  }
}

class _KsLogoPainter extends CustomPainter {
  const _KsLogoPainter();

  @override
  void paint(Canvas canvas, Size size) {
    final double s = size.shortestSide;
    final double cx = s * 0.48;
    final double cy = s * 0.50;

    // Soft inner glow.
    final Rect glowRect = Rect.fromCircle(
      center: Offset(s * 0.28, s * 0.18),
      radius: s * 0.78,
    );
    canvas.drawRect(
      Offset.zero & size,
      Paint()
        ..shader = RadialGradient(
          colors: <Color>[
            const Color(0xFF3C8A67).withValues(alpha: 0.42),
            Colors.transparent,
          ],
        ).createShader(glowRect),
    );

    // Contact shadow beneath the cube.
    final Rect shadowRect = Rect.fromCenter(
      center: Offset(cx, cy + s * 0.285),
      width: s * 0.52,
      height: s * 0.13,
    );
    canvas.drawOval(
      shadowRect,
      Paint()
        ..shader = RadialGradient(
          colors: <Color>[
            Colors.black.withValues(alpha: 0.45),
            Colors.transparent,
          ],
        ).createShader(shadowRect),
    );

    final Offset top = Offset(cx, cy - s * 0.31);
    final Offset right = Offset(cx + s * 0.27, cy - s * 0.165);
    final Offset middle = Offset(cx, cy - s * 0.02);
    final Offset left = Offset(cx - s * 0.27, cy - s * 0.165);
    final double drop = s * 0.26;
    final Offset leftBottom = left + Offset(0, drop);
    final Offset middleBottom = middle + Offset(0, drop);
    final Offset rightBottom = right + Offset(0, drop);

    // Left face.
    final Path leftFace = Path()
      ..moveTo(left.dx, left.dy)
      ..lineTo(middle.dx, middle.dy)
      ..lineTo(middleBottom.dx, middleBottom.dy)
      ..lineTo(leftBottom.dx, leftBottom.dy)
      ..close();
    canvas.drawPath(
      leftFace,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[Color(0xFF7BF2AC), Color(0xFF30CE8D)],
        ).createShader(Rect.fromPoints(left, middleBottom)),
    );

    // Right face.
    final Path rightFace = Path()
      ..moveTo(middle.dx, middle.dy)
      ..lineTo(right.dx, right.dy)
      ..lineTo(rightBottom.dx, rightBottom.dy)
      ..lineTo(middleBottom.dx, middleBottom.dy)
      ..close();
    canvas.drawPath(
      rightFace,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[Color(0xFF22BE92), Color(0xFF0E7E66)],
        ).createShader(Rect.fromPoints(middle, rightBottom)),
    );

    // Top face.
    final Path topFace = Path()
      ..moveTo(top.dx, top.dy)
      ..lineTo(right.dx, right.dy)
      ..lineTo(middle.dx, middle.dy)
      ..lineTo(left.dx, left.dy)
      ..close();
    canvas.drawPath(
      topFace,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[Color(0xFFE9FFC8), Color(0xFFB8FA8B)],
        ).createShader(Rect.fromPoints(top, middle)),
    );

    // Pixel facets for a blocky feel.
    void drawFacet(
      Offset origin,
      Offset u,
      Offset v,
      Color color,
      double inset,
    ) {
      final Offset a = origin + u * inset + v * inset;
      final Offset b = origin + u * (inset + 0.16) + v * inset;
      final Offset c = origin + u * (inset + 0.16) + v * (inset + 0.16);
      final Offset d = origin + u * inset + v * (inset + 0.16);
      canvas.drawPath(
        Path()
          ..moveTo(a.dx, a.dy)
          ..lineTo(b.dx, b.dy)
          ..lineTo(c.dx, c.dy)
          ..lineTo(d.dx, d.dy)
          ..close(),
        Paint()..color = color,
      );
    }

    drawFacet(
      left,
      middle - left,
      leftBottom - left,
      Colors.white.withValues(alpha: 0.16),
      0.22,
    );
    drawFacet(
      left,
      middle - left,
      leftBottom - left,
      Colors.black.withValues(alpha: 0.12),
      0.58,
    );
    drawFacet(
      middle,
      right - middle,
      middleBottom - middle,
      Colors.black.withValues(alpha: 0.14),
      0.34,
    );
    drawFacet(
      top,
      right - top,
      middle - right,
      Colors.white.withValues(alpha: 0.30),
      0.36,
    );

    // Crisp edges.
    final Paint edgePaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = math.max(0.9, s * 0.014)
      ..strokeJoin = StrokeJoin.round
      ..color = Colors.white.withValues(alpha: 0.26);
    canvas.drawPath(topFace, edgePaint);
    canvas.drawPath(leftFace, edgePaint);
    canvas.drawPath(rightFace, edgePaint);

    // Sparkle accent.
    final Offset sparkleCenter = Offset(cx + s * 0.32, cy - s * 0.32);
    final double sparkleRadius = s * 0.075;
    final Path sparkle = Path()
      ..moveTo(sparkleCenter.dx, sparkleCenter.dy - sparkleRadius)
      ..quadraticBezierTo(
        sparkleCenter.dx + sparkleRadius * 0.18,
        sparkleCenter.dy - sparkleRadius * 0.18,
        sparkleCenter.dx + sparkleRadius,
        sparkleCenter.dy,
      )
      ..quadraticBezierTo(
        sparkleCenter.dx + sparkleRadius * 0.18,
        sparkleCenter.dy + sparkleRadius * 0.18,
        sparkleCenter.dx,
        sparkleCenter.dy + sparkleRadius,
      )
      ..quadraticBezierTo(
        sparkleCenter.dx - sparkleRadius * 0.18,
        sparkleCenter.dy + sparkleRadius * 0.18,
        sparkleCenter.dx - sparkleRadius,
        sparkleCenter.dy,
      )
      ..quadraticBezierTo(
        sparkleCenter.dx - sparkleRadius * 0.18,
        sparkleCenter.dy - sparkleRadius * 0.18,
        sparkleCenter.dx,
        sparkleCenter.dy - sparkleRadius,
      )
      ..close();
    canvas.drawPath(sparkle, Paint()..color = Colors.white.withValues(alpha: 0.92));
  }

  @override
  bool shouldRepaint(covariant _KsLogoPainter oldDelegate) => false;
}
