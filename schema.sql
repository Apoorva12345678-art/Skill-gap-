-- Skill Gap project: schema + analysis view (SQLite; standard SQL with window functions)
DROP VIEW IF EXISTS employee_gap;
DROP TABLE IF EXISTS employees;

CREATE TABLE employees (
  employee_number   INTEGER PRIMARY KEY,
  age               INTEGER,
  department        TEXT,
  job_role          TEXT,
  job_level         INTEGER,
  involvement       INTEGER,   -- JobInvolvement 1-4
  training          INTEGER,   -- TrainingTimesLastYear
  total_years       INTEGER,   -- TotalWorkingYears
  years_since_promo INTEGER,   -- YearsSinceLastPromotion
  monthly_income    INTEGER,
  overtime          TEXT,
  attrition         INTEGER    -- 1 = left, 0 = stayed
);

-- Skill-gap indicators (the dataset has no skills column, so proxies are used):
--  under_trained   : fewer than 3 training sessions last year
--  under_leveled   : job level below the median level of peers with similar experience
--  stalled         : 4+ years since last promotion
--  low_involvement : job involvement <= 2
-- gap_index = 25 points per indicator (0-100)
CREATE VIEW employee_gap AS
WITH base AS (
  SELECT *, CASE WHEN total_years < 5  THEN '0-4 yrs'
                 WHEN total_years < 10 THEN '5-9 yrs'
                 WHEN total_years < 20 THEN '10-19 yrs'
                 ELSE '20+ yrs' END AS exp_band
  FROM employees
),
ranked AS (
  SELECT exp_band, job_level,
         ROW_NUMBER() OVER (PARTITION BY exp_band ORDER BY job_level) AS rn,
         COUNT(*)     OVER (PARTITION BY exp_band) AS cnt
  FROM base
),
med AS (
  SELECT exp_band, AVG(job_level) AS median_level
  FROM ranked
  WHERE rn IN ((cnt + 1) / 2, (cnt + 2) / 2)
  GROUP BY exp_band
)
SELECT *, 25 * (under_trained + under_leveled + stalled + low_involvement) AS gap_index
FROM (
  SELECT b.*,
         (b.training < 3)            AS under_trained,
         (b.job_level < m.median_level) AS under_leveled,
         (b.years_since_promo >= 4)  AS stalled,
         (b.involvement <= 2)        AS low_involvement
  FROM base b JOIN med m USING (exp_band)
);
