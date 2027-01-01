# Taiwan Edition data format

This folder contains fictional sample data for the independent FIFA Taiwan fan project. It is not an official EA database and does not modify or unlock content in the original FIFA Mobile client.

## Files

- `data/clubs.sample.json`: fictional club records.
- `data/players.sample.json`: fictional player records.

## Player fields

| Field | Meaning |
|---|---|
| `player_id` | Stable unique ID |
| `name` | Display name |
| `nationality` | ISO 3166-1 alpha-3 country code |
| `position` | Primary position (GK, CB, ST, etc.) |
| `club_id` | Club foreign key |
| `overall` | Sample overall rating, 1-99 |
| `attributes` | Six sample gameplay attributes, each 1-99 |

## Next implementation step

Add read-only API endpoints for listing clubs and players, validate foreign keys, then write automated tests. All sample people, clubs, and stadium names are fictional.
