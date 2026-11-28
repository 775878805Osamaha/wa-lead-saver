import 'package:flutter/material.dart';
import '../data/gateway.dart';
import '../theme/wa_theme.dart';
import '../widgets/shared.dart';

class SettingsPage extends StatefulWidget {
  const SettingsPage({
    super.key, required this.gateway, this.isPreview = false,
  });
  final LeadGateway gateway;
  final bool isPreview;

  @override
  State<SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<SettingsPage> with WidgetsBindingObserver {
  Map<String, bool> _settings = {};
  late Future<AccountInfo> _accountInfo;
  final TextEditingController _countryCodeController = TextEditingController();
  bool _countryLoading = true;
  bool _countrySaving = false;
  bool _countryDirty = false;
  String? _persistedCountryCode;
  String? _countryError;
  bool _loading = true;
  bool _hasLoadedSettings = false;
  String? _saving;
  String? _error;
  int _settingsGeneration = 0;
  int _countryGeneration = 0;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _accountInfo = widget.gateway.loadAccountInfo();
    _load();
    _loadCountryCode();
  }

  Future<void> _load() async {
    if (_saving != null) return;
    final generation = ++_settingsGeneration;
    setState(() { _loading = true; _error = null; });
    try {
      final values = await widget.gateway.loadSettings();
      if (!mounted || generation != _settingsGeneration) return;
      setState(() {
        _settings = values;
        _hasLoadedSettings = true;
      });
    } catch (_) {
      if (mounted && generation == _settingsGeneration) {
        setState(() => _error =
          'تعذر جلب الإعدادات من Android. لم يتم تغيير أي تفضيل.');
      }
    } finally {
      if (mounted && generation == _settingsGeneration) setState(() => _loading = false);
    }
  }

