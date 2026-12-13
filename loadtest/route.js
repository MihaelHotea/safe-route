import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

// Area to pick random start and end points from (defaults: the small sample map)
const MIN_LON = parseFloat(__ENV.MIN_LON || '23.585');
const MAX_LON = parseFloat(__ENV.MAX_LON || '23.600');
const MIN_LAT = parseFloat(__ENV.MIN_LAT || '46.765');
const MAX_LAT = parseFloat(__ENV.MAX_LAT || '46.775');

// 400 (point too far from a road) and 404 (no route) are normal answers, not failures.
// Only server errors (5xx) and network errors count as failed requests.
http.setResponseCallback(http.expectedStatuses(200, 400, 404));

const routeFound = new Rate('route_found');

export const options = {
  stages: [
    { duration: '15s', target: 20 },
    { duration: '30s', target: 20 },
    { duration: '15s', target: 50 },
    { duration: '30s', target: 50 },
    { duration: '10s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{endpoint:route}': ['p(95)<500'],
    'http_req_duration{endpoint:hazards}': ['p(95)<200'],
  },
};

function randomPoint() {
  return {
    lat: (MIN_LAT + Math.random() * (MAX_LAT - MIN_LAT)).toFixed(6),
    lon: (MIN_LON + Math.random() * (MAX_LON - MIN_LON)).toFixed(6),
  };
}

export default function () {
  if (Math.random() < 0.8) {
    const a = randomPoint();
    const b = randomPoint();
    const profile = Math.random() < 0.5 ? 'safest' : 'fastest';
    const url =
      `${BASE_URL}/api/route?fromLat=${a.lat}&fromLon=${a.lon}` +
      `&toLat=${b.lat}&toLon=${b.lon}&profile=${profile}`;
    const res = http.get(url, { tags: { endpoint: 'route' } });
    routeFound.add(res.status === 200);
    check(res, { 'route request has no server error': (r) => r.status < 500 });
  } else {
    const res = http.get(`${BASE_URL}/api/hazards`, { tags: { endpoint: 'hazards' } });
    check(res, { 'hazards returns 200': (r) => r.status === 200 });
  }
  sleep(0.1 + Math.random() * 0.4);
}
