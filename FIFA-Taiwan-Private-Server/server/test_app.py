import json
import os
import tempfile
import threading
import unittest
from urllib.request import Request, urlopen
from urllib.error import HTTPError

_tmp = tempfile.TemporaryDirectory()
os.environ["FIFA_SERVER_DB"] = os.path.join(_tmp.name, "test.db")

import app

class BackendTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        app.init_db()
        cls.server = app.HTTPServer(("127.0.0.1", 0), app.API)
        cls.port = cls.server.server_address[1]
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()
        cls.base = "http://127.0.0.1:%d" % cls.port

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        _tmp.cleanup()

    def request(self, path, payload=None, token=None):
        data = None if payload is None else json.dumps(payload).encode()
        headers = {"Content-Type": "application/json"}
        if token:
            headers["Authorization"] = "Bearer " + token
        req = Request(self.base + path, data=data, headers=headers)
        try:
            with urlopen(req) as response:
                return response.status, json.loads(response.read())
        except HTTPError as exc:
            return exc.code, json.loads(exc.read())

    def test_health(self):
        status, body = self.request("/health")
        self.assertEqual(status, 200)
        self.assertTrue(body["ok"])

    def test_register_profile_and_rename(self):
        status, body = self.request("/api/register", {
            "username": "test_player", "password": "test-password-123"
        })
        self.assertEqual(status, 201)
        token = body["token"]
        status, profile = self.request("/api/me", token=token)
        self.assertEqual(status, 200)
        self.assertEqual(profile["demo_coins"], 100000)
        status, renamed = self.request("/api/club/rename",
                                       {"club_name": "Taipei FC"}, token)
        self.assertEqual(status, 200)
        self.assertEqual(renamed["club_name"], "Taipei FC")

    def test_duplicate_username(self):
        payload = {"username": "duplicate_user", "password": "test-password-123"}
        self.assertEqual(self.request("/api/register", payload)[0], 201)
        self.assertEqual(self.request("/api/register", payload)[0], 409)

    def test_reject_short_password(self):
        status, _ = self.request("/api/register",
                                 {"username": "short_pass", "password": "123"})
        self.assertEqual(status, 400)

    def test_profile_requires_auth(self):
        self.assertEqual(self.request("/api/me")[0], 401)

if __name__ == "__main__":
    unittest.main()
