#!/usr/bin/env python3
"""Local-only prototype backend for FIFA Taiwan Edition research.

This is an independent demo service. It is not compatible with EA services
unless a separately documented, authorized client integration is developed.
"""
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import urlparse, parse_qs
from pathlib import Path
import hashlib
import hmac
import json
import os
import secrets
import sqlite3
import time

HOST = os.environ.get("FIFA_SERVER_HOST", "127.0.0.1")
PORT = int(os.environ.get("FIFA_SERVER_PORT", "8787"))
DB_PATH = os.environ.get("FIFA_SERVER_DB", "taiwan_dev.db")
TOKENS = {}  # In-memory demo sessions; restart logs everyone out.
DATA_DIR = Path(__file__).resolve().parent.parent / "data"
WEB_DIR = Path(__file__).resolve().parent.parent / "web"


def load_catalog(filename):
    with (DATA_DIR / filename).open("r", encoding="utf-8") as stream:
        return json.load(stream)

def db():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn

def init_db():
    with db() as conn:
        conn.executescript("""
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            username TEXT UNIQUE NOT NULL,
            salt BLOB NOT NULL,
            password_hash BLOB NOT NULL,
            created_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS clubs (
            user_id INTEGER PRIMARY KEY,
            club_name TEXT NOT NULL,
            team_rating INTEGER NOT NULL DEFAULT 60,
            FOREIGN KEY(user_id) REFERENCES users(id)
        );
        CREATE TABLE IF NOT EXISTS wallets (
            user_id INTEGER PRIMARY KEY,
            demo_coins INTEGER NOT NULL DEFAULT 100000,
            FOREIGN KEY(user_id) REFERENCES users(id)
        );
        CREATE TABLE IF NOT EXISTS user_players (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id INTEGER NOT NULL,
            player_id TEXT NOT NULL,
            bought_at INTEGER NOT NULL,
            UNIQUE(user_id, player_id),
            FOREIGN KEY(user_id) REFERENCES users(id)
        );
        """)

def send(handler, status, payload):
    raw = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    handler.send_response(status)
    handler.send_header("Content-Type", "application/json; charset=utf-8")
    handler.send_header("Content-Length", str(len(raw)))
    handler.send_header("Cache-Control", "no-store")
    handler.end_headers()
    handler.wfile.write(raw)

def read_json(handler):
    length = int(handler.headers.get("Content-Length", "0"))
    if length > 16384:
        raise ValueError("Request body too large")
    return json.loads(handler.rfile.read(length) or b"{}")

def user_for(handler):
    auth = handler.headers.get("Authorization", "")
    if not auth.startswith("Bearer "):
        return None
    return TOKENS.get(auth[7:])

