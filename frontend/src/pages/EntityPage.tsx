import { useQuery } from "@tanstack/react-query";
import { useParams } from "react-router";
import { getJson } from "../api/client";

export function EntityPage() {
  const { id = "" } = useParams();
  const entity = useQuery({ queryKey: ["entity", id], queryFn: () => getJson<Record<string, unknown>>(`/v1/entities/${id}`) });
  const ubos = useQuery({ queryKey: ["ubos", id], queryFn: () => getJson<{ items?: unknown[] }>(`/v1/entities/${id}/ubos`) });
  const rating = useQuery({ queryKey: ["rating", id], queryFn: () => getJson<{ tier?: string }>(`/v1/pkyc/${id}/rating`) });
  const neighborhood = useQuery({
    queryKey: ["neighborhood", id],
    queryFn: () => getJson<{ nodes?: { node_id?: string }[] }>(`/v1/graph/entities/${id}/neighborhood`)
  });
  return (
    <section>
      <h1>Entity</h1>
      <p className="mono">{id}</p>
      <p>Accounts and devices come from GET /v1/entities/{id}.</p>
      <p>UBO depth {ubos.data?.items?.length ?? 0}. pKYC {rating.data?.tier ?? "STANDARD"}.</p>
      <ul>
        {(neighborhood.data?.nodes ?? []).map((node, index) => <li key={node.node_id ?? index}>{node.node_id}</li>)}
      </ul>
      {entity.isError && <p>GET /v1/entities/{id} returned nothing.</p>}
    </section>
  );
}
