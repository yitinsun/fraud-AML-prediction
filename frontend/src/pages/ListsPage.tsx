import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { getJson, sendJson } from "../api/client";

export function ListsPage() {
  const sanctions = useQuery({
    queryKey: ["sanctions"],
    queryFn: () => getJson<{ items: { name_norm?: string; nameNorm?: string }[] }>("/v1/lists/sanctions")
  });
  const corridors = useQuery({
    queryKey: ["corridors"],
    queryFn: () => getJson<{ items: { country_code?: string; blocked?: boolean }[] }>("/v1/lists/corridors")
  });
  const [name, setName] = useState("");
  async function create() {
    await sendJson("/v1/lists/sanctions", "POST", { nameNorm: name });
    await sanctions.refetch();
  }
  return (
    <section>
      <h1>Lists</h1>
      <input aria-label="Sanction name" value={name} onChange={(event) => setName(event.target.value)} />
      <button type="button" onClick={create}>Create sanction</button>
      <table>
        <thead><tr><th>name</th><th>list</th><th>country</th><th>blocked</th><th>source</th><th>mode</th></tr></thead>
        <tbody>
          {(sanctions.data?.items ?? []).map((row, index) => (
            <tr key={index}><td>{row.nameNorm ?? row.name_norm}</td><td>sanctions</td><td></td><td></td><td>POST</td><td>create</td></tr>
          ))}
          {(corridors.data?.items ?? []).map((row, index) => (
            <tr key={`c${index}`}><td></td><td>corridor</td><td>{row.country_code}</td><td>{String(row.blocked)}</td><td>GET</td><td>display</td></tr>
          ))}
        </tbody>
      </table>
    </section>
  );
}
