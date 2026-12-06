import { useQuery } from "@tanstack/react-query";
import { Bar, BarChart, XAxis, YAxis } from "recharts";
import { getJson, type CommandCenter, type LatencyBudget } from "../api/client";
import styles from "../styles/app.module.css";

const actions = ["ALLOW", "STEP_UP_AUTH", "HOLD_AND_CHALLENGE", "BLOCK"];

export function CommandCenterPage() {
  const command = useQuery({
    queryKey: ["command"],
    queryFn: () => getJson<CommandCenter>("/v1/panel/command-center")
  });
  const latency = useQuery({
    queryKey: ["latency"],
    queryFn: () => getJson<LatencyBudget>("/v1/panel/latency-budget")
  });
  const counts = command.data?.decisionCounts ?? {};
  const chart = actions.map((action) => ({ action, count: counts[action] ?? 0 }));
  return (
    <section>
      <h1>Command center</h1>
      <div className={styles.grid}>
        {actions.map((action) => (
          <article key={action} className={styles.tile}>
            <div className={styles[action as "ALLOW"]}>{action}</div>
            <strong className={styles.mono}>{counts[action] ?? 0}</strong>
          </article>
        ))}
        <article className={styles.wide}>
          <BarChart width={420} height={160} data={chart}>
            <XAxis dataKey="action" hide />
            <YAxis allowDecimals={false} />
            <Bar dataKey="count" fill="#3d7ea6" />
          </BarChart>
        </article>
        <article className={styles.side}>
          <p>Latency budget {latency.data?.totalMs ?? 75} ms</p>
          <ul>
            {(latency.data?.stages ?? [
              { name: "rules", budgetMs: 5 },
              { name: "features", budgetMs: 10 },
              { name: "scoring", budgetMs: 17 },
              { name: "policy", budgetMs: 8 },
              { name: "publish", budgetMs: 35 }
            ]).map((stage) => (
              <li key={stage.name}>{stage.name} {stage.budgetMs} ms</li>
            ))}
          </ul>
          <p>Open cases {command.data?.openCases ?? 0}. pKYC queue {command.data?.pkycQueueDepth ?? 0}.</p>
        </article>
      </div>
      <table>
        <thead>
          <tr><th>tx</th><th>action</th><th>disposition</th><th>latency</th><th>model</th><th>champion</th></tr>
        </thead>
        <tbody>
          {(command.data?.recentDecisions ?? []).map((row) => (
            <tr key={row.txId}>
              <td className={styles.mono}>{row.txId}</td>
              <td>{row.action}</td>
              <td>{row.dispositionCode}</td>
              <td>{row.latencyMs}</td>
              <td>{row.modelVersion}</td>
              <td>{command.data?.championVersion}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {command.isError && <p>GET /v1/panel/command-center returned nothing.</p>}
    </section>
  );
}
