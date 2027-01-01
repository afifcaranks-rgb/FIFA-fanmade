# FIFA Taiwan Edition — Private Server Research

An independent research and development workspace for a community-made backend and localization experiment targeting the user's FIFA Mobile 15.5.04 client.

## Project goals
- Inspect client compatibility and document supported interfaces.
- Prototype an independent local backend with test accounts and sample club data.
- Prepare Traditional Chinese (Taiwan) localization resources.
- Keep all development offline/local until protocol compatibility is established.

## Important boundaries
- This repository does not include EA game APKs, proprietary assets, player models, or copyrighted game data.
- Do not use EA credentials, production accounts, or EA production services.
- Do not bypass authentication, payment, anti-cheat, or other access controls.
- Any coin/economy prototype must use a local development database owned by this project. It does not grant currency in EA's live game.
- Compatibility with the original client is unverified; a standalone test client may be needed.

## Current target
- Client filename supplied by user: `ea-sports-fc-mobile-27-fifa-soccer-15-5-04.apk`
- Reported version: `15.5.04` (APK metadata still needs independent verification)
- Target locale: Traditional Chinese (Taiwan), `zh-TW`

## Planned layout
```
docs/                 research notes and compatibility findings
server/               independent backend prototype
localization/zh-TW/   original translation strings
tools/                safe inspection and validation utilities
```

## Status
Project scaffold only. No client patches, model extraction, or server compatibility has been verified yet.
