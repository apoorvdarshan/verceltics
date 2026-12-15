import assert from "node:assert/strict";
import test from "node:test";
import { VISITS_URL, formatVisits, loadVisits } from "../shared/visits.mjs";

const location = { protocol: "https:", hostname: "verceltics.com" };
const today = "2026-12-15";

function memoryStorage(values = {}) {
  const store = new Map(Object.entries(values));
  return { store, getItem: key => store.get(key) ?? null, setItem: (key, value) => store.set(key, value) };
}

// A stand-in for the counter, so tests never contact the live API.
function counter(body, ok = true) {
  const calls = [];
  return { calls, fetch: async (url, init) => (calls.push([url, init.method]), { ok, json: async () => body }) };
}

test("visitor count posts once a day and only reads afterwards", async () => {
  const storage = memoryStorage();
  const first = counter({ site: "verceltics", visits: 1234 });
  assert.equal(await loadVisits({ location, fetch: first.fetch, getStorage: () => storage, today }), 1234);
  assert.deepEqual(first.calls, [[VISITS_URL, "POST"]]);
  assert.equal(storage.store.get("visit-day"), today);

  const again = counter({ site: "verceltics", visits: 1234 });
  assert.equal(await loadVisits({ location, fetch: again.fetch, getStorage: () => storage, today }), 1234);
  assert.deepEqual(again.calls, [[VISITS_URL, "GET"]]);

  const blocked = counter({ site: "verceltics", visits: 9 });
  const deny = () => { throw new Error("storage blocked"); };
  assert.equal(await loadVisits({ location, fetch: blocked.fetch, getStorage: deny, today }), 9);
  assert.deepEqual(blocked.calls, [[VISITS_URL, "GET"]]);
});

test("visitor count stays hidden on failures and outside the deployed site", async () => {
  for (const [body, ok] of [[{ error: "unknown site" }, false], [{ visits: 0 }, true], [{ visits: "7" }, true], [null, true]]) {
    const storage = memoryStorage();
    assert.equal(await loadVisits({ location, fetch: counter(body, ok).fetch, getStorage: () => storage, today }), null);
    assert.equal(storage.store.size, 0);
  }
  const offline = async () => { throw new TypeError("Failed to fetch"); };
  assert.equal(await loadVisits({ location, fetch: offline, getStorage: () => memoryStorage(), today }), null);

  for (const local of [{ protocol: "http:", hostname: "verceltics.com" }, { protocol: "https:", hostname: "localhost" }]) {
    const unused = counter({ visits: 5 });
    assert.equal(await loadVisits({ location: local, fetch: unused.fetch, getStorage: () => memoryStorage(), today }), null);
    assert.equal(unused.calls.length, 0);
  }
});

test("visitor count label uses grouped digits and singular for one", () => {
  assert.equal(formatVisits(1), "1 visitor");
  assert.equal(formatVisits(1234), "1,234 visitors");
});
