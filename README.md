# Shop account starter

A React account screen backed by Spring Boot, with registration, sign-in, session lookup and sign-out over `/api/auth`. Accounts are stored in PostgreSQL with BCrypt password hashes. Spring Security uses a session cookie and CSRF tokens. The `redis` profile stores sessions in Redis. Kafka publishing is optional and emits an account ID only after registration commits.

## Run with the supplied development services

With Docker running, `docker compose up -d` starts PostgreSQL, Redis and Kafka bound to localhost. These images and credentials are for development only.
Run `cd backend && SPRING_PROFILES_ACTIVE=dev,redis KAFKA_ENABLED=true ./mvnw spring-boot:run` and open `http://localhost:8080`. PostgreSQL defaults to `shop` / `shop` at port 5432; override `DB_URL`, `DB_USER`, and `DB_PASSWORD` as needed.
Redis defaults to localhost:6379 and Kafka to localhost:9092. Override `REDIS_HOST`, `REDIS_PORT`, or `KAFKA_BOOTSTRAP_SERVERS`. Omit the Redis profile to use in-process sessions; omit `KAFKA_ENABLED=true` to disable event publishing.

## Local services created for this workspace

A local PostgreSQL cluster was initialized under `.dev/pg` on port 55432, and Redis on 56379. To restart them from this directory:
`pg_ctl -D .dev/pg -o "-p 55432 -h 127.0.0.1 -k $PWD/.dev" -l .dev/postgres.log start`
`redis-server --port 56379 --bind 127.0.0.1 --daemonize yes --dir "$PWD/.dev" --pidfile "$PWD/.dev/redis.pid" --logfile "$PWD/.dev/redis.log"`
`cd backend && DB_URL=jdbc:postgresql://127.0.0.1:55432/shop REDIS_PORT=56379 SPRING_PROFILES_ACTIVE=dev,redis ./mvnw spring-boot:run`
Open `http://localhost:8080`. The local cluster uses a development-only password and trusts local socket connections; do not expose it.

## Development and tests

Frontend source is in `frontend/public`. It uses React 18 without a separate build tool. React UMD files are copied from npm dependencies in `frontend`; to refresh them run `npm ci --prefix frontend` and copy the two production UMD files into `frontend/public/vendor`.
`(cd backend && ./mvnw test)` runs the HTTP auth flow against H2, including CSRF rejection, duplicate registration, hashing, login, session lookup and logout. The app initializes its starter table from `schema.sql`.
This is an initial authentication slice, not a production deployment. Before production, add migrations, email verification, password recovery and rate limiting; configure TLS, secure cookies, secrets and protected infrastructure. Kafka publishing is best-effort, not a transactional outbox, and no consumer is included.
Kafka-enabled startup was checked without a broker; event delivery has not yet been tested end-to-end.

## Shop pages

The React UI includes a searchable catalogue, product details, a browser-session bag, profile and order history. Six sample products are seeded by `schema.sql`. `GET /api/shop/products` is public; `GET /api/shop/orders` and `POST /api/shop/orders` require authentication, and POST also requires CSRF. Order requests contain product IDs and quantities; the server validates them and calculates prices from the catalogue. Orders are scoped to the signed-in account.

Orders are demonstrations only: no payment, inventory, shipping or fulfillment is connected. The bag is kept only for the browser session. `(cd backend && ./mvnw test)` runs authentication and shop flow tests against H2, including CSRF, validation, server pricing and account isolation. This starter is not production-ready.

## Render demo deployment

The Render Blueprint in `render.yaml` provisions a free Docker web service and free Postgres in the same region. The service obtains database settings from Render, listens on `PORT`, and uses secure cookies. Redis and Kafka are disabled; sessions are in memory and are lost when the instance restarts or spins down.

Render free web services sleep when idle. Free Postgres expires after 30 days; migrate or upgrade before expiry to preserve data. This is a demonstration only, not a production shop: use test data and unique test passwords. No payment or fulfilment is connected.

## Separate services

The Spring API lives in backend/ and the React static site in frontend/public/. For local development, the dev profile serves those assets from the backend working directory. On Render, ecommerce-web publishes frontend/public and rewrites /api/* to the existing API. Update that rewrite if the API URL changes.
