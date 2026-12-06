import { useState } from "react";
import { sendJson } from "../api/client";

export function OnboardingPage() {
  const [name, setName] = useState("Apex Digital Assets LLC");
  const [result, setResult] = useState("");
  async function assess() {
    try {
      const body = await sendJson<Record<string, unknown>>("/v1/onboarding/assess", "POST", { legalName: name });
      setResult(JSON.stringify(body));
    } catch (error) {
      setResult(error instanceof Error ? error.message : "POST /v1/onboarding/assess returned nothing.");
    }
  }
  return (
    <section>
      <h1>Onboarding</h1>
      <input aria-label="Legal name" value={name} onChange={(event) => setName(event.target.value)} />
      <button type="button" onClick={assess}>Assess</button>
      <pre>{result}</pre>
    </section>
  );
}
