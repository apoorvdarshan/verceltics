import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";

import { ArrowUpRight } from "@/components/arrow-up-right";
import { SiteFooter } from "@/components/site-footer";
import { ProviderGuideIndex } from "@/components/provider-guide-index";
import { SiteHeader } from "@/components/site-header";
import { integrationCount, integrationGroups } from "@/data/integrations";
import { ANDROID_PLAY_VERSION, APP_STORE_URL, GOOGLE_PLAY_URL } from "@/lib/product";

const SITE_URL = "https://verceltics.com";
const PAGE_URL = `${SITE_URL}/android`;
const TITLE = "Vercel App for Android: Deployments, Analytics & Cloudflare";
const DESCRIPTION =
  "Check Vercel projects and deployments on Android with Verceltics. Read Web Analytics, inspect Cloudflare DNS and connect 27 providers. Get it on Google Play.";

export const metadata: Metadata = {
  title: TITLE,
  description: DESCRIPTION,
  alternates: { canonical: PAGE_URL },
  openGraph: {
    type: "website",
    siteName: "Verceltics",
    title: `${TITLE} | Verceltics`,
    description: DESCRIPTION,
    url: PAGE_URL,
    images: [{ url: "/og-verceltics.png", width: 1200, height: 630, alt: "Verceltics for Android: hosting, domains and site analytics" }],
  },
  twitter: {
    card: "summary_large_image",
    title: `${TITLE} | Verceltics`,
    description: DESCRIPTION,
    images: ["/og-verceltics.png"],
  },
};

const plans = [
  { code: "M", name: "Monthly", price: "$2.99", detail: "per month" },
  { code: "Y", name: "Yearly", price: "$14.99", detail: "per year · 7-day free trial for new subscribers" },
  { code: "∞", name: "Lifetime", price: "$29.99", detail: "one-time purchase" },
] as const;

const providerNames = (id: string) =>
  integrationGroups.find((group) => group.id === id)?.providers.map((provider) => provider.name).join(", ") ?? "";

const questions = [
  {
    question: "Is there a Vercel app for Android?",
    answer:
      "Verceltics is an independent native Android app for Vercel and 26 other services, available on Google Play. It shows Vercel projects, deployments and Web Analytics next to your other hosting platforms, domains and site services. It is not made by Vercel.",
  },
  {
    question: "How do I install Verceltics on Android?",
    answer:
      "Open Verceltics on Google Play and install it on an Android 9 or later phone or tablet. The public release does not require joining a tester group or opting in to a test.",
  },
  {
    question: "Is Verceltics for Android free?",
    answer: "Yes, for viewing. You can connect one hosting, one registrar and one site account and see everything in them. Verceltics Pro adds more accounts and lets you make changes, such as redeploying or editing DNS. US reference prices are $2.99 a month, $14.99 a year or $29.99 once. Google Play shows the current local price and trial eligibility before purchase.",
  },
  {
    question: "Can I manage Cloudflare from my Android phone?",
    answer:
      "Yes. With a scoped Cloudflare API token, Verceltics shows zones, DNS records, Pages, Workers and analytics, and runs supported operations you confirm. Available data follows your token permissions and Cloudflare plan.",
  },
  {
    question: "Where are my API tokens stored on Android?",
    answer:
      "Tokens are encrypted with Android Keystore in app-private storage. Requests go straight from your phone to each provider's HTTPS API. Verceltics has no backend and never receives your tokens or provider data.",
  },
  {
    question: "Which Android versions are supported?",
    answer: "Verceltics for Android runs on Android 9 and later, on phones and tablets.",
  },
  {
    question: "Is it the same app as on iPhone?",
    answer:
      "It has the same 27 integrations and the same Pro plans, built natively in Kotlin and Jetpack Compose. Purchases are made separately through the App Store or Google Play.",
  },
] as const;

