# Vidya Setu backend

## JWT signing

Access and refresh tokens are signed using HS512. Set `JWT_SECRET` to a
Base64-encoded cryptographically random key of at least 64 bytes in the Render
service environment before deploying. For PowerShell:

```powershell
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$bytes = New-Object byte[] 64
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```

Changing the secret invalidates existing access and refresh tokens, requiring
users to sign in again. Verification remains compatible with previously signed
tokens when the existing secret is retained. Never share or commit the secret.

## Password recovery

- `POST /api/v1/auth/forgot-password` accepts `{"email":"user@example.com"}`.
  Valid requests return `200` whether or not the account exists.
- `POST /api/v1/auth/reset-password-token` accepts
  `{"token":"...","newPassword":"...","confirmPassword":"..."}` and returns
  `204` on success. Reset links expire after 5 minutes and can be used once.
- The previous email-only `POST /api/v1/users/passwords` endpoint is disabled.

## Email-verified signup

- `POST /api/v1/auth/register` starts registration and sends a 6-digit code to
  the supplied email. It returns `202 Accepted`; no user account is created yet.
- `POST /api/v1/auth/verify-registration` accepts `email` and `code`. A valid
  code creates the account and returns `{"message":"Account created successfully."}`.
- Signup codes expire after 5 minutes, are single-use, and allow at most 5
  verification attempts. The frontend should ask for the code after submitting
  the signup form and show account success only after verification succeeds.

Before deploying, apply these migrations to D1 in order:

1. [`007_password_reset_tokens.sql`](src/main/resources/db/migrations/007_password_reset_tokens.sql)
2. [`008_user_session_version.sql`](src/main/resources/db/migrations/008_user_session_version.sql)
3. [`009_pending_registrations.sql`](src/main/resources/db/migrations/009_pending_registrations.sql)

Apply migration 008 only once and coordinate the application rollout so that
older instances do not continue accepting revoked sessions.
Ensure the D1 Worker supports transactional `/batch` requests. Set
`RESEND_API_KEY` in the backend environment and verify the
`edvancedacademics.com` sending domain in Resend. The frontend must handle
`https://edvancedacademics.com/reset-password?token=...` and submit the token
to the reset endpoint; avoid logging reset URLs or sending them to analytics.

Email delivery runs asynchronously; failures are logged without changing the
public response. Its queue is in memory, so queued requests may be lost on an
abrupt shutdown. Password changes invalidate existing access and refresh
tokens. All users must sign in again after deploying this change because older
tokens do not contain a session version. Authenticated requests require a D1
lookup to verify that version.
