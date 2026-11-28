import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:wa_lead_saver_ui/src/data/gateway.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  const channel = MethodChannel('wa_lead_saver/native_v1');
  const gateway = NativeLeadGateway();
  final messenger = TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;

  tearDown(() => messenger.setMockMethodCallHandler(channel, null));

  test('invalid native response cannot become invented overview counts', () async {
    for (final response in [null, false, 'not a map', [1, 2]]) {
      messenger.setMockMethodCallHandler(channel, (_) async => response);
      await expectLater(gateway.loadOverview(), throwsStateError);
    }
  });

  test('mutation requires an explicit true acknowledgement', () async {
    for (final response in <Map<String, Object?>>[{}, {'ok': false}, {'ok': 'true'}]) {
      messenger.setMockMethodCallHandler(channel, (_) async => response);
      await expectLater(gateway.changeCountryCode('+967'), throwsStateError);
      await expectLater(gateway.updateLeadNotes(1, 'test'), throwsStateError);
      await expectLater(gateway.exportHistory(), throwsStateError);
    }
  });

  test('confirmed operations retain existing method and argument contract', () async {
    final calls = <MethodCall>[];
    messenger.setMockMethodCallHandler(channel, (call) async {
      calls.add(call);
      return {'ok': true};
    });
    await gateway.changeCountryCode('+967');
    await gateway.updateLeadNotes(1, '');
    expect(calls.map((c) => c.method), ['setCountryCode', 'updateLeadNotes']);
    expect(calls[0].arguments, {'countryCode': '+967'});
    expect(calls[1].arguments, {'id': 1, 'notes': ''});
  });

  test('native platform exceptions remain visible to the caller', () async {
    messenger.setMockMethodCallHandler(channel, (_) async {
      throw PlatformException(code: 'AUTH_REQUIRED');
    });
    await expectLater(gateway.loadOverview(),
      throwsA(isA<PlatformException>().having((e) => e.code, 'code', 'AUTH_REQUIRED')));
  });
}
