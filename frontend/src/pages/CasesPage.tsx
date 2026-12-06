import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { getJson, sendJson } from "../api/client";

export function CasesPage() {
  const cases = useQuery({
    queryKey: ["cases"],
    queryFn: () => getJson<{ items: { case_id?: string; caseId?: string; tx_id?: string; status?: string; queue_name?: string }[] }>("/v1/cases")
  });
  async function openCase() {
    await sendJson("/v1/cases", "POST", { txId: "tx-lab", queueName: "PRIORITY_FRAML_INVESTIGATIONS" });
    await cases.refetch();
  }
  return (
    <section>
      <h1>Cases</h1>
      <button type="button" onClick={openCase}>Open case</button>
      <table>
        <thead><tr><th>case</th><th>tx</th><th>status</th><th>queue</th><th>link</th><th>owner</th></tr></thead>
        <tbody>
          {(cases.data?.items ?? []).map((row, index) => {
            const id = row.caseId ?? row.case_id ?? String(index);
            return (
              <tr key={id}>
                <td>{id}</td>
                <td>{row.tx_id}</td>
                <td>{row.status}</td>
                <td>{row.queue_name}</td>
                <td><Link to={`/cases/${id}`}>Open</Link></td>
                <td>case-investigation</td>
              </tr>
            );
          })}
        </tbody>
      </table>
      {cases.isSuccess && (cases.data?.items ?? []).length === 0 && <p>GET /v1/cases returned nothing.</p>}
    </section>
  );
}
