import { useEffect, useState } from 'react';

type HealthResponse = { status: string };

export default function App() {
  const [health, setHealth] = useState<HealthResponse | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      try {
        const res = await fetch('/api/v1/health');
        if (!res.ok) {
          throw new Error(`HTTP ${res.status}`);
        }
        const json = (await res.json()) as HealthResponse;
        if (!cancelled) setHealth(json);
      } catch (e) {
        if (!cancelled) setError(e instanceof Error ? e.message : 'Unknown error');
      }
    }

    void load();
    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <div className="page">
      <header className="header">
        <div className="brand">MusicStreaming</div>
        <div className="subtitle">Scaffold: Web + API health check</div>
      </header>

      <main className="card">
        <div className="row">
          <div className="label">API health</div>
          <div className="value">
            {error ? <span className="bad">{error}</span> : health ? health.status : 'loading…'}
          </div>
        </div>
        <div className="hint">
          Dev proxy targets <code>http://localhost:8080</code>.
        </div>
      </main>
    </div>
  );
}
