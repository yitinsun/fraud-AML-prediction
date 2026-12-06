export const FEATURES = [
  "out_tx_count_1h",
  "out_amount_sum_24h",
  "in_to_out_ratio_1h",
  "time_since_last_in_sec",
  "amount_zscore_90d",
  "is_first_time_beneficiary",
  "new_device_and_high_amt",
  "active_call_new_payee",
  "ip_proxy_or_hosting_flag",
  "device_shared_cust_7d",
  "bene_fan_in_unique_24h",
  "min_hops_to_sar_entity",
  "gnn_mule_embedding_score",
  "account_age_days",
  "sanctions_pep_max_score"
];

export interface DecisionItem {
  txId: string;
  action: string;
  dispositionCode: string;
  latencyMs: number;
  modelVersion: string;
}

export interface CommandCenter {
  championVersion: string;
  decisionCounts: Record<string, number>;
  openCases: number;
  pkycQueueDepth: number;
  recentDecisions: DecisionItem[];
}

export interface PipelineHealth {
  mysql: string;
  kafka: string;
  flink: string;
  spark: string;
  services: { id: string; port: number; status: string }[];
}

export interface LatencyBudget {
  totalMs: number;
  stages: { name: string; budgetMs: number }[];
}

export async function getJson<T>(path: string): Promise<T> {
  const response = await fetch(path);
  if (!response.ok) {
    throw new Error(await response.text());
  }
  return response.json() as Promise<T>;
}

export async function sendJson<T>(path: string, method: string, body: unknown): Promise<T> {
  const response = await fetch(path, {
    method,
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body)
  });
  const text = await response.text();
  if (!response.ok) {
    throw new Error(text || response.statusText);
  }
  return JSON.parse(text) as T;
}
