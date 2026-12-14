package com.example.tlu_gpms_system.testreport;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Extension xuất file mapping cho báo cáo 5.2 Integration Test.
 *
 * Gắn trên class integration test: {@code @ExtendWith(ItcReportExtension.class)}.
 * Mỗi method test gắn {@link IntegrationTestCase} (case chức năng) hoặc {@link SecurityTestCase} (case 401/403).
 * Sau khi chạy xong class, ghi vào {@code doc/test_report/Integration_Test_Report/<feature>/}
 * ({@code <feature>} là package ngay sau {@code features}, ví dụ {@code score_config}):
 * <ul>
 *   <li>{@code <Sheet>_round<N>.xlsx}: sheet Feature, cột A–P (dán từ A11, bỏ dòng tiêu đề).</li>
 *   <li>{@code <Sheet>_SecurityTest_round<N>.xlsx}: sheet SecurityTest, cột A–J (dán từ A2, bỏ dòng tiêu đề).</li>
 * </ul>
 * Sheet Cover / Test case list và ô B2/B3 của sheet Feature do user điền thủ công.
 * Tham số: {@code -Dutc.round=1..3}, {@code -Dutc.tester=<Tên>}, {@code -Ditc.outDir=<thư mục>} (tùy chọn).
 */
public class ItcReportExtension implements TestWatcher, AfterAllCallback {

    private static final String DEFAULT_OUT_DIR = "doc/test_report/Integration_Test_Report";
    private static final Map<String, List<Row>> RESULTS = new ConcurrentHashMap<>();

    private static final String[] FEATURE_HEADER = {
            "Test Case ID", "Test Case Description", "Test Case Procedure", "Expected Results", "Pre-conditions",
            "Round 1", "Test date", "Tester", "Round 2", "Test date", "Tester", "Round 3", "Test date", "Tester",
            "Defect IDs", "Note"};
    private static final String[] SECURITY_HEADER = {
            "Test Case ID", "Scenario Name", "Role / Session", "Coverage Technique", "Given", "When",
            "Then (Expected: HTTP Status / Visibility)", "Status", "Defect ID", "Notes"};

    @Override
    public void testSuccessful(ExtensionContext context) {
        record(context, Outcome.PASSED, "");
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        record(context, Outcome.FAILED, shortMessage(cause));
    }

    @Override
    public void testAborted(ExtensionContext context, Throwable cause) {
        record(context, Outcome.ABORTED, shortMessage(cause));
    }

    @Override
    public void testDisabled(ExtensionContext context, Optional<String> reason) {
        record(context, Outcome.DISABLED, reason.orElse(""));
    }

