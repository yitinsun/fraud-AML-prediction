import { cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { RouterProvider, createMemoryRouter } from "react-router";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { FEATURES } from "./api/client";
import { routes } from "./App";

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

beforeEach(() => {
  const services = Array.from({ length: 10 }, (_, index) => ({ id: `svc-${index}`, port: 8080 + index, status: "DOWN" }));
  vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL) => {
    const url = String(input);
    if (url.includes("/v1/framl/score")) {
      return json({ message: "SCORE_SLA", fallbackAction: "ALLOW" }, 504);
    }
    if (url.includes("/v1/panel/command-center")) {
      return json({
        championVersion: "framl-ensemble-v4.2.1",
        decisionCounts: { ALLOW: 2, STEP_UP_AUTH: 1, HOLD_AND_CHALLENGE: 1, BLOCK: 1 },
        openCases: 1,
        pkycQueueDepth: 0,
        recentDecisions: []
      });
    }
    if (url.includes("/v1/panel/latency-budget")) {
      return json({ totalMs: 75, stages: [{ name: "rules", budgetMs: 5 }, { name: "features", budgetMs: 10 }, { name: "scoring", budgetMs: 17 }, { name: "policy", budgetMs: 8 }, { name: "publish", budgetMs: 35 }] });
    }
    if (url.includes("/v1/panel/pipeline-health")) {
      return json({ mysql: "UP", kafka: "DOWN", flink: "DOWN", spark: "DOWN", services });
    }
    if (url.includes("/v1/framl/decisions")) {
      return json({
        items: [
          { txId: "allow-1", action: "ALLOW", dispositionCode: "FRAML_ALLOW", latencyMs: 1, modelVersion: "m" },
          { txId: "hold-1", action: "HOLD_AND_CHALLENGE", dispositionCode: "FRAML_APP_MULE_HIGH_RISK", latencyMs: 2, modelVersion: "m" },
          { txId: "step-1", action: "STEP_UP_AUTH", dispositionCode: "FRAML_STEP_UP", latencyMs: 3, modelVersion: "m" },
          { txId: "block-1", action: "BLOCK", dispositionCode: "FRAML_SANCTIONS_BLOCK", latencyMs: 4, modelVersion: "m" }
        ]
      });
    }
    if (url.includes("/sar-draft")) {
      return json({ narrative: "Case case_1 transaction tx action HOLD.", citedFeatureSnapshotId: "fs_cited" });
    }
    return json({ items: [], nodes: [], status: "OPEN" });
  }));
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

function renderAt(path: string) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={client}>
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </QueryClientProvider>
  );
}

const pages: [string, string][] = [
  ["/", "Command center"],
  ["/decisions", "Decisions"],
  ["/interdictions", "Interdictions"],
  ["/entities/e1", "Entity"],
  ["/graph", "Graph"],
  ["/features", "Features"],
  ["/cases", "Cases"],
  ["/cases/case_1", "Case"],
  ["/typologies", "Typologies"],
  ["/models", "Models"],
  ["/pkyc", "pKYC"],
  ["/lists", "Lists"],
  ["/pipeline", "Pipeline"],
  ["/onboarding", "Onboarding"],
  ["/sessions", "Sessions"]
];

it("renders every workspace without a login wall", () => {
  for (const [path, heading] of pages) {
    cleanup();
    renderAt(path);
    expect(screen.getByRole("heading", { name: heading })).toBeInTheDocument();
    expect(screen.queryByText(/sign in/i)).toBeNull();
  }
});

it("shows the four actions and hides allow on interdictions", async () => {
  renderAt("/");
  for (const action of ["ALLOW", "STEP_UP_AUTH", "HOLD_AND_CHALLENGE", "BLOCK"]) {
    expect(await screen.findByText(action)).toBeInTheDocument();
  }
  expect(screen.queryByText("REVIEW")).toBeNull();
  cleanup();
  renderAt("/interdictions");
  expect(await screen.findByText("HOLD_AND_CHALLENGE")).toBeInTheDocument();
  expect(screen.queryByText("ALLOW")).toBeNull();
});

it("prints feature names, the cited snapshot, pipeline ports, and the SLA message", async () => {
  const user = userEvent.setup();
  renderAt("/features");
  for (const name of FEATURES) {
    expect(screen.getByText(new RegExp(name))).toBeInTheDocument();
  }
  cleanup();
  renderAt("/cases/case_1");
  await user.click(screen.getByRole("button", { name: "Draft SAR" }));
  expect(await screen.findByText(/fs_cited/)).toBeInTheDocument();
  cleanup();
  renderAt("/pipeline");
  expect(await screen.findByText("8080")).toBeInTheDocument();
  expect(screen.getByText("8089")).toBeInTheDocument();
  cleanup();
  renderAt("/decisions");
  await user.click(screen.getByRole("button", { name: "Score" }));
  expect(await screen.findByRole("alert")).toHaveTextContent("SCORE_SLA");
  expect(screen.getByLabelText("Score request")).toHaveValue('{"tx_id":"keep"}');
});
