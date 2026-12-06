import { useQuery } from "@tanstack/react-query";
import { getJson } from "../api/client";

export function GraphPage() {
  const rings = useQuery({
    queryKey: ["rings"],
    queryFn: () => getJson<{ items: Record<string, unknown>[] }>("/v1/graph/rings")
  });
  const items = rings.data?.items ?? [];
  return (
    <section>
      <h1>Graph</h1>
      <table>
        <thead>
          <tr><th>entity</th><th>fan-in</th><th>fan-out</th><th>shared devices</th><th>hops</th><th>edge</th></tr>
        </thead>
        <tbody>
          {items.map((row, index) => (
            <tr key={index}>
              <td>{String(row.entity_id ?? row.from_id ?? "")}</td>
              <td>{String(row.fan_in ?? "")}</td>
              <td>{String(row.fan_out ?? "")}</td>
              <td>{String(row.shared_devices ?? "")}</td>
              <td>{String(row.min_hops ?? "")}</td>
              <td>{String(row.edge_type ?? "TRANSFERS_TO")}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {rings.isSuccess && items.length === 0 && <p>GET /v1/graph/rings returned nothing.</p>}
    </section>
  );
}
