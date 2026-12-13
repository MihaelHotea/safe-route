# SafeRoute

A route planner for cyclists and runners that prefers **safe** streets over the shortest ones. It runs its own routing engine on OpenStreetMap data and lets logged-in users report hazards (potholes, blocked lanes, broken glass) that other people's routes then avoid.

![SafeRoute screenshot](docs/screenshot.png)

## Features

- **Two route profiles:** *fastest* (shortest distance) and *safest* (distance weighted by how safe each street is).
- **Own routing engine:** A* on an in-memory graph built from OpenStreetMap, written in Java without a routing library.
- **Safety model from OSM tags:** road type, bike lanes and tracks, speed limit and surface all change a street's penalty.
- **One-way streets respected,** with the usual bicycle exceptions.
- **Hills (optional):** with elevation data, climbing makes the safest profile's cost higher, and the route panel shows the total climb in metres.
- **Community hazards:** stored in PostgreSQL/PostGIS, expire after 30 days, and add a penalty to nearby streets in the safest profile.
- **Accounts:** register and log in (BCrypt passwords, stateless JWT). Reporting needs an account; viewing routes and hazards does not.
- **Abuse protection:** at most 20 reports per user per 24 hours, and no duplicate report of the same type within 25 m.

## Architecture

```mermaid
flowchart LR
    Browser["Browser<br/>Next.js + Leaflet"] -->|"REST + JWT"| API
 
    subgraph backend ["Spring Boot back end"]
        API["Controllers<br/>route, hazards, auth"]
        Planner["RoutePlanner<br/>A* on in-memory graph"]
        Repos["Repositories<br/>JdbcTemplate"]
        Refresher["HazardRefresher<br/>every 60 s"]
        API --> Planner
        API --> Repos
        Refresher --> Planner
    end
 
    OSM[("OpenStreetMap extract<br/>.osm file")] -->|"loaded at start-up"| Planner
    Repos --> DB[("PostgreSQL + PostGIS")]
    Refresher --> DB
```

| Part | Technology |
| --- | --- |
| Back end | Java 21, Spring Boot, Spring Security (JWT), JdbcTemplate, Flyway |
| Database | PostgreSQL with PostGIS |
| Front end | Next.js (App Router), TypeScript, Leaflet |
| Tooling | Docker Compose, GitHub Actions, Testcontainers, k6 |

## Quick start

You need Docker with Compose.

```bash
git clone <your-repo-url>
cd saferoute
docker compose up --build
```

Then open <http://localhost:3000>. Register an account to report hazards.

