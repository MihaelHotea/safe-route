'use client';

import { useEffect, useRef, useState } from 'react';
import type { CircleMarker, LatLngTuple, LeafletMouseEvent, Map as LeafletMap } from 'leaflet';
import 'leaflet/dist/leaflet.css';

const API = 'http://localhost:8080';

type Point = { lat: number; lng: number };

type RouteResult = {
  profile: string;
  meters: number;
  cost: number;
  settled: number;
  coordinates: [number, number][];
};

type Stats = { fastest: number; safest: number };

async function fetchRoute(from: Point, to: Point, profile: 'fastest' | 'safest'): Promise<RouteResult> {
  const params = new URLSearchParams({
    fromLat: String(from.lat),
    fromLon: String(from.lng),
    toLat: String(to.lat),
    toLon: String(to.lng),
    profile,
  });
  const response = await fetch(`${API}/api/route?${params}`);
  if (!response.ok) {
    let message = 'Could not find a route';
    try {
      const body = await response.json();
      if (body.message) {
        message = body.message;
      }
    } catch {
    }
    throw new Error(message);
  }
  return response.json();
}

function toLatLngs(coordinates: [number, number][]): LatLngTuple[] {
  return coordinates.map(([lon, lat]) => [lat, lon] as LatLngTuple);
}

export default function RouteMap() {
  const container = useRef<HTMLDivElement>(null);
  const [message, setMessage] = useState('Click the map to set the start point.');
  const [stats, setStats] = useState<Stats | null>(null);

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

      const points: Point[] = [];
      const markers: CircleMarker[] = [];

      function reset() {
        points.length = 0;
        markers.forEach((marker) => marker.remove());
        markers.length = 0;
        fastestLine.setLatLngs([]);
        safestLine.setLatLngs([]);
        setStats(null);
      }

      leafletMap.on('click', async (event: LeafletMouseEvent) => {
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
          setStats({ fastest: fastest.meters, safest: safest.meters });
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
          maxWidth: 260,
        }}
      >
        <div style={{ marginBottom: stats ? 8 : 0 }}>{message}</div>
        {stats && (
          <div>
            <div>
              <span style={{ color: '#d95f02' }}>■</span> Fastest: {Math.round(stats.fastest)} m
            </div>
            <div>
              <span style={{ color: '#1b9e77' }}>■</span> Safest: {Math.round(stats.safest)} m (
              {extra >= 0 ? '+' : ''}
              {extra.toFixed(1)}%)
            </div>
          </div>
        )}
      </div>
    </div>
  );
}