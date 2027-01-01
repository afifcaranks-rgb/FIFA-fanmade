# Development status

## Completed
- GitHub project scaffold and local Python demo API.
- Local demo registration, login, club profile, demo wallet and player inventory.
- Fictional league, club, player and transfer-market catalogs.
- Traditional Chinese (Taiwan) transfer-market page.
- Original native Android UI for Home, Squad, Market, Play modes and Settings, with bottom navigation; no WebView.
- New pre-game hub at `/`: login, home dashboard, events, squad preview, market link and match-mode selection.
- Backend routes `/` and `/home` now serve the pre-game hub; `/shop` continues to serve the transfer market.

## Pre-game UI flow
1. Login or create a local demo account.
2. Open the home dashboard.
3. Visit events, squad management or transfer market.
4. Select Quick Friendly, Season or Training mode.
5. Review the pre-match preparation screen.

## Not yet completed
- Actual 3D gameplay engine and match simulation.
- Real squad editing and persistent formation selection.
- Event objectives and rewards.
- Real match gameplay engine and Android backend integration.
- Identification/licensing clearance for third-party visual assets.

## APK reference and UI implementation
- Inspected the owner-provided FC Mobile APK structure; see `docs/APK_REFERENCE_AND_NATIVE_UI.md`.
- The original EA APK could not be copied into ChatGPT Library because its storage quota was full.
- EA proprietary code, artwork, logos and protected assets are not transplanted. The Android client uses original native UI and fictional data.

## Important
This is an independent fan-made prototype. It does not connect to EA accounts or EA production services. Demo coins and player data belong only to this local prototype.
