# Local backend prototype

Python 3 standard library only. No packages required.

## Run (Termux or desktop)

```sh
cd FIFA-Taiwan-Private-Server/server
python app.py
```

Default address: `http://127.0.0.1:8787`

The service binds to localhost intentionally. It is a development API, not an EA server
replacement and not yet compatible with the FIFA Mobile client.

## Routes

- `GET /health` — service status
- `POST /api/register` — JSON: `{"username":"demo_user","password":"password123"}`
- `POST /api/login` — same credentials
- `GET /api/me` — requires `Authorization: Bearer TOKEN`
- `POST /api/club/rename` — requires bearer token; JSON: `{"club_name":"Taipei FC"}`

New local demo accounts receive 100,000 prototype coins. These are database values
for this independent test service only; they do not affect currency in EA's game.

Sessions are held in memory and expire when the process restarts. This prototype is
for local testing only: it has no TLS, production session store, rate limiting, or
internet-facing security hardening.
