# M follow-up checkpoint - v0.3.2

Status: integrated code and CI PASS; partial emulator acceptance; release HOLD.
- Branch integration/newswipe-next, draft PR #8; main unchanged.
- CI provisioning fix 668aa5b6d46034c6a59fa1992004234d3025291d: Ubuntu 24.04, explicit Android SDK setup, fixed release version metadata. Push CI 47544619790 PASS. Previous CI failure 47543681442: sdkmanager not found.
- Runtime code adde0986c57ec3fa9aff322ae6ac2cd9e4bdf1bc, version 0.3.2/72; push CI 47545356819 PASS.
- Local full check: 912/912 tests across 128 suites, zero failures/errors; lint, debug build, theme checks and diff check PASS. Four new sentence/word tests. Legacy clipboard service boundary regression retained and passed after moving adapter to NextClipboardRuntime.
- Debug APK at app/build/outputs/apk/debug/app-debug.apk, 22182284 bytes, SHA256 f8c40b480e3770c97e53b3bb3a391af80bbd14f20c88e4349adbc0e97e0e9e95. BuildConfig identifies adde098. Release workflow and signed upgrade not exercised.
- Explicit Korean and English word candidates, conservative sentence correction, live selection/text verification, guarded restore, opt-in Enter correction preset (up word/right sentence/left restore), existing text-action panel entries, searchable Text Tools via separate clipboard runtime. No default suggestion bar or automatic replacement.
- Disposable emulator-5584: exact APK installed and IME visible; English mode; Enter-up gesture first attempt did not open panel, shorter retry opened text actions (captures/m032-retry.png); current word preview showed teh -> the (captures/m032-word.png); choosing candidate and hiding IME showed actual practice editor text the (captures/m032-applied.png). Screenshots retained locally. This is one real English correction case, not a general runtime pass.
- Prior 0.3.0 app smoke: 8 visible, 2 installed but not visible, 33 missing; not evidence of cross-app delivery or 0.3.2 acceptance.
- Open: Korean word/sentence and restore E2E, clipboard search/insertion, custom mapping and layout parity, privacy/editor focus, physical devices, baseline latency/memory/frame measurements, B/C final reports, verified normal-word learning, backup, signing/upgrade. Do not merge main or tag a release until acceptance.
