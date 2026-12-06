import { useState } from "react";
import { FEATURES, getJson } from "../api/client";
import styles from "../styles/app.module.css";

export function FeaturesPage() {
  const [account, setAccount] = useState("acct_44109283");
  const [snapshot, setSnapshot] = useState<Record<string, unknown> | null>(null);
  const [empty, setEmpty] = useState("");

  async function load() {
    try {
      setSnapshot(await getJson<Record<string, unknown>>(`/v1/features/${account}/snapshot`));
      setEmpty("");
    } catch {
      setSnapshot(null);
      setEmpty(`GET /v1/features/${account}/snapshot returned nothing.`);
    }
  }

  return (
    <section>
      <h1>Features</h1>
      <input aria-label="Account" value={account} onChange={(event) => setAccount(event.target.value)} />
      <button type="button" onClick={load}>Load snapshot</button>
      <aside>
        <h2>Inspector</h2>
        {FEATURES.map((name) => (
          <div key={name} className={styles.mono}>{name}: {String(snapshot?.[name] ?? "")}</div>
        ))}
      </aside>
      {empty && <p>{empty}</p>}
    </section>
  );
}
