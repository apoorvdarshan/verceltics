import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";

import { ArrowUpRight } from "@/components/arrow-up-right";
import { InstrumentHero } from "@/components/instrument-hero";
import { ProviderPatchbay } from "@/components/provider-directory";
import { SiteFooter } from "@/components/site-footer";
import { ProviderGuideIndex } from "@/components/provider-guide-index";
import { SiteHeader } from "@/components/site-header";
import { StoreButtons } from "@/components/store-buttons";
import { DISCORD, GOOGLE_PLAY_URL, INSTAGRAM, IOS_APP_STORE_VERSION, LINKEDIN } from "@/lib/product";

const SITE_URL = "https://verceltics.com";
const APP_STORE = "https://apps.apple.com/us/app/verceltics/id6761645656";
const GITHUB = "https://github.com/apoorvdarshan/verceltics";
const PUBLIC_PROFILES = [
  GITHUB,
  "https://www.producthunt.com/products/verceltics-2",
  LINKEDIN,
  INSTAGRAM,
  "https://ko-fi.com/apoorvdarshan",
  "https://x.com/apoorvdarshan",
] as const;

export const metadata: Metadata = {
  title: { absolute: "Verceltics: Vercel and Cloudflare App for iPhone and Android" },
  description: "Manage Vercel, Cloudflare, domains, DNS and website analytics on iPhone, iPad and Android. 27 integrations, tokens on your device, open source.",
  alternates: { canonical: `${SITE_URL}/` },
};

const checks = [
  { number: "01", name: "Deploy", detail: "Status, environments, releases and logs" },
  { number: "02", name: "DNS", detail: "Zones, records, nameservers and changes" },
  { number: "03", name: "Renew", detail: "Expiry, privacy, forwarding and transfers" },
  { number: "04", name: "Traffic", detail: "Visitors, cache, threats and HTTPS" },
  { number: "05", name: "Index", detail: "Clicks, sitemaps, coverage and URLs" },
  { number: "06", name: "Uptime", detail: "Monitor state, latency and availability" },
] as const;

const plans = [
  { code: "M", name: "Monthly", price: "$2.99", detail: "per month" },
  { code: "Y", name: "Yearly", price: "$14.99", detail: "per year · eligible 7-day trial" },
  { code: "∞", name: "Lifetime", price: "$29.99", detail: "one-time purchase" },
] as const;

const faqs: readonly { question: string; answer: string; link?: { href: string; label: string } }[] = [
  {
    question: "What is Verceltics?",
    answer: "Verceltics is an independent native workspace for hosting platforms, domain registrars, and site-intelligence services on iPhone and iPad, with a native Android app available on Google Play.",
  },
  {
    question: "What is free, and what needs Pro?",
    answer: "Viewing is free: one hosting, one registrar, and one site account, with every list, detail, report, and log. Verceltics Pro lets you change things at your providers, such as redeploying, editing DNS, or clearing a cache, and connect as many accounts as you like.",
  },
  {
    question: "Does Verceltics merge provider data?",
    answer: "No. Providers remain separate. Google Search Console and Google Analytics, for example, have separate connections and separate dashboards inside Sites.",
  },
  {
    question: "Where are credentials stored?",
    answer: "On iPhone and iPad, credentials and OAuth tokens use device-only, when-unlocked iOS Keychain protection. On Android, they are encrypted with Android Keystore in app-private storage. Requests go directly to the provider’s HTTPS API or an explicitly selected HTTPS host for a supported self-hosted service; Verceltics does not run a credential proxy.",
  },
  {
    question: "Does it work on iPad?",
    answer: "Yes. Verceltics is a universal app with a sidebar, adaptive metric grids, wider tables, and full-width charts on iPad.",
  },
  {
    question: "Can I build it myself?",
    answer: "Yes. The SwiftUI app, the Kotlin Android app, and the website are open source under the MIT license. A source build uses your own provider credentials and OAuth configuration.",
  },
  {
    question: "Which hosting platforms does Verceltics support?",
    answer: "Verceltics supports Vercel, Cloudflare, Netlify, Railway, Render, DigitalOcean, Heroku, Fly.io, Firebase Hosting, and AWS Amplify. Available data and operations depend on each provider API and account permissions.",
  },
  {
    question: "Which domain registrars does Verceltics support?",
    answer: "Verceltics supports Name.com, Namecheap, Porkbun, Spaceship, Dynadot, NameSilo, Gandi, and GoDaddy for provider-specific domain and DNS features where their APIs allow them.",
  },
  {
    question: "Is Verceltics affiliated with Vercel or another supported provider?",
    answer: "No. Verceltics is an independent, open-source app and is not affiliated with, endorsed by, or sponsored by any supported provider.",
  },
  {
    question: "How can I report a bug or request a feature?",
    answer: `Use Report an issue or Request a feature in the app’s About screen. You can open a GitHub issue template with your GitHub account, or join ${DISCORD} and use /bug or /feature without a GitHub account. Reports become public GitHub issues; never include secrets or private account data.`,
  },
  {
    question: "Is there an Android app?",
    answer: "Yes. Verceltics for Android is publicly available on Google Play with all 27 integrations and the same Pro plans. Install it directly on an Android 9 or later phone or tablet; no tester group or test opt-in is required.",
    link: { href: "/android", label: "Verceltics for Android" },
  },
];

