"""Skill Gap web project - zero dependencies (Python 3.8+ standard library only).
Run:  python server.py     then open http://localhost:8000
"""
import csv, json, re, sqlite3, os
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler

ROOT = os.path.dirname(os.path.abspath(__file__))
DB = os.path.join(ROOT, "hr.db")
CSV = os.path.join(ROOT, "data", "WA_Fn-UseC_-HR-Employee-Attrition.csv")

def build_db():
    con = sqlite3.connect(DB)
    con.executescript(open(os.path.join(ROOT, "sql", "schema.sql")).read())
    with open(CSV, newline="", encoding="utf-8-sig") as f:
        rows = [(int(r["EmployeeNumber"]), int(r["Age"]), r["Department"], r["JobRole"],
                 int(r["JobLevel"]), int(r["JobInvolvement"]), int(r["TrainingTimesLastYear"]),
                 int(r["TotalWorkingYears"]), int(r["YearsSinceLastPromotion"]),
                 int(r["MonthlyIncome"]), r["OverTime"], 1 if r["Attrition"] == "Yes" else 0)
                for r in csv.DictReader(f)]
    con.executemany("INSERT INTO employees VALUES (?,?,?,?,?,?,?,?,?,?,?,?)", rows)
    con.commit(); con.close()
    print(f"Database built: {len(rows)} employees")

def load_queries():
    text = open(os.path.join(ROOT, "sql", "queries.sql")).read()
    parts = re.split(r"^-- name:\s*(\w+)\s*$", text, flags=re.M)
    return {parts[i]: parts[i + 1].strip() for i in range(1, len(parts), 2)}

QUERIES = load_queries()

class Handler(BaseHTTPRequestHandler):
    def send(self, code, body, ctype):
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers(); self.wfile.write(body)

    def do_GET(self):
        path = self.path.split("?")[0]
        if path in ("/", "/index.html"):
            return self.send(200, open(os.path.join(ROOT, "static", "index.html"), "rb").read(),
                             "text/html; charset=utf-8")
        m = re.fullmatch(r"/api/(\w+)", path)
        if m and m.group(1) in QUERIES:
            con = sqlite3.connect(DB); con.row_factory = sqlite3.Row
            data = [dict(r) for r in con.execute(QUERIES[m.group(1)])]; con.close()
            return self.send(200, json.dumps(data).encode(), "application/json")
        self.send(404, b"Not found", "text/plain")

    def log_message(self, *a): pass

if __name__ == "__main__":
    build_db()
    print("Open http://localhost:8000  (Ctrl+C to stop)")
    ThreadingHTTPServer(("", 8000), Handler).serve_forever()
