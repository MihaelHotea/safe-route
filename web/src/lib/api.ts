export const API = 'http://localhost:8080';

export const HAZARD_TYPES: Record<string, string> = {
  pothole: 'Pothole',
  blocked_lane: 'Blocked lane',
  construction: 'Construction',
  dangerous_crossing: 'Dangerous crossing',
  broken_glass: 'Broken glass',
  other: 'Other',
};

export type Point = { lat: number; lng: number };

export type RouteResult = {
  profile: string;
  meters: number;
  cost: number;
  settled: number;
  hazardsPassed: number;
  coordinates: [number, number][];
  climbMeters: number | null;
};

export type Hazard = {
  id: number;
  type: string;
  description: string | null;
  lat: number;
  lon: number;
  createdAt: string;
  expiresAt: string;
};

export type Auth = { token: string; displayName: string };

export class UnauthorizedError extends Error {}

async function readError(response: Response, fallback: string): Promise<string> {
  try {
    const body = await response.json();
    if (body.message) {
      return body.message;
    }
  } catch {
    // no readable message in the reply
  }
  return `${fallback} (HTTP ${response.status})`;
}

export async function fetchRoute(from: Point, to: Point, profile: 'fastest' | 'safest'): Promise<RouteResult> {
  const params = new URLSearchParams({
    fromLat: String(from.lat),
    fromLon: String(from.lng),
    toLat: String(to.lat),
    toLon: String(to.lng),
    profile,
  });
  const response = await fetch(`${API}/api/route?${params}`);
  if (!response.ok) {
    throw new Error(await readError(response, 'Could not find a route'));
  }
  return response.json();
}

export async function fetchHazards(): Promise<Hazard[]> {
  const response = await fetch(`${API}/api/hazards`);
  if (!response.ok) {
    throw new Error('Could not load hazards');
  }
  return response.json();
}

export async function postHazard(
  body: { lat: number; lon: number; type: string; description: string },
  token: string,
): Promise<Hazard> {
  const response = await fetch(`${API}/api/hazards`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  });
  if (response.status === 401) {
    throw new UnauthorizedError('Your session expired. Please log in again.');
  }
  if (!response.ok) {
    throw new Error(await readError(response, 'Could not save the report'));
  }
  return response.json();
}

export async function authenticate(
  mode: 'login' | 'register',
  fields: { email: string; displayName: string; password: string },
): Promise<Auth> {
  const body =
    mode === 'login'
      ? { email: fields.email, password: fields.password }
      : { email: fields.email, displayName: fields.displayName, password: fields.password };
  const response = await fetch(`${API}/api/auth/${mode}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  if (!response.ok) {
    throw new Error(await readError(response, mode === 'login' ? 'Could not log in' : 'Could not register'));  }
  return response.json();
}