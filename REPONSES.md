# OAuth 2.0 Lab — Answers

These are practice answers for the oral demo. Try explaining each one aloud without reading it first.

## Checkpoint 1 — OpenID Connect discovery

Open [the discovery document](http://localhost:8180/realms/formation/.well-known/openid-configuration) with Keycloak running.

| Field | What it means |
|---|---|
| `issuer` | `http://localhost:8180/realms/formation` identifies the realm that issued the token. |
| `authorization_endpoint` | The client redirects the browser to `/realms/formation/protocol/openid-connect/auth` so the user can sign in and the client can receive an authorization code. |
| `token_endpoint` | The client sends the code and PKCE verifier to `/realms/formation/protocol/openid-connect/token` to exchange them for tokens. |
| `jwks_uri` | The API uses `/realms/formation/protocol/openid-connect/certs` to get Keycloak's public signing keys and verify tokens. |

## Alice's access token

The values below are from the test run. A new realm can give Alice a different `sub`, and each new token has its own `exp`. The full token is not included.

| Claim | Value from the demo | What it means |
|---|---|---|
| `iss` | `http://localhost:8180/realms/formation` | The issuer, which must match the API's configured issuer URL. |
| `sub` | `626ea245-c328-4f64-bfd8-7506208c696f` | Keycloak's identifier for Alice within this realm. |
| `exp` | `1797871269` (21 Dec 2026, 16:41:09 UTC) | The expiration time in Unix seconds. |
| `azp` | `formation-client` | The client that obtained the token. |
| `preferred_username` | `alice` | The username that Spring uses for display in this lab. |
| `realm_access.roles` | `["user"]` | The realm roles Keycloak put in the token. Spring maps `user` to `ROLE_USER`. |
| `aud` | `formation-api` | The intended recipient, which our API checks. |

Reading a JWT lets you see these claims. Only validation tells the API whether it can trust them.

## Nine questions from the exercise

1. **Why doesn't the client receive the password?**

   Alice types it into Keycloak's sign-in page. Keycloak sends an authorization code back to the client, and the client exchanges that code for tokens.

2. **What's the difference between `401` and `403`?**

   `401` means the API didn't get valid authentication, like `/api/me` with no token. `403` means the API accepted the token, but the caller lacks permission, like Alice calling the admin endpoint.

3. **What is PKCE for?**

   The client sends a challenge derived from a secret, one-time verifier when it starts login. Keycloak asks for that verifier during the code exchange, so someone who intercepts just the authorization code can't redeem it.

4. **How does the API verify a token without calling Keycloak on every request?**

   Spring gets and caches Keycloak's public signing keys. It uses a key to verify the signature locally and checks the issuer, audience, and expiration before granting access.

5. **What if a character in the token is changed?**

   If the change alters the signed content or signature bytes, validation fails. Test 7 changes a signature character and shows the API returning `401`.

6. **Why must `issuer-uri` match `iss` exactly?**

   The API is configured to trust tokens from one specific issuer. A different host, port, or realm makes it a different issuer, even if both URLs reach the same server.

7. **What is the difference between an access token and a refresh token?**

   The client sends an access token to the API. It sends a refresh token to Keycloak to ask for a new access token. A short access-token lifetime limits how long a leaked token can be used.

8. **Why avoid Direct Access Grants (the password grant)?**

   That grant asks the app to handle the user's password and skips the normal browser sign-in flow. Authorization Code + PKCE lets Keycloak handle the credentials and supports authentication steps such as MFA.

9. **What are the trade-offs of using Keycloak instead of our own JWT login?**

   Keycloak provides a shared sign-in service and handles credentials and token issuance, so we write less authentication code. We still need to run and configure Keycloak, and our API remains responsible for deciding what each role can do.
