import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'src/data/gateway.dart';
import 'src/screens/app_shell.dart';
import 'src/screens/authenticated_gate.dart';
import 'src/screens/protected_popup_observer.dart';
import 'src/theme/wa_theme.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const WaLeadSaverApp(
    gateway: NativeLeadGateway(),
    requiresAuthentication: true,
  ));
}

class WaLeadSaverApp extends StatefulWidget {
  const WaLeadSaverApp({
    super.key,
    required this.gateway,
    this.isPreview = false,
    this.requiresAuthentication = false,
  });
  final LeadGateway gateway;
  final bool isPreview;
  final bool requiresAuthentication;

  @override
  State<WaLeadSaverApp> createState() => _WaLeadSaverAppState();
}

class _WaLeadSaverAppState extends State<WaLeadSaverApp> {
  final _popupObserver = ProtectedPopupObserver();

  @override
  Widget build(BuildContext context) => MaterialApp(
        navigatorObservers: [_popupObserver],
        title: 'WA Lead Saver',
        debugShowCheckedModeBanner: false,
        theme: makeWaTheme(),
        locale: const Locale('ar'),
        supportedLocales: const [Locale('ar'), Locale('en')],
        localizationsDelegates: const [
          GlobalMaterialLocalizations.delegate,
          GlobalWidgetsLocalizations.delegate,
          GlobalCupertinoLocalizations.delegate,
        ],
        builder: (context, child) => Directionality(
          textDirection: TextDirection.rtl,
          child: child ?? const SizedBox.shrink(),
        ),
        home: widget.requiresAuthentication
            ? AuthenticatedGate(gateway: widget.gateway, onLock: _popupObserver.dismissAll)
            : WaAppShell(gateway: widget.gateway, isPreview: widget.isPreview),
      );
}
