'use client';

import { useEffect, useRef, useState } from 'react';
import type { CircleMarker, LatLngTuple, LeafletMouseEvent, Map as LeafletMap } from 'leaflet';
import 'leaflet/dist/leaflet.css';
import AuthForm from '@/components/AuthForm';
import { clearAuth, getAuth, saveAuth, useAuth } from '@/lib/authStore';
import {
  type Auth,
  type Hazard,
  type Point,
  HAZARD_TYPES,
  UnauthorizedError,
  fetchHazards,
  fetchRoute,
  postHazard,
} from '@/lib/api';

type Stats = { fastest: number; safest: number; fastestHazards: number; safestHazards: number };

function toLatLngs(coordinates: [number, number][]): LatLngTuple[] {
  return coordinates.map(([lon, lat]) => [lat, lon] as LatLngTuple);
}

function popupContent(hazard: Hazard): HTMLElement {
  const box = document.createElement('div');
  const title = document.createElement('strong');
  title.textContent = HAZARD_TYPES[hazard.type] ?? hazard.type;
  box.appendChild(title);
  if (hazard.description) {
    const text = document.createElement('div');
    text.textContent = hazard.description;
    box.appendChild(text);
  }
  return box;
}

export default function RouteMap() {
  const container = useRef<HTMLDivElement>(null);
  const report = useRef({ active: false, type: 'pothole', description: '' });
  const [message, setMessage] = useState('Click the map to set the start point.');
  const [stats, setStats] = useState<Stats | null>(null);
  const [reporting, setReporting] = useState(false);
  const [hazardType, setHazardType] = useState('pothole');
  const [description, setDescription] = useState('');
  const user = useAuth();

  function handleAuth(auth: Auth) {
    saveAuth(auth);
    setMessage(`Logged in as ${auth.displayName}. You can report hazards now.`);
  }

  function logout() {
    clearAuth();
    report.current.active = false;
    setReporting(false);
    setMessage('Logged out.');
  }

  function toggleReporting() {
    if (!getAuth()) {
      setMessage('Log in to report a hazard.');
      return;
    }
    const next = !report.current.active;
    report.current.active = next;
    setReporting(next);
    setMessage(next ? 'Click the hazard location on the map.' : 'Click the map to plan a route.');
  }

  function changeType(value: string) {
    report.current.type = value;
    setHazardType(value);
  }

  function changeDescription(value: string) {
    report.current.description = value;
    setDescription(value);
  }

  useEffect(() => {
    let map: LeafletMap | undefined;
    let cancelled = false;

    async function setup() {
      const imported = await import('leaflet');
      const L = ('default' in imported ? imported.default : imported) as typeof import('leaflet');
      if (cancelled || !container.current) {
        return;
      }

      const leafletMap = L.map(container.current).setView([46.77, 23.59], 13);
      map = leafletMap;

      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 19,
        attribution: '© OpenStreetMap contributors',
      }).addTo(leafletMap);

      const fastestLine = L.polyline([], { color: '#d95f02', weight: 4 }).addTo(leafletMap);
      const safestLine = L.polyline([], { color: '#1b9e77', weight: 5 }).addTo(leafletMap);
      const hazardLayer = L.layerGroup().addTo(leafletMap);

      const points: Point[] = [];
      const markers: CircleMarker[] = [];

      function addHazardMarker(hazard: Hazard) {
        L.circleMarker([hazard.lat, hazard.lon], {
          radius: 7,
          color: '#7f2704',
          weight: 2,
          fillColor: '#f16913',
          fillOpacity: 0.9,
          bubblingMouseEvents: false,
        })
          .bindPopup(popupContent(hazard))
          .addTo(hazardLayer);
      }

      function reset() {
        points.length = 0;
        markers.forEach((marker) => marker.remove());
        markers.length = 0;
        fastestLine.setLatLngs([]);
        safestLine.setLatLngs([]);
        setStats(null);
      }

      async function submitHazard(lat: number, lon: number) {
        const token = getAuth()?.token;
        if (!token) {
          report.current.active = false;
          setReporting(false);
          setMessage('Log in to report a hazard.');
          return;
        }
        setMessage('Saving the report...');
        try {
          const hazard = await postHazard(
            { lat, lon, type: report.current.type, description: report.current.description },
            token,
          );
          addHazardMarker(hazard);
          report.current.active = false;
          report.current.description = '';
          setReporting(false);
          setDescription('');
          setMessage('Hazard reported. Thank you!');
        } catch (error) {
          if (error instanceof UnauthorizedError) {
            clearAuth();
            report.current.active = false;
            setReporting(false);
          }
          setMessage(error instanceof Error ? error.message : 'Could not save the report');
        }
      }

      fetchHazards()
        .then((list) => {
          if (!cancelled) {
            list.forEach(addHazardMarker);
          }
        })
        .catch(() => setMessage('Could not load hazards (is the API running?)'));

      leafletMap.on('click', async (event: LeafletMouseEvent) => {
        if (report.current.active) {
          await submitHazard(event.latlng.lat, event.latlng.lng);
          return;
        }

        if (points.length >= 2) {
          reset();
        }
        const point = { lat: event.latlng.lat, lng: event.latlng.lng };
        points.push(point);
        markers.push(
          L.circleMarker([point.lat, point.lng], {
            radius: 8,
            color: 'white',
            weight: 2,
            fillColor: points.length === 1 ? '#2b83ba' : '#d7191c',
            fillOpacity: 1,
            bubblingMouseEvents: false,
          }).addTo(leafletMap),
        );

        if (points.length === 1) {
          setMessage('Now click the destination.');
          return;
        }

        setMessage('Calculating routes...');
        try {
          const [fastest, safest] = await Promise.all([
            fetchRoute(points[0], points[1], 'fastest'),
            fetchRoute(points[0], points[1], 'safest'),
          ]);
          fastestLine.setLatLngs(toLatLngs(fastest.coordinates));
          safestLine.setLatLngs(toLatLngs(safest.coordinates));
          setStats({
            fastest: fastest.meters,
            safest: safest.meters,
            fastestHazards: fastest.hazardsPassed,
            safestHazards: safest.hazardsPassed,
          });
          setMessage('Click again to start a new route.');
        } catch (error) {
          setMessage(error instanceof Error ? error.message : 'Something went wrong');
        }
      });
    }

    setup();

    return () => {
      cancelled = true;
      map?.remove();
    };
  }, []);

  const extra = stats ? (stats.safest / stats.fastest - 1) * 100 : 0;

  return (
    <div style={{ position: 'relative', height: '100%', width: '100%' }}>
      <div ref={container} style={{ height: '100%', width: '100%' }} />
      <div
        style={{
          position: 'absolute',
          top: 12,
          left: 56,
          zIndex: 1000,
          padding: '10px 14px',
          background: 'white',
          color: '#222',
          borderRadius: 8,
          boxShadow: '0 1px 6px rgba(0,0,0,0.3)',
          fontFamily: 'sans-serif',
          fontSize: 14,
          maxWidth: 280,
          maxHeight: 'calc(100% - 40px)',
          overflowY: 'auto',
        }}
      >
        <div>{message}</div>
        {stats && (
          <div style={{ marginTop: 8 }}>
            <div>
              <span style={{ color: '#d95f02' }}>■</span> Fastest: {Math.round(stats.fastest)} m,{' '}
              {stats.fastestHazards} hazards
            </div>
            <div>
              <span style={{ color: '#1b9e77' }}>■</span> Safest: {Math.round(stats.safest)} m (
              {extra >= 0 ? '+' : ''}
              {extra.toFixed(1)}%), {stats.safestHazards} hazards
            </div>
          </div>
        )}
        {user ? (
          <div style={{ marginTop: 10, display: 'flex', flexDirection: 'column', gap: 6 }}>
            <div>
              Logged in as <strong>{user.displayName}</strong>{' '}
              <button onClick={logout}>Log out</button>
            </div>
            <select value={hazardType} onChange={(e) => changeType(e.target.value)}>
              {Object.entries(HAZARD_TYPES).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
            <input
              type="text"
              maxLength={300}
              placeholder="Description (optional)"
              value={description}
              onChange={(e) => changeDescription(e.target.value)}
            />
            <button onClick={toggleReporting}>{reporting ? 'Cancel' : 'Report a hazard'}</button>
          </div>
        ) : (
          <AuthForm onAuth={handleAuth} />
        )}
      </div>
    </div>
  );
}