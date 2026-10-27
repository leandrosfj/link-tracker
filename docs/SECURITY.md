# Security, privacy and exposure boundaries

## What is protected

Administrative HTML/API require a valid HS256 JWT from an HttpOnly, SameSite=Lax cookie, signed with an environment key. JWT issuer, audience, signature and expiry are validated; the persisted account supplies workspace scope. Token lifetime is 15 minutes without refresh. The Secure flag is mandatory outside the explicit local demo. Logout clears the browser cookie but does not revoke a copied token.

CSRF protects login, logout and all other mutations, including authenticated requests. The standard Spring bearer filter is installed directly: the resource-server convenience DSL would exempt bearer requests from CSRF, which is inappropriate when a browser automatically sends the token in a cookie. A regression test enforces this boundary. Stateless JWT authentication must also avoid clearing CSRF on every request: the session CSRF strategy is a no-op, while the login/logout handlers explicitly clear the CSRF cookie. After login, the client loads `/app` to receive a fresh masked token and cookie. Subsequent authenticated reads and mutations keep that pair until logout. The real-cookie integration test is isolated from tests using synthetic `.with(csrf())` request helpers, so those helpers cannot hide lifecycle failures.

Passwords use BCrypt with cost 12. An invalid account still performs a password-hash comparison to reduce trivial timing differences. Login errors do not reveal whether the email exists. Rate limits use Bucket4j and a bounded Caffeine cache, separately for login and redirect paths. Limits are per-process/remote address and are not a distributed abuse-prevention service; cache eviction/restarts reset state.

Same-origin UI/API do not enable cross-origin resource sharing. Spring Security supplies content-type/frame/referrer protections and the configured Content Security Policy permits only local resources, with no inline scripts/styles. No external fonts/CDN scripts are loaded. The app does not trust forwarded IP headers by default. A future proxy deployment must configure trusted proxies explicitly before changing this behavior.

## Redirect trust boundary

Destinations must be HTTPS, match a configured exact hostname and have no embedded credentials, control characters or unsupported port. The validator rejects lookalike subdomains and malformed/ambiguous URLs. Creation and each redirect apply the current allowlist. UTM values are encoded and do not become arbitrary query syntax. The app does not fetch destination contents. An allowlisted site can itself redirect elsewhere; choose trusted destinations if deploying this design.

The public origin is configured, not derived from the incoming Host header. Short codes are eight SecureRandom base62 characters with a database uniqueness constraint and bounded retries. Randomness reduces casual enumeration but is not authentication; never place confidential destinations behind a public short code.

## Input and storage

Bean Validation bounds fields; unknown JSON properties are rejected. SQL uses parameters. Templates and DOM creation escape user content; the frontend never injects link names as HTML. Mutation audit writes share the link transaction. Foreign administrative resources return 404 without revealing the owning workspace.

Request Content-Length above 16 KiB is rejected; field validation and servlet limits also apply. This is not a comprehensive streaming-body/DoS defense: a deployment should put a request-body limit at its trusted proxy. Dependencies and container bases require ongoing updates; this project does not claim a security audit or production certification.

## Click privacy

Events contain only UUID, link ID and UTC timestamp. No raw IP, user agent, fingerprint, country or referrer is stored. Temporary rate-limit keys contain remote addresses in memory for up to two minutes and are bounded to 10,000 entries. Click totals are event totals; bots/repeat visits may count. Retention and country/origin collection are explicit future decisions, not hidden features.

No body/token/password is included in application warnings. Do not enable verbose request logging without reviewing its data exposure. Health is public without details; metrics require a session. Redis has no public host port in Compose; neither does PostgreSQL.

## Independent demonstration and publication

All fixtures and business behavior are generic and independently authored. Complete public documentation explains this demo's operation and design, without exposing private source mappings, partner-specific contracts, proprietary heuristics, commercial thresholds or internal infrastructure.

Reusable screenshots must show only this demo and its fictional data. Review images, examples, filenames, metadata and Git history before any publication. Keep provenance/exposure analysis outside the repository. Removing names alone is not a sufficient intellectual-property boundary. A technical review cannot establish legal ownership or override employment/third-party rights.

The included MIT license intentionally allows reuse of independently authored code if published. Decide which material should be reusable before making a repository public; retain proprietary differentiators privately or replace them with independent generic examples. This local delivery does not authorize publication or use of employer-owned material.
