import { typologies } from "../data/typologies";

export function TypologiesPage() {
  return (
    <section>
      <h1>Typologies</h1>
      <table>
        <thead><tr><th>typology</th><th>signal</th><th>action source</th><th>owner</th><th>store</th><th>status</th></tr></thead>
        <tbody>
          {typologies.map((row) => (
            <tr key={row.typology}>
              <td>{row.typology}</td>
              <td>{row.signal}</td>
              <td>{row.action}</td>
              <td>scoring</td>
              <td>MySQL</td>
              <td>v1</td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  );
}
