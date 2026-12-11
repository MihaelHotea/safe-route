'use client';

import { useState } from 'react';
import { authenticate, type Auth } from '@/lib/api';

export default function AuthForm({ onAuth }: { onAuth: (auth: Auth) => void }) {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit() {
    setBusy(true);
    setError('');
    try {
      const auth = await authenticate(mode, { email, displayName, password });
      onAuth(auth);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Something went wrong');
    } finally {
      setBusy(false);
    }
  }

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        submit();
      }}
      style={{ marginTop: 10, display: 'flex', flexDirection: 'column', gap: 6 }}
    >
      <div style={{ fontWeight: 600 }}>{mode === 'login' ? 'Log in to report hazards' : 'Create an account'}</div>
      <input
        type="email"
        placeholder="Email"
        autoComplete="email"
        value={email}
        onChange={(e) => setEmail(e.target.value)}
        required
      />
      {mode === 'register' && (
        <input
          type="text"
          placeholder="Display name"
          autoComplete="nickname"
          value={displayName}
          onChange={(e) => setDisplayName(e.target.value)}
          minLength={2}
          maxLength={40}
          required
        />
      )}
      <input
        type="password"
        placeholder="Password (min. 8 characters)"
        autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
        value={password}
        onChange={(e) => setPassword(e.target.value)}
        minLength={mode === 'register' ? 8 : undefined}
        required
      />
      {error && <div style={{ color: '#b00020' }}>{error}</div>}
      <button type="submit" disabled={busy}>
        {busy ? 'Please wait...' : mode === 'login' ? 'Log in' : 'Register'}
      </button>
      <button
        type="button"
        onClick={() => {
          setMode(mode === 'login' ? 'register' : 'login');
          setError('');
        }}
      >
        {mode === 'login' ? 'No account? Register' : 'Have an account? Log in'}
      </button>
    </form>
  );
}