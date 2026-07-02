# comment-backend

A Spring Boot REST API that accepts a transcribed comment (and, optionally, the
recorded audio file) from the Android app and writes both to the local
filesystem — no database required.

## What it stores

For every submitted comment, it creates:

```
uploaded-comments/
└── 2026-07-02/
    └── 1751234567890-3f2a1c9e-.../
        ├── transcript.txt      # the plain-text transcript
        ├── metadata.json       # id, timestamp, language, file names, received time
        └── audio.m4a           # only present if an audio file was uploaded
```

Comments are grouped into day folders (UTC) so the storage directory doesn't
become one giant flat folder over time.

## Endpoints

Both are mounted at the same path — matching the Android app's `ApiService`,
which posts multipart when audio is available and falls back to JSON otherwise.
Spring picks the right handler based on `Content-Type`.

### `POST /api/comments` — multipart/form-data (transcript + audio)

| field       | type   | required |
|-------------|--------|----------|
| `transcript`| text   | yes      |
| `timestamp` | text (long, epoch millis) | no — defaults to server time |
| `language`  | text   | no       |
| `audio`     | file   | no       |

### `POST /api/comments` — application/json (transcript only)

```json
{
  "transcript": "This is my comment",
  "timestamp": 1751234567890,
  "language": "en-US"
}
```

Both return `201 Created` with a JSON body describing where the files were written:

```json
{
  "id": "3f2a1c9e-...",
  "transcriptPath": "/abs/path/uploaded-comments/2026-07-02/.../transcript.txt",
  "audioPath": "/abs/path/uploaded-comments/2026-07-02/.../audio.m4a",
  "timestamp": 1751234567890
}
```

## Build and run

Requires JDK 17+. Maven Wrapper isn't bundled in this zip, so use a local Maven
install (or generate the wrapper yourself with `mvn -N wrapper:wrapper`).

```bash
# from the comment-backend/ directory
mvn spring-boot:run
```

Or build a runnable jar:

```bash
mvn clean package
java -jar target/comment-backend-1.0.0.jar
```

By default it listens on **port 8080** and writes to `./uploaded-comments`
(relative to wherever you launch it from).

## Configuration

Edit `src/main/resources/application.yml`, or override at launch time:

```bash
java -jar target/comment-backend-1.0.0.jar \
  --server.port=9090 \
  --comment.storage.location=/var/data/comments \
  --spring.servlet.multipart.max-file-size=50MB \
  --spring.servlet.multipart.max-request-size=55MB
```

## Running with HTTPS on port 443

Two things stand between "it runs" and "it runs on 443": a TLS certificate, and permission to bind a port below 1024 (Linux/macOS block this for non-root processes by default).

### Option A — quick local/dev test (self-signed cert)

Only good for testing against your own machine — browsers and the Android app won't trust a self-signed cert without extra config (see the Android note below).

```bash
./generate-dev-cert.sh localhost changeit
```

This writes `src/main/resources/keystore.p12`. Then run with SSL turned on:

```bash
SERVER_SSL_ENABLED=true \
SERVER_SSL_KEYSTORE_PASSWORD=changeit \
SERVER_PORT=443 \
mvn spring-boot:run
```

Binding port 443 needs root or an explicit capability grant. Either:
```bash
sudo -E mvn spring-boot:run          # quick and dirty, not great practice
```
or, once you've built the jar, grant the JVM permission to bind low ports without running as root:
```bash
mvn clean package
sudo setcap 'cap_net_bind_service=+ep' $(readlink -f $(which java))
SERVER_SSL_ENABLED=true SERVER_SSL_KEYSTORE_PASSWORD=changeit SERVER_PORT=443 \
  java -jar target/comment-backend-1.0.0.jar
```
Note `setcap` applies to that `java` binary for *any* process it runs, not just this app — fine on a dedicated server, worth knowing on a shared one.

### Option B — real certificate (Let's Encrypt), for anything beyond your own machine

This requires a real domain name pointing at the server (Let's Encrypt won't issue certs for bare IP addresses), and port 80 briefly reachable for the challenge.

```bash
sudo apt install certbot
sudo certbot certonly --standalone -d api.yourdomain.com
```

This produces `/etc/letsencrypt/live/api.yourdomain.com/{fullchain,privkey}.pem`. Spring Boot wants a PKCS12 keystore, so convert:

