# OAuth 2.0 + Keycloak lab

A local Spring Boot project for practicing and explaining **Authorization Code + PKCE**. It contains a Keycloak realm, an OpenID Connect client, and a stateless API. The two Spring apps have separate Maven modules.

## Run locally

You need Java 17, Maven, and Docker Compose. Copy the environment template, then start Keycloak and build both apps:

```bash
cp .env.example .env
docker compose up -d
mvn -q clean package
```

The ports and local demo passwords live in `.env`. Docker Compose reads it automatically, and both Spring apps import it, so plain `java -jar` picks up the same values. The template uses client port `8081` and API port `8082`.

Wait until [the OpenID Connect discovery URL](http://localhost:8180/realms/formation/.well-known/openid-configuration) returns JSON. Start each app in its own terminal from this directory, in this order:

```bash
java -jar resource-server/target/resource-server-1.0.0-SNAPSHOT.jar
```

```bash
java -jar client-app/target/client-app-1.0.0-SNAPSHOT.jar
```

Open the client at the `CLIENT_PORT` from `.env`, which is `http://localhost:8081/` by default. Use `localhost` in the browser so the callback matches the exact redirect URI registered with Keycloak.

**If a port is busy:** change `CLIENT_PORT` or `API_PORT` in `.env` before the first Keycloak start. Keycloak registers the client redirect with the `CLIENT_PORT` it was started with, so changing it later requires updating the client’s **Valid redirect URIs** in the Keycloak console. If you change `API_PORT`, the client follows it automatically.

| Service | Local address |
|---|---|
| Keycloak | `http://localhost:8180` |
| OIDC client | `http://localhost:${CLIENT_PORT}` |
| Protected API | `http://localhost:${API_PORT}` |

The full URL reference for Keycloak, the client, the API, and the Google callback is in [ENDPOINTS.md](ENDPOINTS.md).

| Lab account | Username from `.env` | Password from `.env` | Realm roles |
|---|---|---|---|
| Client user | `ALICE_USERNAME` | `ALICE_PASSWORD` | `user` |
| Client admin | `BOB_USERNAME` | `BOB_PASSWORD` | `user`, `admin` |
| Keycloak console | `KEYCLOAK_ADMIN_USERNAME` | `KEYCLOAK_ADMIN_PASSWORD` | Keycloak admin console only |

These are disposable local credentials. Keep `.env` private; it is ignored by Git. Usernames and passwords are read when Keycloak first imports the realm, so changing them later in `.env` does not rename existing users. To apply them, create a fresh Keycloak container with `docker compose down` then `docker compose up -d`; this also removes any changes made in the admin console, such as a Google identity provider. The client displays the access token so you can inspect it locally; redact it in screenshots. Use the authorization-code flow for the lab, including the direct API tests. Keycloak’s password grant stays disabled.

See [GOOGLE-OAUTH2.md](GOOGLE-OAUTH2.md) for adding Google sign-in through Keycloak.

## Demo checklist

The links below are screenshots from the running lab, captured with the client on `18081` and the API on `18082`. The test commands use the default ports. See [REPONSES.md](REPONSES.md) for the discovery fields, Alice's observed JWT claims, and the nine comprehension questions.

| Capture | Try this | Expected |
|---|---|---|
| [1](captures/01.png) | `curl -i http://localhost:8082/api/public` | `200`, no token needed |
| [2](captures/02.png) | `curl -i http://localhost:8082/api/me` | `401`, no valid authentication |
| [3](captures/03.png) | Open the client and sign in as Alice | Redirect to Keycloak, then see Alice and her access token |
| [4](captures/04.png) | Open `/call/api/me` on the client as Alice | `200`, `alice`, `ROLE_USER` |
| [5](captures/05.png) | Open `/call/api/admin/stats` on the client as Alice | `403`, no admin role |
| [6](captures/06.png) | Sign in as Bob in a private window and open `/call/api/admin/stats` | `200`, sample admin stats |
| [7](captures/07.png) | Send a modified or expired lab token directly to `/api/me` | `401` |

Capture 7 uses a modified token obtained via the regular PKCE login. To sign out, open `http://localhost:18081/logout` (or `/logout` on the client); the client ends both its session and the Keycloak session, then returns to the sign-in page. To try the alternative expiration test from the PDF, save the access token displayed by the client while it is valid. After the displayed expiry plus 60 seconds (Spring Security’s default clock skew), send that same token directly, so the client cannot refresh it for you. In Bash:

```bash
read -rs -p 'Paste the lab access token: ' TOKEN
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8082/api/me
unset TOKEN
```

## Read the code in this order

Follow one request: sign in as Alice, then open `/call/api/me`.

| File | What it does | How to explain it |
|---|---|---|
| [Client `SecurityConfig.java`](client-app/src/main/java/com/example/oauthlab/client/SecurityConfig.java) | Starts the Keycloak login when someone visits without a session. | “Spring sends Alice to Keycloak and handles the code exchange with PKCE. The client never sees her password.” |
| [Client `application.yml`](client-app/src/main/resources/application.yml) | Tells Spring where Keycloak is and registers `formation-client` as a public client. | “`none` means no client secret. Spring uses a PKCE verifier for the code exchange.” |
| [`ClientController.java`](client-app/src/main/java/com/example/oauthlab/client/ClientController.java) | `home()` displays the signed-in user. `callApi()` sends a separate HTTP request with `Authorization: Bearer …`. | “The browser talks to the client; the client forwards the access token to the API.” |
| [API `application.yml`](resource-server/src/main/resources/application.yml) and [`SecurityConfig.java`](resource-server/src/main/java/com/example/oauthlab/api/SecurityConfig.java) | Spring validates the token against Keycloak’s public keys, issuer, expiration and our API audience. `readAuthorities()` maps Keycloak roles before the route rules are applied. | “A valid token identifies Alice. The admin endpoint also requires `ROLE_ADMIN`, which Alice doesn’t have.” |
| [`ApiController.java`](resource-server/src/main/java/com/example/oauthlab/api/ApiController.java) | `profile()` reads the accepted JWT and returns a simple JSON response. | “If Spring denies access, it never runs this controller method.” |

**Practice explaining it:** Predict what happens if you visit `/api/me` directly, then if Alice calls it through the client, then if Alice calls `/api/admin/stats`. Run the three requests and explain `401`, `200`, and `403` out loud.

## Explore the flow

1. **Identity and access:** Draw the user, Keycloak, client and API. Explain why the password goes to Keycloak and why the API receives the access token rather than the ID token.
2. **PKCE:** In browser developer tools, follow the authorization redirect and find `code_challenge_method=S256`. Explain why the callback contains a code and why the later `code_verifier` exchange happens server-side.
3. **JWT validation:** Open the discovery JSON and locate `issuer`, `authorization_endpoint`, `token_endpoint`, and `jwks_uri`. Decode Alice’s test JWT locally and compare `iss`, `aud`, `sub`, `exp`, `azp`, `preferred_username`, and `realm_access` with what the API expects. Explain why reading a token does not validate it.
4. **Authorization:** Read the resource server’s `SecurityConfig.java`. Trace `realm_access.roles` to `ROLE_ADMIN`, then ask your audience to predict Alice’s and Bob’s status codes before showing them.

To practice without a walkthrough, try adding a `manager` realm role and a separate endpoint that requires it. Explain which changes belong in Keycloak and which belong in Spring.

## PDF checkpoints and oral demo

| Checkpoint | What to show |
|---|---|
| 0 — Start Keycloak | Sign in to the [admin console](http://localhost:8180/admin/) with `KEYCLOAK_ADMIN_USERNAME` and `KEYCLOAK_ADMIN_PASSWORD` from `.env`. |
| 1 — Configure the realm | In `formation`, find the realm roles `user` and `admin`, their assignments on Alice and Bob, and the public client `formation-client`. Show the discovery JSON. The [realm import](keycloak/formation-realm.json) preconfigures these items. |
| 2 — Protect the API | Show captures 1 and 2, or run the same requests live. |
| 3 — Sign in through the client | Show capture 3, or demonstrate the Keycloak redirect and callback. |
| 4 — Test and explain | Walk through all seven results and open `REPONSES.md` to explain the token claims. |

For the **10-minute oral demo**, start with the hotel analogy: Keycloak is reception, the access token is a key card, and the API is the door that checks the card. Then draw the flow in seven steps:

1. The client redirects the browser to Keycloak with a PKCE challenge.
2. Alice signs in on Keycloak.
3. Keycloak redirects back with a one-time authorization code.
4. The client sends the code and its PKCE verifier to Keycloak.
5. Keycloak returns the tokens.
6. The client calls the API with the access token.
7. The API validates the token, checks the route permissions, and returns a response.

Show Alice's profile, then compare Alice and Bob on the admin route. Finish by opening the [API's `SecurityConfig.java`](resource-server/src/main/java/com/example/oauthlab/api/SecurityConfig.java) and explaining `permitAll()`, `authenticated()`, and `hasRole("ADMIN")`.

## Troubleshooting

| Symptom | What to check |
|---|---|
| Spring cannot load the issuer configuration | Wait for the discovery URL to return JSON and check `docker compose logs keycloak`. |
| Keycloak rejects `redirect_uri` | Match the client's port and exact callback URI in Keycloak. Use `localhost`, not `127.0.0.1`, in the browser. |
| A fresh token gets `401` | Check `iss` against `issuer-uri` and make sure the token's `aud` includes `formation-api`. Try a fresh sign-in after changing the realm. |
| Bob gets `403` | Check Bob's `admin` role in Keycloak and verify it's in `realm_access.roles`. Reauthenticate to get a new token after changing roles. |
| Keycloak says the account is not fully set up | Check the first name, last name, email, and verified-email setting in the user's profile. |

Stop the Java processes with `Ctrl+C` and pause Keycloak with `docker compose stop`.
