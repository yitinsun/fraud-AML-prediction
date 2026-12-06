import { QueryClient, QueryClientProvider, useQuery } from "@tanstack/react-query";
import { Link, Outlet, RouterProvider, createBrowserRouter } from "react-router";
import { getJson, type PipelineHealth } from "./api/client";
import { CasePage } from "./pages/CasePage";
import { CasesPage } from "./pages/CasesPage";
import { CommandCenterPage } from "./pages/CommandCenterPage";
import { DecisionsPage } from "./pages/DecisionsPage";
import { EntityPage } from "./pages/EntityPage";
import { FeaturesPage } from "./pages/FeaturesPage";
import { GraphPage } from "./pages/GraphPage";
import { InterdictionsPage } from "./pages/InterdictionsPage";
import { ListsPage } from "./pages/ListsPage";
import { ModelsPage } from "./pages/ModelsPage";
import { OnboardingPage } from "./pages/OnboardingPage";
import { PipelinePage } from "./pages/PipelinePage";
import { PkycPage } from "./pages/PkycPage";
import { SessionsPage } from "./pages/SessionsPage";
import { TypologiesPage } from "./pages/TypologiesPage";
import styles from "./styles/app.module.css";

const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: false } }
});

const links = [
  ["/", "Command"],
  ["/decisions", "Decisions"],
  ["/interdictions", "Interdictions"],
  ["/entities/acct_44109283", "Entity"],
  ["/graph", "Graph"],
  ["/features", "Features"],
  ["/cases", "Cases"],
  ["/typologies", "Typologies"],
  ["/models", "Models"],
  ["/pkyc", "pKYC"],
  ["/lists", "Lists"],
  ["/pipeline", "Pipeline"],
  ["/onboarding", "Onboarding"],
  ["/sessions", "Sessions"]
];

function Shell() {
  const pipeline = useQuery({
    queryKey: ["pipeline"],
    queryFn: () => getJson<PipelineHealth>("/v1/panel/pipeline-health")
  });
  const chips = [
    ["MySQL", pipeline.data?.mysql],
    ["Kafka", pipeline.data?.kafka],
    ["Flink", pipeline.data?.flink],
    ["Spark", pipeline.data?.spark]
  ];
  return (
    <div className={styles.shell}>
      <nav className={styles.rail}>
        {links.map(([path, label]) => (
          <Link key={path} to={path}>{label}</Link>
        ))}
      </nav>
      <main className={styles.main}>
        <div className={styles.top}>
          {chips.map(([name, status]) => (
            <span key={name} className={styles.chip}>{name} {status ?? "DOWN"}</span>
          ))}
          <span className={styles.chip}>framl-ensemble-v4.2.1</span>
        </div>
        <Outlet />
      </main>
    </div>
  );
}

export const routes = [
  {
    path: "/",
    element: <Shell />,
    children: [
      { index: true, element: <CommandCenterPage /> },
      { path: "decisions", element: <DecisionsPage /> },
      { path: "interdictions", element: <InterdictionsPage /> },
      { path: "entities/:id", element: <EntityPage /> },
      { path: "graph", element: <GraphPage /> },
      { path: "features", element: <FeaturesPage /> },
      { path: "cases", element: <CasesPage /> },
      { path: "cases/:id", element: <CasePage /> },
      { path: "typologies", element: <TypologiesPage /> },
      { path: "models", element: <ModelsPage /> },
      { path: "pkyc", element: <PkycPage /> },
      { path: "lists", element: <ListsPage /> },
      { path: "pipeline", element: <PipelinePage /> },
      { path: "onboarding", element: <OnboardingPage /> },
      { path: "sessions", element: <SessionsPage /> }
    ]
  }
];

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={createBrowserRouter(routes)} />
    </QueryClientProvider>
  );
}
