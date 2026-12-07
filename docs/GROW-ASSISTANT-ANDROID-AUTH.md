# Grow Assistant Android authentication

Plant identification requests authenticate with Farm Decor's API using anonymous installation credentials. No API key or permanent shared secret is embedded in the APK.

## Client behaviour

- A random UUID v4 is generated once per app installation. It is not derived from a hardware, advertising or account identifier.
- The UUID is stored locally and sent to `POST /api/v1/auth/install` only when the app needs its first token pair or has no valid refresh token.
- Access and refresh tokens are stored as an AES-GCM encrypted payload. The AES key is generated and retained by Android Keystore; token values are never written as plaintext preferences.
- Access tokens are refreshed five minutes before expiry. The refresh endpoint rotates both tokens.
- If refresh returns HTTP 401, the app clears the token pair and registers the same installation ID again.
- Plant identification adds `Authorization: Bearer <access_token>`. On one HTTP 401, it refreshes/re-registers and retries the multipart request once. It does not retry other errors.
- Guide browsing remains public and does not require an installation token.

## Backend contract

The API must implement the endpoints and response shapes in the backend project's `docs/ANDROID-AUTHENTICATION.md`:

- `POST auth/install`
- `POST auth/refresh`
- Protected `POST grow/identify`

The base API URL remains configured through `GROW_ASSISTANT_BASE_URL` and must use HTTPS.

## Operational notes

This is anonymous installation authentication and abuse reduction, not proof that a request comes from an untampered device. The backend must still enforce per-installation and source-IP rate limits, a global provider daily cap, request validation and monitoring. Keep plant identification disabled until the backend migration is applied and the protected identification route is implemented and tested end-to-end.

If app data is restored to a different device without its original Keystore key, the encrypted token payload cannot be decrypted. The client discards that payload and obtains a new token pair using the saved installation ID; if the installation ID is also absent, a new random ID is generated.
