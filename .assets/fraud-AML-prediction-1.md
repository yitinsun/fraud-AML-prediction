# Fraud-AML Prediction: Architecture, Features, Graph ML, and Governance

## 1. Microservices & Streaming Architecture

A production FRAML platform separates **sub-second payment decisioning** from **asynchronous network and investigative enrichment** while sharing a single governed lakehouse and entity model.

* **Payment Switch & Risk Gateway (Hot Path — less than 50–100 ms):** Receives ISO 20022 payment events, calls a low-latency scoring orchestrator via gRPC/REST, enforces deterministic sanctions/embargo/limit rules first, and queries pre-materialized features plus fast tabular/sequence inference before releasing or holding the transfer.
* **Event Backbone & Stateful Stream Processor:** Publishes payment events, auth telemetry, device signals, and KYC/UBOs to partitioned topics (e.g., Kafka) keyed by `account_id` or `entity_id`. Stateful stream processors (e.g., Flink) maintain keyed sliding windows and emit real-time feature updates and near-real-time AML typology alerts.
* **Asynchronous Graph & Case Services (Warm Path):** Consumes event streams to update entity/transaction graphs, run multi-hop mule or layering scoring, assemble investigation dossiers, and write immutable audit/lineage records to open lakehouse tables (e.g., Apache Iceberg).
* **Access & Governance Control Plane:** Enforces role-based access (separating fraud operations from restricted AML/SAR investigation visibility), tracks end-to-end lineage from raw event to decision, and logs model inputs, scores, reason codes, and overrides.

---

## 2. Feature Engineering Schemas

Strong FRAML schemas pair **point-in-time correctness** (preventing data leakage during training) with **cross-domain context** across customer, device, account, and counterparty dimensions.

* **Customer & KYC/KYB Schema:** `entity_id`, `entity_type` (individual, corporate, trust), `kyc_risk_tier`, `account_age_days`, `ubo_max_depth`, `pep_flag`, `sanctions_match_score`, `expected_monthly_volume_usd`.
* **Session & Device Schema:** `session_id`, `device_id`, `ip_asn_type` (residential, hosting, VPN/proxy), `geo_country`, `impossible_travel_flag`, `typing_cadence_zscore`, `active_voice_call_flag`.
* **Transaction & Velocity Schema:** `tx_id`, `originator_account_id`, `beneficiary_account_id`, `rail` (FedNow, RTP, ACH, wire, card, crypto), `amount_usd`, `out_tx_count_1h`, `out_amount_sum_24h_usd`, `in_to_out_pass_through_ratio_1h`, `zscore_amount_vs_90d_baseline`.
* **Network & Counterparty Schema:** `counterparty_risk_score`, `shared_device_account_count_7d`, `incoming_unique_senders_24h` (fan-in), `outgoing_unique_receivers_24h` (fan-out), `hop_distance_to_flagged_mule`, `crypto_mixer_exposure_bps`.

---

## 3. Graph ML Algorithms for Mule & Layering Detection

Tabular models evaluate rows independently; Graph Neural Networks (GNNs) learn structural patterns across accounts, devices, IPs, and counterparties.

* **Heterogeneous & Temporal GNNs:** Model typed nodes (`Account`, `Person`, `Device`, `IP`, `Merchant/VASP`) and timestamped edges (`TRANSFERS_TO`, `LOGGED_IN_FROM`, `CONTROLS`). Time-aware message passing captures ordering—distinguishing rapid pass-through layering ($A \to B \to C$ within minutes) from routine recurring payments.
* **Graph Attention Networks (GAT / Relational GNNs):** Weight neighbors and edge types dynamically so high-signal links (e.g., a shared device across five new accounts or an immediate outgoing wire after a P2P spike) dominate node representations over noisy routine ties.
* **GNN + GBDT Hybrid Pipeline:** Use a GNN (trained with supervised SAR/mule labels or self-supervised link/subgraph objectives) to produce dense structural embeddings or risk features, then feed them into a gradient-boosted tree model (e.g., XGBoost/LightGBM) for fast tabular scoring and tree-based feature attribution.
* **Structural & Cycle Signals:** Pair learned embeddings with graph heuristics—strongly connected cycles, funnel/hub-and-spoke fan-in/fan-out ratios, and shortest-path distance to confirmed mule or sanctioned clusters.

---

## 4. Regulatory Explainability & Model Risk Governance

Model risk expectations have shifted alongside rapid AI adoption:

* **U.S. Banking MRM Shift (SR 11-7 to SR 26-2):** In April 2026, U.S. banking regulators (Federal Reserve, OCC, FDIC) issued **SR 26-2** (and rescinded OCC Bulletin 2011-12), replacing **SR 11-7** with non-enforceable guidance focused primarily on institutions over $30 billion in assets while excluding generative and agentic AI in a footnote for separate governance. Even where guidance is non-enforceable, unsafe or unsound practices remain actionable, and frameworks like UK PRA SS1/23 and Canada's OSFI Guideline E-23 keep strict AI/ML validation expectations in force.
* **EU AI Act Alignment:** High-risk financial use cases under the EU AI Act require documented risk management, data governance, audit logging, human oversight, and robustness/accuracy controls—overlapping directly with MRM validation.
* **Explainability & Effective Challenge:** Generate both **global** importance (validating model behavior across cohorts) and **local** per-decision explanations (top contributing features or counterfactual conditions) for investigators and regulators. Maintain independent model validation with real authority to block or restrict deployments, paired with drift, fairness, adversarial/security testing, and tested fallback rules.
