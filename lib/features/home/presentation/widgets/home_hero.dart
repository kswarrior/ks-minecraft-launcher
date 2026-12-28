import 'package:material_ui/material_ui.dart';

import '../../../../core/constants/app_info.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';

/// Editorial hero copy on the home screen.
class HomeHero extends StatelessWidget {
  const HomeHero({
    super.key,
    required this.compactHeight,
    required this.narrow,
  });

  final bool compactHeight;
  final bool narrow;

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (BuildContext context, BoxConstraints constraints) {
        final double availableWidth = constraints.maxWidth.isFinite
            ? constraints.maxWidth
            : 460;
        final double titleSize;
        if (narrow) {
          titleSize = (availableWidth / 9.4).clamp(30.0, 42.0);
        } else if (compactHeight) {
          titleSize = 42;
        } else {
          titleSize = availableWidth > 560 ? 62 : 52;
        }

        final TextStyle titleStyle = TextStyle(
          fontFamily: AppFonts.display,
          fontWeight: FontWeight.w800,
          fontSize: titleSize,
          height: 1.04,
          letterSpacing: -titleSize * 0.035,
          color: AppColors.textPrimary,
        );

        return Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            _EyebrowPill(compact: compactHeight || narrow),
            SizedBox(height: compactHeight ? 9 : 14),
            Text('Your world.', style: titleStyle),
            ShaderMask(
              blendMode: BlendMode.srcIn,
              shaderCallback: (Rect bounds) =>
                  AppColors.headlineGradient.createShader(bounds),
              child: Text(
                'One tap away.',
                style: titleStyle.copyWith(color: Colors.white),
              ),
            ),
            SizedBox(height: compactHeight ? 10 : 16),
            ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 470),
              child: Text(
                'KS MCL is a focused Minecraft launcher — crafted to take you '
                'from home screen to adventure without the clutter.',
                style: TextStyle(
                  fontFamily: AppFonts.body,
                  fontWeight: FontWeight.w400,
                  fontSize: compactHeight ? 12.8 : 14.5,
                  height: 1.55,
                  color: AppColors.textSecondary,
                ),
              ),
            ),
            SizedBox(height: compactHeight ? 14 : 22),
            _StatsRow(compact: compactHeight || narrow),
            SizedBox(height: compactHeight ? 8 : 14),
            Text(
              AppInfo.legalNotice,
              style: TextStyle(
                fontFamily: AppFonts.body,
                fontWeight: FontWeight.w500,
                fontSize: compactHeight || narrow ? 9.2 : 10,
                letterSpacing: 0.1,
                color: AppColors.textTertiary.withValues(alpha: 0.9),
              ),
            ),
          ],
        );
      },
    );
  }
}

class _EyebrowPill extends StatelessWidget {
  const _EyebrowPill({required this.compact});

  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: EdgeInsets.symmetric(
        horizontal: compact ? 10 : 12,
        vertical: compact ? 6 : 7,
      ),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(100),
        color: Colors.white.withValues(alpha: 0.05),
        border: Border.all(color: Colors.white.withValues(alpha: 0.10)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          const Icon(
            Icons.auto_awesome_rounded,
            size: 12,
            color: AppColors.mint,
          ),
          const SizedBox(width: 7),
          Text(
            'A CLEANER WAY TO LAUNCH',
            style: TextStyle(
              fontFamily: AppFonts.body,
              fontWeight: FontWeight.w600,
              fontSize: compact ? 8.8 : 9.4,
              letterSpacing: compact ? 1.4 : 1.65,
              color: AppColors.textPrimary.withValues(alpha: 0.82),
            ),
          ),
        ],
      ),
    );
  }
}

class _StatsRow extends StatelessWidget {
  const _StatsRow({required this.compact});

  final bool compact;

  @override
  Widget build(BuildContext context) {
    return FittedBox(
      fit: BoxFit.scaleDown,
      alignment: Alignment.centerLeft,
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          _Stat(value: '02', label: 'FOCUSED SCREENS', compact: compact),
          _StatDivider(compact: compact),
          _Stat(value: '00', label: 'DISTRACTIONS', compact: compact),
          _StatDivider(compact: compact),
          _Stat(value: '01', label: 'TAP TO LAUNCH', compact: compact),
        ],
      ),
    );
  }
}

class _Stat extends StatelessWidget {
  const _Stat({
    required this.value,
    required this.label,
    required this.compact,
  });

  final String value;
  final String label;
  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize: MainAxisSize.min,
      children: <Widget>[
        Text(
          value,
          style: TextStyle(
            fontFamily: AppFonts.display,
            fontWeight: FontWeight.w700,
            fontSize: compact ? 15 : 18.5,
            height: 1.0,
            letterSpacing: 0.3,
            color: AppColors.textPrimary,
          ),
        ),
        const SizedBox(height: 4),
        Text(
          label,
          style: TextStyle(
            fontFamily: AppFonts.body,
            fontWeight: FontWeight.w600,
            fontSize: compact ? 7.4 : 8.2,
            letterSpacing: compact ? 1.0 : 1.25,
            color: AppColors.textSecondary.withValues(alpha: 0.82),
          ),
        ),
      ],
    );
  }
}

class _StatDivider extends StatelessWidget {
  const _StatDivider({required this.compact});

  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: 1,
      height: compact ? 24 : 30,
      margin: EdgeInsets.symmetric(horizontal: compact ? 14 : 20),
      color: Colors.white.withValues(alpha: 0.11),
    );
  }
}