By default the app loads the small sample map in `data/sample.osm`, so routes only work inside that area. To use a full city, see [Using your own map](#using-your-own-map).

Useful addresses:

| URL | What |
| --- | --- |
| <http://localhost:3000> | Web app |
| <http://localhost:8080/actuator/health> | Health check (includes the database) |

Before deploying anywhere real, set a long random `SAFEROUTE_JWT_SECRET` (at least 32 characters). The default is for local development only, and so are the database credentials in `docker-compose.yml`.

## Using your own map

1. Download an OpenStreetMap extract for your region (for example from [Geofabrik](https://download.geofabrik.de/)) and cut out your city with [osmium-tool](https://osmcode.org/osmium-tool/):

   ```bash
   osmium extract -b MIN_LON,MIN_LAT,MAX_LON,MAX_LAT region.osm.pbf -o city.osm.pbf
   osmium tags-filter city.osm.pbf w/highway -o city-roads.osm.pbf
   osmium cat city-roads.osm.pbf -f osm,add_metadata=false -o city-roads.osm
   ```

2. Optional, for hills: download the elevation tile(s) that cover your city into an `elevation` folder next to the map file. Tiles are named by their south-west corner, for example `N46E023.hgt` for Cluj-Napoca:

   ```bash
   mkdir -p /path/to/folder/elevation
   curl -L -o /path/to/folder/elevation/N46E023.hgt.gz https://s3.amazonaws.com/elevation-tiles-prod/skadi/N46/N46E023.hgt.gz
   gunzip /path/to/folder/elevation/N46E023.hgt.gz
   ```

   Without this folder the app still works; routes just ignore hills.

3. Start the app with that file:

   ```bash
   SAFEROUTE_DATA_DIR=/path/to/folder SAFEROUTE_DATA_FILE=city-roads.osm docker compose up --build
   ```

## API

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| GET | `/api/route?fromLat&fromLon&toLat&toLon&profile=safest\|fastest` | none | Route as a list of `[lon, lat]` points, with distance, cost, hazards passed and total climb (`climbMeters`, `null` when no elevation data is loaded). `400` if a point is more than 500 m from a usable road, `404` if there is no route. |
| GET | `/api/hazards` | none | Active (not expired) hazards. |
| POST | `/api/hazards` | JWT | Report a hazard: `type`, `description` (max 300 characters), `lat`, `lon`. `409` for a nearby duplicate, `429` over the daily limit. |
| POST | `/api/auth/register` | none | Create an account. |
| POST | `/api/auth/login` | none | Returns a JWT (valid 12 hours). |

Hazard types: `pothole`, `blocked_lane`, `construction`, `dangerous_crossing`, `broken_glass`, `other`.

## How the routing works

**Graph.** At start-up the OpenStreetMap file is parsed and every rideable street segment becomes a pair of directed edges. Ways that bikes cannot use (private access, parking aisles, footways without bike permission and similar) are skipped. Only the largest strongly connected part of the graph is used for snapping clicks to the road network, so a click never lands on a dead-end fragment that cannot reach anything.

**Penalties.** Every edge gets a penalty of at least 1.0 from its OSM tags. The *safest* profile minimizes `meters × penalty`; the *fastest* profile minimizes plain meters.

| Tag | Effect on the penalty |
| --- | --- |
| `highway` | cycleway 1.0, living street 1.1, residential 1.2, path/footway/track 1.3, service 1.4, unclassified 1.5, tertiary 1.8, secondary 2.5, primary 3.5, other 2.0 |
| `cycleway` | track ×0.5, lane or shared bus lane ×0.7 |
| `maxspeed` | 70 or more ×1.5, 50 or more ×1.2, 30 or less ×0.9 |
| `surface` | unpaved ×1.5, cobblestone ×1.2 |

**Hills.** When elevation data is available, each edge's safety cost is also multiplied by a slope factor, based on the grade (rise divided by distance) in the direction of travel. Plain distance is not changed, so the *fastest* profile ignores hills.

| Grade | Cost multiplier |
| --- | --- |
| 5% uphill | 1.5 |
| 10% uphill | 2.0 |
| 20% uphill or steeper | 3.0 (cap) |
| downhill up to 6% | 1.0 |
| steeper downhill | up to 1.5 (braking gets riskier) |

Very short edges are measured as if they were at least 20 m long, so small height errors do not turn into fake cliffs.

**Hazards.** Each active hazard is snapped to the nearest graph node within 40 m and adds a one-off cost when a route passes through that node (pothole 150, broken glass 100, blocked lane 400, dangerous crossing 300, construction 800, other 100 metres-equivalent, capped at 1500 per node). Hazards only affect the safest profile. They are reloaded every 60 seconds and right after a new report.

**A\*.** The search uses straight-line (haversine) distance as its heuristic. Because every penalty and slope factor is at least 1.0, the heuristic never overestimates, so A* returns the same routes as Dijkstra while visiting far fewer nodes.

## Results

Measured on a development machine (not a server), on a city extract of OpenStreetMap data.

| Measurement | Result |
| --- | --- |
| Graph size | 86,286 nodes, 179,572 directed edges |
| Start-up (parse + build graph) | about 1.4 s |
| Dijkstra vs A\* (195 random pairs, earlier graph version) | 46,887 nodes in 8.5 ms vs 11,428 nodes in 3.9 ms, same distances |
| Safest vs fastest (earlier graph version) | about 10% longer on average, with a clearly lower average penalty (1.43 vs 2.08) |
| Nearest-node lookup (86k nodes) | about 5 ms before, under 10 µs with the grid index (measured on random data) |
| Load test (k6, 50 virtual users) | **TODO: add requests per second and p95 from the k6 summary** |

The load test script is in `loadtest/route.js`.

## Development

Requirements: Java 21, Node 22, Docker.

```bash
# database only
docker compose up -d db
 
# back end (http://localhost:8080)
./mvnw spring-boot:run
 
# front end (http://localhost:3000)
cd web
npm install
npm run dev
```

## Tests

```bash
./mvnw verify
```

- Unit tests cover the router, the penalty scoring, one-way handling, the graph and the OSM loader.
- `HazardRepositoryTest` starts a real PostGIS container with Testcontainers (Docker must be running) and checks the migrations and the hazard queries: expiry, duplicate radius, per-user counts and the type constraint.
- The web app is checked with `npm run lint` and `npm run build` in `web/`.
- GitHub Actions runs all of this on every push (`.github/workflows/ci.yml`).

Load test (needs only Docker, with the app running):

```bash
docker run --rm -i --network host grafana/k6 run - < loadtest/route.js
```

## Known limitations

- The login token is kept in the browser's `localStorage`. That is simple but readable by any script on the page; an HTTP-only cookie would be safer.
- Safety is estimated from OSM tags and slope only. There is no lighting or traffic data yet, and many streets have no `maxspeed` or `surface` tag.
- Elevation comes from SRTM, which measures the ground (and sometimes tree tops or roofs) at about 30 m resolution, not the road surface. Roads on bridges or in tunnels can get wrong slopes.
- The graph is held in memory, so the whole map has to fit in the back end's heap.

## Data and licence

Map data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), available under the Open Database Licence. Map tiles in the web app are from OpenStreetMap as well.

Elevation data is SRTM, provided as [Terrain Tiles on AWS](https://registry.opendata.aws/terrain-tiles/). Please follow the attribution requirements listed there if you publish a site that uses it.
 