# QA UI polish

Separate stacked branch from fc484809f4601d2c096d72f36aa2ae7673c34183 to preserve the running auth handoff check.
- Settings: preserve unsaved country-code edits on resume, explicit discard, current account status only and visible permission state. No new permission or collection capability.
- History: normalize status codes, separate failure and unknown colors from success.
- Customer cards: current CRM status visible without opening details; Unicode code point avatar.
- Dashboard: adaptive card heights for increased font sizes and basic validation of measured accuracy counts.
- App bar: constrain long labels. Adds two status unit tests and one settings widget test.
- Runtime gates unchanged. Production and customer records untouched. OCR, licensed fonts and device verification remain outstanding.

## Follow-up on actual CI failures

- Run 46044207479: 39 Flutter tests passed / 1 failed. The Settings resume regression revealed a pre-existing setState callback returning Future<AccountInfo> (also present in explicit refresh). The fix starts the future outside setState and assigns it inside a synchronous block. The original regression remains unchanged; added explicit refresh coverage.
- Run 46043804391: 37 Flutter tests passed, APK compiled and DEX check passed; Android startup check failed at am start -W Status: timeout, 11040 ms. Artifact 15221108985 contains an empty crash buffer, active process, resumed WaFlutterHostActivity and a still-visible splash screen. This is not proof of a runtime crash nor of a successful startup.
- Updated startup test allows further observation after the framework timeout, but still requires foreground QA activity, real login UI including recheck, two cold starts, and no process crash or ANR. A bounded 90-second observation is a test-harness allowance, not a performance acceptance threshold. UI dumps are fresh and individual dump commands bounded. Guest handoff still required before APK upload. No new APK is approved by these source edits alone.
- Existing PR #3 remains historical; corrections are on the stacked PR #4, without merging or changing production.

## Second follow-up: 46086374137

Native tests and Flutter analyzer passed. Flutter 39 passed / 2 failed. The earlier setState Future assertion no longer appears; both remaining errors are missing lazily built ListView elements after scrolling (country field after discard, account card after footer refresh). Tests now scroll back to the actual target and retain the original assertions, also measuring the account fetch call count. Settings keep the existing scroll view mounted during refresh, disable stale setting writes and display refresh/error state. Initial load and initial failure still have dedicated screens. This is a candidate change until CI verifies it. AuthenticatedGate intentionally disposes protected UI during revalidation, so preserving an unsaved draft across authenticated revalidation is not yet verified. No changes to authentication, permissions, storage or production.

## Verified baseline and tool UI follow-up

Run 46196543362 succeeded on exact head 22bdf0714d46fd74e8bb6a3f03f657b28b0b76d4; 41 Flutter tests passed, Kotlin/Room passed, signed APK and DEX validation passed, two cold starts and real guest login handoff/cancellation/recheck succeeded. Verified APK artifact 15284023098, diagnostics 15284401425. No successful authenticated account test or Samsung ARM test claimed.

Follow-up changes only presentation and duplicate launch protection: dashboard uses truthful manual input labels rather than promising camera OCR or synchronization; visible export and tool busy states; Arabic native input/help dialogs and QA RTL; scrollable native dialogs for small screens. Existing tool identifiers, authentication, data and permission logic remain unchanged. The existing dispatch regression asserts accurate labels and the OCR limitation. Candidate must pass existing build/runtime gates. OCR and licensed fonts remain outstanding.

## Verified follow-up and native response contract

Run 46201050566 passed on d49b3dfbbd82b0f6f97e8ff9523fc1201a81f314: 41 Flutter tests, native tests, signed APK + DEX, two cold starts, guest login handoff/cancel/recheck. Artifact 15285274008; diagnostics 15284769755.

Next candidate makes native bridge top-level response validation strict and requires explicit ok:true on existing void operations, matching the Kotlin router and host. No automatic retries of writes. A malformed reply does not establish that a write did or did not commit. Adds a 20-second timeout on read-only access verification; expired results cannot unlock UI and the user can retry. Five regression tests cover malformed replies, acknowledgements, argument parity, error propagation and timeout/late results. No changes to collection capabilities, native authorization policy, database or production. Tests pending.

## Verified 46-test baseline and stricter read contracts

Run 46202301502 succeeded on 41acf2ef7b04695d163f9c7134612bb3e656f674: all 46 Flutter tests, Kotlin tests, APK signature and DEX check, two real cold starts, guest login handoff/cancel/recheck. APK artifact 15285893811, diagnostics 15286138010.

Next candidate rejects missing or invalid overview counts, malformed pagination envelopes, invalid record IDs and non-boolean settings responses. Confirmed empty lists and zero counts remain valid. Error copy distinguishes an unconfirmed write from a proven rollback, since a response failure may occur after a committed operation. No new writes, permissions, data collection or authentication changes. Three added contract tests; verification pending.

## Verified 49-test baseline and protected popup lifecycle

Run 46203023587 succeeded on b26be5a11f09939807b5ee709fe047ae43b50742: 49 Flutter tests, native unit tests, signature and DEX checks, two cold starts and real guest login handoff/cancel/recheck. APK artifact 15285769385; diagnostics 15286881292.

The next candidate addresses a structural UI privacy gap: root Navigator popup routes can outlive the protected home widget when AuthenticatedGate switches to the login view. Track root popup routes with a stable observer and remove active popups without a reverse animation at the start of access revalidation. Cancel pending dialogs without a result and clear queued snackbars. No credentials, authorization policy or database changes. Two synthetic widget regressions cover a customer detail sheet and a name editor when access is revoked. These are not real-device authenticated tests; verification pending.
