"use client";

import { useSyncExternalStore } from "react";

// The year in the prerendered HTML, shown until the page loads its scripts.
const PRERENDERED_YEAR = 2027;

const subscribe = () => () => {};

/** The current year, for the footer's copyright line, so it never needs a yearly edit. */
export function CurrentYear() {
  return useSyncExternalStore(
    subscribe,
    () => new Date().getFullYear(),
    () => PRERENDERED_YEAR,
  );
}
