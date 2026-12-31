# Free and Pro

One set of rules for iOS and Android. RevenueCat's "Verceltics Pro" entitlement is the only thing that grants Pro.

## Free

- One connected account in each workspace: one hosting, one registrar, one site service.
- Everything can be viewed: lists, details, reports, logs, full audits, API catalogs, links out and copying.
- API requests that only read, including GraphQL dataset queries.
- One read-only SQL statement at a time (`SELECT` or `EXPLAIN`) in the D1 console.
- Updating the credentials of an account that is already connected, switching accounts and removing accounts.

## Pro

- Adding another account to a workspace that already has one.
- Anything that changes something at a provider: redeploy, retry, rollback, purge cache, DNS records and settings,
  security rules, secrets, cron triggers, domains, storage, deleting, uploads, every other SQL statement and every API
  request the app already treats as a write.

## How it behaves

- Ask before the form or confirmation opens, never after someone has filled it in. The one exception is a second account
  of the same provider: the app can only tell it from an update after checking the credentials.
- After a purchase the action the person asked for continues.
- Accounts already connected stay connected and usable, whatever the plan. Only adding a new one is limited.
- A lapsed subscription keeps full viewing.
- About always has a Verceltics Pro row, because browsing no longer runs into the paywall.

## Prices

| Plan | US | India |
|---|---:|---:|
| Monthly | $2.99 | ₹99 |
| Yearly, with a 7-day trial for eligible first-time subscribers | $14.99 | ₹499 |
| Lifetime | $29.99 | ₹999 |

The apps always show the price the store returns, never one written in code.

## Comeback offer

The first year of Yearly for $7.99, then the normal yearly price.

- Who: someone whose Pro subscription or trial has ended. On iOS also someone whose Pro is still active but set not to
  renew. Never a lifetime owner, and never a renewing subscriber.
- Where: the Yearly card of the paywall, already selected, and the Verceltics Pro row in About.
- iOS: promotional offer `comeback_yearly` on the yearly product. Android: offer `comeback-yearly` on the yearly base
  plan, tagged `comeback` and `rc-ignore-offer` so it is never picked as the default for everyone else.
- If the store doesn't return the offer, the paywall shows the normal plans.

## Paywall copy

- Title: "Do more with Pro."
- Text: "Everything you connect is free to view. Pro lets you make changes and connect as many accounts as you like."
- "Make changes from your phone": "Redeploy, roll back, edit DNS, clear caches and send API requests that write."
- "Unlimited accounts": "Free includes one hosting, one registrar and one site account. Pro has no limit."
- "Your credentials stay with you": unchanged.
- No plan selected: "Choose a plan to make changes and add more accounts."

With the comeback offer:

- Title: "Welcome back."
- Text: "Your first year of Pro is $7.99, then $14.99 a year."
- Yearly card: badge "Welcome back offer", price "$7.99", detail "first year, then $14.99 per year".
- Button: "Get a year for $7.99".
- Terms: "$7.99 for the first year, then $14.99 per year. Renews annually until canceled."

## About row, "Verceltics Pro"

- Free: "Make changes and add more accounts", opens the paywall.
- Comeback: "Come back for $7.99 for the first year", opens the paywall.
- Active: "Active", opens the store's subscription page. Lifetime: "Lifetime access", no action.
