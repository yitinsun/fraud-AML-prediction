import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { getJson, sendJson } from "../api/client";

export function PkycPage() {
  const queue = useQuery({
    queryKey: ["pkyc"],
    queryFn: () => getJson<{ items: { entity_id?: string; reason?: string }[] }>("/v1/pkyc/queue")
  });
  const [entity, setEntity] = useState("ent_lab");
  async function rescore() {
    await sendJson(`/v1/pkyc/${entity}/rescore`, "POST", {});
    await queue.refetch();
  }
  return (
    <section>
      <h1>pKYC</h1>
      <input aria-label="Entity id" value={entity} onChange={(event) => setEntity(event.target.value)} />
      <button type="button" onClick={rescore}>Rescore</button>
      <table>
        <thead><tr><th>entity</th><th>reason</th><th>tier</th><th>age</th><th>queue</th><th>owner</th></tr></thead>
        <tbody>
          {(queue.data?.items ?? []).map((row, index) => (
            <tr key={row.entity_id ?? index}>
              <td>{row.entity_id}</td>
              <td>{row.reason}</td>
              <td>STANDARD</td>
              <td></td>
              <td>rescore</td>
              <td>pkyc-risk</td>
            </tr>
          ))}
        </tbody>
      </table>
      {queue.isSuccess && (queue.data?.items ?? []).length === 0 && <p>GET /v1/pkyc/queue returned nothing.</p>}
    </section>
  );
}
