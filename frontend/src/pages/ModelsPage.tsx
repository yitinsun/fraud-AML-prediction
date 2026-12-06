import { useQuery } from "@tanstack/react-query";
import { getJson, sendJson } from "../api/client";

export function ModelsPage() {
  const models = useQuery({
    queryKey: ["models"],
    queryFn: () => getJson<{ items: { version: string; role: string; active: boolean; coefficients_json?: string }[] }>("/v1/models")
  });
  async function promote(version: string) {
    await sendJson(`/v1/models/${version}/promote`, "POST", {});
    await models.refetch();
  }
  return (
    <section>
      <h1>Models</h1>
      <table>
        <thead><tr><th>version</th><th>role</th><th>active</th><th>coefficients</th><th>lab</th><th>action</th></tr></thead>
        <tbody>
          {(models.data?.items ?? []).map((row) => (
            <tr key={row.version}>
              <td>{row.version}</td>
              <td>{row.role}</td>
              <td>{String(row.active)}</td>
              <td><pre>{row.coefficients_json ?? "{}"}</pre></td>
              <td>lab action, no access check</td>
              <td><button type="button" onClick={() => promote(row.version)}>Promote</button></td>
            </tr>
          ))}
        </tbody>
      </table>
      {models.isError && <p>GET /v1/models returned nothing.</p>}
    </section>
  );
}
