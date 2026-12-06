# Frontend technology stack

Node.js **24**. Not part of any backend POM. Versions follow the reference
panel toolchain where this project does not need a newer major.

## Versions

Exact versions. Do not float them.

- `react` 19.2.0 and `react-dom` 19.2.0
- `typescript` 5.9.3
- `vite` 6.4.1 and `@vitejs/plugin-react` 4.7.0
- `vitest` 3.2.4 and `jsdom` 26.1.0
- `react-router` 7.18.7
- `@tanstack/react-query` 5.108.5
- `@tanstack/react-table` 8.21.3
- `recharts` 2.15.4
- `@testing-library/react` 16.3.0
- `@testing-library/user-event` 14.6.1
- `@testing-library/jest-dom` 6.9.1
- `@types/react` 19.3.0 and `@types/react-dom` 19.3.0

## Files

```text
frontend/package.json
frontend/vite.config.ts
frontend/tsconfig.json
frontend/index.html
frontend/src/main.tsx
frontend/src/App.tsx
frontend/src/api/client.ts
frontend/src/data/typologies.ts
frontend/src/styles/app.module.css
frontend/src/pages/CommandCenterPage.tsx
frontend/src/pages/DecisionsPage.tsx
frontend/src/pages/InterdictionsPage.tsx
frontend/src/pages/EntityPage.tsx
frontend/src/pages/GraphPage.tsx
frontend/src/pages/FeaturesPage.tsx
frontend/src/pages/CasesPage.tsx
frontend/src/pages/CasePage.tsx
frontend/src/pages/TypologiesPage.tsx
frontend/src/pages/ModelsPage.tsx
frontend/src/pages/PkycPage.tsx
frontend/src/pages/ListsPage.tsx
frontend/src/pages/PipelinePage.tsx
frontend/src/pages/OnboardingPage.tsx
frontend/src/pages/SessionsPage.tsx
```

One page component per route. `typologies.ts` copies the table in
`specs/domain/typologies.md`. Colors in `app.module.css`: background
`#121417`, text `#e7e4dc`, ALLOW `#2f7d4a`, STEP_UP_AUTH `#3d7ea6`,
HOLD_AND_CHALLENGE `#e0a100`, BLOCK `#c4362c`.

Module root: `frontend/`.

## Allow-list

Runtime:

- `react`, `react-dom`, `react-router`
- `@tanstack/react-query`, `@tanstack/react-table`
- `recharts`

Build and test:

- `vite`, `@vitejs/plugin-react`, `typescript`
- `vitest`, `jsdom`
- `@testing-library/react`, `@testing-library/user-event`, `@testing-library/jest-dom`
- `@types/react`, `@types/react-dom`

HTTP via `fetch` only. No axios, no auth library, no component kit, no CSS framework.
Style with CSS modules.

## Dev server

Port **5173**. Proxy `/v1` and `/health` to `http://localhost:8080`.

`engines.node` must require major 24.
