<p align="center">
  <img src="docs/icon.png" width="112" alt="Verceltics app icon" />
</p>

<h1 align="center">Verceltics</h1>

<p align="center">
  Hosting, domains, deployments, analytics, search, speed, and uptime<br>
  in one private iPhone, iPad, and Android workspace.
</p>

<p align="center">
  <a href="https://apps.apple.com/us/app/verceltics/id6761645656">App Store</a> ·
  <a href="https://play.google.com/store/apps/details?id=com.apoorvdarshan.verceltics">Google Play</a> ·
  <a href="https://verceltics.com">Website</a> ·
  <a href="https://verceltics.com/privacy">Privacy</a> ·
  <a href="https://verceltics.com/terms">Terms</a>
</p>

<p align="center">
  <a href="https://github.com/apoorvdarshan/verceltics/releases/latest"><img src="https://img.shields.io/github/v/release/apoorvdarshan/verceltics?label=release&color=4fa1ff" alt="Latest release" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="MIT license" /></a>
  <a href="https://swift.org"><img src="https://img.shields.io/badge/Swift-5-orange.svg" alt="Swift 5" /></a>
  <a href="https://developer.apple.com/ios/"><img src="https://img.shields.io/badge/Platform-iOS%2018%2B-black.svg" alt="iOS 18 or later" /></a>
  <a href="https://github.com/apoorvdarshan/verceltics/stargazers"><img src="https://img.shields.io/github/stars/apoorvdarshan/verceltics?style=flat&color=yellow" alt="GitHub stars" /></a>
  <a href="https://www.bestpractices.dev/projects/14649"><img src="https://www.bestpractices.dev/projects/14649/badge" alt="OpenSSF Best Practices" /></a>
  <a href="https://scorecard.dev/viewer/?uri=github.com/apoorvdarshan/verceltics"><img src="https://api.scorecard.dev/projects/github.com/apoorvdarshan/verceltics/badge" alt="OpenSSF Scorecard" /></a>
</p>

Verceltics is an independent, open-source operator workspace for the infrastructure and site services developers already use. Each provider keeps its own dashboard and capabilities; Verceltics supplies the native navigation, secure local credential storage, responsive caching, and iPhone/iPad interface around them. The `main` branch documents the current source build and can be ahead of the latest App Store release.

**Version status:** iOS **2.1 (43)** is the current App Store release.
Android **1.0.1 (45)** is the current public Google Play release.
Screenshots and feature descriptions document the current source build.

## Android

