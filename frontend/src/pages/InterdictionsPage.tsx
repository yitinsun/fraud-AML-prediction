import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { FEATURES, getJson, type DecisionItem } from "../api/client";
import styles from "../styles/app.module.css";

export function InterdictionsPage() {
  const decisions = useQuery({
    queryKey: ["decisions"],
    queryFn: () => getJson<{ items: DecisionItem[] }>("/v1/framl/decisions")
  });
  const rows = (decisions.data?.items ?? []).filter((row) => row.action !== "ALLOW");
  const [selected, setSelected] = useState<DecisionItem | null>(null);
  return (
    <section>
      <h1>Interdictions</h1>
      <table>
        <thead>
          <tr><th>tx</th><th>action</th><th>disposition</th><th>rail</th><th>amount</th><th>reason</th></tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.txId} onClick={() => setSelected(row)}>
              <td className={styles.mono}>{row.txId}</td>
              <td className={styles[row.action as "BLOCK"]}>{row.action}</td>
              <td>{row.dispositionCode}</td>
              <td>{row.modelVersion}</td>
              <td>{row.latencyMs}</td>
              <td>{row.dispositionCode}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {decisions.isSuccess && rows.length === 0 && <p>GET /v1/framl/decisions returned no interdictions.</p>}
      {selected && (
        <aside>
          <h2>Inspector</h2>
          {FEATURES.map((name) => <div key={name} className={styles.mono}>{name}</div>)}
        </aside>
      )}
    </section>
  );
}