const pageJsonLd = {
  "@context": "https://schema.org",
  "@graph": [
    {
      "@type": "BreadcrumbList",
      itemListElement: [
        { "@type": "ListItem", position: 1, name: "Verceltics", item: `${SITE_URL}/` },
        { "@type": "ListItem", position: 2, name: "Android", item: PAGE_URL },
      ],
    },
    {
      "@type": "WebPage",
      "@id": `${PAGE_URL}#webpage`,
      url: PAGE_URL,
      name: TITLE,
      description: DESCRIPTION,
      isPartOf: { "@id": `${SITE_URL}/#website` },
      about: { "@id": `${PAGE_URL}#app` },
      dateModified: "2026-11-05",
    },
    {
      "@type": "MobileApplication",
      "@id": `${PAGE_URL}#app`,
      name: "Verceltics for Android",
      operatingSystem: "Android 9 or later",
      applicationCategory: "DeveloperApplication",
      applicationSubCategory: "Infrastructure monitoring and management",
      softwareVersion: ANDROID_PLAY_VERSION,
      description:
        "A private, open-source native Android app for hosting platforms, domain registrars, DNS, website analytics, search performance, speed and uptime. 27 integrations, available on Google Play.",
      url: PAGE_URL,
      downloadUrl: GOOGLE_PLAY_URL,
      image: `${SITE_URL}/og-verceltics.png`,
      screenshot: [
        `${SITE_URL}/screens/android/analytics.webp`,
        `${SITE_URL}/screens/android/hosting.webp`,
        `${SITE_URL}/screens/android/registrars.webp`,
      ],
      publisher: { "@id": `${SITE_URL}/#organization` },
      offers: plans.map((plan) => ({ "@type": "Offer", price: plan.price.replace("$", ""), priceCurrency: "USD", description: `${plan.name} access to Verceltics Pro` })),
    },
    {
      "@type": "FAQPage",
      mainEntity: questions.map((entry) => ({
        "@type": "Question",
        name: entry.question,
        acceptedAnswer: { "@type": "Answer", text: entry.answer },
      })),
    },
  ],
};

