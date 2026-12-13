import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/**
 * Skill Gap Analysis on the IBM HR Employee Attrition dataset (no external libraries).
 *
 * Run:   javac SkillGapHR.java && java SkillGapHR WA_Fn-UseC_-HR-Employee-Attrition.csv
 *   or:  java SkillGapHR.java WA_Fn-UseC_-HR-Employee-Attrition.csv      (Java 11+)
 *
 * NOTE: this dataset has no explicit "skills" column, so the skill gap is measured with
 * four proxy indicators built from existing columns (thresholds are constants below):
 *
 *   1. UNDER-TRAINED   : TrainingTimesLastYear < TRAINING_BENCHMARK
 *   2. UNDER-LEVELED   : JobLevel below the median level of peers with similar total experience
 *   3. STALLED GROWTH  : YearsSinceLastPromotion >= STALL_YEARS
 *   4. LOW INVOLVEMENT : JobInvolvement <= 2 (not fully applying their capability)
 *
 * Skill Gap Index (0-100) = share of the four indicators an employee (or group) triggers.
 */
public class SkillGapHR {

    // ---------- Tunable thresholds ----------
    static final int TRAINING_BENCHMARK = 3;
    static final int STALL_YEARS = 4;
    static final int LOW_INVOLVEMENT_MAX = 2;

    static class Emp {
        int id, age, level, involvement, training, totalYears, sincePromo, income, edu, perf;
        boolean attrition;
        String dept, role, overtime;
        boolean underTrained, underLeveled, stalled, lowInvolvement;

        int flags() {
            return (underTrained ? 1 : 0) + (underLeveled ? 1 : 0)
                 + (stalled ? 1 : 0) + (lowInvolvement ? 1 : 0);
        }
        double gapIndex() { return flags() * 25.0; }
    }

    // ---------- Loading ----------
    static List<Emp> load(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file);
        String header = lines.get(0).replace("\uFEFF", "");
        String[] cols = header.split(",");
        Map<String, Integer> ix = new HashMap<>();
        for (int i = 0; i < cols.length; i++) ix.put(cols[i].trim(), i);

