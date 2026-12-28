import 'package:material_ui/material_ui.dart';

import 'core/constants/app_info.dart';
import 'core/theme/app_theme.dart';
import 'features/home/presentation/home_page.dart';
import 'features/launching/domain/minecraft_launch_gateway.dart';

/// Root widget for KS MCL.
class KsMclApp extends StatelessWidget {
  const KsMclApp({
    super.key,
    required this.gateway,
    this.preflightDuration = const Duration(milliseconds: 3200),
  });

  /// Platform integration used when the user starts the launch flow.
  final MinecraftLaunchGateway gateway;

  /// Duration of the launching screen's preflight progress animation.
  final Duration preflightDuration;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: AppInfo.name,
      debugShowCheckedModeBanner: false,
      theme: AppTheme.dark,
      home: HomePage(
        gateway: gateway,
        preflightDuration: preflightDuration,
      ),
    );
  }
}