```bash
sudo openssl pkcs12 -export \
  -in /etc/letsencrypt/live/api.yourdomain.com/fullchain.pem \
  -inkey /etc/letsencrypt/live/api.yourdomain.com/privkey.pem \
  -out keystore.p12 \
  -name comment-backend \
  -password pass:CHANGE_THIS_PASSWORD
```

Then run the same way as Option A, pointing `SERVER_SSL_KEYSTORE` at that file:
```bash
SERVER_SSL_ENABLED=true \
SERVER_SSL_KEYSTORE=file:/path/to/keystore.p12 \
SERVER_SSL_KEYSTORE_PASSWORD=CHANGE_THIS_PASSWORD \
SERVER_PORT=443 \
sudo -E java -jar target/comment-backend-1.0.0.jar
```

**Renewal gotcha:** Let's Encrypt certs expire every 90 days. `certbot renew` will refresh the `.pem` files automatically via a cron/systemd timer, but it won't regenerate `keystore.p12` or restart this app — you'd need a small script (a certbot deploy-hook is the standard place) that re-runs the `openssl pkcs12 -export` step and restarts the service after each renewal.

### Option C — reverse proxy in front of plain HTTP (recommended for production)

Rather than teaching this Spring app to manage certs at all, run it on its normal HTTP port (8080) behind nginx or Caddy, which terminates TLS on 443 and forwards to the app internally. This is the more common production pattern because the proxy layer handles cert renewal for you automatically (Caddy does this with zero config) and you're not juggling PKCS12 conversion at all.

Minimal Caddy example (`Caddyfile`):
```
api.yourdomain.com {
    reverse_proxy localhost:8080
}
```
Caddy obtains and renews the Let's Encrypt cert itself — no certbot, no keystore conversion, no cron job.

### Pointing the Android app at HTTPS

Once this is serving HTTPS with a **real, CA-trusted certificate** (Option B or C), just change:
```java
private static final String UPLOAD_URL = "https://api.yourdomain.com/api/comments";
```
and you can remove the network security config / cleartext exception added earlier — it's only needed for plain HTTP.

If you're testing against the **self-signed** cert from Option A, the app will reject the TLS handshake unless you explicitly trust that cert. That means adding a network security config with a `<trust-anchors>` pointing at your dev cert — fine for a local testing build, but don't ship an app trusting a self-signed cert to real users, since it defeats the point of certificate validation. Let me know if you want that config added for a dev build.

## Testing it with curl

These assume the default plain-HTTP setup on port 8080. If you've switched to
HTTPS on 443 (previous section), swap the URL for `https://localhost/api/comments`
— add `-k` to the curl commands if you're using the self-signed dev cert, since
curl won't trust it by default either.

Transcript only (JSON):
```bash
curl -X POST http://localhost:8080/api/comments \
  -H "Content-Type: application/json" \
  -d '{"transcript":"Hello from curl","timestamp":1751234567890,"language":"en-US"}'
```

Transcript + audio file (multipart):
```bash
curl -X POST http://localhost:8080/api/comments \
  -F "transcript=Hello from curl" \
  -F "timestamp=1751234567890" \
  -F "language=en-US" \
  -F "audio=@/path/to/sample.m4a;type=audio/mp4"
```

## Pointing the Android app at this server

In `MainActivity.java` in the Android project, set:
```java
private static final String UPLOAD_URL = "http://<your-machine-ip>:8080/api/comments";
```
If you're running the backend on your dev machine and testing on a physical
phone over Wi-Fi, use your machine's LAN IP, not `localhost`. Since this is
plain HTTP, you'll also need the Android network security config from the
earlier build instructions to allow cleartext traffic to that IP — or put
this behind HTTPS (e.g. a reverse proxy with a real cert, or a tool like
`ngrok`) for anything beyond local testing.

## Notes on hardening for real deployment

This is intentionally minimal — no auth, no database, no virus scanning of
uploads. Before exposing it beyond your local network, consider:
- Adding authentication (API key header, or full OAuth if this sits behind a
  broader system) — right now anyone who can reach the port can write files.
- Validating/limiting audio content-type and running it through a scanner if
  untrusted users can reach this endpoint.
- Moving from local disk to object storage (S3, GCS, etc.) if you need this
  to run on ephemeral infrastructure (e.g. most container platforms wipe
  local disk on redeploy).
- Rate limiting, since each request writes to disk.
