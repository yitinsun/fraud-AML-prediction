import { useQuery } from "@tanstack/react-query";
import { createColumnHelper, getCoreRowModel, useReactTable } from "@tanstack/react-table";
import { useState } from "react";
import { getJson, type DecisionItem } from "../api/client";
import styles from "../styles/app.module.css";

const columns = createColumnHelper<DecisionItem>();
const defs = [
  columns.accessor("txId", { header: "tx" }),
  columns.accessor("action", { header: "action" }),
  columns.accessor("dispositionCode", { header: "disposition" }),
  columns.accessor("latencyMs", { header: "latency" }),
  columns.accessor("modelVersion", { header: "model" })
];

export function DecisionsPage() {
  const decisions = useQuery({
    queryKey: ["decisions"],
    queryFn: () => getJson<{ items: DecisionItem[] }>("/v1/framl/decisions")
  });
  const table = useReactTable({
    data: decisions.data?.items ?? [],
    columns: defs,
    getCoreRowModel: getCoreRowModel()
  });
  const [raw, setRaw] = useState('{"tx_id":"keep"}');
  const [sla, setSla] = useState("");
  const [selected, setSelected] = useState("");

  async function score() {
    const response = await fetch("/v1/framl/score", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: raw
    });
    if (response.status === 504) {
      const body = await response.json() as { message?: string };
      setSla(body.message ?? "SCORE_SLA");
    }
  }

  return (
    <section>
      <h1>Decisions</h1>
      <table>
        <thead>
          {table.getHeaderGroups().map((group) => (
            <tr key={group.id}>
              {group.headers.map((header) => <th key={header.id}>{String(header.column.columnDef.header)}</th>)}
              <th>queue</th>
            </tr>
          ))}
        </thead>
        <tbody>
          {table.getRowModel().rows.map((row) => (
            <tr key={row.id} onClick={() => setSelected(row.original.txId)}>
              {row.getVisibleCells().map((cell) => <td key={cell.id}>{String(cell.getValue())}</td>)}
              <td>{row.original.action}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {decisions.isError && <p>GET /v1/framl/decisions returned nothing.</p>}
      <label>
        Score request
        <textarea aria-label="Score request" value={raw} onChange={(event) => setRaw(event.target.value)} />
      </label>
      <button type="button" onClick={score}>Score</button>
      {sla && <p role="alert">{sla}</p>}
      {selected && <aside className={styles.mono}>Selected {selected}</aside>}
    </section>
  );
}
