import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../../../core/constants/app_info.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/ks_logo.dart';
import '../../../core/widgets/voxel_backdrop.dart';
import '../domain/minecraft_launch_gateway.dart';
import 'launch_controller.dart';
import 'widgets/launch_status_panel.dart';
import 'widgets/launch_visual.dart';

/// Screen 2 of 2: the focused Minecraft launching experience.
class LaunchingPage extends StatefulWidget {
  const LaunchingPage({
    super.key,
    required this.gateway,
    this.preflightDuration = const Duration(milliseconds: 3200),
  });

  final MinecraftLaunchGateway gateway;
  final Duration preflightDuration;

  @override
  State<LaunchingPage> createState() => _LaunchingPageState();
}

class _LaunchingPageState extends State<LaunchingPage>
    with SingleTickerProviderStateMixin {
  late final LaunchController _controller;

  @override
  void initState() {
    super.initState();
    _controller = LaunchController(
      gateway: widget.gateway,
      vsync: this,
      preflightDuration: widget.preflightDuration,
    )..start();
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: AppColors.background,
      body: Stack(
        children: <Widget>[
          const Positioned.fill(
            child: VoxelBackdrop(intensity: 0.82, showCubes: true),
          ),
          SafeArea(
            child: LayoutBuilder(
              builder: (BuildContext context, BoxConstraints constraints) {
                final double width = constraints.maxWidth;
                final double height = constraints.maxHeight;
                final bool compactHeight = height < 460;
                final double horizontal = (width * 0.045).clamp(18.0, 40.0);
                final double vertical = compactHeight ? 10 : 18;

                return Padding(
                  padding: EdgeInsets.fromLTRB(
                    horizontal,
                    vertical,
                    horizontal,
                    vertical,
                  ),
                  child: Column(
                    children: <Widget>[
                      _LaunchingHeader(
                        compact: compactHeight,
                        onClose: () => Navigator.of(context).maybePop(),
                      ),
                      SizedBox(height: compactHeight ? 4 : 10),
                      Expanded(
                        child: LayoutBuilder(
                          builder:
                              (
                                BuildContext context,
                                BoxConstraints body,
                              ) {
                                final bool isWide =
                                    body.maxWidth >= 700 &&
                                    body.maxWidth > body.maxHeight * 1.05;
                                return isWide
                                    ? _buildWide(body, compactHeight)
                                    : _buildNarrow(body, compactHeight);
                              },
                        ),
                      ),
                    ],
                  ),
                );
              },
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildWide(BoxConstraints body, bool compactHeight) {
    final double gap = (body.maxWidth * 0.05).clamp(24.0, 56.0);
    final double visualSize = math
        .min(body.maxHeight * 0.94, body.maxWidth * 0.42)
        .clamp(140.0, 360.0);
    final double panelWidth = math.min(
      430.0,
      math.max(260.0, body.maxWidth - visualSize - gap),
    );
    final bool dense = compactHeight || panelWidth < 360;

    return Center(
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          SizedBox.square(
            dimension: visualSize,
            child: const LaunchVisual(),
          ),
          SizedBox(width: gap),
          SizedBox(
            width: panelWidth,
            height: body.maxHeight,
            child: Center(
              child: SingleChildScrollView(
                padding: const EdgeInsets.symmetric(vertical: 4),
                child: LaunchStatusPanel(
                  controller: _controller,
                  compact: dense,
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildNarrow(BoxConstraints body, bool compactHeight) {
    final double visualSize = math
        .min(body.maxWidth * 0.62, body.maxHeight * 0.34)
        .clamp(140.0, 260.0);
    final bool dense = compactHeight || body.maxWidth < 355;

    return SingleChildScrollView(
      child: ConstrainedBox(
        constraints: BoxConstraints(minHeight: body.maxHeight),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: <Widget>[
            SizedBox.square(
              dimension: visualSize,
              child: const LaunchVisual(),
            ),
            SizedBox(height: compactHeight ? 8 : 12),
            LaunchStatusPanel(controller: _controller, compact: dense),
          ],
        ),
      ),
    );
  }
}

class _LaunchingHeader extends StatelessWidget {
  const _LaunchingHeader({required this.compact, required this.onClose});

  final bool compact;
  final VoidCallback onClose;

  @override
  Widget build(BuildContext context) {
    return Row(
      children: <Widget>[
        KsLogo(size: compact ? 32 : 36, showGlow: true),
        const SizedBox(width: 10),
        Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            Text(
              AppInfo.name,
              style: TextStyle(
                fontFamily: AppFonts.display,
                fontWeight: FontWeight.w700,
                fontSize: compact ? 16 : 18,
                height: 1.05,
                letterSpacing: 0.2,
                color: AppColors.textPrimary,
              ),
            ),
            const SizedBox(height: 2),
            Text(
              'LAUNCHING',
              style: TextStyle(
                fontFamily: AppFonts.body,
                fontWeight: FontWeight.w600,
                fontSize: compact ? 8 : 8.5,
                letterSpacing: 1.9,
                color: AppColors.textSecondary,
              ),
            ),
          ],
        ),
        const Spacer(),
        IconButton(
          key: const Key('launching_close_button'),
          onPressed: onClose,
          tooltip: 'Back to home',
          icon: const Icon(Icons.close_rounded, size: 20),
          style: IconButton.styleFrom(
            foregroundColor: AppColors.textPrimary,
            backgroundColor: Colors.white.withValues(alpha: 0.06),
            fixedSize: Size.square(compact ? 36 : 40),
            minimumSize: Size.square(compact ? 36 : 40),
            padding: EdgeInsets.zero,
            shape: const CircleBorder(),
            side: BorderSide(color: Colors.white.withValues(alpha: 0.13)),
          ),
        ),
      ],
    );
  }
}
