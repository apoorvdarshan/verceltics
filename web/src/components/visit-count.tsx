"use client";

import { useEffect, useState } from "react";

import { formatVisits, loadVisits } from "../../shared/visits.mjs";

// One request per page load; client-side navigation reuses the count.
let pending: Promise<number | null> | undefined;

/** Footer visitor count. Renders nothing until a count arrives, and nothing at all if it can't load. */
export function VisitCount() {
  const [visits, setVisits] = useState<number | null>(null);

  useEffect(() => {
    let active = true;
    pending ??= loadVisits();
    pending.then((count) => {
      if (active) setVisits(count);
    });
    return () => {
      active = false;
    };
  }, []);

  if (visits === null) return null;

  return (
    <span className="footer-visits">
      <i aria-hidden="true">·</i>
      {formatVisits(visits)}
    </span>
  );
}
