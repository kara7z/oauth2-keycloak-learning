# Endpoints

Local ports come from `.env`:

| Service | Base URL |
|---|---|
| Keycloak | `http://localhost:8180` |
| Spring client | `http://localhost:${CLIENT_PORT}` (default `8081`; local `.env` uses `18081`) |
| Resource server (API) | `http://localhost:${API_PORT}` (default `8082`) |

## Keycloak — realm `formation`

| Purpose | Method | URL | Notes |
|---|---|---|---|
| OIDC discovery | `GET` | `http://localhost:8180/realms/formation/.well-known/openid-configuration` | Issuer, endpoint URLs, and JWKS location |
| Authorization endpoint | `GET` | `http://localhost:8180/realms/formation/protocol/openid-connect/auth` | Browser redirect; Keycloak login page |
| Token endpoint | `POST` | `http://localhost:8180/realms/formation/protocol/openid-connect/token` | Server-to-server code exchange with PKCE `code_verifier` |
| UserInfo endpoint | `GET` | `http://localhost:8180/realms/formation/protocol/openid-connect/userinfo` | Standard OIDC user claims endpoint |
| JWKS endpoint | `GET` | `http://localhost:8180/realms/formation/protocol/openid-connect/certs` | Public keys used by the API to verify JWT signatures |
| Logout (end session) | `GET` | `http://localhost:8180/realms/formation/protocol/openid-connect/logout` | Called by the client with `id_token_hint` and `post_logout_redirect_uri` |
| Google broker callback | `GET` | `http://localhost:8180/realms/formation/broker/google/endpoint` | Register this exact URL as the Authorized redirect URI in Google Cloud; Keycloak handles it |
| Keycloak admin console | `GET` | `http://localhost:8180/admin/` | Sign in with `KEYCLOAK_ADMIN_USERNAME` / `KEYCLOAK_ADMIN_PASSWORD` |
| Admin REST API | — | `http://localhost:8180/admin/realms` | Keycloak administration API |

## Spring client app

Base URL: `http://localhost:${CLIENT_PORT}`

Every client route requires a signed-in session. Anonymous requests redirect to Keycloak.

| Purpose | Method | Path | Notes |
|---|---|---|---|
| Start login | `GET` | `/oauth2/authorization/keycloak` | Redirects to Keycloak authorization endpoint with `state`, `nonce`, and PKCE |
| Login callback | `GET` | `/login/oauth2/code/keycloak` | Must match the client redirect URI in Keycloak; Spring exchanges the code for tokens |
| Home page | `GET` | `/` | Shows signed-in username, token expiry, scopes, and the local lab access token |
| Sign out | `GET` | `/logout` | Ends the client session, redirects through Keycloak logout, then returns to `/` |
| Call public API | `GET` | `/call/api/public` | Forwards to API `/api/public` with the Bearer token |
| Call profile API | `GET` | `/call/api/me` | Forwards to API `/api/me` with the Bearer token |
| Call admin API | `GET` | `/call/api/admin/stats` | Forwards to API `/api/admin/stats` with the Bearer token |

## Resource server API

Base URL: `http://localhost:${API_PORT}`

| Purpose | Method | Path | Required access | Expected result |
|---|---|---|---|---|
| Public info | `GET` | `/api/public` | No token | `200` |
| Current profile | `GET` | `/api/me` | Valid Bearer access token | `200`; `401` if missing, invalid, tampered, or expired |
| Admin stats | `GET` | `/api/admin/stats` | Valid Bearer token with `admin` realm role (`ROLE_ADMIN`) | `200` for admin; `403` for a non-admin user; `401` without a valid token |

## Registered values

| Setting | Value |
|---|---|
| Realm | `formation` |
| Issuer | `http://localhost:8180/realms/formation` |
| Client ID | `formation-client` |
| Client type | Public client; no client secret; Authorization Code + PKCE (`S256`) |
| Redirect URI | `http://localhost:${CLIENT_PORT}/login/oauth2/code/keycloak` |
| Post-logout redirect URI | `http://localhost:${CLIENT_PORT}/*` |
| Requested scopes | `openid profile` (Keycloak also issues `email`) |
| API audience | `formation-api` |
| Google redirect URI | `http://localhost:8180/realms/formation/broker/google/endpoint` |

## Quick checks

```bash
curl -i http://localhost:8082/api/public
curl -i http://localhost:8082/api/me
```

Both API routes exist on the resource server only. Use the client paths below `http://localhost:${CLIENT_PORT}` for the browser login, token display, proxies, and logout.