        List<Emp> out = new ArrayList<>();
        for (int r = 1; r < lines.size(); r++) {
            String line = lines.get(r);
            if (line.isBlank()) continue;
            String[] v = line.split(",", -1);
            Emp e = new Emp();
            e.id = num(v, ix, "EmployeeNumber");
            e.age = num(v, ix, "Age");
            e.level = num(v, ix, "JobLevel");
            e.involvement = num(v, ix, "JobInvolvement");
            e.training = num(v, ix, "TrainingTimesLastYear");
            e.totalYears = num(v, ix, "TotalWorkingYears");
            e.sincePromo = num(v, ix, "YearsSinceLastPromotion");
            e.income = num(v, ix, "MonthlyIncome");
            e.edu = num(v, ix, "Education");
            e.perf = num(v, ix, "PerformanceRating");
            e.attrition = v[ix.get("Attrition")].trim().equalsIgnoreCase("Yes");
            e.dept = v[ix.get("Department")].trim();
            e.role = v[ix.get("JobRole")].trim();
            e.overtime = v[ix.get("OverTime")].trim();
            out.add(e);
        }
        return out;
    }

    static int num(String[] v, Map<String, Integer> ix, String col) {
        return Integer.parseInt(v[ix.get(col)].trim());
    }

    // ---------- Skill gap flags ----------
    static String expBracket(int years) {
        if (years < 5) return "0-4 yrs";
        if (years < 10) return "5-9 yrs";
        if (years < 20) return "10-19 yrs";
        return "20+ yrs";
    }

    static double median(List<Integer> xs) {
        List<Integer> s = new ArrayList<>(xs);
        Collections.sort(s);
        int n = s.size();
        return n % 2 == 1 ? s.get(n / 2) : (s.get(n / 2 - 1) + s.get(n / 2)) / 2.0;
    }

    static void computeFlags(List<Emp> emps) {
        Map<String, List<Integer>> levelsByExp = new HashMap<>();
        for (Emp e : emps)
            levelsByExp.computeIfAbsent(expBracket(e.totalYears), k -> new ArrayList<>()).add(e.level);
        Map<String, Double> medianLevel = new HashMap<>();
        levelsByExp.forEach((k, v) -> medianLevel.put(k, median(v)));

        for (Emp e : emps) {
            e.underTrained = e.training < TRAINING_BENCHMARK;
            e.underLeveled = e.level < medianLevel.get(expBracket(e.totalYears));
            e.stalled = e.sincePromo >= STALL_YEARS;
            e.lowInvolvement = e.involvement <= LOW_INVOLVEMENT_MAX;
        }
    }

    // ---------- Group statistics ----------
    record Stats(String name, int n, double attr, double avgTrain, double pctUnderTrained,
                 double pctUnderLeveled, double pctStalled, double pctLowInv, double gapIndex) {}

    static double pct(List<Emp> g, Predicate<Emp> p) {
        return g.isEmpty() ? 0 : 100.0 * g.stream().filter(p).count() / g.size();
    }

    static Stats stats(String name, List<Emp> g) {
        return new Stats(name, g.size(),
                pct(g, e -> e.attrition),
                g.stream().mapToInt(e -> e.training).average().orElse(0),
                pct(g, e -> e.underTrained),
                pct(g, e -> e.underLeveled),
                pct(g, e -> e.stalled),
                pct(g, e -> e.lowInvolvement),
                g.stream().mapToDouble(Emp::gapIndex).average().orElse(0));
    }

    static List<Stats> groupStats(List<Emp> emps, Function<Emp, String> key) {
        return emps.stream().collect(Collectors.groupingBy(key)).entrySet().stream()
                .map(en -> stats(en.getKey(), en.getValue()))
                .sorted(Comparator.comparingDouble(Stats::gapIndex).reversed())
                .collect(Collectors.toList());
    }

    // ---------- Printing ----------
    static void printGroupTable(String title, String label, List<Stats> rows) {
        System.out.println("\n=== " + title + " ===");
        System.out.printf("%-27s %5s %7s %9s %9s %9s %9s %9s %8s%n",
                label, "N", "Attr%", "AvgTrain", "UnderTr%", "UnderLv%", "Stall%", "LowInv%", "GapIdx");
        System.out.println("-".repeat(100));
        for (Stats s : rows)
            System.out.printf("%-27s %5d %7.1f %9.2f %9.1f %9.1f %9.1f %9.1f %8.1f%n",
                    s.name(), s.n(), s.attr(), s.avgTrain(), s.pctUnderTrained(),
                    s.pctUnderLeveled(), s.pctStalled(), s.pctLowInv(), s.gapIndex());
    }

    static void printFlagImpact(List<Emp> emps) {
        System.out.println("\n=== DOES EACH SKILL-GAP INDICATOR RELATE TO ATTRITION? ===");
        System.out.printf("%-20s %12s %12s %8s%n", "Indicator", "Attr% (has)", "Attr% (not)", "Lift");
        System.out.println("-".repeat(56));
        Object[][] flags = {
            {"Under-trained", (Predicate<Emp>) e -> e.underTrained},
            {"Under-leveled", (Predicate<Emp>) e -> e.underLeveled},
            {"Stalled growth", (Predicate<Emp>) e -> e.stalled},
            {"Low involvement", (Predicate<Emp>) e -> e.lowInvolvement},
        };
        for (Object[] f : flags) {
            @SuppressWarnings("unchecked")
            Predicate<Emp> p = (Predicate<Emp>) f[1];
            List<Emp> has = emps.stream().filter(p).collect(Collectors.toList());
            List<Emp> not = emps.stream().filter(p.negate()).collect(Collectors.toList());
            double a = pct(has, e -> e.attrition), b = pct(not, e -> e.attrition);
            System.out.printf("%-20s %12.1f %12.1f %7.2fx%n", f[0], a, b, b == 0 ? 0 : a / b);
        }

        System.out.println("\n=== ATTRITION BY NUMBER OF GAP INDICATORS TRIGGERED ===");
        System.out.printf("%-12s %6s %8s%n", "Indicators", "N", "Attr%");
        System.out.println("-".repeat(28));
        for (int k = 0; k <= 4; k++) {
            final int kk = k;
            List<Emp> g = emps.stream().filter(e -> e.flags() == kk).collect(Collectors.toList());
            if (!g.isEmpty())
                System.out.printf("%-12d %6d %8.1f%n", k, g.size(), pct(g, e -> e.attrition));
        }
    }

    static void printCorrelation(List<Emp> emps) {
        double[] gap = emps.stream().mapToDouble(Emp::gapIndex).toArray();
        double[] att = emps.stream().mapToDouble(e -> e.attrition ? 1 : 0).toArray();
        System.out.printf("%nCorrelation (Skill Gap Index vs Attrition): %.3f%n", pearson(gap, att));
    }

    static double pearson(double[] x, double[] y) {
        int n = x.length;
        double mx = Arrays.stream(x).average().orElse(0), my = Arrays.stream(y).average().orElse(0);
        double sxy = 0, sxx = 0, syy = 0;
        for (int i = 0; i < n; i++) {
            sxy += (x[i] - mx) * (y[i] - my);
            sxx += (x[i] - mx) * (x[i] - mx);
            syy += (y[i] - my) * (y[i] - my);
        }
        return sxx == 0 || syy == 0 ? 0 : sxy / Math.sqrt(sxx * syy);
    }

    // ---------- CSV export ----------
    static void writeEmployeeCsv(String path, List<Emp> emps) throws IOException {
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(Path.of(path)))) {
            w.println("EmployeeNumber,Department,JobRole,Attrition,UnderTrained,UnderLeveled,StalledGrowth,LowInvolvement,SkillGapIndex");
            for (Emp e : emps)
                w.printf(Locale.US, "%d,%s,%s,%s,%d,%d,%d,%d,%.0f%n", e.id, e.dept, e.role,
                        e.attrition ? "Yes" : "No", e.underTrained ? 1 : 0, e.underLeveled ? 1 : 0,
                        e.stalled ? 1 : 0, e.lowInvolvement ? 1 : 0, e.gapIndex());
        }
    }

    static void writeGroupCsv(String path, List<Stats> rows) throws IOException {
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(Path.of(path)))) {
            w.println("group,employees,attrition_pct,avg_training,under_trained_pct,under_leveled_pct,stalled_pct,low_involvement_pct,skill_gap_index");
            for (Stats s : rows)
                w.printf(Locale.US, "%s,%d,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f%n", s.name(), s.n(),
                        s.attr(), s.avgTrain(), s.pctUnderTrained(), s.pctUnderLeveled(),
                        s.pctStalled(), s.pctLowInv(), s.gapIndex());
        }
    }

    // ---------- Main ----------
    public static void main(String[] args) throws IOException {
        Path file = Path.of(args.length > 0 ? args[0] : "WA_Fn-UseC_-HR-Employee-Attrition.csv");
        if (!Files.exists(file)) {
            System.err.println("File not found: " + file + "\nUsage: java SkillGapHR <path-to-csv>");
            System.exit(1);
        }

        List<Emp> emps = load(file);
        computeFlags(emps);

        System.out.println("SKILL GAP ANALYSIS - IBM HR Employee Attrition dataset");
        System.out.printf("Employees: %d | Overall attrition: %.1f%% | Avg Skill Gap Index: %.1f / 100%n",
                emps.size(), pct(emps, e -> e.attrition),
                emps.stream().mapToDouble(Emp::gapIndex).average().orElse(0));
        System.out.printf("Thresholds: training < %d/yr, stalled >= %d yrs since promotion, involvement <= %d%n",
                TRAINING_BENCHMARK, STALL_YEARS, LOW_INVOLVEMENT_MAX);

        List<Stats> byRole = groupStats(emps, e -> e.role);
        List<Stats> byDept = groupStats(emps, e -> e.dept);
        List<Stats> byExp = groupStats(emps, e -> expBracket(e.totalYears));
        List<Stats> byLevel = groupStats(emps, e -> "Level " + e.level);

        printGroupTable("SKILL GAP BY JOB ROLE (highest gap first)", "Job Role", byRole);
        printGroupTable("SKILL GAP BY DEPARTMENT", "Department", byDept);
        printGroupTable("SKILL GAP BY EXPERIENCE", "Experience", byExp);
        printGroupTable("SKILL GAP BY JOB LEVEL", "Job Level", byLevel);

        printFlagImpact(emps);
        printCorrelation(emps);

        // Upskilling priority: employees with 3+ indicators
        List<Emp> critical = emps.stream().filter(e -> e.flags() >= 3).collect(Collectors.toList());
        System.out.println("\n=== UPSKILLING PRIORITY (employees with 3+ indicators) ===");
        System.out.printf("%d employees (%.1f%% of workforce), attrition rate %.1f%% vs %.1f%% overall%n",
                critical.size(), 100.0 * critical.size() / emps.size(),
                pct(critical, e -> e.attrition), pct(emps, e -> e.attrition));
        Map<String, Long> byRoleCritical = critical.stream()
                .collect(Collectors.groupingBy(e -> e.role, Collectors.counting()));
        System.out.println("Roles with most priority employees:");
        byRoleCritical.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(5)
                .forEach(en -> System.out.printf("  %-27s %d%n", en.getKey(), en.getValue()));

        // Recommendations
        System.out.println("\n=== RECOMMENDATIONS ===");
        System.out.println("1. Focus training budgets on: " + byRole.stream().limit(3)
                .map(Stats::name).collect(Collectors.joining(", ")));
        Stats worstDept = byDept.get(0);
        System.out.printf("2. Department with the widest gap: %s (index %.1f)%n", worstDept.name(), worstDept.gapIndex());
        Stats lowestTrain = byRole.stream().min(Comparator.comparingDouble(Stats::avgTrain)).get();
        System.out.printf("3. Least-trained role: %s (%.2f sessions/yr on average)%n", lowestTrain.name(), lowestTrain.avgTrain());
        System.out.println("4. Review growth paths for long-stalled employees before they leave.");

        writeEmployeeCsv("employee_skill_gap.csv", emps);
        writeGroupCsv("role_skill_gap.csv", byRole);
        writeGroupCsv("department_skill_gap.csv", byDept);
        System.out.println("\nSaved: employee_skill_gap.csv, role_skill_gap.csv, department_skill_gap.csv");
    }
}
