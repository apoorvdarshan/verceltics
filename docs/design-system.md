# Verceltics design system: Lines

The logo is a small route map: three coloured lines with round stops, one of them joining the others. The app has three
workspaces: Hosting, Registrars and Sites. So each workspace is a line, and everything inside it is a stop on that line.

Use this file for both apps. Colour, type, geometry and wording match on iOS and Android. Navigation, menus, sheets and
system controls stay native to each platform.

## Principles

1. **The line carries meaning.** A line shows belonging (account to its projects), order (deployments over time) or
   length (days until a domain expires, share of visitors). If a line would say nothing, leave it out.
2. **Open page, few boxes.** Content sits directly on the canvas. A filled group is only for things that act as one unit,
   such as a settings list, a form or a code block. No outlined cards, no shadows, no gradients, no glow.
3. **Quiet when healthy, clear when not.** A healthy state is a small dot and grey text. Colour in text is for problems
   and for the workspace accent.
4. **Readable first.** Sentence case everywhere. No all-caps labels, no letter spacing, no text under 12 pt/sp.
5. **One accent per workspace.** Provider brand colours appear only inside the provider's own logo.

## Colour

| Token | Light | Dark | Use |
| --- | --- | --- | --- |
| canvas | `#FFFFFF` | `#000000` | page background |
| surface | `#F4F5F8` | `#131315` | filled group, search field |
| surfaceRaised | `#E9EBF0` | `#212124` | control inside a group, secondary button, chip |
| textPrimary (ink) | `#0B0C0F` | `#FFFFFF` | titles, values |
| textSecondary | `#5A5D68` | `#A1A1AA` | supporting text |
| textTertiary | `#70737F` | `#7C7C86` | chevrons, axis labels |
| divider | ink at 9% | white at 11% | hairline inside a group, chart grid |
| track | ink at 9% | white at 13% | unfilled part of a line |
| lineHosting (signal) | `#0866F0` | `#2B8CFF` | Hosting line, links, primary button |
| lineRegistrars | ink | ink | Registrars line |
| lineSites | `#8B3DF0` | `#B072FF` | Sites line |
| success | `#0B8548` | `#35D07F` | healthy dot |
| warning | `#A65C00` | `#FFB224` | needs attention |
| danger | `#CF261D` | `#FF5F57` | failed, expired |

Text on a filled lineHosting button is white in light mode and black in dark mode. An ink button uses canvas-coloured text.

## Type

Onest (SIL Open Font License) on both platforms, bundled as static Regular, Medium, SemiBold and Bold. Numbers use the
typeface's own proportional figures; tabular figures only where digits line up in a column, such as share rows. Code, hashes, log lines and API bodies use the platform's monospaced font.

| Role | Size / line | Weight |
| --- | --- | --- |
| page title | 34 / 40, tracking -0.5 | Bold |
| hero number | 44 / 48, tracking -1 | SemiBold |
| title | 24 / 30 | Bold |
| section title | 20 / 26 | Bold |
| row title | 17 / 22 | SemiBold |
| body | 16 / 23 | Regular |
| supporting | 14 / 19 | Regular |
| small | 13 / 17 | Medium |
| smallest | 12 / 16 | Medium |

## Geometry

- Page margin 20 (24 on regular width). Section gap 36. Gap from a section title to its content 14.
- Filled group radius 22, inner control radius 14. Buttons, chips and search fields are capsules.
- Line thickness 5, round caps. Small bars are 5 as well. Chart line 4.
- Rail: the vertical line's centre is 20 from the row's leading edge (page margin 20, so 40 from the screen edge).
  Row text starts 56 from the row's leading edge.
- Stop: a 40 x 40 icon centred on the rail with a 4-wide canvas-coloured gap around it, so the line visibly breaks
  around the stop. Icon radius 12. Small stop: a 14 dot in the line colour with a 4 gap.
- Minimum touch target 44 pt / 48 dp.

## Components

