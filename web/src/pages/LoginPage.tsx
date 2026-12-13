import { FormEvent, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { login, register } from '../api/auth';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { safeNext } from '../auth/RequireAuth';

type Mode = 'login' | 'register';

const MIN_PASSWORD = 8;

/** S01 Autentificare / Înregistrare (F-M01). */
export default function LoginPage() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const next = safeNext(params.get('next'));
  const { signIn } = useAuth();
  const [mode, setMode] = useState<Mode>('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setFieldErrors({});
    if (mode === 'register' && password.length < MIN_PASSWORD) {
      setFieldErrors({ password: `Parola trebuie să aibă cel puțin ${MIN_PASSWORD} caractere.` });
      return;
    }
    setBusy(true);
    try {
      const response =
        mode === 'login' ? await login(email.trim(), password) : await register(email.trim(), password, displayName.trim());
      signIn(response);
      navigate(next, { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        if (mode === 'login' && err.status === 401) setError('E-mailul sau parola nu sunt corecte.');
        else if (mode === 'register' && err.status === 409) setError('Există deja un cont cu acest e-mail.');
        else setError(err.message);
        setFieldErrors(err.errors);
      } else {
        setError('A apărut o eroare.');
      }
      setBusy(false);
    }
  };

  const switchMode = (m: Mode) => {
    setMode(m);
    setError(null);
    setFieldErrors({});
  };

  return (
    <div className="content login">
      <div className="login-brand">
        <h1 className="logo big">ESSENZA</h1>
        <small className="muted">Alege parfumul potrivit, cu încredere</small>
      </div>

      <div className="chips center-chips" role="tablist">
        <button type="button" role="tab" className="chip" aria-selected={mode === 'login'} onClick={() => switchMode('login')}>
          Autentificare
        </button>
        <button type="button" role="tab" className="chip" aria-selected={mode === 'register'} onClick={() => switchMode('register')}>
          Înregistrare
        </button>
      </div>

      <form className="form" onSubmit={submit} noValidate>
        {mode === 'register' && (
          <label>
            <span className="sr-only">Nume afișat</span>
            <input
              className="input"
              placeholder="Nume afișat"
              value={displayName}
              onChange={(e) => setDisplayName(e.target.value)}
              maxLength={50}
              required
              autoComplete="nickname"
            />
            {fieldErrors.displayName && <small className="field-error">{fieldErrors.displayName}</small>}
          </label>
        )}
        <label>
          <span className="sr-only">Email</span>
          <input
            className="input"
            type="email"
            placeholder="Email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            autoComplete="email"
          />
          {fieldErrors.email && <small className="field-error">{fieldErrors.email}</small>}
        </label>
        <label>
          <span className="sr-only">Parolă</span>
          <input
            className="input"
            type="password"
            placeholder="Parolă"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
            autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
          />
          {fieldErrors.password && <small className="field-error">{fieldErrors.password}</small>}
        </label>
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        <button type="submit" className="btn primary" disabled={busy || !email || !password || (mode === 'register' && !displayName.trim())}>
          {mode === 'login' ? 'Autentificare' : 'Creează contul'}
        </button>
      </form>

      <button type="button" className="link-button" onClick={() => switchMode(mode === 'login' ? 'register' : 'login')}>
        {mode === 'login' ? 'Nu ai cont? Înregistrează-te' : 'Ai deja cont? Autentifică-te'}
      </button>

      <div className="divider">
        <span>sau</span>
      </div>
      <button type="button" className="btn" onClick={() => navigate('/', { replace: true })}>
        Continuă ca vizitator
      </button>
      <small className="muted center">Vizitatorii pot scana și citi fișele publice</small>
    </div>
  );
}
