import 'package:flutter/material.dart';

import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/voxel_backdrop.dart';
import '../../launching/domain/minecraft_launch_gateway.dart';
import '../../launching/presentation/launching_page.dart';
import 'widgets/home_hero.dart';
import 'widgets/home_top_bar.dart';
import 'widgets/launch_card.dart';

/// Screen 1 of 2: the KS MCL home screen.
class HomePage extends StatefulWidget {
  const HomePage({
    super.key,
    required this.gateway,
    this.preflightDuration = const Duration(milliseconds: 3200),
  });

  final MinecraftLaunchGateway gateway;
  final Duration preflightDuration;

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> with SingleTickerProviderStateMixin {
  late final AnimationController _entrance = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1100),
  )..forward();

  @override
  void dispose() {
    _entrance.dispose();
    super.dispose();
  }

  void _openLaunchingPage() {
    Navigator.of(context).push(
      PageRouteBuilder<void>(
        transitionDuration: const Duration(milliseconds: 520),
        reverseTransitionDuration: const Duration(milliseconds: 360),
        pageBuilder:
            (
              BuildContext context,
              Animation<double> animation,
              Animation<double> secondaryAnimation,
            ) {
              return LaunchingPage(
                gateway: widget.gateway,
                preflightDuration: widget.preflightDuration,
              );
            },
        transitionsBuilder:
            (
              BuildContext context,
              Animation<double> animation,
              Animation<double> secondaryAnimation,
              Widget child,
            ) {
              final Animation<double> curved = CurvedAnimation(
                parent: animation,
                curve: Curves.easeOutCubic,
                reverseCurve: Curves.easeInCubic,
              );
              return FadeTransition(
                opacity: curved,
                child: ScaleTransition(
                  scale: Tween<double>(begin: 0.965, end: 1.0).animate(curved),
                  child: child,
                ),
              );
            },
      ),
    );
  }

  Widget _staggered({
    required double begin,
    required double end,
    required Widget child,
    Offset offset = const Offset(0, 0.06),
  }) {
    final Animation<double> curve = CurvedAnimation(
      parent: _entrance,
      curve: Interval(begin, end, curve: Curves.easeOutCubic),
    );
    return FadeTransition(
      opacity: curve,
      child: SlideTransition(
        position: Tween<Offset>(begin: offset, end: Offset.zero).animate(curve),
        child: child,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: AppColors.background,
      body: Stack(
        children: <Widget>[
          const Positioned.fill(child: VoxelBackdrop()),
          SafeArea(
            child: LayoutBuilder(
              builder: (BuildContext context, BoxConstraints constraints) {
                final double width = constraints.maxWidth;
                final double height = constraints.maxHeight;
                final bool isWide = width >= 720 && width > height * 1.15;
                return isWide
                    ? _buildWideLayout(constraints)
                    : _buildNarrowLayout(constraints);
              },
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildWideLayout(BoxConstraints constraints) {
    final double width = constraints.maxWidth;
    final double height = constraints.maxHeight;
    final bool compactHeight = height < 480;
    final double horizontal = width < 980 ? 30 : 46;
    final double vertical = compactHeight ? 10 : 22;
    final double cardWidth = (width * 0.36).clamp(300.0, 380.0).toDouble();
    final double gap = width < 900 ? 28 : 48;

    return Padding(
      padding: EdgeInsets.fromLTRB(
        horizontal,
        vertical,
        horizontal,
        vertical * 0.9,
      ),
      child: Column(
        children: <Widget>[
          _staggered(
            begin: 0.0,
            end: 0.45,
            offset: const Offset(0, -0.15),
            child: HomeTopBar(compact: compactHeight),
          ),
          SizedBox(height: compactHeight ? 2 : 8),
          Expanded(
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: <Widget>[
                Expanded(
                  child: _staggered(
                    begin: 0.12,
                    end: 0.72,
                    offset: const Offset(-0.04, 0.04),
                    child: Align(
                      alignment: Alignment.centerLeft,
                      child: SingleChildScrollView(
                        padding: const EdgeInsets.symmetric(vertical: 6),
                        child: HomeHero(
                          compactHeight: compactHeight,
                          narrow: false,
                        ),
                      ),
                    ),
                  ),
                ),
                SizedBox(width: gap),
                SizedBox(
                  width: cardWidth,
                  child: _staggered(
                    begin: 0.28,
                    end: 0.92,
                    offset: const Offset(0, 0.08),
                    child: Align(
                      alignment: Alignment.center,
                      child: ConstrainedBox(
                        constraints: const BoxConstraints(maxHeight: 520),
                        child: LaunchCard(onLaunch: _openLaunchingPage),
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildNarrowLayout(BoxConstraints constraints) {
    final double width = constraints.maxWidth;
    final double height = constraints.maxHeight;
    final double horizontal = (width * 0.055).clamp(18.0, 32.0).toDouble();
    final bool compact = width < 370;
    final double cardHeight = (height * 0.46).clamp(350.0, 430.0).toDouble();

    return SingleChildScrollView(
      padding: EdgeInsets.fromLTRB(horizontal, 14, horizontal, 24),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          _staggered(
            begin: 0.0,
            end: 0.45,
            offset: const Offset(0, -0.15),
            child: HomeTopBar(compact: compact),
          ),
          const SizedBox(height: 26),
          _staggered(
            begin: 0.12,
            end: 0.72,
            child: HomeHero(compactHeight: false, narrow: true),
          ),
          const SizedBox(height: 22),
          _staggered(
            begin: 0.28,
            end: 0.92,
            offset: const Offset(0, 0.08),
            child: LaunchCard(
              onLaunch: _openLaunchingPage,
              height: cardHeight,
            ),
          ),
        ],
      ),
    );
  }
}