const ipadScreens = [
  {
    src: "/screens/ipad/analytics.webp",
    label: "Traffic analytics",
    detail: "Requests, visitors, cache, threats and HTTPS",
    alt: "Traffic analytics workspace in Verceltics on iPad",
  },
  {
    src: "/screens/ipad/hosting.webp",
    label: "Hosting",
    detail: "10 hosting platforms in an adaptive provider sheet",
    alt: "Hosting platform connections in Verceltics on iPad",
  },
  {
    src: "/screens/ipad/registrars.webp",
    label: "Registrars",
    detail: "Domains, DNS, renewals, privacy and transfers",
    alt: "Domain registrar connections in Verceltics on iPad",
  },
  {
    src: "/screens/ipad/sites.webp",
    label: "Site services",
    detail: "Search, analytics, speed and uptime connections",
    alt: "Site intelligence service connections in Verceltics on iPad",
  },
] as const;

const applicationJsonLd = {
  "@context": "https://schema.org",
  "@type": "SoftwareApplication",
  "@id": `${SITE_URL}/#app`,
  name: "Verceltics",
  alternateName: "Verceltics: Hosting & Domains",
  operatingSystem: "iOS 18.0 or later; iPadOS 18.0 or later; Android 9 or later",
  applicationCategory: "DeveloperApplication",
  applicationSubCategory: "Infrastructure monitoring and management",
  softwareVersion: IOS_APP_STORE_VERSION,
  description: "Verceltics is a private native app for iPhone, iPad and Android for hosting, domains, analytics, search performance, speed, and uptime.",
  url: `${SITE_URL}/`,
  downloadUrl: [APP_STORE, GOOGLE_PLAY_URL],
  image: `${SITE_URL}/og-verceltics.png`,
  publisher: { "@id": `${SITE_URL}/#organization` },
  featureList: [
    "Hosting platform dashboards",
    "Domain and DNS management",
    "Deployment and release monitoring",
    "Website analytics and search performance",
    "Page speed and uptime monitoring",
    "Device-only credential storage",
  ],
  screenshot: [
    `${SITE_URL}/screens/ios/analytics.webp`,
    `${SITE_URL}/screens/ios/hosting.webp`,
    `${SITE_URL}/screens/ios/registrars.webp`,
    `${SITE_URL}/screens/ios/sites.webp`,
    `${SITE_URL}/screens/ipad/analytics.webp`,
    `${SITE_URL}/screens/ipad/hosting.webp`,
    `${SITE_URL}/screens/ipad/registrars.webp`,
    `${SITE_URL}/screens/ipad/sites.webp`,
  ],
  sameAs: [APP_STORE, GOOGLE_PLAY_URL, `${SITE_URL}/android`, ...PUBLIC_PROFILES],
  offers: plans.map((plan) => ({ "@type": "Offer", price: plan.price.replace("$", ""), priceCurrency: "USD", description: `${plan.name} access` })),
};

