import json
import unittest
from pathlib import Path

DATA = Path(__file__).resolve().parents[1] / "data"

def read(name):
    with (DATA / name).open(encoding="utf-8") as stream:
        return json.load(stream)

class CatalogTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.leagues = read("leagues.json")
        cls.clubs = read("clubs.generated.json")
        cls.players = read("players.generated.json")
        cls.shop = read("shop_catalog.json")

    def test_expected_catalog_size(self):
        self.assertEqual(len(self.leagues), 20)
        self.assertEqual(len(self.clubs), 320)
        self.assertEqual(len(self.players), 8000)
        self.assertEqual(len(self.shop), 8000)

    def test_unique_ids(self):
        for rows, key in ((self.leagues, "league_id"), (self.clubs, "club_id"),
                          (self.players, "player_id"), (self.shop, "listing_id")):
            values = [row[key] for row in rows]
            self.assertEqual(len(values), len(set(values)), key)

    def test_player_club_and_league_references(self):
        club_ids = {row["club_id"] for row in self.clubs}
        league_ids = {row["league_id"] for row in self.leagues}
        for player in self.players:
            self.assertIn(player["club_id"], club_ids)
            self.assertIn(player["league_id"], league_ids)
            self.assertGreaterEqual(player["overall"], 1)
            self.assertLessEqual(player["overall"], 99)

    def test_shop_links_and_prices(self):
        player_ids = {row["player_id"] for row in self.players}
        for item in self.shop:
            self.assertIn(item["player_id"], player_ids)
            self.assertGreater(item["price_coins"], 0)

if __name__ == "__main__":
    unittest.main()