    @Override
    public void afterAll(ExtensionContext context) throws Exception {
        Class<?> testClass = context.getRequiredTestClass();
        List<Row> rows = RESULTS.remove(testClass.getName());
        if (rows == null || rows.isEmpty()) return;

        int round = Math.max(1, Math.min(3, parseInt(option("utc.round", "UTC_ROUND", "1"), 1)));
        String tester = option("utc.tester", "UTC_TESTER", "");
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        // Gom file theo feature của test class: <outDir>/<feature>/
        Path outDir = Paths.get(option("itc.outDir", "ITC_OUT_DIR", DEFAULT_OUT_DIR))
                .resolve(ReportXlsx.featureFolder(testClass));

        IntegrationTestFeature feature = testClass.getAnnotation(IntegrationTestFeature.class);
        String sheet = feature != null && !feature.sheet().isBlank() ? feature.sheet().trim() : moduleName(testClass);
        String fileBase = moduleName(testClass);

        List<Row> featureRows = new ArrayList<>();
        List<Row> securityRows = new ArrayList<>();
        for (Row r : rows) (r.security ? securityRows : featureRows).add(r);
        Comparator<Row> byId = Comparator.comparingInt((Row r) -> r.idNumber).thenComparing(r -> r.id);
        featureRows.sort(byId);
        securityRows.sort(byId);

        Map<String, Integer> idCount = new HashMap<>();
        for (Row r : rows) idCount.merge(r.id, 1, Integer::sum);

        // ---- sheet Feature (A–P), dòng nhóm Function chỉ ghi ở cột A
        if (!featureRows.isEmpty()) {
            int passed = 0, failed = 0, pending = 0;
            Map<String, List<Row>> groups = new LinkedHashMap<>();
            for (Row r : featureRows) groups.computeIfAbsent(r.function, k -> new ArrayList<>()).add(r);

            List<String[]> table = new ArrayList<>();
            table.add(FEATURE_HEADER);
            for (Map.Entry<String, List<Row>> g : groups.entrySet()) {
                String[] groupRow = new String[16];
                groupRow[0] = g.getKey();
                table.add(groupRow);
                for (Row r : g.getValue()) {
                    String[] c = new String[16];
                    c[0] = r.id;
                    c[1] = r.col1;
                    c[2] = r.col2;
                    c[3] = r.col3;
                    c[4] = r.col4;
                    int base = 5 + (round - 1) * 3;
                    c[base] = r.outcome.featureLabel;
                    c[base + 1] = date;
                    c[base + 2] = tester;
                    if (round == 1) { c[8] = "Pending"; c[11] = "Pending"; }
                    List<String> notes = new ArrayList<>();
                    if (!r.note.isEmpty()) notes.add(r.note);
                    if (!r.id.startsWith("ITC")) notes.add("[CẢNH BÁO] ID phải bắt đầu bằng ITC");
                    if (idCount.get(r.id) > 1) notes.add("[CẢNH BÁO] Trùng mã test case");
                    c[15] = String.join(" | ", notes);
                    table.add(c);
                    if (r.outcome == Outcome.PASSED) passed++;
                    else if (r.outcome == Outcome.FAILED) failed++;
                    else pending++;
                }
            }
            Path out = outDir.resolve(fileBase + "_round" + round + ".xlsx");
            ReportXlsx.write(out, sheet, table);
            System.out.printf("[ITC-REPORT] %s | round %d | %d Passed, %d Failed, %d Pending | %s%n",
                    sheet, round, passed, failed, pending, out.toAbsolutePath());
        }

        // ---- sheet SecurityTest (A–J): Status là kết quả round hiện tại, round + ngày ghi ở Notes
        if (!securityRows.isEmpty()) {
            int pass = 0, fail = 0, other = 0;
            List<String[]> table = new ArrayList<>();
            table.add(SECURITY_HEADER);
            for (Row r : securityRows) {
                String[] c = new String[10];
                c[0] = r.id;
                c[1] = r.col1;
                c[2] = r.col2;
                c[3] = r.technique;
                c[4] = r.col3;
                c[5] = r.col4;
                c[6] = r.col5;
                c[7] = r.outcome.securityLabel;
                List<String> notes = new ArrayList<>();
                notes.add("Round " + round + " - " + date + (tester.isEmpty() ? "" : " - " + tester));
                if (!r.note.isEmpty()) notes.add(r.note);
                if (!r.id.startsWith("TC-SEC-")) notes.add("[CẢNH BÁO] ID phải bắt đầu bằng TC-SEC-");
                if (idCount.get(r.id) > 1) notes.add("[CẢNH BÁO] Trùng mã test case");
                c[9] = String.join(" | ", notes);
                table.add(c);
                if (r.outcome == Outcome.PASSED) pass++;
                else if (r.outcome == Outcome.FAILED) fail++;
                else other++;
            }
            Path out = outDir.resolve(fileBase + "_SecurityTest_round" + round + ".xlsx");
            ReportXlsx.write(out, "SecurityTest", table);
            System.out.printf("[ITC-REPORT] SecurityTest (%s) | round %d | %d Pass, %d Fail, %d Blocked/Skip | %s%n",
                    sheet, round, pass, fail, other, out.toAbsolutePath());
        }
        // Sheet Cover / Test case list và ô B2/B3 của sheet Feature do user điền thủ công, không xuất file
    }

