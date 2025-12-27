import Hls from 'hls.js';
import { useEffect, useRef, useState } from 'react';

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

type TrackDraftResponse = {
  id: string;
  title: string;
  status: string;
  createdAt: string;
};

type UploadResponse = {
  uploadId: string;
  putUrl: string;
  expiresAt: string;
  requiredHeaders: Record<string, string>;
};

type UploadStatusResponse = {
  uploadId: string;
  state: string;
  bucket: string;
  objectKey: string;
  contentType: string;
  sizeBytes: number;
  eTag: string | null;
};

type CompleteUploadResponse = {
  uploadId: string;
  state: string;
  eTag: string | null;
  uploadedAt: string;
};

type DownloadUrlResponse = {
  uploadId: string;
  url: string;
  expiresAt: string;
};

type PlaybackSessionResponse = {
  sessionId: string;
  manifestUrl: string;
  expiresAt: string;
};

type TrackHlsStatusSummary = {
  state: string;
  error: string | null;
  updatedAt: string | null;
};

type TrackListItem = {
  id: string;
  title: string;
  status: string;
  createdAt: string;
  updatedAt: string;
  hls: TrackHlsStatusSummary;
};

type TrackListResponse = {
  items: TrackListItem[];
  nextOffset: number | null;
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

  const [draftTitle, setDraftTitle] = useState('');
  const [rightsAccepted, setRightsAccepted] = useState(false);
  const [uploadFile, setUploadFile] = useState<File | null>(null);
  const [upload, setUpload] = useState<UploadResponse | null>(null);
  const [uploadStatus, setUploadStatus] = useState<UploadStatusResponse | null>(null);
  const [uploadDone, setUploadDone] = useState<CompleteUploadResponse | null>(null);
  const [downloadUrl, setDownloadUrl] = useState<DownloadUrlResponse | null>(null);
  const [lastTrackId, setLastTrackId] = useState<string | null>(null);
  const [playbackSession, setPlaybackSession] = useState<PlaybackSessionResponse | null>(null);

  const [myTracks, setMyTracks] = useState<TrackListItem[]>([]);
  const [myTracksNextOffset, setMyTracksNextOffset] = useState<number | null>(null);
  const [myTracksLoading, setMyTracksLoading] = useState(false);
  const [myTracksError, setMyTracksError] = useState<string | null>(null);

  const [publicTracks, setPublicTracks] = useState<TrackListItem[]>([]);
  const [publicTracksNextOffset, setPublicTracksNextOffset] = useState<number | null>(null);
  const [publicTracksLoading, setPublicTracksLoading] = useState(false);
  const [publicTracksError, setPublicTracksError] = useState<string | null>(null);

  const hlsAudioRef = useRef<HTMLAudioElement | null>(null);
  const hlsRef = useRef<Hls | null>(null);
  const [hlsError, setHlsError] = useState<string | null>(null);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [uploadStep, setUploadStep] = useState<string | null>(null);

  const selectedTrack = lastTrackId ? myTracks.find((t) => t.id === lastTrackId) ?? null : null;

  useEffect(() => {
    const audio = hlsAudioRef.current;
    const manifestUrl = playbackSession?.manifestUrl ?? null;

    setHlsError(null);

    if (hlsRef.current) {
      hlsRef.current.destroy();
      hlsRef.current = null;
    }

    if (!audio || !manifestUrl) return;

    if (audio.canPlayType('application/vnd.apple.mpegurl')) {
      audio.src = manifestUrl;
      return;
    }

    if (!Hls.isSupported()) {
      setHlsError('HLS is not supported in this browser.');
      return;
    }

    const hls = new Hls();
    hlsRef.current = hls;

    hls.on(Hls.Events.ERROR, (_event, data) => {
      if (data?.fatal) {
        setHlsError(`HLS error: ${data.type}/${data.details}`);
      }
    });

    hls.loadSource(manifestUrl);
    hls.attachMedia(audio);

    return () => {
      hls.destroy();
      hlsRef.current = null;
    };
  }, [playbackSession?.manifestUrl]);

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

  useEffect(() => {
    if (!auth) {
      setMyTracks([]);
      setMyTracksNextOffset(null);
      setMyTracksError(null);
      setMyTracksLoading(false);
      setPublicTracks([]);
      setPublicTracksNextOffset(null);
      setPublicTracksError(null);
      setPublicTracksLoading(false);
      return;
    }

    void loadMyTracks({ reset: true });
    void loadPublicTracks({ reset: true });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [auth?.accessToken]);

  useEffect(() => {
    if (!auth) return;

    const shouldPoll = myTracks.some((t) => t.hls.state === 'PENDING' || t.hls.state === 'PROCESSING');
    if (!shouldPoll) return;

    const interval = window.setInterval(() => {
      if (!myTracksLoading) void loadMyTracks({ reset: true });
    }, 3000);

    return () => window.clearInterval(interval);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [auth?.accessToken, myTracks, myTracksLoading]);

  useEffect(() => {
    if (!auth) return;

    const shouldPoll = publicTracks.some((t) => t.hls.state === 'PENDING' || t.hls.state === 'PROCESSING');
    if (!shouldPoll) return;

    const interval = window.setInterval(() => {
      if (!publicTracksLoading) void loadPublicTracks({ reset: true });
    }, 3000);

    return () => window.clearInterval(interval);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [auth?.accessToken, publicTracks, publicTracksLoading]);

  async function parseJsonError(res: Response): Promise<string> {
    try {
      const json = (await res.json()) as ErrorResponse;
      return `${json.code}: ${json.message}${json.traceId ? ` (traceId=${json.traceId})` : ''}`;
    } catch {
      return `HTTP ${res.status}`;
    }
  }

  async function requireAuth(): Promise<AuthResponse> {
    if (!auth) throw new Error('Not signed in');
    return auth;
  }

  async function loadMyTracks(options: { reset: boolean } = { reset: false }) {
    setMyTracksError(null);
    if (myTracksLoading) return;

    const currentAuth = await requireAuth();
    const offset = options.reset ? 0 : (myTracksNextOffset ?? 0);

    setMyTracksLoading(true);
    try {
      const res = await fetch(`/api/v1/catalog/tracks/mine?limit=20&offset=${offset}`, {
        headers: { Authorization: `Bearer ${currentAuth.accessToken}` },
      });
      if (!res.ok) {
        setMyTracksError(await parseJsonError(res));
        return;
      }
      const json = (await res.json()) as TrackListResponse;
      setMyTracks((prev) => (options.reset ? json.items : [...prev, ...json.items]));
      setMyTracksNextOffset(json.nextOffset);
    } finally {
      setMyTracksLoading(false);
    }
  }

  async function loadPublicTracks(options: { reset: boolean } = { reset: false }) {
    setPublicTracksError(null);
    if (publicTracksLoading) return;

    const currentAuth = await requireAuth();
    const offset = options.reset ? 0 : (publicTracksNextOffset ?? 0);

    setPublicTracksLoading(true);
    try {
      const res = await fetch(`/api/v1/catalog/tracks/public?limit=20&offset=${offset}`, {
        headers: { Authorization: `Bearer ${currentAuth.accessToken}` },
      });
      if (!res.ok) {
        setPublicTracksError(await parseJsonError(res));
        return;
      }
      const json = (await res.json()) as TrackListResponse;
      setPublicTracks((prev) => (options.reset ? json.items : [...prev, ...json.items]));
      setPublicTracksNextOffset(json.nextOffset);
    } finally {
      setPublicTracksLoading(false);
    }
  }

  async function publishTrack(trackId: string) {
    setUploadError(null);
    const currentAuth = await requireAuth();

    const res = await fetch(`/api/v1/catalog/tracks/${trackId}/publish`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${currentAuth.accessToken}` },
    });
    if (!res.ok) {
      setUploadError(await parseJsonError(res));
      return;
    }

    await Promise.all([loadMyTracks({ reset: true }), loadPublicTracks({ reset: true })]);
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

  async function createDraftAndUpload() {
    setUploadError(null);
    setUploadStep(null);
    setUpload(null);
    setUploadStatus(null);
    setUploadDone(null);
    setDownloadUrl(null);
    setLastTrackId(null);
    setPlaybackSession(null);

    const currentAuth = await requireAuth();
    if (!draftTitle.trim()) {
      setUploadError('Title is required.');
      return;
    }
    if (!rightsAccepted) {
      setUploadError('You must accept the rights attestation.');
      return;
    }
    if (!uploadFile) {
      setUploadError('Choose an audio file first.');
      return;
    }
    if (!uploadFile.type || !uploadFile.type.startsWith('audio/')) {
      setUploadError(
        `File must have an audio/* content type (got: ${uploadFile.type || 'empty'}).`,
      );
      return;
    }

    setUploadStep('Creating track draft…');
    const draftRes = await fetch('/api/v1/catalog/tracks/drafts', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${currentAuth.accessToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ title: draftTitle, rightsAttestationAccepted: true }),
    });
    if (!draftRes.ok) {
      setUploadError(await parseJsonError(draftRes));
      setUploadStep(null);
      return;
    }
    const draft = (await draftRes.json()) as TrackDraftResponse;
    setLastTrackId(draft.id);
    void loadMyTracks({ reset: true });

    setUploadStep('Requesting pre-signed upload URL…');
    const createRes = await fetch('/api/v1/media/uploads', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${currentAuth.accessToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        trackId: draft.id,
        fileName: uploadFile.name,
        contentType: uploadFile.type,
        sizeBytes: uploadFile.size,
      }),
    });
    if (!createRes.ok) {
      setUploadError(await parseJsonError(createRes));
      setUploadStep(null);
      return;
    }
    const created = (await createRes.json()) as UploadResponse;
    setUpload(created);

    setUploadStep('Uploading directly to MinIO (S3)…');
    try {
      const putRes = await fetch(created.putUrl, {
        method: 'PUT',
        headers: {
          'Content-Type': created.requiredHeaders['Content-Type'] ?? uploadFile.type,
        },
        body: uploadFile,
      });
      if (!putRes.ok) {
        const txt = await putRes.text().catch(() => '');
        setUploadError(
          `Upload PUT failed: HTTP ${putRes.status}${txt ? `: ${txt.slice(0, 200)}` : ''}`,
        );
        setUploadStep(null);
        return;
      }
    } catch (e) {
      setUploadError(e instanceof Error ? e.message : 'Upload failed');
      setUploadStep(null);
      return;
    }

    setUploadStep('Completing upload…');
    const completeRes = await fetch(`/api/v1/media/uploads/${created.uploadId}/complete`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${currentAuth.accessToken}`,
      },
    });
    if (!completeRes.ok) {
      setUploadError(await parseJsonError(completeRes));
      setUploadStep(null);
      return;
    }
    const done = (await completeRes.json()) as CompleteUploadResponse;
    setUploadDone(done);
    void loadMyTracks({ reset: true });
    setUploadStep(null);
  }

  async function createPlaybackSession(trackIdOverride?: string) {
    setUploadError(null);
    setPlaybackSession(null);
    const currentAuth = await requireAuth();
    const trackId = trackIdOverride ?? lastTrackId;
    if (!trackId) return;
    if (trackIdOverride) setLastTrackId(trackIdOverride);

    const res = await fetch('/api/v1/playback/sessions', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${currentAuth.accessToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ trackId }),
    });
    if (!res.ok) {
      setUploadError(await parseJsonError(res));
      return;
    }
    setPlaybackSession((await res.json()) as PlaybackSessionResponse);
  }

	  async function getDownloadUrl() {
	    setUploadError(null);
	    const currentAuth = await requireAuth();
    const id = uploadDone?.uploadId ?? upload?.uploadId;
    if (!id) return;

    const res = await fetch(`/api/v1/media/uploads/${id}/download`, {
      headers: { Authorization: `Bearer ${currentAuth.accessToken}` },
    });
    if (!res.ok) {
      setUploadError(await parseJsonError(res));
      return;
    }
    setDownloadUrl((await res.json()) as DownloadUrlResponse);
  }

  async function loadUploadStatus() {
    setUploadError(null);
    setUploadStatus(null);
    const currentAuth = await requireAuth();
    if (!upload) return;
    const res = await fetch(`/api/v1/media/uploads/${upload.uploadId}`, {
      headers: { Authorization: `Bearer ${currentAuth.accessToken}` },
    });
    if (!res.ok) {
      setUploadError(await parseJsonError(res));
      return;
    }
    setUploadStatus((await res.json()) as UploadStatusResponse);
  }

  return (
    <div className="page">
      <header className="header">
        <div className="brand">MusicStreaming</div>
        <div className="subtitle">
          Scaffold: Web + API health + auth + my tracks + publish + public browse + pre-signed uploads
        </div>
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
            <input
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="me@example.com"
            />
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

        <hr className="divider" />

        <div className="sectionTitle">My tracks (dev demo)</div>
        {auth ? (
          <div className="panel">
            <div className="actions">
              <button onClick={() => void loadMyTracks({ reset: true })} disabled={myTracksLoading}>
                Refresh
              </button>
              <button
                onClick={() => void loadMyTracks({ reset: false })}
                disabled={myTracksLoading || myTracksNextOffset === null}
              >
                Load more
              </button>
            </div>

            {myTracksError ? <div className="bad">{myTracksError}</div> : null}

            {myTracks.length === 0 ? (
              <div className="hint">No tracks yet. Create one using the upload section below.</div>
            ) : (
              <div className="form">
                {myTracks.map((t) => (
                  <div className="row" key={t.id}>
                    <div>
                      <button className="linkButton" onClick={() => setLastTrackId(t.id)}>
                        {t.title}
                      </button>
                      <div className="hint mono">{t.id}</div>
                    </div>
                    <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
                      <span className="mono">{t.status}</span>
                      <span className={t.hls.state === 'READY' ? 'good' : 'warn'}>{t.hls.state}</span>
                      {t.status !== 'PUBLISHED' ? (
                        <button onClick={() => void publishTrack(t.id)} disabled={!auth}>
                          Publish
                        </button>
                      ) : null}
                      <button
                        onClick={() => void createPlaybackSession(t.id)}
                        disabled={!auth || t.hls.state !== 'READY'}
                      >
                        Play
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        ) : (
          <div className="hint">Sign in to see your tracks.</div>
        )}

        <hr className="divider" />

        <div className="sectionTitle">Public tracks (dev demo)</div>
        {auth ? (
          <div className="panel">
            <div className="actions">
              <button onClick={() => void loadPublicTracks({ reset: true })} disabled={publicTracksLoading}>
                Refresh
              </button>
              <button
                onClick={() => void loadPublicTracks({ reset: false })}
                disabled={publicTracksLoading || publicTracksNextOffset === null}
              >
                Load more
              </button>
            </div>

            {publicTracksError ? <div className="bad">{publicTracksError}</div> : null}

            {publicTracks.length === 0 ? (
              <div className="hint">No published tracks yet.</div>
            ) : (
              <div className="form">
                {publicTracks.map((t) => (
                  <div className="row" key={t.id}>
                    <div>
                      <button className="linkButton" onClick={() => setLastTrackId(t.id)}>
                        {t.title}
                      </button>
                      <div className="hint mono">{t.id}</div>
                    </div>
                    <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
                      <span className={t.hls.state === 'READY' ? 'good' : 'warn'}>{t.hls.state}</span>
                      <button
                        onClick={() => void createPlaybackSession(t.id)}
                        disabled={!auth || t.hls.state !== 'READY'}
                      >
                        Play
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        ) : (
          <div className="hint">Sign in to browse public tracks.</div>
        )}

        <hr className="divider" />

        <div className="sectionTitle">Upload original audio (dev demo)</div>
        <div className="form">
          <label className="field">
            <div className="label">Track title</div>
            <input
              value={draftTitle}
              onChange={(e) => setDraftTitle(e.target.value)}
              placeholder="My first track"
            />
          </label>
          <label className="field">
            <div className="label">Audio file</div>
            <input
              type="file"
              accept="audio/*"
              onChange={(e) => setUploadFile(e.target.files?.[0] ?? null)}
            />
          </label>
          <label className="field" style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
            <input
              type="checkbox"
              checked={rightsAccepted}
              onChange={(e) => setRightsAccepted(e.target.checked)}
            />
            <div className="label" style={{ margin: 0 }}>
              I attest I own/have rights to upload this content.
            </div>
          </label>
          <div className="actions">
            <button onClick={() => void createDraftAndUpload()} disabled={!auth || !uploadFile}>
              Create + Upload
            </button>
            <button onClick={() => void loadUploadStatus()} disabled={!auth || !upload}>
              Status
            </button>
          </div>
          {uploadStep ? <div className="hint">{uploadStep}</div> : null}
          {uploadError ? <div className="bad">{uploadError}</div> : null}
        </div>

        {upload ? (
          <div className="panel">
            <div className="row">
              <div className="label">Upload ID</div>
              <div className="value mono">{upload.uploadId}</div>
            </div>
            <div className="row">
              <div className="label">Expires</div>
              <div className="value">{upload.expiresAt}</div>
            </div>
            <div className="row">
              <div className="label">Required header</div>
              <div className="value mono">
                Content-Type: {upload.requiredHeaders['Content-Type']}
              </div>
            </div>
            <div className="row">
              <div className="label">Actions</div>
              <div className="value">
                <button onClick={() => void getDownloadUrl()} disabled={!auth}>
                  Get download URL
                </button>
              </div>
            </div>
          </div>
        ) : null}

        {uploadStatus ? (
          <div className="panel">
            <div className="row">
              <div className="label">State</div>
              <div className="value">{uploadStatus.state}</div>
            </div>
            <div className="row">
              <div className="label">Object</div>
              <div className="value mono">
                {uploadStatus.bucket}/{uploadStatus.objectKey}
              </div>
            </div>
            <div className="row">
              <div className="label">ETag</div>
              <div className="value mono">{uploadStatus.eTag ?? '-'}</div>
            </div>
          </div>
        ) : null}

        {uploadDone ? (
          <div className="panel">
            <div className="row">
              <div className="label">Completed</div>
              <div className="value">
                {uploadDone.state} @ {uploadDone.uploadedAt}
              </div>
            </div>
            <div className="row">
              <div className="label">ETag</div>
              <div className="value mono">{uploadDone.eTag ?? '-'}</div>
            </div>
            <div className="row">
              <div className="label">Actions</div>
              <div className="value">
                <button onClick={() => void getDownloadUrl()} disabled={!auth}>
                  Get download URL
                </button>
              </div>
            </div>
          </div>
        ) : null}

	        {lastTrackId ? (
	          <div className="panel">
	            <div className="row">
	              <div className="label">Track ID</div>
	              <div className="value mono">{lastTrackId}</div>
	            </div>
	            <div className="row">
	              <div className="label">HLS status</div>
	              <div className="value">
	                {selectedTrack ? (
	                  <span className={selectedTrack.hls.state === 'READY' ? 'good' : 'warn'}>
	                    {selectedTrack.hls.state}
	                  </span>
	                ) : (
	                  <span className="hint">loading…</span>
	                )}
	              </div>
	            </div>
	            {selectedTrack?.hls.error ? <div className="bad">{selectedTrack.hls.error}</div> : null}
	            <div className="row">
	              <div className="label">HLS</div>
	              <div className="value">
	                <button
	                  onClick={() => void createPlaybackSession()}
	                  disabled={!auth || !lastTrackId || selectedTrack?.hls.state !== 'READY'}
	                >
	                  Create playback session
	                </button>
	                <button onClick={() => void loadMyTracks({ reset: true })} disabled={!auth || myTracksLoading}>
	                  Refresh status
	                </button>
	              </div>
	            </div>
	            <div className="hint">
	              HLS packaging is async (requires the media worker). Until it’s ready, this may return
	              <code> HLS_NOT_READY</code>.
	            </div>
	          </div>
	        ) : null}

        {playbackSession ? (
          <div className="panel">
            <div className="row">
              <div className="label">Manifest URL</div>
              <div className="value mono">{playbackSession.manifestUrl.slice(0, 64)}…</div>
            </div>
            <div className="row">
              <div className="label">Expires</div>
              <div className="value">{playbackSession.expiresAt}</div>
            </div>
            <div className="row">
              <div className="label">HLS audio</div>
              <div className="value" />
            </div>
            {hlsError ? <div className="bad">{hlsError}</div> : null}
            <audio ref={hlsAudioRef} controls style={{ width: '100%' }} />
          </div>
        ) : null}

        {downloadUrl ? (
          <div className="panel">
            <div className="row">
              <div className="label">Download URL</div>
              <div className="value mono">{downloadUrl.url.slice(0, 64)}…</div>
            </div>
            <div className="row">
              <div className="label">Expires</div>
              <div className="value">{downloadUrl.expiresAt}</div>
            </div>
            <audio controls src={downloadUrl.url} style={{ width: '100%' }} />
          </div>
        ) : null}
      </main>
    </div>
  );
}
