# Panel design

A dense operations console, not a marketing page. One chrome, many workspaces.

## Chrome

- Left rail lists every route in `PRD.md`. The rail stays visible.
- Top bar shows MySQL, Kafka, Flink, and Spark as up/down chips from
  pipeline health, plus the champion version `framl-ensemble-v4.2.1`.
- Main region is a 12-column grid. List pages use a filter strip, a table,
  and a right-hand inspector. Do not navigate away to see one row.

## Workspaces that must look busy on first paint

- Command center: four KPI tiles, a decision-action mix chart, a latency
  budget chart (5 / 15 / 32 / 40 / 75 ms marks), and a live tape of ten rows.
- Interdictions: queue table with action, disposition, rail, amount, and the
  top reason code. Selecting a row opens the inspector with the feature values.
- Entity 360: identity, accounts, devices, UBO depth, pKYC tier, and a
  neighborhood list.
- Graph: ring table (fan-in, fan-out, shared device count, hop distance).
- Case dossier: timeline, disposition form, and the SAR template with the
  cited snapshot id visible.
- Models: champion versus shadow, coefficient JSON in a monospace pane,
  promote control labeled as a lab action with no access check.
- Pipeline: one row per Spring port 8080–8089 plus the two jobs.

## Visual rules

- Background `#121417`, text `#e7e4dc`, ALLOW `#2f7d4a`,
  STEP_UP_AUTH `#3d7ea6`, HOLD_AND_CHALLENGE `#e0a100`, BLOCK `#c4362c`.
- Monospace for ids, scores, and JSON. Proportional type for labels.
- Tables show at least six columns where the API has the fields.
- Empty states name the API that returned nothing. No illustration-only empties.

## Out of the visual design

No login wall, no avatar menu, no permission badges.