    // ---------------------------------------------------------------- helpers

    private static void record(ExtensionContext context, Outcome outcome, String note) {
        Method m = context.getRequiredTestMethod();
        RESULTS.computeIfAbsent(context.getRequiredTestClass().getName(),
                        k -> Collections.synchronizedList(new ArrayList<>()))
                .add(new Row(m, outcome, note));
    }

    // Bỏ hậu tố IntegrationTest / Tests / Test để làm tên file
    private static String moduleName(Class<?> testClass) {
        String n = testClass.getSimpleName();
        for (String suffix : new String[]{"IntegrationTest", "Tests", "Test"}) {
            if (n.endsWith(suffix) && n.length() > suffix.length()) return n.substring(0, n.length() - suffix.length());
        }
        return n;
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String option(String prop, String env, String def) {
        String v = System.getProperty(prop);
        if (v == null || v.trim().isEmpty()) v = System.getenv(env);
        return (v == null || v.trim().isEmpty()) ? def : v.trim();
    }

    private static String shortMessage(Throwable t) {
        String msg = t.getMessage() == null ? "" : t.getMessage().trim();
        int nl = msg.indexOf('\n');
        if (nl >= 0) msg = msg.substring(0, nl);
        String s = t.getClass().getSimpleName() + (msg.isEmpty() ? "" : ": " + msg);
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    // Kết quả chạy test, nhãn theo danh sách hợp lệ của từng sheet trong template
    private enum Outcome {
        PASSED("Passed", "Pass"),
        FAILED("Failed", "Fail"),
        ABORTED("Pending", "Blocked"),
        DISABLED("Pending", "Skip");

        final String featureLabel;
        final String securityLabel;

        Outcome(String featureLabel, String securityLabel) {
            this.featureLabel = featureLabel;
            this.securityLabel = securityLabel;
        }
    }

    /**
     * Một kết quả test.
     * Feature: col1–col4 = Description, Procedure, Expected, Pre-conditions.
     * Security: col1–col5 = Scenario, Role/Session, Given, When, Then.
     */
    private static final class Row {
        final String id, function, col1, col2, col3, col4, col5, technique, note;
        final boolean security;
        final Outcome outcome;
        final int idNumber;

        Row(Method m, Outcome outcome, String note) {
            this.outcome = outcome;
            IntegrationTestCase itc = m.getAnnotation(IntegrationTestCase.class);
            SecurityTestCase sec = m.getAnnotation(SecurityTestCase.class);
            List<String> warnings = new ArrayList<>();
            if (itc != null && sec != null) warnings.add("[CẢNH BÁO] Gắn cả hai annotation, chỉ lấy @SecurityTestCase");
            if (sec != null) {
                security = true;
                id = sec.id().trim();
                function = "";
                col1 = sec.scenario();
                col2 = sec.roleSession();
                col3 = sec.given();
                col4 = sec.when();
                col5 = sec.then();
                technique = sec.technique().label();
            } else if (itc != null) {
                security = false;
                id = itc.id().trim();
                function = itc.function().trim();
                col1 = itc.description();
                col2 = itc.procedure();
                col3 = itc.expected();
                col4 = itc.precondition();
                col5 = "";
                technique = "";
            } else {
                security = false;
                id = "?" + m.getName();
                function = "(chưa gắn annotation)";
                col1 = col2 = col3 = col4 = col5 = technique = "";
                warnings.add("[CẢNH BÁO] Test chưa gắn @IntegrationTestCase / @SecurityTestCase");
            }
            if (!note.isEmpty()) warnings.add(note);
            this.note = String.join(" | ", warnings);
            String digits = id.replaceAll("\\D", "");
            this.idNumber = digits.isEmpty() ? Integer.MAX_VALUE
                    : (int) Math.min(Integer.MAX_VALUE, Long.parseLong(digits.length() > 9 ? digits.substring(0, 9) : digits));
        }
    }
}
