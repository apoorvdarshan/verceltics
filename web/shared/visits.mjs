// Public visitor count shown in the site footer, served by visits.apoorvdarshan.com.
// A browser adds at most one visit a day; the counter also ignores a browser's repeat visits within six hours.
export const VISITS_URL = "https://visits.apoorvdarshan.com/v1/verceltics";
export const VISIT_KEY = "visit-day";

// Only the deployed site reads or adds to the count, never local development.
const isDeployedSite = ({ protocol, hostname }) =>
  protocol === "https:" && !/^(localhost|127\.|\[::1\])/.test(hostname);

/**
 * Counts this browser at most once a day (POST) and otherwise only reads the count (GET).
 * Resolves to the visit total, or to null on any failure so the footer shows nothing.
 * @returns {Promise<number | null>}
 */
export async function loadVisits({
  location = globalThis.location,
  fetch = globalThis.fetch,
  getStorage = () => globalThis.localStorage,
  today = new Date().toISOString().slice(0, 10),
} = {}) {
  try {
    if (!isDeployedSite(location)) return null;
    let counted;
    try {
      counted = getStorage().getItem(VISIT_KEY) === today;
    } catch {
      counted = true; // Storage is blocked: only read the count, so this browser cannot inflate it.
    }
    const response = await fetch(VISITS_URL, { method: counted ? "GET" : "POST", headers: { Accept: "application/json" } });
    if (!response.ok) return null;
    const { visits } = await response.json();
    if (typeof visits !== "number" || !(visits > 0)) return null;
    try {
      getStorage().setItem(VISIT_KEY, today);
    } catch {
      // The count still shows without the reminder.
    }
    return visits;
  } catch {
    return null;
  }
}

/** @param {number} visits */
export function formatVisits(visits) {
  return new Intl.NumberFormat("en-US").format(visits) + (visits === 1 ? " visitor" : " visitors");
}
