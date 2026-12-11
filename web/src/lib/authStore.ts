import { useSyncExternalStore } from 'react';
import type { Auth } from '@/lib/api';

const KEY = 'saferoute.auth';

const listeners = new Set<() => void>();
let cache: { raw: string | null; value: Auth | null } = { raw: null, value: null };

function notify() {
  listeners.forEach((listener) => listener());
}

export function getAuth(): Auth | null {
  try {
    const raw = localStorage.getItem(KEY);
    if (raw !== cache.raw) {
      cache = { raw, value: raw ? (JSON.parse(raw) as Auth) : null };
    }
    return cache.value;
  } catch {
    return null;
  }
}

export function saveAuth(auth: Auth) {
  try {
    localStorage.setItem(KEY, JSON.stringify(auth));
  } catch {
    // storage can be unavailable; the user will have to log in again after a reload
  }
  notify();
}

export function clearAuth() {
  try {
    localStorage.removeItem(KEY);
  } catch {
    // ignore
  }
  notify();
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  window.addEventListener('storage', listener);
  return () => {
    listeners.delete(listener);
    window.removeEventListener('storage', listener);
  };
}

export function useAuth(): Auth | null {
  return useSyncExternalStore(subscribe, getAuth, () => null);
}