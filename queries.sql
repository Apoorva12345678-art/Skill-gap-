-- Each "-- name:" line starts a query that the web API exposes at /api/<name>

-- name: summary
SELECT COUNT(*) AS employees,
       ROUND(100.0 * AVG(attrition), 1) AS attrition_pct,
       ROUND(AVG(gap_index), 1) AS avg_gap_index,
       SUM(gap_index >= 75) AS priority_employees
FROM employee_gap;

-- name: by_role
SELECT job_role AS grp, COUNT(*) AS n,
       ROUND(100.0 * AVG(attrition), 1) AS attrition_pct,
       ROUND(AVG(training), 2) AS avg_training,
       ROUND(100.0 * AVG(under_trained), 1) AS under_trained_pct,
       ROUND(100.0 * AVG(under_leveled), 1) AS under_leveled_pct,
       ROUND(100.0 * AVG(stalled), 1) AS stalled_pct,
       ROUND(100.0 * AVG(low_involvement), 1) AS low_involvement_pct,
       ROUND(AVG(gap_index), 1) AS gap_index
FROM employee_gap GROUP BY job_role ORDER BY gap_index DESC;

-- name: by_department
SELECT department AS grp, COUNT(*) AS n,
       ROUND(100.0 * AVG(attrition), 1) AS attrition_pct,
       ROUND(AVG(training), 2) AS avg_training,
       ROUND(100.0 * AVG(under_trained), 1) AS under_trained_pct,
       ROUND(100.0 * AVG(under_leveled), 1) AS under_leveled_pct,
       ROUND(100.0 * AVG(stalled), 1) AS stalled_pct,
       ROUND(100.0 * AVG(low_involvement), 1) AS low_involvement_pct,
       ROUND(AVG(gap_index), 1) AS gap_index
FROM employee_gap GROUP BY department ORDER BY gap_index DESC;

-- name: by_experience
SELECT exp_band AS grp, COUNT(*) AS n,
       ROUND(100.0 * AVG(attrition), 1) AS attrition_pct,
       ROUND(AVG(training), 2) AS avg_training,
       ROUND(100.0 * AVG(under_trained), 1) AS under_trained_pct,
       ROUND(100.0 * AVG(under_leveled), 1) AS under_leveled_pct,
       ROUND(100.0 * AVG(stalled), 1) AS stalled_pct,
       ROUND(100.0 * AVG(low_involvement), 1) AS low_involvement_pct,
       ROUND(AVG(gap_index), 1) AS gap_index
FROM employee_gap GROUP BY exp_band ORDER BY gap_index DESC;

-- name: flag_impact
SELECT 'Under-trained' AS indicator,
  ROUND(100.0 * AVG(CASE WHEN under_trained = 1 THEN attrition END), 1) AS attrition_with,
  ROUND(100.0 * AVG(CASE WHEN under_trained = 0 THEN attrition END), 1) AS attrition_without FROM employee_gap
UNION ALL SELECT 'Under-leveled',
  ROUND(100.0 * AVG(CASE WHEN under_leveled = 1 THEN attrition END), 1),
  ROUND(100.0 * AVG(CASE WHEN under_leveled = 0 THEN attrition END), 1) FROM employee_gap
UNION ALL SELECT 'Stalled growth',
  ROUND(100.0 * AVG(CASE WHEN stalled = 1 THEN attrition END), 1),
  ROUND(100.0 * AVG(CASE WHEN stalled = 0 THEN attrition END), 1) FROM employee_gap
UNION ALL SELECT 'Low involvement',
  ROUND(100.0 * AVG(CASE WHEN low_involvement = 1 THEN attrition END), 1),
  ROUND(100.0 * AVG(CASE WHEN low_involvement = 0 THEN attrition END), 1) FROM employee_gap;

-- name: by_indicator_count
SELECT (under_trained + under_leveled + stalled + low_involvement) AS indicators,
       COUNT(*) AS n, ROUND(100.0 * AVG(attrition), 1) AS attrition_pct
FROM employee_gap GROUP BY indicators ORDER BY indicators;

-- name: priority
SELECT employee_number, job_role, department, total_years, training, years_since_promo,
       gap_index, CASE attrition WHEN 1 THEN 'Left' ELSE 'Stayed' END AS status
FROM employee_gap WHERE gap_index >= 75
ORDER BY gap_index DESC, employee_number LIMIT 25;
