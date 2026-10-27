# Reusable screenshot catalog

Version 0.1.0, captured on 2026-10-27 from the running local application. All 14 PNGs are original full-page captures with fictional fixtures; no UI state or count was fabricated. Desktop/mobile layout, labels, feedback, chart, modal and overflow were visually checked.

Desktop viewport: 1440×1080 CSS pixels. Mobile viewport: 390×844 CSS pixels. Scale factor: 2. Chromium; English locale; UTC timezone. Full-page output can be taller than the viewport. Capture origin: `http://localhost:18080`, isolated Compose project `link-tracker-gallery`. The normal demo uses port 8080.

| File | PNG pixels | Real scenario |
|---|---|---|
| [v0.1.0-deactivate-confirmation-desktop.png](v0.1.0-deactivate-confirmation-desktop.png) | 2880×2660 | Actual confirmation dialog before deactivation |
| [v0.1.0-deactivate-confirmation-mobile.png](v0.1.0-deactivate-confirmation-mobile.png) | 780×4096 | Actual confirmation dialog before deactivation |
| [v0.1.0-destination-validation-desktop.png](v0.1.0-destination-validation-desktop.png) | 2880×2502 | Actual rejected unapproved HTTPS host |
| [v0.1.0-destination-validation-mobile.png](v0.1.0-destination-validation-mobile.png) | 780×4080 | Actual rejected unapproved HTTPS host |
| [v0.1.0-login-desktop.png](v0.1.0-login-desktop.png) | 2880×2160 | Login before entering the fictional password |
| [v0.1.0-login-mobile.png](v0.1.0-login-mobile.png) | 780×1688 | Login before entering the fictional password |
| [v0.1.0-login-validation-desktop.png](v0.1.0-login-validation-desktop.png) | 2880×2160 | Real rejected credentials and the visible error |
| [v0.1.0-login-validation-mobile.png](v0.1.0-login-validation-mobile.png) | 780×1806 | Real rejected credentials and the visible error |
| [v0.1.0-new-link-activity-desktop.png](v0.1.0-new-link-activity-desktop.png) | 2880×2660 | The same new link after two real local GET redirects |
| [v0.1.0-new-link-activity-mobile.png](v0.1.0-new-link-activity-mobile.png) | 780×4096 | The same new link after two real local GET redirects |
| [v0.1.0-new-link-empty-activity-desktop.png](v0.1.0-new-link-empty-activity-desktop.png) | 2880×2660 | Newly created link with zero persisted clicks |
| [v0.1.0-new-link-empty-activity-mobile.png](v0.1.0-new-link-empty-activity-mobile.png) | 780×4096 | Newly created link with zero persisted clicks |
| [v0.1.0-workspace-desktop.png](v0.1.0-workspace-desktop.png) | 2880×2502 | Authenticated ledger and seeded daily activity |
| [v0.1.0-workspace-mobile.png](v0.1.0-workspace-mobile.png) | 780×3898 | Authenticated ledger and seeded daily activity |

## Reproduce

Use a fresh project/volume for clean fictional rows, retaining any existing data:

```sh
PORT=18080 PUBLIC_URL=http://localhost:18080 docker compose -p link-tracker-gallery up -d --build --wait
npm ci
npx playwright install chromium
BASE_URL=http://localhost:18080 npm run screenshots
```

Wait for Compose health before the browser command. Login uses the documented fictional account. The main browser flow captures seven states at each viewport; four additional fault/race checks validate error behavior without adding mocked portfolio images. Repeated runs add inactive synthetic links; use another project name/port for a pristine dataset rather than deleting a database you need.

After capture, `PORT=18080 PUBLIC_URL=http://localhost:18080 docker compose -p link-tracker-gallery down` removes only this capture instance's containers/network and retains its volume. Restore/start the normal demo with `docker compose up -d --build --wait` if needed.

## Reuse

Use the workspace desktop image as the overview; mobile demonstrates the responsive layout. The remaining images show real validation, zero-data handling, actual clicks and deactivation confirmation. The sample URLs and credential box are deliberately fictional/local. Preserve original PNGs; make any cropped portfolio derivatives separately. Review future captures for private data, browser chrome, secrets and unsupported claims. Keep filenames versioned and record viewport, scale, scenario and reproduction steps.