const faqJsonLd = {
  "@context": "https://schema.org",
  "@type": "FAQPage",
  mainEntity: faqs.map((faq) => ({
    "@type": "Question",
    name: faq.question,
    acceptedAnswer: { "@type": "Answer", text: faq.link ? `${faq.answer} ${faq.link.label}: ${SITE_URL}${faq.link.href}` : faq.answer },
  })),
};

export default function Home() {
  return (
    <div className="site-shell">
      <script dangerouslySetInnerHTML={{ __html: JSON.stringify(applicationJsonLd) }} type="application/ld+json" />
      <script dangerouslySetInnerHTML={{ __html: JSON.stringify(faqJsonLd) }} type="application/ld+json" />
      <SiteHeader />

      <main id="main-content">
        <InstrumentHero />

        <section className="android-section" id="android">
          <span aria-hidden="true" className="anchor-alias" id="android-beta" />
          <header className="section-intro">
            <div>
              <p className="instrument-label"><span>A</span> Android</p>
              <h2>Verceltics for Android is on Google Play.</h2>
            </div>
            <p>All 27 integrations, the same Pro plans, and credentials kept in Android Keystore. Download the public release directly on your Android phone or tablet.</p>
          </header>
            <div className="android-console">
              <div className="price-console-head"><span>Native Android</span><span>Google Play</span><span>Android 9+</span></div>
              <ol className="android-steps">
                <li>
                  <span>1</span>
                  <strong>Install from Google Play</strong>
                  <p>Get Verceltics on an Android 9 or later phone or tablet. No tester signup needed.</p>
                  <a href={GOOGLE_PLAY_URL} rel="noreferrer" target="_blank">Get it on Google Play <ArrowUpRight /></a>
                </li>
                <li>
                  <span>2</span>
                  <strong>Explore your workspace</strong>
                  <p>Try sample data first, or connect your hosting, domain and site-service accounts. Credentials stay encrypted on your device.</p>
                </li>
                <li>
                  <span>3</span>
                  <strong>Connect free. Add Pro.</strong>
                  <p>Connections, lists, search and refresh stay free. Choose monthly, yearly or lifetime Pro for details and provider tools.</p>
                </li>
              </ol>
              <div className="android-actions">
                <a className="price-cta" href={GOOGLE_PLAY_URL} rel="noreferrer" target="_blank">Get it on Google Play <ArrowUpRight /></a>
                <Link className="price-cta price-cta--light" href="/android">Explore the Android app <ArrowUpRight /></Link>
              </div>
            </div>
            <p className="android-more"><Link className="text-control" href="/android">More about Verceltics for Android <span aria-hidden="true">→</span></Link></p>
        </section>

        <section className="patchbay-section" id="patchbay">
          <span aria-hidden="true" className="anchor-alias" id="features" />
          <header className="section-intro patchbay-intro">
            <div>
              <p className="instrument-label"><span>01</span> Connection patchbay</p>
              <h2>27 integrations for hosting, domains, and site intelligence.</h2>
            </div>
            <p>Connect 10 hosting platforms, 8 domain registrars, and 9 site services. Each account keeps its own credentials, API scope, dashboard, and supported operations.</p>
          </header>
          <ProviderPatchbay />
          <a className="directory-control" href="/integrations">Read capabilities for all 27 integrations <span aria-hidden="true">→</span></a>
        </section>

        <section className="inspection-section" id="workflows">
          <span aria-hidden="true" className="anchor-alias" id="how-it-works" />
          <div className="inspection-copy">
            <p className="instrument-label instrument-label--light"><span>02</span> Field checklist</p>
            <h2>Check deployments, DNS, traffic, search, speed, and uptime.</h2>
            <p>Inspect deployment status, DNS records, domain renewals, traffic, indexing, performance, and uptime without opening a desktop dashboard.</p>
            <p className="confirmation-note"><i /> Writes, purchases and destructive requests ask for confirmation.</p>
          </div>
          <ol className="check-tape">
            {checks.map((check) => (
              <li key={check.name}>
                <span>{check.number}</span>
                <strong>{check.name}</strong>
                <p>{check.detail}</p>
                <i aria-hidden="true" />
              </li>
            ))}
          </ol>
        </section>

        <section className="ipad-section">
          <header className="section-intro ipad-intro">
            <div>
              <p className="instrument-label"><span>03</span> Adaptive instrument</p>
              <h2>An iPad operations dashboard—not a stretched iPhone view.</h2>
            </div>
            <p>Adaptive navigation, two-column provider grids and full-width charts turn the portrait canvas into a real operations workspace.</p>
          </header>
          <div className="ipad-console">
            <div className="console-toolbar">
              <span><i /> Live workspace</span>
              <strong>iPad / Portrait workspace</strong>
              <span>1640 × 2360</span>
            </div>
            <div className="ipad-gallery">
              {ipadScreens.map((screen, index) => (
                <figure className="ipad-gallery-item" key={screen.src}>
                  <div className="ipad-screen">
                    <Image
                      alt={screen.alt}
                      fill
                      sizes="(max-width: 780px) 96vw, 46vw"
                      src={screen.src}
                    />
                  </div>
                  <figcaption>
                    <span>{String(index + 1).padStart(2, "0")}</span>
                    <strong>{screen.label}</strong>
                    <p>{screen.detail}</p>
                  </figcaption>
                </figure>
              ))}
            </div>
            <div className="console-features"><span>Adaptive navigation</span><span>Two-column grids</span><span>Full-width charts</span></div>
          </div>
        </section>

        <section className="signals-section">
          <header className="signals-copy">
            <p className="instrument-label"><span>04</span> Connected signals</p>
            <h2>Analytics, search, speed, and uptime stay provider-specific.</h2>
            <p>Search Console, GA4, PageSpeed, Bing, Clarity, Plausible, Umami, UptimeRobot, and Better Stack open as independent dashboards; Verceltics does not merge their data.</p>
            <a className="text-control" href="/vercel-analytics-ios">View Vercel Analytics on iPhone and iPad <span aria-hidden="true">→</span></a>
          </header>
          <div className="signal-rack">
            <figure className="signal-module signal-module--sites">
              <figcaption><span>Connection bank</span><strong>Site services</strong><p>Search · analytics · speed · uptime</p></figcaption>
              <div className="signal-screen"><Image alt="Site service connections in Verceltics" fill sizes="(max-width: 640px) 86vw, (max-width: 1080px) 44vw, 31vw" src="/screens/ios/sites.webp" /></div>
            </figure>
            <div aria-hidden="true" className="signal-separator"><span>→</span><i /><i /></div>
            <figure className="signal-module signal-module--analytics">
              <figcaption><span>Live surface</span><strong>Traffic analytics</strong><p>Requests · cache · threats · HTTPS</p></figcaption>
              <div className="signal-screen"><Image alt="Traffic analytics in Verceltics" fill sizes="(max-width: 640px) 86vw, (max-width: 1080px) 44vw, 31vw" src="/screens/ios/analytics.webp" /></div>
            </figure>
          </div>
        </section>

        <section className="circuit-section" id="privacy">
          <header className="circuit-heading">
            <p className="instrument-label instrument-label--light"><span>05</span> Sealed circuit</p>
            <h2>Credentials stay on your device—not on a Verceltics server.</h2>
            <p>Tokens stay in the device-only iOS Keychain or encrypted with Android Keystore. Provider data moves directly between your device and the provider API or an explicitly selected HTTPS host for a supported self-hosted service.</p>
          </header>
          <div aria-label="Your device connects directly to the selected provider endpoint" className="circuit-path" role="group">
            <div className="circuit-node circuit-node--device">
              <span className="node-icon"><Image alt="" height={46} src="/icon.png" width={46} /></span>
              <span><small>Origin</small><strong>Your device</strong><p>Keychain / Keystore + protected cache</p></span>
            </div>
            <div className="cable"><i /><span>Encrypted HTTPS</span><i /></div>
            <div className="circuit-node circuit-node--provider">
              <span className="node-icon">API</span>
              <span><small>Destination</small><strong>Provider endpoint</strong><p>Direct request and response</p></span>
            </div>
          </div>
          <div className="missing-port">
            <span><i /> Port not fitted</span>
            <strong>Verceltics credential server</strong>
            <b>NOT PRESENT</b>
          </div>
          <div className="circuit-links">
            <a href="/privacy">Read the privacy policy <ArrowUpRight /></a>
            <a href={GITHUB} rel="noreferrer" target="_blank">Audit the source <ArrowUpRight /></a>
          </div>
        </section>

        <section className="pricing-section" id="pricing">
          <header className="section-intro pricing-intro">
            <div>
              <p className="instrument-label"><span>06</span> Ownership plate</p>
              <h2>Free to view. Pro makes changes.</h2>
            </div>
            <p>Connect one hosting, one registrar, and one site account and see everything in them for free. Pro lets you redeploy, edit DNS, clear caches, and connect as many accounts as you like across all 27 integrations. US reference prices are shown; Apple or Google Play displays the current local price and trial eligibility.</p>
          </header>
          <div className="price-console">
            <div className="price-console-head"><span>Verceltics Pro</span><span>Choose access term</span><span>Changes + unlimited accounts</span></div>
            <div className="price-options">
              {plans.map((plan) => (
                <div className="price-row" key={plan.name}>
                  <span>{plan.code}</span><strong>{plan.name}</strong><p>{plan.detail}</p><b>{plan.price}</b>
                </div>
              ))}
            </div>
            <a className="price-cta" href={APP_STORE} rel="noreferrer" target="_blank">View in the App Store <ArrowUpRight /></a>
          </div>
        </section>

        <section className="faq-section">
          <header>
            <p className="instrument-label"><span>07</span> Operator notes</p>
            <h2>Questions about Verceltics.</h2>
          </header>
          <div className="faq-manual">
            {faqs.map((faq, index) => (
              <details key={faq.question}>
                <summary><span>{String(index + 1).padStart(2, "0")}</span><strong>{faq.question}</strong><i aria-hidden="true">+</i></summary>
                <p>{faq.answer}{faq.link ? <> <Link href={faq.link.href}>{faq.link.label}</Link></> : null}</p>
              </details>
            ))}
          </div>
        </section>

        <section className="home-library-section">
          <header className="section-intro"><div><p className="instrument-label"><span>08</span> Guides and technical notes</p><h2>Connect your providers and check the right resource.</h2></div><p>Follow setup instructions, investigate deployments and DNS, and understand what each provider report can tell you.</p></header>
          <div className="library-grid">
            <article className="library-card"><h3><Link href="/guides">Setup and task guides</Link></h3><p>Connection requirements and focused workflows for hosting, registrars and site services.</p><Link className="text-control" href="/guides">Browse the guides →</Link></article>
            <article className="library-card"><h3><Link href="/blog/vercel-analytics-api-mobile-dashboard">Vercel Analytics: API, SDK and reports</Link></h3><p>Understand the difference between collecting events, reading a report and building an API integration.</p><Link className="text-control" href="/blog">Read the blog →</Link></article>
            <article className="library-card"><h3><Link href="/guides/mobile-website-incident-triage">Investigate a website incident</Link></h3><p>Keep deployment, domain, DNS and availability evidence clear when working from your phone.</p><Link className="text-control" href="/guides/mobile-website-incident-triage">Follow the workflow →</Link></article>
          </div>
          <ProviderGuideIndex />
        </section>

        <section className="closing-section">
          <div className="closing-copy">
            <p>Verceltics {IOS_APP_STORE_VERSION} / iPhone + iPad + Android / 27 direct connections</p>
            <h2>Production called.<br />You can answer from here.</h2>
          </div>
          <StoreButtons tone="light" />
          <span aria-hidden="true" className="closing-lamp"><i /></span>
        </section>
      </main>

      <SiteFooter />
    </div>
  );
}
