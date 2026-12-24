# Vidya Setu backend

## Password recovery

- `POST /api/v1/auth/forgot-password` accepts `{"email":"user@example.com"}`.
  Valid requests return `200` whether or not the account exists.
- `POST /api/v1/auth/reset-password-token` accepts
  `{"token":"...","newPassword":"...","confirmPassword":"..."}` and returns
  `204` on success. Reset links expire after 30 minutes and can be used once.
- The previous email-only `POST /api/v1/users/passwords` endpoint is disabled.

Before deploying, apply
[`007_password_reset_tokens.sql`](src/main/resources/db/migrations/007_password_reset_tokens.sql)
to D1, and ensure the D1 Worker supports transactional `/batch` requests. Set
`RESEND_API_KEY` in the backend environment and verify the
`edvancedacademics.com` sending domain in Resend. The frontend must handle
`https://edvancedacademics.com/reset-password?token=...` and submit the token
to the reset endpoint; avoid logging reset URLs or sending them to analytics.

Email delivery runs asynchronously; failures are logged without changing the
public response. Its queue is in memory, so queued requests may be lost on an
abrupt shutdown. Password resets do not invalidate existing access or refresh
tokens.
