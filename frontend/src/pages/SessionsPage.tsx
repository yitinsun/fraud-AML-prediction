import { useState } from "react";
import { sendJson } from "../api/client";

export function SessionsPage() {
  const [call, setCall] = useState(false);
  const [result, setResult] = useState("");
  async function score() {
    try {
      const body = await sendJson<Record<string, unknown>>("/v1/sessions/score", "POST", { activeVoiceCallDetected: call });
      setResult(JSON.stringify(body));
    } catch (error) {
      setResult(error instanceof Error ? error.message : "POST /v1/sessions/score returned nothing.");
    }
  }
  return (
    <section>
      <h1>Sessions</h1>
      <label>
        <input type="checkbox" checked={call} onChange={(event) => setCall(event.target.checked)} />
        Active voice call
      </label>
      <button type="button" onClick={score}>Score session</button>
      <pre>{result}</pre>
    </section>
  );
}
