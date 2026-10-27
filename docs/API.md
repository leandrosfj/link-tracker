# HTTP API

Base URL defaults to `http://localhost:8080`. All JSON administrative endpoints are same-origin and require the `lt_access` HttpOnly cookie. The server ignores Authorization headers: this demo authenticates the panel through its cookie only. Unknown JSON fields are rejected.

## CSRF and a complete example

The login page renders a masked CSRF token in `meta[name="_csrf"]` and its header name in `meta[name="_csrf_header"]`, plus an HttpOnly XSRF cookie. Keep that cookie and send the rendered token under the rendered header for POST/PATCH, including login and logout. Fetch requests from the included UI do this automatically. A successful login clears the previous CSRF cookie. Load `/app` after login, keep its newly issued cookie and use its rendered token for later mutations. Logout clears both access and CSRF cookies; loading `/login` obtains a new pre-login token. There is no cross-origin API.

For a reproducible client that handles cookie/token details, run `python3 scripts/smoke.py`. Do not paste an access token into documentation or console output.

## Authentication

### POST /api/auth/login

```json
{"email":"admin@example.com","password":"DemoLink2026!"}
```

200 returns `{"email":"admin@example.com","role":"ADMIN"}` and sets `lt_access`, with Max-Age 900, Path `/`, HttpOnly, SameSite=Lax. Secure is enabled outside the local demo. The JWT is not returned in the JSON body. Invalid credentials: 401; invalid fields: 400; missing CSRF: 403; rate limit: 429.

### GET /api/auth/me

200 returns the current email and role from the persisted account. Invalid/missing token or removed account: 401.

### POST /api/auth/logout

Requires authentication and CSRF. Returns 204 and expires both the access cookie and the CSRF cookie. It does not blacklist a token copied before logout; that token expires within its original 15-minute lifetime.

## Links

### POST /api/links

```json
{
  "name":"Autumn collection",
  "destinationUrl":"https://example.com/products?offer=demo#details",
  "utmSource":"newsletter",
  "utmMedium":"email",
  "utmCampaign":"autumn-collection",
  "expiresAt":null
}
```

201 response shape (illustrative random code/UUID):

```json
{
  "id":"d5f8bbfb-d3b1-4cf9-a880-448821f17dbf",
  "code":"aB12cD34",
  "shortUrl":"http://localhost:8080/aB12cD34",
  "name":"Autumn collection",
  "destinationUrl":"https://example.com/products?offer=demo#details",
  "utmSource":"newsletter",
  "utmMedium":"email",
  "utmCampaign":"autumn-collection",
  "active":true,
  "expiresAt":null,
  "createdAt":"2026-10-27T12:00:00Z",
  "clicks":0
}
```

Name: nonblank, ≤120 characters. Destination: nonblank, ≤4096; HTTPS, exact allowlisted hostname, no embedded credentials, no custom port other than explicit 443. Each UTM: nonblank, ≤100. Optional expiry must be a future ISO-8601 instant. Destination, existing query and fragment are retained; existing occurrences of the three managed UTM keys are replaced and values are encoded. Other query parameters remain.

### GET /api/links?page=0&size=20

Page is zero-based (0–100,000), size 1–100. Order: newest creation first, stable ID tie-break. Only the authenticated workspace is visible.

```json
{"page":0,"size":20,"total":1,"items":["link objects as above"]}
```

`items` contains objects, not strings; the abbreviated example indicates their schema. `clicks` is persisted all-time event count; recent clicks may still be queued.

### PATCH /api/links/{id}

Only `{"active":false}` is supported. 200 returns the link object; a repeated deactivation is harmless. The response includes the current persisted click count; recent queued events may still arrive later. Unknown/foreign UUID: 404; `active:true`, missing active or extra fields: 400. Invalidation is after commit; existing cache entries may redirect for up to five seconds.

## Redirect

### GET /{code} and HEAD /{code}

Code matches `[A-Za-z0-9]{8}`. A valid link produces:

```http
HTTP/1.1 302 Found
Location: https://example.com/products?offer=demo&utm_source=newsletter&utm_medium=email&utm_campaign=autumn-collection#details
Cache-Control: no-store
```

GET schedules one event; HEAD schedules none. Cache failure falls back to PostgreSQL. Unknown: 404; inactive, expired or disallowed host: 410; no usable cache and unavailable database: 503; per-address limit: 429. Public routes do not require a session and ignore stale/forged authentication cookies.

## Statistics

### GET /api/links/{id}/stats?from=2026-10-21&to=2026-10-23

1–90 UTC dates, from inclusive / to exclusive. Link ownership is checked before aggregation.

```json
{
  "linkId":"d5f8bbfb-d3b1-4cf9-a880-448821f17dbf",
  "from":"2026-10-21",
  "to":"2026-10-23",
  "total":2,
  "days":[{"date":"2026-10-21","clicks":0},{"date":"2026-10-22","clicks":2}]
}
```

Empty dates are zero, not missing. Invalid/reversed/overlong range: 400. Unknown/foreign link: 404.

## Operational endpoints

`GET /actuator/health` and readiness/liveness subpaths are public and omit details. Optional Redis does not make health DOWN; PostgreSQL remains required for overall health. `/actuator/metrics` and individual metric paths require authentication. See [operations](OPERATIONS.md) for metric names.

## Errors

Errors use `application/problem+json`, for example:

```json
{"type":"about:blank","title":"Bad Request","status":400,"detail":"Expiry must be in the future."}
```

Use status for programmatic decisions; do not depend on exact prose. 400: malformed/invalid request; 401: sign in; 403: forbidden/CSRF; 404: unavailable administrative resource; 410: retired public link; 413: known request Content-Length above 16 KiB; 429: rate limit, with `Retry-After: 60`; 503: storage unavailable. Framework validation may return its standard ProblemDetail detail. Limits on string fields do not replace a reverse proxy request-body limit for deployment.
