import { useQuery } from "@tanstack/react-query";
import { getJson, type PipelineHealth } from "../api/client";

export function PipelinePage() {
  const pipeline = useQuery({
    queryKey: ["pipeline"],
    queryFn: () => getJson<PipelineHealth>("/v1/panel/pipeline-health")
  });
  return (
    <section>
      <h1>Pipeline</h1>
      <table>
        <thead><tr><th>id</th><th>port</th><th>status</th><th>kind</th><th>mysql</th><th>jobs</th></tr></thead>
        <tbody>
          {(pipeline.data?.services ?? []).map((row) => (
            <tr key={row.id}>
              <td>{row.id}</td>
              <td>{row.port}</td>
              <td>{row.status}</td>
              <td>spring</td>
              <td>{pipeline.data?.mysql}</td>
              <td>streaming-features 8091 / batch-graph 8092</td>
            </tr>
          ))}
        </tbody>
      </table>
      {pipeline.isError && <p>GET /v1/panel/pipeline-health returned nothing.</p>}
    </section>
  );
}
