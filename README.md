# Omni Notification Service

Email-only notification pipeline with queue processing and audit logging.

Architecture:

Client -> API -> Redis queue -> Email worker -> SMTP provider -> PostgreSQL updates

## What Is Implemented

- Email-only request body (no channels list required)
- SMTP-based email sending via Spring Mail
- Required recipient email in API input
- Persistent incoming and outgoing email audit records
- Resend endpoint to re-queue any previous notification

## Tech Stack

- Spring Boot 4
- PostgreSQL 15
- Redis 7
- Gmail SMTP (App Password)
- Docker Compose

## Prerequisites

- Docker Desktop running
- Optional: curl or Postman

## Environment Variables

The app reads these env vars:

- DB_USER
- DB_PASSWORD
- SMTP_HOST
- SMTP_PORT
- SMTP_USERNAME
- SMTP_PASSWORD
- SMTP_AUTH (true/false)
- SMTP_STARTTLS (true/false)
- MAIL_FROM

Notes:

- This project is preconfigured for Gmail SMTP using App Password.
- Set SMTP_USERNAME to your Gmail address.
- Set SMTP_PASSWORD to your 16-character Gmail App Password (no spaces).
- Set MAIL_FROM to the same Gmail address (recommended).

## Run Setup

1. Create your env file from sample:

```bash
cp .env.example .env
```

On Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

2. Edit `.env` and set your real Gmail values:

```env
SMTP_USERNAME=your-gmail@gmail.com
SMTP_PASSWORD=your-16-char-app-password
MAIL_FROM=your-gmail@gmail.com
```

3. Build and start all services:

```bash
docker compose up --build -d
```

If you are upgrading from an older image, run this once to force-refresh everything:

```bash
docker compose down -v --rmi local
docker compose up --build -d
```

If build still fails, force a clean rebuild without cache:

```bash
docker compose build --no-cache app
docker compose up -d
```

4. Wait for app startup on port 8080.

## API Contract

### Create notification

POST http://localhost:8080/notify

Request body:

```json
{
  "clientRequestId": "req-1001",
  "userId": "user-1",
  "recipientEmail": "real-receiver@gmail.com",
  "subject": "Welcome",
  "message": "Hello from Omni",
  "priority": "high"
}
```

curl:

```bash
curl -X POST http://localhost:8080/notify \
  -H "Content-Type: application/json" \
  -d "{\"clientRequestId\":\"req-1001\",\"userId\":\"user-1\",\"recipientEmail\":\"real-receiver@gmail.com\",\"subject\":\"Welcome\",\"message\":\"Hello from Omni\",\"priority\":\"high\"}"
```

Response:

```json
{
  "id": "<notification-uuid>"
}
```

Note:

- Repeating `POST /notify` with the same `clientRequestId` will now re-queue and send the email again.
- You can also trigger a resend using `POST /notify/{id}/resend`.

### Check status

GET http://localhost:8080/notify/{id}/status

Response:

```json
{
  "status": "DELIVERED",
  "retry": 0,
  "recipientEmail": "real-receiver@gmail.com",
  "subject": "Welcome"
}
```

### Resend

POST http://localhost:8080/notify/{id}/resend

This re-queues the saved mail for sending again.

curl:

```bash
curl -X POST http://localhost:8080/notify/<notification-uuid>/resend
```

### History

GET http://localhost:8080/notify/{id}/history

Returns the full audit timeline and how many times the mail was successfully sent.

Sample response:

```json
{
  "id": "<notification-uuid>",
  "status": "DELIVERED",
  "retry": 0,
  "recipientEmail": "real-receiver@gmail.com",
  "subject": "Welcome",
  "sentCount": 2,
  "history": [
    {
      "direction": "INCOMING",
      "status": "RECEIVED"
    },
    {
      "direction": "OUTGOING",
      "status": "SENT"
    },
    {
      "direction": "INCOMING",
      "status": "RESEND_REQUESTED"
    },
    {
      "direction": "OUTGOING",
      "status": "SENT"
    }
  ]
}
```

## Verification Steps

### 1) Verify Redis queue activity

```bash
docker compose exec redis redis-cli KEYS "email:*"
```

### 2) Verify email delivery

Check the receiver Gmail inbox (and Spam folder if needed).

### 3) Verify DB records

Open psql:

```bash
docker compose exec postgres psql -U postgres -d omninotify
```

Run queries:

```sql
SELECT id, client_request_id, recipient_email, subject, status, retry_count FROM notification ORDER BY created_at DESC;
SELECT id, notification_id, channel, status, error_message, timestamp FROM delivery_log ORDER BY timestamp DESC;
SELECT id, notification_id, direction, recipient_email, subject, status, error_message, timestamp FROM mail_audit ORDER BY timestamp DESC;
```

mail_audit meanings:

- INCOMING + RECEIVED: API request received
- INCOMING + DUPLICATE_REQUEST_REQUEUED: same clientRequestId received again and queued for another send
- INCOMING + RESEND_REQUESTED: resend triggered
- OUTGOING + SENT: SMTP send success
- OUTGOING + RETRY_FAILED / FAILED: SMTP send failed (retry or terminal failure)

## Secrets Checklist

- SMTP_USERNAME: your Gmail address
- SMTP_PASSWORD: your Gmail App Password (secret)
- MAIL_FROM: sender Gmail address (normally same as SMTP_USERNAME)

## Common Issues

- Port conflicts on 8080, 5432, 6379:
  - Change port mappings in docker-compose
- SMTP auth failures with real provider:
  - Verify app password is correct and has no extra spaces
  - Verify SMTP_USERNAME and MAIL_FROM match your Gmail sender
  - Verify SMTP_AUTH=true and SMTP_STARTTLS=true
- API returns 500 on /notify:
  - Force-refresh old images and restart: docker compose down -v --rmi local && docker compose up --build -d
  - Check app logs: docker compose logs -f app
  - Ensure DB migrations are applied after model changes (notification/mail_audit tables)
  - If logs mention SmsWorker or Redis localhost, you are still on an old image; run the force-refresh command above
- No response on localhost:8080:
  - Check app status: docker compose ps
  - If app is not Up, check startup logs: docker compose logs --tail=200 app
  - If logs mention missing ObjectMapper bean, pull latest code and rebuild: docker compose down -v --rmi local && docker compose up --build -d
  - If logs mention Redis localhost/127.0.0.1:6379 or app exits during startup, force-refresh images and restart: docker compose down -v --rmi local && docker compose up --build -d
- Empty or invalid input:
  - clientRequestId, recipientEmail, and message are required

## Stop and Reset

Stop:

```bash
docker compose down
```

Reset containers + volumes:

```bash
docker compose down -v
```
