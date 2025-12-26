import { useEffect, useState } from 'react';

type HealthResponse = { status: string };

type ErrorResponse = {
  code: string;
  message: string;
  traceId: string;
  details: unknown;
  retryable: boolean;
  timestamp: string;
};

type User = {
  id: string;
  email: string;
  createdAt: string;
};

type AuthResponse = {
  user: User;
  accessToken: string;
  accessTokenExpiresInSeconds: number;
  refreshToken: string;
};

export default function App() {
  const [health, setHealth] = useState<HealthResponse | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [auth, setAuth] = useState<AuthResponse | null>(() => {
    try {
      const raw = localStorage.getItem('auth');
      return raw ? (JSON.parse(raw) as AuthResponse) : null;
    } catch {
      return null;
    }
  });
  const [me, setMe] = useState<User | null>(null);
  const [authError, setAuthError] = useState<string | null>(null);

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

  useEffect(() => {
    try {
      if (auth) {
        localStorage.setItem('auth', JSON.stringify(auth));
      } else {
        localStorage.removeItem('auth');
      }
    } catch {
      // ignore
    }
  }, [auth]);

  async function parseJsonError(res: Response): Promise<string> {
    try {
      const json = (await res.json()) as ErrorResponse;
      return `${json.code}: ${json.message}${json.traceId ? ` (traceId=${json.traceId})` : ''}`;
    } catch {
      return `HTTP ${res.status}`;
    }
  }

  async function register() {
    setAuthError(null);
    setMe(null);
    const res = await fetch('/api/v1/auth/register', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password, deviceName: 'web-dev' }),
    });
    if (!res.ok) {
      setAuthError(await parseJsonError(res));
      return;
    }
    setAuth((await res.json()) as AuthResponse);
  }

  async function login() {
    setAuthError(null);
    setMe(null);
    const res = await fetch('/api/v1/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email, password, deviceName: 'web-dev' }),
    });
    if (!res.ok) {
      setAuthError(await parseJsonError(res));
      return;
    }
    setAuth((await res.json()) as AuthResponse);
  }

  async function loadMe() {
    setAuthError(null);
    if (!auth) return;
    const res = await fetch('/api/v1/me', {
      headers: { Authorization: `Bearer ${auth.accessToken}` },
    });
    if (!res.ok) {
      setAuthError(await parseJsonError(res));
      return;
    }
    const json = (await res.json()) as { user: User };
    setMe(json.user);
  }

  async function refresh() {
    setAuthError(null);
    setMe(null);
    if (!auth) return;
    const res = await fetch('/api/v1/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: auth.refreshToken }),
    });
    if (!res.ok) {
      setAuthError(await parseJsonError(res));
      return;
    }
    setAuth((await res.json()) as AuthResponse);
  }

  async function logout() {
    setAuthError(null);
    setMe(null);
    if (!auth) return;
    await fetch('/api/v1/auth/logout', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: auth.refreshToken }),
    });
    setAuth(null);
  }

  return (
    <div className="page">
      <header className="header">
        <div className="brand">MusicStreaming</div>
        <div className="subtitle">Scaffold: Web + API health + auth</div>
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

        <hr className="divider" />

        <div className="sectionTitle">Auth (dev demo)</div>
        <div className="form">
          <label className="field">
            <div className="label">Email</div>
            <input value={email} onChange={(e) => setEmail(e.target.value)} placeholder="me@example.com" />
          </label>
          <label className="field">
            <div className="label">Password</div>
            <input
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="password123"
              type="password"
            />
          </label>
          <div className="actions">
            <button onClick={() => void register()} disabled={!email || !password}>
              Register
            </button>
            <button onClick={() => void login()} disabled={!email || !password}>
              Login
            </button>
            <button onClick={() => void refresh()} disabled={!auth}>
              Refresh
            </button>
            <button onClick={() => void loadMe()} disabled={!auth}>
              Me
            </button>
            <button onClick={() => void logout()} disabled={!auth}>
              Logout
            </button>
          </div>
          {authError ? <div className="bad">{authError}</div> : null}
        </div>

        {auth ? (
          <div className="panel">
            <div className="row">
              <div className="label">Signed in</div>
              <div className="value">{auth.user.email}</div>
            </div>
            <div className="row">
              <div className="label">Access token</div>
              <div className="value mono">{auth.accessToken.slice(0, 32)}…</div>
            </div>
            <div className="row">
              <div className="label">Refresh token</div>
              <div className="value mono">{auth.refreshToken.slice(0, 16)}…</div>
            </div>
          </div>
        ) : null}

        {me ? (
          <div className="panel">
            <div className="row">
              <div className="label">/me</div>
              <div className="value">{me.email}</div>
            </div>
          </div>
        ) : null}
      </main>
    </div>
  );
}