Verceltics for Android has all 27 integrations and the same Pro plans as iOS.
Download it directly from [Google Play](https://play.google.com/store/apps/details?id=com.apoorvdarshan.verceltics)
on an Android 9 or later phone or tablet. No tester group or test opt-in is required.

Optional test builds are separate from the public release. Existing testers can manage
their participation through [Google Play testing](https://play.google.com/apps/testing/com.apoorvdarshan.verceltics)
and the [Verceltics Testers](https://groups.google.com/g/verceltics-testers) Google Group.

Send feedback to [ad13dtu@gmail.com](mailto:ad13dtu@gmail.com) or use the app's About screen.

The iOS app is fully native SwiftUI. The Android app is a separate native Kotlin and Jetpack Compose app; it does not embed Flutter or share a cross-platform UI runtime. See [Native mobile architecture](docs/native-mobile-architecture.md) for the current parity boundary.

## Screenshots

The README highlights the iPhone experience. Verceltics also has a fully adaptive iPad interface; visit the [website](https://verceltics.com) for the complete iPad gallery.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/ios/analytics.png" width="260" alt="Traffic analytics on iPhone"><br><strong>Traffic analytics</strong><br><sub>Requests, visitors, bandwidth, cache, threats, HTTPS, and trend</sub></td>
    <td align="center"><img src="docs/screenshots/ios/hosting.png" width="260" alt="Hosting connection list on iPhone"><br><strong>10 hosting platforms</strong><br><sub>Projects, deployments, domains, DNS, logs, storage, and provider operations</sub><br><sub>Vercel · Cloudflare · Netlify · Railway · Render · DigitalOcean · Heroku · Fly.io · Firebase Hosting · AWS Amplify</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/ios/registrars.png" width="260" alt="Registrar connection list on iPhone"><br><strong>8 domain registrars</strong><br><sub>Domains, DNS, renewals, transfers, contacts, certificates, and privacy</sub><br><sub>Name.com · Namecheap · Porkbun · Spaceship · Dynadot · NameSilo · Gandi · GoDaddy</sub></td>
    <td align="center"><img src="docs/screenshots/ios/sites.png" width="260" alt="Site services connection list on iPhone"><br><strong>9 site services</strong><br><sub>Search, analytics, performance, behavioral insights, and uptime</sub><br><sub>Google Search Console · Google Analytics · PageSpeed &amp; CrUX · Bing Webmaster · Microsoft Clarity · Plausible · Umami · UptimeRobot · Better Stack</sub></td>
  </tr>
</table>

## Supported providers

Verceltics 2.1 includes 27 separate integrations: 10 hosting platforms, 8 registrars, and 9 site services. Providers stay separated by the job they perform; Google Search Console and Google Analytics, for example, are independent connections and dashboards inside the Sites workspace. Available data and operations vary with each provider API, credential scope, account plan, and enabled service.

### Hosting — 10

- Vercel
- Cloudflare
- Netlify
- Railway
- Render
- DigitalOcean
- Heroku
- Fly.io
- Firebase Hosting
- AWS Amplify

### Registrars — 8

- Name.com
- Namecheap
- Porkbun
- Spaceship
- Dynadot
- NameSilo
- Gandi
- GoDaddy

### Site services — 9

- Google Search Console
- Google Analytics
- PageSpeed & CrUX
- Bing Webmaster
- Microsoft Clarity
- Plausible
- Umami
- UptimeRobot
- Better Stack

## What the app does

- **Native workspaces** — Hosting, Registrars, and Sites remain separate, with provider-aware dashboards and account menus.
- **Cloudflare control** — Accounts, zones, DNS CRUD, analytics, Pages, Workers, storage, security, cache, and guarded advanced API operations.
- **Hosting dashboards** — Projects, services, deployments, environments, domains, logs, jobs, bandwidth, channels, releases, and provider operation catalogs where supported.
- **Registrar dashboards** — Domains, expiry and renewal state, nameservers, DNS, contacts, transfers, privacy, certificates, and provider operation catalogs where supported.
- **Separate site dashboards** — Search Console, Google Analytics, PageSpeed, Bing, Clarity, Plausible, Umami, UptimeRobot, and Better Stack each open independently.
- **Deep provider data** — Search performance, indexing, sitemaps, URL inspection, GA4 reporting, Lighthouse and CrUX, uptime, response time, and availability.
- **Responsive caching** — Sites can reopen from protected, backup-excluded local snapshots; other recently viewed dashboards use in-memory cache. Data refreshes when the app becomes active, and pull to refresh remains available.
- **iPad layout** — Sidebar-adaptable navigation, adaptive grids, wider detail surfaces, and full-width charts on regular size class.
- **Appearance** — System, light, and dark modes.
- **Guarded operations** — Cross-host redirects are blocked; detected writes, purchases, and destructive requests require confirmation.
- **Open source** — The complete SwiftUI app, native Android app, and Next.js website are available in this repository.

## Privacy architecture

Provider credentials and Google OAuth tokens are stored with device-only, when-unlocked iOS Keychain protection on iPhone and iPad, and encrypted with Android Keystore in app-private storage on Android. Provider-data requests go directly from the app to provider HTTPS APIs or an explicitly selected HTTPS host for supported self-hosted services.

```text
iPhone / iPad
  ├─ device-only iOS Keychain
  ├─ protected, backup-excluded local snapshots
  ├─ HTTPS ───────────────────────────────> selected provider API
  └─ credential-free public IPv4 lookup ─> api.ipify.org (registrar setup only)

No Verceltics credential proxy or provider-data server sits in between.
```

- No app tracking or advertising SDK
- No provider-data telemetry
- No third-party favicon service; favicon checks stay on the project site's own HTTPS origin
- Registrar setup can request the device network's public IPv4 from ipify without credentials or provider data. Namecheap stores the explicitly accepted address as required `ClientIp` connection metadata and sends it with Namecheap API requests; Name.com only copies it to the system pasteboard after an explicit action and never saves or sends it as a Name.com credential.
- Google API data is used only for the connected user-facing feature and handled under Google's Limited Use requirements
- The website is delivered through Cloudflare Workers Static Assets and uses Cloudflare Web Analytics, which sets no cookies, stores nothing on the visitor's device and reports only totals such as page views, referring sites and countries

Read the complete [Privacy Policy](https://verceltics.com/privacy) and [Security Policy](SECURITY.md).

## Pricing

| Plan | Price | Trial |
|---|---:|---|
| Monthly | $4.99/month | None |
| Yearly | $34.99/year | 7 days for eligible first-time subscribers |
| Lifetime | $59.99 once | Not applicable |

All paid options unlock the same Verceltics Pro entitlement. App Store pricing can vary by country, currency, and tax. The source is MIT-licensed and may be built or modified for personal use; personal builds require their own provider credentials and any OAuth configuration needed by the selected Google integrations.

## Tech stack

### iOS

- SwiftUI with sidebar-adaptable `TabView`
- Swift Charts for native, interactive analytics
- Swift 5 language mode with main-actor default isolation and structured concurrency
- Observation (`@Observable`) and `async`/`await`
- iOS Keychain for device-only credential storage
- RevenueCat + StoreKit for subscriptions, lifetime access, optional tips, and restoration

### Android

- Kotlin with Jetpack Compose and Material 3 native interactions
- Android Keystore-backed credential protection and app-private, backup-excluded storage
- A native provider catalog covering all 27 integrations
- Native flows for all 27 integrations, multiple accounts per provider, and the RevenueCat paywall with Google Play Billing

### Web

- Next.js App Router with static export
- React and TypeScript
- Tailwind CSS v4 plus a custom app-matched design system
- Cloudflare Workers Static Assets via Wrangler

## Repository structure

```text
verceltics/
├── android/                 # Native Kotlin and Jetpack Compose Android app
├── ios/                     # SwiftUI iPhone and iPad app
├── web/                     # Next.js website, privacy, and terms
├── docs/screenshots/ios/    # Current iPhone screenshots used by this README
├── docs/screenshots/ipad/   # Current iPad screenshot source assets
├── scripts/                 # Provider catalogs, test runners, and CI helper scripts
├── store/                   # Store listings, product catalog, and release switches
└── tests/                   # Catalog and request-integrity tests
```

## Run the iOS app

1. Clone the repository.

   ```bash
   git clone https://github.com/apoorvdarshan/verceltics.git
   cd verceltics
   ```

2. Open `ios/verceltics.xcodeproj` in Xcode.
3. Select your Apple development team in Signing & Capabilities.
4. Choose an iPhone running iOS 18 or later, or an iPad running iPadOS 18 or later.
5. Build and run.

Production App Store entitlements are managed by Apple and RevenueCat. A source build still needs your own provider credentials and any OAuth configuration required by the Google integrations you intend to test.

## Run the Android app

The Android project requires JDK 17 and Android SDK Platform 37.0.

```bash
cd android
./gradlew assembleDebug
```

Open the `android` directory in Android Studio to run the app on an Android emulator. See [the parity matrix](docs/native-mobile-architecture.md#screen-by-screen-status) for what each provider workflow supports.

Android Google sign-in (Search Console, Google Analytics and Firebase Hosting) uses the same public OAuth client as iOS, with the browser PKCE flow and the client's reverse-ID redirect scheme. A fork can use its own client by adding it to `~/.gradle/gradle.properties`:

```properties
VERCELTICS_GOOGLE_OAUTH_CLIENT_ID=123456-example.apps.googleusercontent.com
```

Android purchases use the same RevenueCat project, `Verceltics Pro` entitlement, and product IDs as iOS. Add the RevenueCat Google Play public SDK key to `~/.gradle/gradle.properties`:

```properties
VERCELTICS_REVENUECAT_API_KEY=goog_example
```

Release builds for Google Play are signed with the upload key named in `~/.gradle/gradle.properties`. The key and its password file stay outside the repository:

```properties
VERCELTICS_UPLOAD_KEYSTORE=/path/to/verceltics-upload.jks
VERCELTICS_UPLOAD_KEYSTORE_PASSWORD_FILE=/path/to/password.txt
```

Without them, release builds are unsigned. Release automation signs with the same upload key
from the `ANDROID_KEYSTORE_*` repository secrets; see [store/README.md](store/README.md).

Builds without a RevenueCat key keep Pro locked and show "Plans unavailable" on the paywall. Debug builds may use a RevenueCat Test Store key (`test_...`), but release builds refuse one because the SDK crashes on it, and `bundleRelease` requires a `goog_` key. In RevenueCat, mark the Google Play lifetime product as non-consumable and the four tips as consumable.

## Run the website

The website uses `https://verceltics.com/` as its canonical origin. Its Cloudflare
Worker redirects HTTP, `www`, and known HTML aliases before serving static pages.
The [October 3 SEO review](docs/seo-review-2026-10-03.md) records Search Console
findings, implemented changes, and the indexing follow-up.

```bash
cd web
npm install
npm run dev
```

Open [http://localhost:3000](http://localhost:3000).

Create the production static export:

```bash
npm run build
```

Deploy the exported `web/out` directory through the configured Cloudflare Workers Static Assets project:

```bash
npm run deploy
```

## Discord community bot

Vercie runs on the website's Cloudflare Worker. It handles `/ask` for app help,
`/bug` and `/feature` for public GitHub issues, and optional store release
announcements. See [Discord setup](services/discord-bot/README.md) for credentials,
server command registration, and deployment.

Join the [Verceltics Discord community](https://discord.gg/qv5nsTmkxA) for help.
In the app's **About** screen, **Report an issue** and **Request a feature** offer
two routes:

| Route | Bug report | Feature request |
| --- | --- | --- |
| With a GitHub account | [Bug template](https://github.com/apoorvdarshan/verceltics/issues/new?template=bug_report.yml) | [Feature template](https://github.com/apoorvdarshan/verceltics/issues/new?template=feature_request.yml) |
| Through Discord, without a GitHub account | [Bug reports](https://discord.gg/fcdja6gx5J), then `/bug` | [Feature requests](https://discord.gg/R798cm6n3h), then `/feature` |

Both routes create **public GitHub issues**. Redact credentials, private account
data, and screenshots before submitting. `/bug` and `/feature` share a five-minute
per-user cooldown. Report vulnerabilities privately using [SECURITY.md](SECURITY.md).

## Authentication model

| Category | Authentication |
|---|---|
| Vercel | Personal access token |
| Cloudflare | Scoped API token, or email + Global API Key |
| Other hosting providers | Provider token/key; Firebase Hosting uses Google OAuth |
| Registrars | Provider API key/token and any provider-required account metadata |
| Google Search Console / Analytics | Google OAuth with the documented read-only scopes |
| Other site services | Provider API key/token or user-selected HTTPS host where supported |

The app validates and scopes credential use to known provider hosts. Advanced operation catalogs expose provider-relative APIs; review every write request before confirmation.

## Testing

Run the repository tests (provider catalogs, privacy manifest, CI helper scripts, the offline store
release scripts, and the store listings and screenshots):

```bash
./scripts/test.sh
```

Run the iOS unit (`vercelticsTests`) and UI (`vercelticsUITests`) tests on an iOS Simulator:

```bash
bash scripts/test-ios.sh
```

The script creates its own simulator and deletes it afterwards, so existing simulators are never
reset; it fails if either test bundle runs zero tests. UI tests launch the Debug app with
`-uiTesting`, a Simulator-only test mode compiled only into Debug builds: accounts stay in memory,
RevenueCat and App Store update checks are never contacted, and UserDefaults start empty. They
cover the developer welcome, first-run connection welcome, provider catalog, the Vercel token form,
the Hosting/Registrars/Sites/About tabs, the Search tab, the soft paywall on Pro details, and
persistence of the welcome, last workspace, and appearance across relaunches.

Run the native Android checks, then the instrumentation and Compose UI tests on an emulator:

```bash
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
./gradlew :app:connectedDebugAndroidTest
```

CI runs the same checks only for the files they cover: `ios-tests.yml` on the GitHub-hosted
`xcode-27` runner, and `ci.yml` for the catalogs, website, Android build, and instrumentation tests
split across two API 36 emulators restored from a clean snapshot. Unit test results are never
restored from the Gradle build cache.

For purchase testing, use Apple sandbox or TestFlight together with RevenueCat customer history and entitlement tools. The checked-in StoreKit configuration mirrors the monthly, yearly, lifetime, and optional-tip products for local reference.

## Disclaimer

Verceltics is not affiliated with, endorsed by, or sponsored by any supported hosting platform, registrar, or site-intelligence service. Provider names and marks belong to their respective owners.

## Contributing

iOS (`ios-v*`) and Android (`android-v*`) tag and store automation is documented in
[store/README.md](store/README.md). GitHub Actions builds, signs, and uploads both apps; Xcode
Cloud is no longer used for Verceltics and must not be re-created. Every store switch is off until
explicitly enabled, and a manual **Run workflow** only validates a signed build without uploading.

See [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request. Our [Code of Conduct](CODE_OF_CONDUCT.md) applies to GitHub and the Verceltics Discord community. Report security issues privately using [SECURITY.md](SECURITY.md).

## License

[MIT](LICENSE)

## Contact

- Email: [ad13dtu@gmail.com](mailto:ad13dtu@gmail.com)
- X: [@apoorvdarshan](https://x.com/apoorvdarshan)
- Instagram: [@apoorvxi](https://www.instagram.com/apoorvxi/)
- LinkedIn: [Verceltics](https://www.linkedin.com/company/verceltics)
- Discord: [Verceltics community](https://discord.gg/qv5nsTmkxA)
- Support: [ko-fi.com/apoorvdarshan](https://ko-fi.com/apoorvdarshan)
- Issues: [github.com/apoorvdarshan/verceltics/issues](https://github.com/apoorvdarshan/verceltics/issues)

## Contributors

<a href="https://github.com/apoorvdarshan/verceltics/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=apoorvdarshan/verceltics" alt="Verceltics contributors" />
</a>

## Star History

<p align="center">
<a href="https://github.com/apoorvdarshan/verceltics/stargazers">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://verceltics.com/api/star-history.svg?theme=dark&amp;v=6" />
   <source media="(prefers-color-scheme: light)" srcset="https://verceltics.com/api/star-history.svg?theme=light&amp;v=6" />
   <img width="860" alt="Verceltics GitHub star history" src="https://verceltics.com/api/star-history.svg?theme=light&amp;v=6" />
 </picture>
</a>
</p>

---

<p align="center">Built with care by <a href="https://x.com/apoorvdarshan">Apoorv Darshan</a>.</p>