export default function AndroidPage() {
  return (
    <div className="site-shell">
      <script dangerouslySetInnerHTML={{ __html: JSON.stringify(pageJsonLd) }} type="application/ld+json" />
      <SiteHeader />

      <main className="product-main" id="main-content">
        <nav aria-label="Breadcrumb" className="product-breadcrumbs">
          <Link href="/">Verceltics</Link><span aria-hidden="true">/</span>
          <span aria-current="page">Android</span>
        </nav>
        <header className="product-hero">
          <div className="product-hero-copy">
            <p className="instrument-label"><span>AND</span> Android</p>
            <h1>An Android app for Vercel projects and deployments.</h1>
            <p>
              Verceltics brings {integrationCount} hosting, domain and site services into one native Android app: Vercel projects and analytics, Cloudflare DNS and Workers, your registrars, Search Console, PageSpeed and uptime. Download the public release on Google Play for your phone or tablet.
            </p>
            <div className="discovery-actions">
              <a className="primary-control" href={GOOGLE_PLAY_URL} rel="noreferrer" target="_blank">Get it on Google Play <ArrowUpRight /></a>
              <a className="text-control" href="#install">How to get started <span aria-hidden="true">→</span></a>
              <Link className="text-control" href="/guides/connect-vercel">Connect your Vercel account <span aria-hidden="true">→</span></Link>
            </div>
            <p className="independence-note">Independent and open source. Not affiliated with or endorsed by any supported provider.</p>
          </div>
          <figure className="product-screen-console">
            <div className="product-screen-head"><span><i /> Direct API</span><strong>Project analytics</strong><span>Android 9+</span></div>
            <div className="product-screen product-screen--android"><Image alt="Vercel project analytics in the Verceltics Android app with sample data" fill priority sizes="(max-width: 780px) 82vw, 420px" src="/screens/android/analytics.webp" /></div>
            <figcaption>Vercel project analytics · sample data</figcaption>
          </figure>
        </header>

        <section aria-labelledby="android-install" className="product-guide" id="install">
          <span aria-hidden="true" className="anchor-alias" id="join" />
          <header>
            <p className="instrument-label"><span>01</span> Get started</p>
            <p>Connecting your first project? <Link href="/guides/connect-vercel">Set up Vercel</Link>, then <Link href="/guides/vercel-deployment-build-events">inspect a deployment</Link> or <Link href="/guides/vercel-web-analytics-on-mobile">read its analytics</Link>.</p>
            <h2 id="android-install">From Google Play to your workspace.</h2>
          </header>
          <div className="android-console">
            <div className="price-console-head"><span>Native Android</span><span>Google Play</span><span>Android 9+</span></div>
            <ol className="android-steps">
              <li>
                <span>1</span>
                <strong>Install Verceltics</strong>
                <p>Download the public release on your Android phone or tablet. No tester signup needed.</p>
                <a href={GOOGLE_PLAY_URL} rel="noreferrer" target="_blank">Get it on Google Play <ArrowUpRight /></a>
              </li>
              <li>
                <span>2</span>
                <strong>Explore or connect</strong>
                <p>Try sample data before connecting your own hosting, registrar and site-service accounts. Your credentials stay encrypted on your device.</p>
              </li>
              <li>
                <span>3</span>
                <strong>Add Pro when you need it</strong>
                <p>Viewing is free with one account in each workspace. Pro lets you make changes and connect as many accounts as you like.</p>
              </li>
            </ol>
            <div className="android-actions">
              <a className="price-cta" href={GOOGLE_PLAY_URL} rel="noreferrer" target="_blank">Get it on Google Play <ArrowUpRight /></a>
              <a className="price-cta price-cta--light" href="#pricing">Compare Pro plans <ArrowUpRight /></a>
            </div>
          </div>
          <div className="product-guide-copy">
            <p>Available on Android 9 and later, on phones and tablets. Install directly from the public Google Play listing; beta participation is optional.</p>
          </div>
        </section>

        <section className="product-capabilities">
          <header>
            <p className="instrument-label"><span>02</span> What you can check</p>
            <h2>Your whole stack on one Android screen.</h2>
          </header>
          <div className="capability-grid">
            <article><span>01</span><h3>Hosting</h3><p>{providerNames("hosting")}: projects, deployments, logs, DNS and releases.</p></article>
            <article><span>02</span><h3>Domains</h3><p>{providerNames("registrars")}: expiry, auto renew, locks, nameservers and DNS.</p></article>
            <article><span>03</span><h3>Site services</h3><p>{providerNames("sites")}: search, traffic, speed and uptime.</p></article>
            <article><span>04</span><h3>Sample data</h3><p>Tap Explore sample data on first launch to try every screen with fictional accounts before connecting your own.</p></article>
          </div>
        </section>

        <section aria-labelledby="android-pricing" className="product-guide" id="pricing">
          <header>
            <p className="instrument-label"><span>03</span> Pricing</p>
            <h2 id="android-pricing">Free to view. Pro makes changes.</h2>
          </header>
          <div className="price-console">
            <div className="price-console-head"><span>Verceltics Pro</span><span>Google Play Billing</span><span>Changes + unlimited accounts</span></div>
            <div className="price-options">
              {plans.map((plan) => (
                <div className="price-row" key={plan.name}>
                  <span>{plan.code}</span><strong>{plan.name}</strong><p>{plan.detail}</p><b>{plan.price}</b>
                </div>
              ))}
            </div>
          </div>
          <div className="product-guide-copy">
            <p>US reference prices. Google Play shows the current local price and trial eligibility at checkout, and that price applies. Free includes one hosting, one registrar and one site account, with every detail, report and log.</p>
          </div>
        </section>

        <section className="direct-architecture">
          <div>
            <p className="instrument-label instrument-label--light"><span>04</span> Private connection</p>
            <h2>Your tokens stay on your phone.</h2>
            <p>Verceltics encrypts every token with Android Keystore in app-private storage. Requests go straight to each provider&apos;s official HTTPS API. There is no Verceltics server in between.</p>
            <Link href="/privacy">Read the full privacy architecture <span aria-hidden="true">→</span></Link>
          </div>
          <dl>
            <div><dt>Credential storage</dt><dd>Android Keystore</dd></div>
            <div><dt>Request path</dt><dd>Phone → provider API</dd></div>
            <div><dt>Verceltics proxy</dt><dd>None</dd></div>
            <div><dt>Source</dt><dd>Open under MIT</dd></div>
          </dl>
        </section>

        <section className="product-faq">
          <header>
            <p className="instrument-label"><span>05</span> Android notes</p>
            <h2>Verceltics for Android questions.</h2>
            <div className="product-guide-copy">
              <p>On iPhone or iPad? <a href={APP_STORE_URL} rel="noreferrer" target="_blank">Download Verceltics on the App Store</a>. Using Vercel? See <Link href="/vercel-analytics-ios">Vercel Analytics on iPhone and iPad</Link> and all <Link href="/integrations">{integrationCount} integrations</Link>.</p>
            </div>
          </header>
          <div className="faq-manual">
            {questions.map((entry, index) => (
              <details key={entry.question}>
                <summary><span>{String(index + 1).padStart(2, "0")}</span><strong>{entry.question}</strong><i aria-hidden="true">+</i></summary>
                <p>{entry.answer}</p>
              </details>
            ))}
          </div>
        </section>

        <section className="home-library-section">
          <header className="section-intro"><div><p className="instrument-label"><span>06</span> Setup guides</p><h2>Connect the services you use.</h2></div><p>Each guide lists the access you need, the steps and what to check if data is missing. New here? <Link href="/guides/try-verceltics-with-sample-data">Try the sample data first</Link>, or read <Link href="/guides/verceltics-pro-purchases-and-restore">how Pro purchases and restore work</Link>.</p></header>
          <ProviderGuideIndex />
        </section>
      </main>

      <SiteFooter />
    </div>
  );
}
