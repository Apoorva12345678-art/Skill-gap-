# Skill Gap Analysis - SQL + Web Project

Dataset: IBM HR Employee Attrition (`data/WA_Fn-UseC_-HR-Employee-Attrition.csv`).

## Run
```
python server.py
```
Open http://localhost:8000 (needs only Python 3.8+, no pip installs).
The first run builds `hr.db` (SQLite) from the CSV.

## Structure
| File | Purpose |
|---|---|
| `sql/schema.sql` | Table, plus the `employee_gap` view that computes the skill-gap indicators |
| `sql/queries.sql` | Analysis queries; each `-- name:` block becomes `/api/<name>` |
| `server.py` | Builds the database, serves the API and the website |
| `static/index.html` | Dashboard (cards, bar charts, tables) |

## Method
The dataset has no skills column, so four proxy indicators are used:
under-trained (<3 trainings/yr), under-leveled (below median level for the same
experience band), stalled growth (4+ yrs since promotion), low involvement (<=2).
Skill Gap Index = 25 points per indicator.

Open `hr.db` in DB Browser for SQLite to run your own queries on `employee_gap`.
