import 'package:flutter/material.dart';

/// Tracks transient root routes so that revalidation can remove them without
/// a reverse animation. No customer content or session data is retained here.
class ProtectedPopupObserver extends NavigatorObserver {
  final Set<Route<dynamic>> _popups = {};

  @override
  void didPush(Route<dynamic> route, Route<dynamic>? previousRoute) {
    if (route is PopupRoute<dynamic>) _popups.add(route);
  }

  @override
  void didPop(Route<dynamic> route, Route<dynamic>? previousRoute) {
    _popups.remove(route);
  }

  @override
  void didRemove(Route<dynamic> route, Route<dynamic>? previousRoute) {
    _popups.remove(route);
  }

  @override
  void didReplace({Route<dynamic>? newRoute, Route<dynamic>? oldRoute}) {
    _popups.remove(oldRoute);
    if (newRoute is PopupRoute<dynamic>) _popups.add(newRoute);
  }

  void dismissAll() {
    final nav = navigator;
    if (nav == null) return;
    for (final route in _popups.toList().reversed) {
      if (route.isActive && route.navigator == nav) {
        nav.removeRoute(route);
      }
    }
    _popups.clear();
  }
}
