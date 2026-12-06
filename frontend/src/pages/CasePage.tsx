import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { useParams } from "react-router";
import { getJson, sendJson } from "../api/client";

export function CasePage() {
  const { id = "" } = useParams();
  const dossier = useQuery({
    queryKey: ["case", id],
    queryFn: () => getJson<Record<string, unknown>>(`/v1/cases/${id}`)
  });
  const [outcome, setOutcome] = useState("CONFIRMED");
  const [snapshot, setSnapshot] = useState("");
  const [narrative, setNarrative] = useState("");

  async function draft() {
    const body = await sendJson<{ narrative: string; citedFeatureSnapshotId: string }>(`/v1/cases/${id}/sar-draft`, "POST", {});
    setNarrative(body.narrative);
    setSnapshot(body.citedFeatureSnapshotId);
  }

  async function dispose() {
    await sendJson(`/v1/cases/${id}/dispositions`, "POST", { outcome });
  }

  return (
    <section>
      <h1>Case</h1>
      <p>Timeline for {id}. Status {String(dossier.data?.status ?? "OPEN")}.</p>
      <label>
        Disposition
        <select aria-label="Disposition" value={outcome} onChange={(event) => setOutcome(event.target.value)}>
          <option>CONFIRMED</option>
          <option>FALSE_POSITIVE</option>
          <option>ESCALATED</option>
        </select>
      </label>
      <button type="button" onClick={dispose}>Record disposition</button>
      <button type="button" onClick={draft}>Draft SAR</button>
      <pre>{narrative}</pre>
      <p>Snapshot {snapshot}</p>
      {dossier.isError && <p>GET /v1/cases/{id} returned nothing.</p>}
    </section>
  );
}
