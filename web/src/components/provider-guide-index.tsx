import Link from "next/link";
import chapters from "@/content/reference.json";
import { integrationGroups } from "@/data/integrations";

const documented = new Set(chapters.map(chapter => chapter.provider));

/** Every provider's setup guide and API pages, one step from the page it sits on. */
export function ProviderGuideIndex() {
  return <div className="library-grid provider-guide-index">
    {integrationGroups.map(group => <section className="library-card" key={group.id}>
      <h3>{group.label}</h3>
      <ul>{group.providers.map(provider => <li key={provider.slug}>
        <Link href={`/guides/connect-${provider.slug}`}>Connect {provider.name}</Link>
        {documented.has(provider.slug) && <Link href={`/docs/${provider.slug}`}><span className="sr-only">{provider.name} </span>API docs</Link>}
      </li>)}</ul>
    </section>)}
  </div>;
}
