# Reusable screenshot catalog

Version: 0.1.0 checkpoint, 2026-10-27. These are original, unaltered PNG captures of the running local demo with fictional fixtures. They show implemented screens, not a production service. **Visual approval and the full screenshot set are pending because a real CSRF lifecycle bug stops the browser flow before creation.**

Desktop viewport: 1440×1080 CSS pixels. Mobile viewport: 390×844 CSS pixels. Device scale factor: 2; full-page capture. Chromium, English locale, UTC timezone. Mobile full-page output is taller than its viewport.

| File | PNG dimensions | Actual scenario |
|---|---|---|
| [v0.1.0-login-desktop.png](v0.1.0-login-desktop.png) | 2880×2160 | Login page before entering the password |
| [v0.1.0-login-mobile.png](v0.1.0-login-mobile.png) | 780×1688 | Login page before entering the password |
| [v0.1.0-workspace-desktop.png](v0.1.0-workspace-desktop.png) | 2880×2502 | Authenticated workspace with synthetic seed, selected link and daily chart |
| [v0.1.0-workspace-mobile.png](v0.1.0-workspace-mobile.png) | 780×3762 | Authenticated workspace with synthetic seed, selected link and daily chart |

## Reproduction

With a fresh local demo stack, run `npm ci`, `npx playwright install chromium`, then `npm run screenshots` from the repository root. The Playwright test captures login, signs in with the fictional local account, waits for the live API/chart and captures workspace at desktop/mobile sizes.

After fixing the issue in [HANDOFF.md](../../HANDOFF.md), the same flow should continue to rejected-destination validation, newly created link activity and deactivation confirmation. Do not mark those images captured until the files exist and the real interaction succeeds. Do not substitute mocked UI states.

## Reuse requirements

Keep original PNGs and descriptive versioned filenames. Review framing, readability, mobile overflow and sensitive content. Prepare any cropped portfolio derivatives separately, preserving originals. Avoid adding overlays that imply unsupported features or measured production traffic. Document future screenshots with viewport, scale, scenario and reproduction steps.