class API(BaseHTTPRequestHandler):
    def log_message(self, fmt, *args):
        print("%s - %s" % (self.address_string(), fmt % args))

    def do_GET(self):
        path = urlparse(self.path).path
        page_routes = {
            "/": WEB_DIR / "pregame" / "index.html",
            "/home": WEB_DIR / "pregame" / "index.html",
            "/shop": WEB_DIR / "shop" / "index.html",
            "/shop/": WEB_DIR / "shop" / "index.html"
        }
        if path in page_routes:
            page = page_routes[path]
            if not page.is_file():
                return send(self, 404, {"error": "Requested UI page not found"})
            raw = page.read_bytes()
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(raw)))
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            self.wfile.write(raw)
            return
        if path == "/health":
            return send(self, 200, {"ok": True, "service": "FIFA Taiwan dev backend",
                                    "mode": "local prototype", "time": int(time.time())})

        # Public read-only fictional football catalog and player shop.
        query = parse_qs(urlparse(self.path).query)
        if path in ("/api/leagues", "/api/clubs", "/api/players", "/api/shop"):
            filename = {
                "/api/leagues": "leagues.json",
                "/api/clubs": "clubs.generated.json",
                "/api/players": "players.generated.json",
                "/api/shop": "shop_catalog.json"
            }[path]
            rows = load_catalog(filename)
            if path == "/api/shop":
                player_rows = {p["player_id"]: p for p in load_catalog("players.generated.json")}
                rows = [dict(item, player=player_rows.get(item["player_id"])) for item in rows]
            for field in ("league_id", "club_id", "position", "rarity", "nationality"):
                value = query.get(field, [None])[0]
                if value:
                    rows = [row for row in rows if row.get(field) == value or
                            (row.get("player") or {}).get(field) == value]
            search = query.get("search", [""])[0].strip().casefold()
            if search:
                rows = [row for row in rows if search in str(row.get("name", (row.get("player") or {}).get("name", ""))).casefold()]
            try:
                page = max(1, int(query.get("page", ["1"])[0]))
                limit = min(100, max(1, int(query.get("limit", ["50"])[0])))
            except ValueError:
                return send(self, 400, {"error": "page and limit must be integers"})
            total = len(rows)
            start = (page - 1) * limit
            return send(self, 200, {"items": rows[start:start + limit], "page": page,
                                    "limit": limit, "total": total,
                                    "pages": (total + limit - 1) // limit})

        uid = user_for(self)
        if not uid:
            return send(self, 401, {"error": "Sign in to the local demo server"})
        if path == "/api/me":
            with db() as conn:
                row = conn.execute("""
                    SELECT u.id, u.username, c.club_name, c.team_rating,
                           w.demo_coins
                    FROM users u JOIN clubs c ON c.user_id=u.id
                    JOIN wallets w ON w.user_id=u.id WHERE u.id=?
                """, (uid,)).fetchone()
            if not row:
                return send(self, 404, {"error": "Demo profile not found"})
            return send(self, 200, dict(row))
        if path == "/api/inventory":
            with db() as conn:
                owned = conn.execute(
                    "SELECT player_id FROM user_players WHERE user_id=?", (uid,)).fetchall()
            ids = {row["player_id"] for row in owned}
            players = [p for p in load_catalog("players.generated.json") if p["player_id"] in ids]
            return send(self, 200, {"items": players})
        return send(self, 404, {"error": "Route not found"})

    def do_POST(self):
        path = urlparse(self.path).path
        try:
            data = read_json(self)
        except (ValueError, json.JSONDecodeError):
            return send(self, 400, {"error": "Invalid JSON or request too large"})

        if path == "/api/register":
            username = str(data.get("username", "")).strip()
            password = str(data.get("password", ""))
            if not 3 <= len(username) <= 24 or not username.replace("_", "").isalnum():
                return send(self, 400, {"error": "Username must be 3-24 letters, numbers, or underscores"})
            if len(password) < 8:
                return send(self, 400, {"error": "Password must be at least 8 characters"})
            salt = secrets.token_bytes(16)
            digest = hashlib.pbkdf2_hmac("sha256", password.encode(), salt, 200000)
            try:
                with db() as conn:
                    cur = conn.execute(
                        "INSERT INTO users(username,salt,password_hash,created_at) VALUES(?,?,?,?)",
                        (username, salt, digest, int(time.time())))
                    uid = cur.lastrowid
                    conn.execute("INSERT INTO clubs(user_id,club_name) VALUES(?,?)",
                                 (uid, username + " FC"))
                    conn.execute("INSERT INTO wallets(user_id) VALUES(?)", (uid,))
            except sqlite3.IntegrityError:
                return send(self, 409, {"error": "Username already exists"})
            token = secrets.token_urlsafe(32)
            TOKENS[token] = uid
            return send(self, 201, {"token": token, "message": "Local demo account created"})

        if path == "/api/login":
            username = str(data.get("username", "")).strip()
            password = str(data.get("password", ""))
            with db() as conn:
                row = conn.execute("SELECT id,salt,password_hash FROM users WHERE username=?",
                                   (username,)).fetchone()
            if not row:
                return send(self, 401, {"error": "Invalid username or password"})
            digest = hashlib.pbkdf2_hmac("sha256", password.encode(), row["salt"], 200000)
            if not hmac.compare_digest(digest, row["password_hash"]):
                return send(self, 401, {"error": "Invalid username or password"})
            token = secrets.token_urlsafe(32)
            TOKENS[token] = row["id"]
            return send(self, 200, {"token": token, "message": "Signed in to local demo"})

        if path == "/api/shop/buy":
            uid = user_for(self)
            if not uid:
                return send(self, 401, {"error": "Authorization required"})
            player_id = str(data.get("player_id", "")).strip()
            catalog = load_catalog("shop_catalog.json")
            listing = next((item for item in catalog if item["player_id"] == player_id), None)
            if not listing:
                return send(self, 404, {"error": "Player not found in shop"})
            price = int(listing["price_coins"])
            with db() as conn:
                owned = conn.execute(
                    "SELECT 1 FROM user_players WHERE user_id=? AND player_id=?",
                    (uid, player_id)).fetchone()
                if owned:
                    return send(self, 409, {"error": "Player already owned"})
                wallet = conn.execute(
                    "SELECT demo_coins FROM wallets WHERE user_id=?", (uid,)).fetchone()
                if not wallet or wallet["demo_coins"] < price:
                    return send(self, 400, {"error": "Not enough demo coins"})
                conn.execute("UPDATE wallets SET demo_coins=demo_coins-? WHERE user_id=?",
                             (price, uid))
                conn.execute("INSERT INTO user_players(user_id,player_id,bought_at) VALUES(?,?,?)",
                             (uid, player_id, int(time.time())))
                balance = conn.execute(
                    "SELECT demo_coins FROM wallets WHERE user_id=?", (uid,)).fetchone()["demo_coins"]
            return send(self, 200, {"ok": True, "player_id": player_id,
                                    "price_coins": price, "demo_coins": balance})

        if path == "/api/club/rename":
            uid = user_for(self)
            if not uid:
                return send(self, 401, {"error": "Authorization required"})
            name = str(data.get("club_name", "")).strip()
            if not 2 <= len(name) <= 32:
                return send(self, 400, {"error": "Club name must be 2-32 characters"})
            with db() as conn:
                conn.execute("UPDATE clubs SET club_name=? WHERE user_id=?", (name, uid))
            return send(self, 200, {"ok": True, "club_name": name})

        return send(self, 404, {"error": "Route not found"})

if __name__ == "__main__":
    init_db()
    print("FIFA Taiwan local backend: http://%s:%s" % (HOST, PORT))
    print("Local prototype only. Do not expose this development server to the internet.")
    HTTPServer((HOST, PORT), API).serve_forever()
