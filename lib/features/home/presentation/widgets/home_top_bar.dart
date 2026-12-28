import 'package:material_ui/material_ui.dart';

import '../../../../core/constants/app_info.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/widgets/ks_logo.dart';
import '../../../../core/widgets/pulse_dot.dart';

/// Brand header shared by the home screen layout.
class HomeTopBar extends StatelessWidget {
  const HomeTopBar({super.key, required this.compact});

  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Row(
      children: <Widget>[
        KsLogo(size: compact ? 34 : 42, showGlow: true),
        SizedBox(width: compact ? 10 : 12),
        Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            Text(
              AppInfo.name,
              style: TextStyle(
                fontFamily: AppFonts.display,
                fontWeight: FontWeight.w700,
                fontSize: compact ? 17 : 20,
                height: 1.05,
                letterSpacing: 0.3,
                color: AppColors.textPrimary,
              ),
            ),
            const SizedBox(height: 3),
            Text(
              'MINECRAFT LAUNCHER',
              style: TextStyle(
                fontFamily: AppFonts.body,
                fontWeight: FontWeight.w600,
                fontSize: compact ? 8 : 8.8,
                letterSpacing: compact ? 1.55 : 2.0,
                color: AppColors.textSecondary,
              ),
            ),
          ],
        ),
        const Spacer(),
        _VersionPill(compact: compact),
      ],
    );
  }
}

class _VersionPill extends StatelessWidget {
  const _VersionPill({required this.compact});

  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: EdgeInsets.fromLTRB(7, compact ? 5 : 6, 12, compact ? 5 : 6),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(100),
        color: Colors.white.withValues(alpha: 0.05),
        border: Border.all(color: Colors.white.withValues(alpha: 0.11)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          const PulseDot(size: 4.2, active: true),
          const SizedBox(width: 1),
          Text(
            compact ? 'v${AppInfo.version}' : 'FOUNDATION  •  v${AppInfo.version}',
            style: TextStyle(
              fontFamily: AppFonts.body,
              fontWeight: FontWeight.w600,
              fontSize: compact ? 8.5 : 9.2,
              letterSpacing: compact ? 0.7 : 1.15,
              color: AppColors.textPrimary.withValues(alpha: 0.84),
            ),
          ),
        ],
      ),
    );
  }
}