**Page header.** Large left-aligned page title. The account switcher and refresh are toolbar actions.

**Account stop.** First stop of the rail: the provider logo in a 40 circle filled with surfaceRaised, the account name
(row title), a plain summary below it ("5 projects"). The rail starts at this circle. No "Connected" badge when healthy.

**Rail list.** Project, app, site or service rows on one continuous vertical line in the workspace colour. Row: name
(row title) with the time or key value right-aligned in supporting grey, then the domain, then one line for the latest
commit. Row spacing 26. The rail ends at the last stop and never runs past it. A failed latest deployment shows a danger dot
at the icon's lower right and "Failed" in danger colour instead of the time. The whole row is the touch target; no chevron.

**Deployment rail.** Newest first. Production deployments are small stops on the rail. Preview deployments sit one step
to the right (centre 20 further) and join the rail with the logo's S-curve, 3 thick, in lineSites colour. Failed stops are
danger-coloured rings (hollow). Building stops are hollow in the line colour and pulse gently.

**Runway.** Domain rows on a shared time scale from today (left) to 12 months (right), sorted by soonest expiry. Row: domain
name left, "347 days" right; under them a full-width 5-thick track with a line from a 13 dot at today to a 13 dot at the
expiry day. Colour: ink; warning at 30 days or fewer; danger when expired (dot only). More than 12 months: the line runs
the full width with no end dot. A small scale (Today, 3 mo, 6 mo, 9 mo, 1 yr) sits above the first row. Below the line, only
exceptions: "Auto-renew off", "Unlocked", in supporting grey.

**Metric trio.** Up to three metrics side by side with no boxes: label (small, grey), value (title), change
("+14%", success or danger). Each starts with a 5-thick, 24-long line in its own colour: blue, ink, violet. On analytics
the trio is also the chart's metric switch: the selected line grows to the full column width and the others go to 35%.

**Chart.** One 4-thick rounded line in the metric's colour, smooth monotone interpolation, a 13 dot at the last point.
No area fill. Three horizontal grid lines in divider colour, value labels inside at the top left of each line, dates below.
Dragging moves a stop along the line and shows its value and date in place of the headline.

**Share rows.** Breakdown lists (pages, countries, referrers): label left, value right, a 5-thick line under them whose
length is the share of the largest value, on a track. Sentence-case section title above. Top five, then "Show all".

**Score line.** PageSpeed scores: label and score, then a track from 0 to 100 with a dot at the score. Success from 90,
warning from 50, danger below 50.

**Filled group.** Settings and details: surface fill, radius 22, rows 52 or taller, divider inset to the text. Row icons are
plain 20 symbols in textSecondary, with no tile behind them. Detail rows: label left in textSecondary, value right in textPrimary;
long values go under the label.

**Status.** An 8 dot plus sentence-case text at 13. Text is textSecondary when healthy, and the state colour for warning or danger.

**Primary button.** Capsule, 52 high, lineHosting fill. **Secondary button.** Capsule, 44 to 48 high, surfaceRaised fill, ink text.

**Segmented choice.** Capsule track in surface; the selected segment is ink with canvas text.

**Banner.** Surface group with a 5-thick vertical line in the state colour at the leading edge, title, message, text action.

**Loading.** The same rail or runway with blank stops and grey bars, fading gently. Never spinning cards.

**Empty.** Three short logo lines, one sentence, one button.

**Navigation.** iOS keeps the system tab bar. Android uses a floating capsule dock. The selected tab takes its workspace
colour (Hosting blue, Registrars ink, Sites violet, About ink).

**Welcome.** The logo's three lines draw themselves once across the screen with provider logos as stops, joining into one
line that leads to the headline and button. Reduced motion shows the finished drawing.

## Wording

Say what a thing is in plain words. "Expires in 12 days", not "Attention". "5 projects", not "5/5". Avoid middle-dot
chains: use separate lines, commas or spacing. Buttons say what happens: "Connect hosting", "Open website".
