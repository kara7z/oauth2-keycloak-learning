# Sign in with Google through Keycloak

This guide adds Google as an identity provider in Keycloak. Keycloak handles the Google OAuth 2.0 / OpenID Connect flow and still issues the access token that the resource server validates.

```text
Browser -> Spring client -> Keycloak -> Google -> Keycloak -> Spring client -> API
```

The Spring apps do not need any code changes. Keep Keycloak as the token issuer for the API; do not point the resource server directly at Google.

## 1. Create a Google OAuth client

1. Open the [Google Cloud Console](https://console.cloud.google.com/).
2. Go to **APIs & Services -> OAuth consent screen**.
   - Choose **External** user type.
   - Enter an app name and support email.
   - Keep the app in **Testing** mode and add your Google account under **Test users**.
   - Add the scopes `openid`, `email`, and `profile`.
3. Go to **Credentials -> Create credentials -> OAuth client ID**.
   - Application type: **Web application**.
   - Authorized JavaScript origins:
     ```text
     http://localhost:8180
     ```
   - Authorized redirect URI:
     ```text
     http://localhost:8180/realms/formation/broker/google/endpoint
     ```
4. Copy the **Client ID** and **Client secret** when Google shows them.

Use `localhost` for both the browser and the redirect URI. Google requires an exact match and does not treat `127.0.0.1` as the same hostname.

## 2. Add Google to the formation realm

1. Open the Keycloak admin console at [http://localhost:8180/admin/](http://localhost:8180/admin/).
2. Sign in with `KEYCLOAK_ADMIN_USERNAME` and `KEYCLOAK_ADMIN_PASSWORD` from `.env`.
3. Select the **formation** realm. Do not add the provider in the **master** realm: the lab client uses `formation`, so a Google provider in `master` will not appear on its login page.
4. Go to **Identity providers -> Add provider -> Google**.
5. In **General settings**, fill in:
   - **Alias:** `google`
   - **Display name:** `Google`
   - **Client ID:** the ID from Google Cloud
   - **Client Secret:** the secret from Google Cloud
   - Leave **Redirect URI** unchanged.
6. Open **Advanced settings** and find **Scopes**. In newer Keycloak versions this field is called **Scopes** instead of **Default scopes**. Enter:
   ```text
   openid profile email
   ```
   If the field already shows these scopes as its default, keep it.
7. Optional: enable **Trust Email** if you do not want Keycloak to verify the Google email again.
8. Click **Add** (or **Save** if you are editing the provider).

Do not commit the Google client secret to Git. Enter it in the Keycloak admin console and keep it there.

## 3. Test the login

1. Open a private browser window and visit the client at `http://localhost:${CLIENT_PORT}/` (default `8081`, or `18081` in the local `.env`).
2. The Keycloak login page should show **Sign in with Google**.
3. Choose your Google account and accept the consent screen.
4. On the first login, Keycloak may show a **Review profile** page. Confirm your username and email, then save.
5. The client home page should show `Signed in as: ...` with a Keycloak access token.
6. Test the client routes:
   - `/call/api/me` should return `200`.
   - `/call/api/admin/stats` should return `403` unless the user has `ROLE_ADMIN`.

The token issued after Google sign-in still has:

```text
iss: http://localhost:8180/realms/formation
aud: formation-api
```

That proves Keycloak issued the token. Google was only the upstream identity provider.

The existing local accounts (`alice` and `bob`) continue to work alongside Google.

## 4. Give Google users realm roles

A user created through Google login receives the realm default role. To let Google users call `/call/api/me`, no extra role is needed because the route only requires authentication.

To let a Google user call `/call/api/admin/stats`, assign the `admin` realm role:

1. Open **Users** in the formation realm.
2. Select the user created by the Google login.
3. Open **Role mapping -> Assign role**.
4. Select `admin` and assign it.

To give every new Google user the `user` role automatically, open **Configure -> Realm roles**, select `user`, and enable **Default role**.

## 5. Keep the setup when Keycloak restarts

The Google provider configuration is stored in the Keycloak container database. Use this command for normal restarts so the container is kept:

```bash
docker compose start keycloak
```

Do **not** recreate the container with `docker compose down` and `docker compose up -d` unless you accept losing the Google provider and other console changes. Recreating the container reimports `keycloak/formation-realm.json`, which only contains the local realm accounts and client configuration. You would need to add the Google provider again in the admin console.

## Troubleshooting

| Symptom | What to check |
|---|---|
| Google shows `redirect_uri_mismatch` | The Authorized redirect URI in Google Cloud must be exactly `http://localhost:8180/realms/formation/broker/google/endpoint`. Check for `https`, `127.0.0.1`, or a trailing slash. |
| Google shows `invalid_client` or “The OAuth client was not found” | The Client ID in Keycloak does not exactly match the Google OAuth client. Check for a trailing space or newline, make sure the provider is in the **formation** realm, and confirm the client has not been deleted in Google Cloud. After changing the Client ID, Keycloak requires you to re-enter the Client Secret. |
| No **Sign in with Google** button | Check that the provider is enabled and **Hide on login page** is off in the Keycloak provider settings. |
| Login fails after choosing a Google account | Check that your Google account is listed under **Test users** while the consent screen is in Testing mode. |
| Keycloak shows a connection error during login | Check that the Keycloak container can reach `accounts.google.com`, including any proxy or firewall. |
| Google user gets `403` on `/api/admin/stats` | Assign the `admin` realm role to the user in Keycloak. |
| Keycloak asks to link an existing account | The Google email matches an existing Keycloak user. Sign in with the local password to link the account, or use another Google account. |