  Future<void> _change(String key, bool next) async {
    if (_saving != null) return;
    ++_settingsGeneration;
    setState(() => _saving = key);
    try {
      await widget.gateway.changeSetting(key, next);
      if (!mounted) return;
      setState(() => _settings = {..._settings, key: next});
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('تعذر تأكيد حفظ الإعداد؛ حدّث الإعدادات للتحقق')),
      );
    } finally {
      if (mounted) setState(() => _saving = null);
    }
  }

  Future<void> _loadCountryCode() async {
    if (_countrySaving) return;
    final generation = ++_countryGeneration;
    if (mounted) setState(() {
      _countryLoading = true;
      _countryError = null;
    });
    try {
      final code = await widget.gateway.loadCountryCode();
      if (!mounted || generation != _countryGeneration) return;
      _persistedCountryCode = code;
      if (!_countryDirty) _countryCodeController.text = code;
    } catch (_) {
      if (mounted && generation == _countryGeneration) {
        setState(() => _countryError = 'تعذر قراءة رمز الدولة من Android');
      }
    } finally {
      if (mounted && generation == _countryGeneration) setState(() => _countryLoading = false);
    }
  }

  bool _validCountryCode(String value) {
    if (value.length < 2 || value.length > 5 || !value.startsWith('+')) {
      return false;
    }
    final digits = value.codeUnits.skip(1);
    return value.codeUnitAt(1) != 48 &&
        digits.every((digit) => digit >= 48 && digit <= 57);
  }

  Future<void> _saveCountryCode() async {
    if (_countrySaving || _countryLoading) return;
    final code = _countryCodeController.text.trim();
    if (!_validCountryCode(code)) {
      setState(() => _countryError = 'الرمز غير صالح، مثال: +967');
      return;
    }
    ++_countryGeneration;
    setState(() {
      _countrySaving = true;
      _countryError = null;
    });
    try {
      await widget.gateway.changeCountryCode(code);
      if (!mounted) return;
      setState(() {
        _persistedCountryCode = code;
        _countryDirty = false;
        _countryCodeController.text = code;
      });
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('تم حفظ رمز الدولة الافتراضي')),
      );
    } catch (_) {
      if (mounted) {
        setState(() => _countryError = 'تعذر تأكيد حفظ الرمز؛ حدّث الإعدادات للتحقق');
      }
    } finally {
      if (mounted) setState(() => _countrySaving = false);
    }
  }

  Widget _countryCodeCard() => Card(
    child: Padding(
      padding: const EdgeInsets.all(12),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        const Text('رمز الدولة الافتراضي', style: TextStyle(
          fontSize: 14, fontWeight: FontWeight.w800,
        )),
        const SizedBox(height: 4),
        const Text('يستخدم عند إدخال أرقام محلية، مثل +967',
          style: TextStyle(fontSize: 12, color: WaPalette.muted)),
        const SizedBox(height: 8),
        Row(children: [
          Expanded(child: TextField(
            key: const Key('country_code_input'),
            controller: _countryCodeController,
            onChanged: (value) => setState(() {
              _countryDirty = value.trim() != _persistedCountryCode;
              _countryError = null;
            }),
            enabled: !_countryLoading && !_countrySaving,
            keyboardType: TextInputType.phone,
            textDirection: TextDirection.ltr,
            maxLength: 5,
            decoration: InputDecoration(
              isDense: true, counterText: '', hintText: '+967',
              errorText: _countryError,
            ),
          )),
          const SizedBox(width: 8),
          FilledButton(
            key: const Key('save_country_code'),
            onPressed: _countryLoading || _countrySaving ? null : _saveCountryCode,
            child: const Text('حفظ'),
          ),
        ]),
        if (_countryDirty) ...[
          const SizedBox(height: 6),
          const Text('تعديل غير محفوظ', style: TextStyle(color: WaPalette.amber)),
          TextButton(
            key: const Key('discard_country_code'),
            onPressed: _countryLoading || _countrySaving || _persistedCountryCode == null ? null : () {
              setState(() {
                _countryCodeController.text = _persistedCountryCode!;
                _countryDirty = false;
                _countryError = null;
              });
            },
            child: const Text('إلغاء التعديل'),
          ),
        ],
      ]),
    ),
  );

  Future<void> _openPermissionSettings(String permission) async {
    if (widget.isPreview) return;
    try {
      await widget.gateway.openPermissionSettings(permission);
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('تعذر فتح إعدادات الصلاحية في Android')),
      );
    }
  }

  void _refreshAccount() {
    final next = widget.gateway.loadAccountInfo();
    if (!mounted) return;
    setState(() {
      _accountInfo = next;
    });
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _refreshAccount();
      if (_saving == null) _load();
      _loadCountryCode();
    }
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _countryCodeController.dispose();
    super.dispose();
  }

  Future<void> _returnToNative() async {
    try {
      await widget.gateway.returnToNative();
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text(
          'تعذر العودة إلى التطبيق الأصلي من هذه النسخة',
        )),
      );
    }
  }

  Widget _accountCard() => FutureBuilder<AccountInfo>(
    future: _accountInfo,
    builder: (context, snapshot) {
      final info = snapshot.connectionState == ConnectionState.done
          ? snapshot.data : null;
      return Card(
        key: const Key('account_license_card'),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(14, 12, 14, 12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Row(children: [
                Icon(Icons.verified_user_outlined, color: WaPalette.green),
                SizedBox(width: 8),
                Text('الحساب والترخيص', style: TextStyle(
                  fontWeight: FontWeight.w800, fontSize: 16,
                )),
              ]),
              const SizedBox(height: 8),
              if (snapshot.hasError)
                const Text('تعذر قراءة حالة الحساب من Android',
                  style: TextStyle(color: WaPalette.red))
              else if (info == null)
                const LinearProgressIndicator()
              else ...[
                Text(info.licenseStatus.isEmpty ? 'حالة غير معروفة' : info.licenseStatus,
                  key: const Key('license_status'),
                  style: TextStyle(
                    fontWeight: FontWeight.w800,
                    color: info.canSaveContacts
                        ? WaPalette.green : WaPalette.amber,
                  )),
                if (info.email.isNotEmpty) ...[
                  const SizedBox(height: 5),
                  Text(info.email, maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    textDirection: TextDirection.ltr,
                    style: const TextStyle(fontSize: 13),
                  ),
                ],
                if (info.accountNumber.isNotEmpty)
                  Text(info.accountNumber, maxLines: 1,
                    overflow: TextOverflow.ellipsis),
                Text(info.role, style: const TextStyle(
                  fontSize: 12, color: WaPalette.muted,
                )),
                if (info.licenseMessage.isNotEmpty)
                  Text(info.licenseMessage, style: const TextStyle(
                    fontSize: 12, color: WaPalette.muted,
                  )),
              ],
              if (!widget.isPreview) ...[
                const SizedBox(height: 8),
                OutlinedButton.icon(
                  key: const Key('return_to_native'),
                  onPressed: _returnToNative,
                  icon: const Icon(Icons.arrow_back),
                  label: const Text('العودة لإدارة الحساب'),
                ),
              ],
            ],
          ),
        ),
      );
    },
  );

  Widget _permissionCard({
    required String keyName,
    required String title,
    required String subtitle,
    required IconData icon,
  }) {
    final granted = _settings[keyName];
    return Card(
      child: ListTile(
        onTap: widget.isPreview ? null : () => _openPermissionSettings(keyName),
        dense: true,
        minVerticalPadding: 2,
        contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 1),
        leading: Icon(icon, color: WaPalette.green),
        title: Text(title, style: const TextStyle(
          fontSize: 14, fontWeight: FontWeight.w800,
        )),
        subtitle: Text('$subtitle · ${granted == null ? 'غير معروفة' : granted ? 'ممنوحة' : 'غير ممنوحة'}', style: const TextStyle(
          color: WaPalette.muted, fontSize: 11.5,
        )),
        trailing: Icon(
          granted == null
              ? Icons.help_outline
              : granted
                  ? Icons.check_circle
                  : Icons.error_outline,
          color: granted == null
              ? WaPalette.muted
              : granted ? WaPalette.accent : WaPalette.red,
        ),
      ),
    );
  }

  Widget _switchCard({
    required String keyName,
    required String title,
    required String hint,
    required IconData icon,
  }) {
    return Card(
      child: SwitchListTile.adaptive(
        contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 0),
        visualDensity: const VisualDensity(vertical: -1),
        secondary: Icon(icon, color: WaPalette.green),
        title: Text(title, style: const TextStyle(
          fontWeight: FontWeight.w800, fontSize: 14,
        )),
        subtitle: Text(hint, style: const TextStyle(
          color: WaPalette.muted, fontSize: 11.5,
        )),
        value: _settings[keyName] ?? false,
        onChanged: !_loading && _error == null && _saving == null && _settings.containsKey(keyName)
            ? (next) => _change(keyName, next)
            : null,
        activeTrackColor: WaPalette.accent,
        activeThumbColor: Colors.white,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    if (_loading && !_hasLoadedSettings) {
      return const WaFeedback(message: 'جاري قراءة الإعدادات', loading: true);
    }
    if (_error != null && !_hasLoadedSettings) {
      return Column(
        children: [
          Expanded(child: WaFeedback(message: _error!, onRetry: _load)),
          if (!widget.isPreview)
            Padding(
              padding: const EdgeInsets.fromLTRB(12, 0, 12, 20),
              child: OutlinedButton.icon(
                key: const Key('return_native_on_settings_error'),
                onPressed: _returnToNative,
                icon: const Icon(Icons.arrow_back),
                label: const Text('العودة لتسجيل الدخول وإدارة الحساب'),
              ),
            ),
        ],
      );
    }
    return ListView(
      key: const Key('settings_list'),
      padding: const EdgeInsets.fromLTRB(12, 8, 12, 24),
      children: [
        const WaSectionHeader(
          title: 'الإعدادات',
          subtitle: 'تخصيص والتحكم في التطبيق',
        ),
        const SizedBox(height: 6),
        if (_loading) ...[
          const LinearProgressIndicator(),
          const SizedBox(height: 8),
        ],
        if (_error != null) ...[
          Text(_error!, style: const TextStyle(color: WaPalette.red)),
          TextButton(onPressed: _load, child: const Text('إعادة المحاولة')),
          const SizedBox(height: 8),
        ],
        _accountCard(),
        const SizedBox(height: 8),
        _countryCodeCard(),
        const SizedBox(height: 8),
        _permissionCard(
          keyName: 'notificationPermission',
          title: 'إذن قراءة الإشعارات',
          subtitle: 'حالة الوصول إلى الإشعارات في Android',
          icon: Icons.notifications_outlined,
        ),
        const SizedBox(height: 6),
        _permissionCard(
          keyName: 'contactsPermission',
          title: 'صلاحية جهات الاتصال',
          subtitle: 'السماح بحفظ الأرقام',
          icon: Icons.contact_page_outlined,
        ),
        const SizedBox(height: 6),
        _permissionCard(
          keyName: 'batteryOptimizationIgnored',
          title: 'استثناء تحسين البطارية',
          subtitle: 'حالة استثناء التطبيق من تحسين البطارية',
          icon: Icons.battery_charging_full_outlined,
        ),
        const SizedBox(height: 6),
        _switchCard(
          keyName: 'monitorWhatsApp',
          title: 'مراقبة واتساب الرسمي',
          hint: 'اكتشاف الأرقام من إشعارات WhatsApp',
          icon: Icons.chat_bubble_outline,
        ),
        const SizedBox(height: 6),
        _switchCard(
          keyName: 'monitorWhatsAppBusiness',
          title: 'مراقبة واتساب للأعمال',
          hint: 'اكتشاف الأرقام من WhatsApp Business',
          icon: Icons.business_outlined,
        ),
        const SizedBox(height: 6),
        _switchCard(
          keyName: 'ignoreGroupMessages',
          title: 'تجاهل رسائل المجموعات',
          hint: 'عدم إضافة أرقام من المجموعات',
          icon: Icons.groups_outlined,
        ),
        const SizedBox(height: 16),
        const WaSectionHeader(title: 'الحفظ والترخيص'),
        _switchCard(
          keyName: 'autoSaveLeads',
          title: 'الحفظ التلقائي للعملاء',
          hint: 'الحفظ عند توفر الصلاحيات وتأكيد الرقم',
          icon: Icons.person_add_alt_1_outlined,
        ),
        const SizedBox(height: 12),
        OutlinedButton.icon(
          onPressed: _loading || _saving != null ? null : () {
            _refreshAccount();
            _load();
            _loadCountryCode();
          },
          icon: const Icon(Icons.refresh),
          label: const Text('تحديث حالة الإعدادات'),
        ),
      ],
    );
  }
}
