package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Integration test (MockMvc) chức năng Xem điểm tổng hội đồng của Chủ tịch / Thư ký
 * (/lecturer/defense/councils/{hội đồng}?tab=summary).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/XemDiemTongHoiDong.lecturer.spec.ts
 * (ITC423–ITC429, ITC431, ITC432, TC-SEC-127–TC-SEC-131). ITC430, ITC433–ITC444, TC-SEC-132, TC-SEC-133 CHỈ chạy ở đây:
 * .env.e2e chưa có tài khoản Chủ tịch / Ủy viên của hội đồng nào, bảng điểm từng sinh viên chưa được gắn vào màn hình,
 * và các trạng thái điểm khác cần ghi phiếu chấm không có API xóa. MockMvc tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "View Council Total Scores",
        sheet = "XemDiemTongHoiDong",
        requirement = "The Council Chairperson and the Council Secretary view every individual score, the council average, the final score and "
                + "the result of each student of their defense council",
        description = "Council detail screen, \"Tổng hợp\" tab (/lecturer/defense/councils)",
        precondition = "\"HD KTPM 01\" is published; \"SV1 Test Đạt\" (99B14001) and \"SV2 Test Trượt\" (99B14002) have completed the defense; "
                + "\"SV3 Test Mới\" (99B14003) is scheduled and has not been graded by the council")
class XemDiemTongHoiDongIntegrationTest {

    private static final String FN_VIEW = "View Council Total Scores";
    private static final String FN_EXPORT = "Export Council Score Sheet";
    private static final String FN_BOARD = "View Student Score Board";

    private static final String CHAIR = "Lê Hoàng Nam";
    private static final String SECRETARY = "Nguyễn Kỹ thuật phần mềm";
    private static final String KHOA = "Lê Văn Khoa";
    private static final String YEN = "Hoàng Thị Yến";
    private static final String THAO = "Lý Thị Thanh Thảo";
    private static final String PASS_CODE = "99B14001";
    private static final String FAIL_CODE = "99B14002";
    private static final String NEW_CODE = "99B14003";
    private static final String UNKNOWN_ID = "00000000-0000-7000-8000-000000000000";
    private static final String FORBIDDEN_SCORE = "Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này";

    private static final String LOGIN_SEC = "1. Log in as the Council Secretary.\n";
    private static final String LOGIN_CHAIR = "1. Log in as the Council Chairperson.\n";
    private static final String OPEN_SUMMARY = "2. Open council \"HD KTPM 01\" and select the \"Tổng hợp\" tab.\n";
    private static final String API_OK = "1. The API GET /defense-council/{id of \"HD KTPM 01\"}/defense-score returns HTTP 200 with code = 1000";
    private static final String READ_NEW = "3. Read the row of \"SV3 Test Mới\" (99B14003).";

    private static final String COUNCIL_STATE = "council \"HD KTPM 01\" (code \"KTPM202601\"), which is published; its Chairperson is \"Lê Hoàng Nam\", "
            + "its Secretary is \"Nguyễn Kỹ thuật phần mềm\" and its members are \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\".";
    private static final String PRE_COUNCIL = "1. The logged-in lecturer is the Secretary of " + COUNCIL_STATE;
    private static final String PRE_CHAIR = "1. The logged-in lecturer is the Chairperson of " + COUNCIL_STATE;
    private static final String PASS_STATE = "\n2. The defense of student \"SV1 Test Đạt\" (99B14001) is completed; submitted scores: supervisor 8.0; examiners "
            + "\"Hoàng Thị Yến\" 7.0 and \"Lê Văn Khoa\" 5.6; council \"Lê Hoàng Nam\" 8.0, \"Nguyễn Kỹ thuật phần mềm\" 8.0, "
            + "\"Lê Văn Khoa\" 9.0, \"Hoàng Thị Yến\" 8.0, \"Lý Thị Thanh Thảo\" 6.0.";
    private static final String PRE_PASS = PRE_COUNCIL + PASS_STATE;
    private static final String PRE_FAIL = PRE_COUNCIL + "\n2. The defense of student \"SV2 Test Trượt\" (99B14002) is completed; submitted scores: "
            + "supervisor 6.0; examiners \"Hoàng Thị Yến\" 6.0 and \"Lê Văn Khoa\" 5.0; council \"Lý Thị Thanh Thảo\" 6.0, the other four members 5.0.";
    private static final String PRE_NEW = PRE_COUNCIL + "\n2. Student \"SV3 Test Mới\" (99B14003) is scheduled for defense; both examiner sheets are "
            + "submitted with 7.5; the supervisor sheet is a draft; no council member has graded; no defense minutes exist.";
    private static final String NEW_SCHEDULED = "\n2. Student \"SV3 Test Mới\" (99B14003) is scheduled for defense; ";
    private static final String NOTHING_STORED = "The official scores of the student in the database are not changed by viewing.";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie secretary;
    private String councilId;

    @BeforeEach
    void setUp() throws Exception {
        secretary = cookieOfMember(SECRETARY);
        for (JsonNode c : body(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn()).path("data")) {
            if ("HD KTPM 01".equals(c.path("name").asText())) councilId = c.path("councilPublicId").asText();
        }
        assertThat(councilId).isNotBlank();
        assertThat(sheets(PASS_CODE, "COUNCIL")).as("Tiền điều kiện: 99B14001 đủ 5 phiếu Hội đồng").hasSize(5);
        assertThat(sheets(FAIL_CODE, "COUNCIL")).as("Tiền điều kiện: 99B14002 đủ 5 phiếu Hội đồng").hasSize(5);
        assertThat(sheets(NEW_CODE, "COUNCIL")).as("Tiền điều kiện: 99B14003 chưa có phiếu Hội đồng").isEmpty();
    }

    // ================================================================ Xem bảng tổng hợp

    @Test
    @IntegrationTestCase(id = "ITC423", function = FN_VIEW,
            description = "Verify that the Council Secretary sees only the students who passed the review, in defense order, on the score summary",
            procedure = LOGIN_SEC + "2. Open the \"Hội đồng\" list, click \"Vào chi tiết\" on council \"KTPM202601\".\n3. Select the \"Tổng hợp\" tab.",
            expected = API_OK + ".\n"
                    + "2. The response contains exactly 3 students in the order \"99B14001\", \"99B14002\", \"99B14003\"; students \"2251190001\" to "
                    + "\"2251190004\" who have not passed the review are not listed.\n"
                    + "3. The database has the same 3 students of the council at the review-passed stage or later, in the same defense order.",
            precondition = PRE_COUNCIL + "\n2. The council has 7 students: 3 passed the review and 4 have not passed it yet.")
    void ITC423_listOnlyReviewPassed() throws Exception {
        JsonNode data = scores(secretary);
        List<String> codes = new ArrayList<>();
        data.forEach(x -> codes.add(x.path("studentCode").asText()));
        assertThat(codes).containsExactly(PASS_CODE, FAIL_CODE, NEW_CODE);
        assertThat(jdbcTemplate.queryForList("SELECT s.student_code FROM defense_assignment d JOIN defense_council dc ON dc.id = d.council_id "
                + "JOIN thesis_topic tt ON tt.id = d.thesis_topic_id JOIN student s ON s.id = tt.student_id WHERE dc.code = 'KTPM202601' "
                + "AND tt.current_stage IN ('STAGE_5_REVIEW_PASSED', 'STAGE_6_DEFENSE_COMPLETED') ORDER BY d.slot_order", String.class))
                .isEqualTo(codes);
    }

    @Test
    @IntegrationTestCase(id = "ITC424", function = FN_VIEW,
            description = "Verify that the Council Secretary sees every individual score, the council average, the final score and the result of a student who passed the defense",
            procedure = LOGIN_SEC + OPEN_SUMMARY + "3. Read the row of \"SV1 Test Đạt\" (99B14001).",
            expected = API_OK + "; 5 council sheets are submitted, the council score is 7.8, the final score is 7.5, the result is PASSED and no score is hidden.\n"
                    + "2. The supervisor score is 8.0, the examiner scores are 7.0 and 5.6; the council scores are, in the order Chairperson, Secretary, members, "
                    + "\"Lê Hoàng Nam\" 8.0, \"Nguyễn Kỹ thuật phần mềm\" 8.0, and \"Lê Văn Khoa\" 9.0, \"Hoàng Thị Yến\" 8.0, \"Lý Thị Thanh Thảo\" 6.0.\n"
                    + "3. The defense is COMPLETED, the minutes are FINALIZED and the post-defense revision is REQUIRED.\n"
                    + "4. The individual scores equal the submitted sheets stored in the database.",
            precondition = PRE_PASS)
    void ITC424_passedStudent() throws Exception {
        JsonNode item = item(scores(secretary), PASS_CODE);
        JsonNode b = item.path("board");
        assertTotals(b, 5, 7.8, 7.5, "PASSED");
        assertThat(b.path("scoreHidden").asBoolean()).isFalse();
        assertThat(b.path("advisor").path("score").asDouble()).isEqualTo(8.0);
        assertThat(examinerScores(b)).containsExactly(7.0, 5.6);
        assertThat(councilScores(b)).isEqualTo(Map.of(CHAIR, 8.0, SECRETARY, 8.0, KHOA, 9.0, YEN, 8.0, THAO, 6.0));
        assertThat(b.path("council").get(0).path("role").asText()).isEqualTo("CHAIRPERSON");
        assertThat(b.path("council").get(1).path("role").asText()).isEqualTo("SECRETARY");
        assertThat(b.path("defenseStatus").asText()).isEqualTo("COMPLETED");
        assertThat(item.path("minutesStatus").asText()).isEqualTo("FINALIZED");
        assertThat(item.path("revisionStatus").asText()).isEqualTo("REQUIRED");
        assertThat(sheets(PASS_CODE, "COUNCIL")).isEqualTo(councilScores(b));
        assertThat(sheets(PASS_CODE, "EXAMINER")).isEqualTo(Map.of(YEN, 7.0, KHOA, 5.6));
        assertThat(sheets(PASS_CODE, "ADVISOR")).isEqualTo(Map.of(SECRETARY, 8.0));
    }

    @Test
    @IntegrationTestCase(id = "ITC425", function = FN_VIEW,
            description = "Verify that the Council Secretary sees the final score and the failed result of a student who failed the defense",
            procedure = LOGIN_SEC + OPEN_SUMMARY + "3. Read the row of \"SV2 Test Trượt\" (99B14002).",
            expected = API_OK + "; the council score is 5.2, the final score is 5.4 and the result is FAILED.\n"
                    + "2. The supervisor score is 6.0, the examiner scores are 6.0 and 5.0, the council score of \"Lý Thị Thanh Thảo\" is 6.0 and of the other four members 5.0.\n"
                    + "3. No post-defense revision is required.\n"
                    + "4. The individual scores equal the submitted sheets stored in the database.",
            precondition = PRE_FAIL)
    void ITC425_failedStudent() throws Exception {
        JsonNode item = item(scores(secretary), FAIL_CODE);
        JsonNode b = item.path("board");
        assertTotals(b, 5, 5.2, 5.4, "FAILED");
        assertThat(b.path("advisor").path("score").asDouble()).isEqualTo(6.0);
        assertThat(examinerScores(b)).containsExactly(6.0, 5.0);
        assertThat(councilScores(b)).isEqualTo(Map.of(CHAIR, 5.0, SECRETARY, 5.0, KHOA, 5.0, YEN, 5.0, THAO, 6.0));
        assertThat(item.path("revisionRequired").asBoolean()).isFalse();
        assertThat(isEmpty(item.path("revisionStatus"))).isTrue();
        assertThat(sheets(FAIL_CODE, "COUNCIL")).isEqualTo(councilScores(b));
        assertThat(sheets(FAIL_CODE, "EXAMINER")).isEqualTo(Map.of(YEN, 6.0, KHOA, 5.0));
        assertThat(sheets(FAIL_CODE, "ADVISOR")).isEqualTo(Map.of(SECRETARY, 6.0));
    }

    @Test
    @IntegrationTestCase(id = "ITC426", function = FN_VIEW,
            description = "Verify that no council average or final score is displayed for a student whose council has not graded yet",
            procedure = LOGIN_SEC + OPEN_SUMMARY + READ_NEW,
            expected = API_OK + "; 0 council sheets are submitted, the council score and the final score are empty and the result is PENDING.\n"
                    + "2. The supervisor sheet is DRAFT and carries no score, the examiner scores are 7.5 and 7.5, all 5 council members are NOT_STARTED without score.\n"
                    + "3. No defense minutes and no post-defense revision are returned.\n"
                    + "4. The database has no council sheet for the student.",
            precondition = PRE_NEW)
    void ITC426_pendingStudent() throws Exception {
        JsonNode item = item(scores(secretary), NEW_CODE);
        JsonNode b = item.path("board");
        assertTotals(b, 0, null, null, "PENDING");
        assertThat(b.path("advisor").path("status").asText()).isEqualTo("DRAFT");
        assertThat(isEmpty(b.path("advisor").path("score"))).isTrue();
        assertThat(examinerScores(b)).containsExactly(7.5, 7.5);
        assertThat(b.path("council")).hasSize(5);
        for (JsonNode e : b.path("council")) {
            assertThat(e.path("status").asText()).isEqualTo("NOT_STARTED");
            assertThat(isEmpty(e.path("score"))).isTrue();
        }
        assertThat(isEmpty(item.path("minutesStatus"))).isTrue();
        assertThat(isEmpty(item.path("revisionStatus"))).isTrue();
        assertThat(sheets(NEW_CODE, "COUNCIL")).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC427", function = FN_VIEW,
            description = "Verify that scores deviating by 1.5 or more are marked with a warning on the score summary",
            procedure = LOGIN_SEC + OPEN_SUMMARY + "3. Read the scores in the row of \"SV1 Test Đạt\" (99B14001).",
            expected = API_OK + " and flags exactly 2 deviated scores of the student.\n"
                    + "2. The council score 6.0 of \"Lý Thị Thanh Thảo\" is flagged with deviation 1.80 (step COUNCIL).\n"
                    + "3. The examiner score 5.6 of \"Lê Văn Khoa\" is flagged with deviation 2.20 (step EXAMINER).\n"
                    + "4. The supervisor score 8.0 is not flagged and has deviation 0.63.",
            precondition = PRE_PASS)
    void ITC427_deviationWarning() throws Exception {
        JsonNode b = item(scores(secretary), PASS_CODE).path("board");
        assertThat(b.path("hasDeviation").asBoolean()).isTrue();
        List<JsonNode> flagged = flagged(b);
        assertThat(flagged).hasSize(2);
        assertEntry(flagged.get(0), KHOA, 5.6, 2.20, "EXAMINER");
        assertEntry(flagged.get(1), THAO, 6.0, 1.80, "COUNCIL");
        assertThat(b.path("advisor").path("deviated").asBoolean()).isFalse();
        assertThat(b.path("advisor").path("deviation").asDouble()).isEqualTo(0.63);
    }

    @Test
    @IntegrationTestCase(id = "ITC428", function = FN_VIEW,
            description = "Verify that deviated scores are only warnings and are still included in the averages",
            procedure = LOGIN_SEC + OPEN_SUMMARY + "3. Read the row of \"SV1 Test Đạt\" (99B14001).",
            expected = API_OK + "; the student has deviated scores.\n"
                    + "2. The council score 7.8 equals the average of all 5 council scores and the final score 7.5 equals the average of all 8 individual scores "
                    + "stored in the database, including the deviated scores 6.0 and 5.6.",
            precondition = PRE_PASS)
    void ITC428_deviatedScoresStillCounted() throws Exception {
        JsonNode b = item(scores(secretary), PASS_CODE).path("board");
        assertThat(b.path("hasDeviation").asBoolean()).isTrue();
        List<Double> council = new ArrayList<>(sheets(PASS_CODE, "COUNCIL").values());
        List<Double> all = new ArrayList<>(council);
        all.addAll(sheets(PASS_CODE, "EXAMINER").values());
        all.addAll(sheets(PASS_CODE, "ADVISOR").values());
        assertThat(all).hasSize(8).contains(5.6, 6.0);
        assertThat(b.path("councilScore").asDouble()).isEqualTo(7.8).isEqualTo(round1(council));
        assertThat(b.path("finalScore").asDouble()).isEqualTo(7.5).isEqualTo(round1(all));
    }

    @Test
    @IntegrationTestCase(id = "ITC429", function = FN_VIEW,
            description = "Verify that the scores displayed for students with a completed defense equal the official result stored by the system",
            procedure = LOGIN_SEC + OPEN_SUMMARY + "3. Read \"Điểm TB HĐ\" and \"Điểm tổng kết\" of \"SV1 Test Đạt\" (99B14001) and \"SV2 Test Trượt\" (99B14002).",
            expected = API_OK + ".\n"
                    + "2. For both students, the returned council score and final score equal the official council score and final score stored in the database.",
            precondition = PRE_COUNCIL + "\n2. The defenses of \"SV1 Test Đạt\" (99B14001) and \"SV2 Test Trượt\" (99B14002) are completed, so their scores are locked.")
    void ITC429_equalsOfficialResult() throws Exception {
        JsonNode data = scores(secretary);
        Map<String, List<String>> shown = new LinkedHashMap<>();
        Map<String, List<String>> official = new LinkedHashMap<>();
        for (String code : List.of(PASS_CODE, FAIL_CODE)) {
            JsonNode b = item(data, code).path("board");
            shown.put(code, List.of(b.path("councilScore").asText(), b.path("finalScore").asText()));
            official.put(code, officialScores(code));
        }
        assertThat(shown).as("council score / final score displayed vs official result").isEqualTo(official);
    }

    @Test
    @IntegrationTestCase(id = "ITC430", function = FN_VIEW,
            description = "Verify that the Council Chairperson sees an empty score summary when the council has no student who passed the review",
            procedure = LOGIN_CHAIR + "2. Open council \"HD KTPM 02\" and select the \"Tổng hợp\" tab.",
            expected = "1. The API GET /defense-council/{id of \"HD KTPM 02\"}/defense-score returns HTTP 200 with code = 1000 and an empty list.\n"
                    + "2. The database has no student assigned to the council.",
            precondition = "1. The lecturer \"Lê Hoàng Nam\" is the Chairperson of council \"HD KTPM 02\" (code \"KTPM202602\").\n2. The council has no assigned student.")
    void ITC430_chairEmptyCouncil() throws Exception {
        assertThat(jdbcTemplate.update("INSERT INTO defense_council_member (public_id, assigned_at, role, council_id, teacher_id) "
                + "SELECT UNHEX(REPLACE(UUID(), '-', '')), NOW(6), 'CHAIRPERSON', dc.id, t.id FROM defense_council dc, teacher t JOIN account a ON a.id = t.account_id "
                + "WHERE dc.code = 'KTPM202602' AND t.id = ?", teacherId(CHAIR))).isEqualTo(1);
        String id = uuid(jdbcTemplate.queryForObject("SELECT HEX(public_id) FROM defense_council WHERE code = 'KTPM202602'", String.class));
        JsonNode data = expect(request("/defense-council/" + id + "/defense-score", cookieOfMember(CHAIR)), 200, 1000).path("data");
        assertThat(data.isArray()).isTrue();
        assertThat(data).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_assignment d JOIN defense_council dc ON dc.id = d.council_id "
                + "WHERE dc.code = 'KTPM202602'", Integer.class)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC431", function = FN_VIEW,
            description = "Verify that no score is returned when the Council Secretary opens the score summary of a council that does not exist",
            procedure = LOGIN_SEC + "2. Open the score summary URL of a council id that does not exist.",
            expected = "1. The API GET /defense-council/{unknown id}/defense-score returns HTTP 404 with code = 3101.\n"
                    + "2. The response message is \"Không tìm thấy Hội đồng bảo vệ\" and no score data is returned.\n"
                    + "3. The database has no council with that id.",
            precondition = "1. The Council Secretary has an active account.\n2. The council id does not exist in the system.")
    void ITC431_unknownCouncil() throws Exception {
        JsonNode res = expect(request("/defense-council/" + UNKNOWN_ID + "/defense-score", secretary), 404, 3101);
        assertThat(res.path("message").asText()).isEqualTo("Không tìm thấy Hội đồng bảo vệ");
        assertThat(isEmpty(res.path("data"))).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_council WHERE public_id = UNHEX(?)", Integer.class,
                UNKNOWN_ID.replace("-", ""))).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC435", function = FN_VIEW,
            description = "Verify that the Council Chairperson sees all scores of all students of the council",
            procedure = LOGIN_CHAIR + OPEN_SUMMARY + "3. Read the rows of the 3 students.",
            expected = API_OK + " and 3 students \"99B14001\", \"99B14002\", \"99B14003\"; no score is hidden for any student.\n"
                    + "2. \"SV1 Test Đạt\": council score 7.8, final score 7.5, PASSED; \"SV2 Test Trượt\": council score 5.2, final score 5.4, FAILED; "
                    + "\"SV3 Test Mới\": no council score, no final score, PENDING.\n"
                    + "3. The council scores of \"SV1 Test Đạt\" equal the submitted sheets stored in the database and the sheet of \"Lê Hoàng Nam\" is marked as their own.",
            precondition = PRE_CHAIR + PASS_STATE)
    void ITC435_chairSeesAllScores() throws Exception {
        JsonNode data = scores(cookieOfMember(CHAIR));
        assertThat(data).hasSize(3);
        for (JsonNode x : data) assertThat(x.path("board").path("scoreHidden").asBoolean()).isFalse();
        JsonNode pass = item(data, PASS_CODE).path("board");
        assertTotals(pass, 5, 7.8, 7.5, "PASSED");
        assertTotals(item(data, FAIL_CODE).path("board"), 5, 5.2, 5.4, "FAILED");
        assertTotals(item(data, NEW_CODE).path("board"), 0, null, null, "PENDING");
        assertThat(councilScores(pass)).isEqualTo(sheets(PASS_CODE, "COUNCIL"));
        for (JsonNode e : pass.path("council")) {
            assertThat(e.path("mine").asBoolean()).isEqualTo(CHAIR.equals(e.path("teacherName").asText()));
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC436", function = FN_VIEW,
            description = "Verify that the Council Chairperson sees the submitted council scores but no total score when only 2 of 5 council sheets are submitted",
            procedure = LOGIN_CHAIR + OPEN_SUMMARY + READ_NEW,
            expected = API_OK + "; 2 council sheets are submitted, no score is hidden, the council score and the final score are empty and the result is PENDING.\n"
                    + "2. The council scores of \"Nguyễn Kỹ thuật phần mềm\" 8.0 and \"Lê Văn Khoa\" 7.0 are returned; the draft sheet of \"Hoàng Thị Yến\" carries no score.\n"
                    + "3. " + NOTHING_STORED,
            precondition = PRE_CHAIR + NEW_SCHEDULED + "supervisor 8.0 and examiners 7.5, 7.5 are submitted.\n3. Council sheets: \"Nguyễn Kỹ thuật phần mềm\" 8.0 and "
                    + "\"Lê Văn Khoa\" 7.0 are submitted, \"Hoàng Thị Yến\" is a draft, the others have not graded.")
    void ITC436_twoOfFiveSheets() throws Exception {
        submitAdvisor("8.0");
        insertSheet("COUNCIL", SECRETARY, "8.0");
        insertSheet("COUNCIL", KHOA, "7.0");
        insertSheet("COUNCIL", YEN, null);
        List<String> before = officialScores(NEW_CODE);
        JsonNode b = item(scores(cookieOfMember(CHAIR)), NEW_CODE).path("board");
        assertTotals(b, 2, null, null, "PENDING");
        assertThat(b.path("scoreHidden").asBoolean()).isFalse();
        assertThat(councilScores(b)).isEqualTo(Map.of(SECRETARY, 8.0, KHOA, 7.0));
        for (JsonNode e : b.path("council")) {
            if (YEN.equals(e.path("teacherName").asText())) assertThat(e.path("status").asText()).isEqualTo("DRAFT");
        }
        assertThat(officialScores(NEW_CODE)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC437", function = FN_VIEW,
            description = "Verify that the total scores are calculated from the submitted sheets when the minimum of 3 council sheets is submitted",
            procedure = LOGIN_SEC + OPEN_SUMMARY + READ_NEW,
            expected = API_OK + "; 3 council sheets are submitted, the council score is 7.0, the final score is 7.3 and the result is PASSED.\n"
                    + "2. The 2 members who have not graded are NOT_STARTED and are not counted; no score is flagged as deviated.\n"
                    + "3. " + NOTHING_STORED,
            precondition = PRE_COUNCIL + NEW_SCHEDULED + "supervisor 8.0 and examiners 7.5, 7.5 are submitted.\n3. Council sheets submitted: \"Lê Hoàng Nam\" 8.0, "
                    + "\"Nguyễn Kỹ thuật phần mềm\" 7.0, \"Lê Văn Khoa\" 6.0; the other 2 members have not graded.")
    void ITC437_threeOfFiveSheets() throws Exception {
        submitAdvisor("8.0");
        insertSheet("COUNCIL", CHAIR, "8.0");
        insertSheet("COUNCIL", SECRETARY, "7.0");
        insertSheet("COUNCIL", KHOA, "6.0");
        List<String> before = officialScores(NEW_CODE);
        JsonNode b = item(scores(secretary), NEW_CODE).path("board");
        assertTotals(b, 3, 7.0, 7.3, "PASSED");
        assertThat(councilScores(b)).isEqualTo(Map.of(CHAIR, 8.0, SECRETARY, 7.0, KHOA, 6.0));
        for (JsonNode e : b.path("council")) {
            if (List.of(YEN, THAO).contains(e.path("teacherName").asText())) assertThat(e.path("status").asText()).isEqualTo("NOT_STARTED");
        }
        assertThat(flagged(b)).isEmpty();
        assertThat(officialScores(NEW_CODE)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC438", function = FN_VIEW,
            description = "Verify that the two supervisor scores are averaged and counted as one score when the thesis has a co-supervisor",
            procedure = LOGIN_SEC + OPEN_SUMMARY + READ_NEW,
            expected = API_OK + "; the supervisor score 9.0 and the co-supervisor score 7.0 of \"Lê Hoàng Nam\" are returned.\n"
                    + "2. The council score is 7.0, the final score is 7.3 (the supervisor average 8.0 counts as 1 of 8 individual scores) and the result is PASSED.\n"
                    + "3. " + NOTHING_STORED,
            precondition = PRE_COUNCIL + NEW_SCHEDULED + "the co-supervisor is \"Lê Hoàng Nam\".\n3. Submitted scores: supervisor 9.0, co-supervisor 7.0, "
                    + "examiners 7.5, 7.5, all 5 council members 7.0.")
    void ITC438_coAdvisor() throws Exception {
        submitAdvisor("9.0");
        jdbcTemplate.update("UPDATE thesis_topic SET co_lecturer_id = ? WHERE id = ?", teacherId(CHAIR), topicId());
        insertSheet("ADVISOR", CHAIR, "7.0");
        insertCouncil("7.0", "7.0", "7.0", "7.0", "7.0");
        List<String> before = officialScores(NEW_CODE);
        JsonNode b = item(scores(secretary), NEW_CODE).path("board");
        assertThat(b.path("advisor").path("score").asDouble()).isEqualTo(9.0);
        assertThat(b.path("coAdvisor").path("teacherName").asText()).isEqualTo(CHAIR);
        assertThat(b.path("coAdvisor").path("score").asDouble()).isEqualTo(7.0);
        assertTotals(b, 5, 7.0, 7.3, "PASSED");
        assertThat(officialScores(NEW_CODE)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC439", function = FN_VIEW,
            description = "Verify that the result is passed when the council score and the final score are exactly 5.5",
            procedure = LOGIN_SEC + OPEN_SUMMARY + READ_NEW,
            expected = API_OK + ".\n2. The council score is 5.5, the final score is 5.5 and the result is PASSED.\n3. " + NOTHING_STORED,
            precondition = PRE_COUNCIL + NEW_SCHEDULED + "submitted scores: supervisor 5.5, examiners 5.5, 5.5, all 5 council members 5.5.")
    void ITC439_passBoundary() throws Exception {
        submitAdvisor("5.5");
        setExaminers("5.5");
        insertCouncil("5.5", "5.5", "5.5", "5.5", "5.5");
        List<String> before = officialScores(NEW_CODE);
        assertTotals(item(scores(secretary), NEW_CODE).path("board"), 5, 5.5, 5.5, "PASSED");
        assertThat(officialScores(NEW_CODE)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC440", function = FN_VIEW,
            description = "Verify that the result is failed when the council score is 5.4 although the final score is above 5.5",
            procedure = LOGIN_SEC + OPEN_SUMMARY + READ_NEW,
            expected = API_OK + ".\n2. The council score is 5.4, the final score is 6.0 and the result is FAILED.\n3. " + NOTHING_STORED,
            precondition = PRE_COUNCIL + NEW_SCHEDULED + "submitted scores: supervisor 7.0, examiners 7.0, 7.0, all 5 council members 5.4.")
    void ITC440_failBoundary() throws Exception {
        submitAdvisor("7.0");
        setExaminers("7.0");
        insertCouncil("5.4", "5.4", "5.4", "5.4", "5.4");
        List<String> before = officialScores(NEW_CODE);
        assertTotals(item(scores(secretary), NEW_CODE).path("board"), 5, 5.4, 6.0, "FAILED");
        assertThat(officialScores(NEW_CODE)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC441", function = FN_VIEW,
            description = "Verify that a council score deviating by exactly 1.5 is flagged with a warning",
            procedure = LOGIN_SEC + OPEN_SUMMARY + READ_NEW,
            expected = API_OK + ".\n2. Only the council score of \"Lý Thị Thanh Thảo\" is flagged, with deviation 1.50 (step COUNCIL).\n"
                    + "3. The council score is 6.4 and still includes the flagged score.\n4. " + NOTHING_STORED,
            precondition = PRE_COUNCIL + NEW_SCHEDULED + "submitted scores: supervisor 6.4, examiners 6.4, 6.4; council \"Lý Thị Thanh Thảo\" 7.875, "
                    + "the other four members 6.0 (council average 6.375).")
    void ITC441_deviationBoundary() throws Exception {
        submitAdvisor("6.4");
        setExaminers("6.4");
        insertCouncil("6.0", "6.0", "6.0", "6.0", "7.875");
        List<String> before = officialScores(NEW_CODE);
        JsonNode b = item(scores(secretary), NEW_CODE).path("board");
        List<JsonNode> flagged = flagged(b);
        assertThat(b.path("hasDeviation").asBoolean()).isTrue();
        assertThat(flagged).hasSize(1);
        assertThat(flagged.get(0).path("teacherName").asText()).isEqualTo(THAO);
        assertThat(flagged.get(0).path("deviation").asDouble()).isEqualTo(1.50);
        assertThat(flagged.get(0).path("deviationStep").asText()).isEqualTo("COUNCIL");
        assertThat(b.path("councilScore").asDouble()).isEqualTo(6.4);
        assertThat(officialScores(NEW_CODE)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC442", function = FN_VIEW,
            description = "Verify that a council score deviating by slightly less than 1.5 is not flagged",
            procedure = LOGIN_SEC + OPEN_SUMMARY + READ_NEW,
            expected = API_OK + ".\n2. No score is flagged as deviated and the student has no deviation warning.\n3. The council score is 6.4.\n4. " + NOTHING_STORED,
            precondition = PRE_COUNCIL + NEW_SCHEDULED + "submitted scores: supervisor 6.4, examiners 6.4, 6.4; council \"Lý Thị Thanh Thảo\" 7.87, "
                    + "the other four members 6.0 (deviation 1.496).")
    void ITC442_belowDeviationBoundary() throws Exception {
        submitAdvisor("6.4");
        setExaminers("6.4");
        insertCouncil("6.0", "6.0", "6.0", "6.0", "7.87");
        List<String> before = officialScores(NEW_CODE);
        JsonNode b = item(scores(secretary), NEW_CODE).path("board");
        assertThat(b.path("hasDeviation").asBoolean()).isFalse();
        assertThat(flagged(b)).isEmpty();
        assertThat(b.path("councilScore").asDouble()).isEqualTo(6.4);
        assertThat(officialScores(NEW_CODE)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC444", function = FN_VIEW,
            description = "Verify that the request is rejected when the council id has an invalid format",
            procedure = LOGIN_SEC + "2. Request the score summary with the council id \"abc\".",
            expected = "1. The API GET /defense-council/abc/defense-score returns HTTP 400 with code = 1006.\n"
                    + "2. The response message is \"Yêu cầu không hợp lệ\" and no score data is returned.",
            precondition = "1. The Council Secretary has an active account.")
    void ITC444_invalidCouncilId() throws Exception {
        JsonNode res = expect(request("/defense-council/abc/defense-score", secretary), 400, 1006);
        assertThat(res.path("message").asText()).isEqualTo("Yêu cầu không hợp lệ");
        assertThat(isEmpty(res.path("data"))).isTrue();
    }

    // ================================================================ Xuất bảng điểm

    @Test
    @IntegrationTestCase(id = "ITC432", function = FN_EXPORT,
            description = "Verify that the score summary provides the same scores for the exported council score sheet",
            procedure = LOGIN_SEC + OPEN_SUMMARY + "3. Click \"Xuất bảng điểm\" (the file is generated from the score summary data).",
            expected = API_OK + " and 3 students.\n"
                    + "2. The data for the file is: \"99B14001\" with 8.0, 7.0, 5.6, 5 council scores, 7.8, 7.5, PASSED; \"99B14002\" with 6.0, 6.0, 5.0, 5 council scores, "
                    + "5.2, 5.4, FAILED; \"99B14003\" with examiner scores 7.5, 7.5 and no average, final score or result.\n"
                    + "3. No data is changed: the sheets stored in the database remain the same.",
            precondition = PRE_PASS + "\n3. \"SV2 Test Trượt\" (99B14002) failed the defense; \"SV3 Test Mới\" (99B14003) has not been graded by the council.")
    void ITC432_exportData() throws Exception {
        List<Map<String, Object>> before = allSheets();
        JsonNode data = scores(secretary);
        assertThat(data).hasSize(3);
        JsonNode pass = item(data, PASS_CODE).path("board");
        assertThat(pass.path("advisor").path("score").asDouble()).isEqualTo(8.0);
        assertThat(examinerScores(pass)).containsExactly(7.0, 5.6);
        assertThat(councilScores(pass)).hasSize(5).isEqualTo(sheets(PASS_CODE, "COUNCIL"));
        assertTotals(pass, 5, 7.8, 7.5, "PASSED");
        JsonNode fail = item(data, FAIL_CODE).path("board");
        assertThat(fail.path("advisor").path("score").asDouble()).isEqualTo(6.0);
        assertThat(examinerScores(fail)).containsExactly(6.0, 5.0);
        assertThat(councilScores(fail)).hasSize(5).isEqualTo(sheets(FAIL_CODE, "COUNCIL"));
        assertTotals(fail, 5, 5.2, 5.4, "FAILED");
        JsonNode pending = item(data, NEW_CODE).path("board");
        assertThat(examinerScores(pending)).containsExactly(7.5, 7.5);
        assertThat(councilScores(pending)).isEmpty();
        assertTotals(pending, 0, null, null, "PENDING");
        assertThat(allSheets()).isEqualTo(before);
    }

    // ================================================================ Bảng điểm từng sinh viên

    @Test
    @IntegrationTestCase(id = "ITC433", function = FN_BOARD,
            description = "Verify that the Council Secretary gets the score board of a student graded by all 5 council members",
            procedure = LOGIN_SEC + "2. Open council \"HD KTPM 01\" and select the \"Chấm điểm\" tab.\n3. Select student \"SV1 Test Đạt\" (99B14001).",
            expected = "1. The API GET /defense-score/{assignment of 99B14001} returns HTTP 200 with code = 1000.\n"
                    + "2. 5 council sheets are submitted, the council score is 7.8, the final score is 7.5, the result is PASSED and a deviation exists.\n"
                    + "3. The database has 5 submitted council sheets with the same scores.",
            precondition = PRE_PASS)
    void ITC433_boardComplete() throws Exception {
        JsonNode b = expect(request("/defense-score/" + assignmentId(PASS_CODE), secretary), 200, 1000).path("data");
        assertTotals(b, 5, 7.8, 7.5, "PASSED");
        assertThat(b.path("hasDeviation").asBoolean()).isTrue();
        assertThat(sheets(PASS_CODE, "COUNCIL")).hasSize(5).isEqualTo(councilScores(b));
    }

    @Test
    @IntegrationTestCase(id = "ITC434", function = FN_BOARD,
            description = "Verify that the score board has no total score for a student whose council has not graded yet",
            procedure = LOGIN_SEC + "2. Open council \"HD KTPM 01\" and select the \"Chấm điểm\" tab.\n3. Select student \"SV3 Test Mới\" (99B14003).",
            expected = "1. The API GET /defense-score/{assignment of 99B14003} returns HTTP 200 with code = 1000.\n"
                    + "2. 0 council sheets are submitted, the council score and the final score are empty, the result is PENDING and no deviation exists.\n"
                    + "3. The database has no council sheet for the student.",
            precondition = PRE_NEW)
    void ITC434_boardPending() throws Exception {
        JsonNode b = expect(request("/defense-score/" + assignmentId(NEW_CODE), secretary), 200, 1000).path("data");
        assertTotals(b, 0, null, null, "PENDING");
        assertThat(b.path("hasDeviation").asBoolean()).isFalse();
        assertThat(sheets(NEW_CODE, "COUNCIL")).isEmpty();
    }

    @Test
    @IntegrationTestCase(id = "ITC443", function = FN_BOARD,
            description = "Verify that no score board is returned for a student assignment that does not exist",
            procedure = LOGIN_SEC + "2. Request the score board of a student assignment id that does not exist.",
            expected = "1. The API GET /defense-score/{unknown id} returns HTTP 404 with code = 3111.\n"
                    + "2. The response message is \"Không tìm thấy phân công sinh viên trong Hội đồng\" and no score data is returned.\n"
                    + "3. The database has no student assignment with that id.",
            precondition = "1. The Council Secretary has an active account.\n2. The assignment id does not exist in the system.")
    void ITC443_unknownAssignment() throws Exception {
        JsonNode res = expect(request("/defense-score/" + UNKNOWN_ID, secretary), 404, 3111);
        assertThat(res.path("message").asText()).isEqualTo("Không tìm thấy phân công sinh viên trong Hội đồng");
        assertThat(isEmpty(res.path("data"))).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM defense_assignment WHERE public_id = UNHEX(?)", Integer.class,
                UNKNOWN_ID.replace("-", ""))).isZero();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-127", scenario = "A student views the total scores of a defense council",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "GET /defense-council/{id of \"HD KTPM 01\"}/defense-score with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; no score data")
    void TC_SEC_127_student() throws Exception {
        JsonNode res = expect(request(scorePath(), cookieOfRole("STUDENT")), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(isEmpty(res.path("data"))).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-128", scenario = "An unauthenticated visitor views the total scores of a defense council",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login session is sent",
            when = "GET /defense-council/{id of \"HD KTPM 01\"}/defense-score",
            then = "HTTP 401, code = 2000; no score data")
    void TC_SEC_128_anonymous() throws Exception {
        assertThat(isEmpty(expect(request(scorePath(), null), 401, 2000).path("data"))).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-129", scenario = "A lecturer outside the council views its total scores",
            roleSession = "Supervisor (SUPERVISOR) who is not a member of \"HD KTPM 01\", logged in", technique = Technique.EP,
            given = "Logged in with a lecturer account that does not belong to \"HD KTPM 01\"",
            when = "GET /defense-council/{id of \"HD KTPM 01\"}/defense-score with that session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này\"; no score data")
    void TC_SEC_129_outsider() throws Exception {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN teacher t ON t.account_id = a.id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = 'SUPERVISOR' AND a.status = 1 "
                + "AND a.id NOT IN (SELECT user_id FROM user_role WHERE role_name IN ('ADMIN', 'HEAD_OF_MAJOR')) "
                + "AND t.id NOT IN (SELECT m.teacher_id FROM defense_council_member m JOIN defense_council dc ON dc.id = m.council_id "
                + "WHERE dc.code = 'KTPM202601') ORDER BY a.id LIMIT 1", Long.class);
        assertThat(ids).as("Không có giảng viên ngoài HD KTPM 01").hasSize(1);
        JsonNode res = expect(request(scorePath(), cookieOf(ids.get(0))), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo(FORBIDDEN_SCORE);
        assertThat(isEmpty(res.path("data"))).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-130", scenario = "The total scores are requested with a tampered session token",
            roleSession = "Council Secretary session with a modified token signature", technique = Technique.ERROR_GUESSING,
            given = "The session token of the Council Secretary has been modified",
            when = "GET /defense-council/{id of \"HD KTPM 01\"}/defense-score with the modified token",
            then = "HTTP 401, code = 2000; no score data")
    void TC_SEC_130_tamperedToken() throws Exception {
        String[] parts = secretary.getValue().split("\\.");
        // Đổi ký tự đầu của chữ ký (ký tự cuối có thể không đổi giá trị byte)
        parts[2] = (parts[2].charAt(0) == 'A' ? 'B' : 'A') + parts[2].substring(1);
        JsonNode res = expect(request(scorePath(), new Cookie("access_token", String.join(".", parts))), 401, 2000);
        assertThat(isEmpty(res.path("data"))).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-131", scenario = "The total scores are requested with a session that has been logged out",
            roleSession = "Council Secretary session after logging out", technique = Technique.STATE_TRANSITION,
            given = "The Council Secretary has logged out, the old token is reused",
            when = "GET /defense-council/{id of \"HD KTPM 01\"}/defense-score with the old token",
            then = "HTTP 401, code = 2000; no score data")
    void TC_SEC_131_loggedOutToken() throws Exception {
        expect(mockMvc.perform(post("/log-out").cookie(secretary)).andReturn(), 200, 1000);
        assertThat(isEmpty(expect(request(scorePath(), secretary), 401, 2000).path("data"))).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-132", scenario = "A council member who is neither Chairperson nor Secretary requests the total scores before all sheets are submitted",
            roleSession = "Council member (\"Ủy viên\") \"Lê Văn Khoa\" of \"HD KTPM 01\", logged in", technique = Technique.DECISION_TABLE,
            given = "Only the Chairperson has submitted a council sheet (8.0) for \"SV3 Test Mới\" (99B14003); \"Lê Văn Khoa\" is also examiner 2 with 7.5",
            when = "GET /defense-council/{id of \"HD KTPM 01\"}/defense-score with the council member session",
            then = "HTTP 200, code = 1000; for \"SV3 Test Mới\" the scores are hidden: the Chairperson sheet is SUBMITTED without score, the score of examiner 1 is not returned, "
                    + "no council score, final score, result or deviation; only the member's own examiner score 7.5 is visible")
    void TC_SEC_132_councilMemberHidden() throws Exception {
        insertSheet("COUNCIL", CHAIR, "8.0");
        JsonNode b = item(scores(cookieOfMember(KHOA)), NEW_CODE).path("board");
        assertThat(b.path("scoreHidden").asBoolean()).isTrue();
        assertThat(b.path("submittedCouncilCount").asInt()).isEqualTo(1);
        assertThat(b.path("council").get(0).path("status").asText()).isEqualTo("SUBMITTED");
        assertThat(councilScores(b)).isEmpty();
        assertThat(isEmpty(b.path("examiners").get(0).path("score"))).isTrue();
        assertThat(b.path("examiners").get(1).path("teacherName").asText()).isEqualTo(KHOA);
        assertThat(b.path("examiners").get(1).path("score").asDouble()).isEqualTo(7.5);
        for (String f : List.of("councilScore", "finalScore", "result")) assertThat(isEmpty(b.path(f))).as(f).isTrue();
        assertThat(b.path("hasDeviation").asBoolean()).isFalse();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-133", scenario = "The Head of another major views the total scores of a defense council",
            roleSession = "Head of Major (HEAD_OF_MAJOR) of \"Hệ thống thông tin\", not a member of \"HD KTPM 01\", logged in", technique = Technique.DECISION_TABLE,
            given = "Logged in with the account of the Head of major \"Hệ thống thông tin\"; \"HD KTPM 01\" belongs to major \"Kỹ thuật phần mềm\"",
            when = "GET /defense-council/{id of \"HD KTPM 01\"}/defense-score with that session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này\"; no score data")
    void TC_SEC_133_headOfOtherMajor() throws Exception {
        Long head = jdbcTemplate.queryForObject("SELECT head_account_id FROM major WHERE name = 'Hệ thống thông tin'", Long.class);
        JsonNode res = expect(request(scorePath(), cookieOf(head)), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo(FORBIDDEN_SCORE);
        assertThat(isEmpty(res.path("data"))).isTrue();
    }

    // ================================================================ helpers

    private String scorePath() {
        return "/defense-council/" + councilId + "/defense-score";
    }

    private JsonNode scores(Cookie cookie) throws Exception {
        return expect(request(scorePath(), cookie), 200, 1000).path("data");
    }

    // Dữ liệu chèn bằng JDBC phải được đọc lại từ DB, không lấy từ bộ nhớ đệm JPA của transaction test
    private MvcResult request(String path, Cookie cookie) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(cookie == null ? get(path) : get(path).cookie(cookie)).andReturn();
    }

    private JsonNode item(JsonNode data, String studentCode) {
        for (JsonNode x : data) if (studentCode.equals(x.path("studentCode").asText())) return x;
        throw new AssertionError("Không có sinh viên " + studentCode + " trong bảng tổng hợp");
    }

    private boolean isEmpty(JsonNode n) {
        return n.isMissingNode() || n.isNull();
    }

    private void assertTotals(JsonNode b, int submitted, Double council, Double fin, String result) {
        assertThat(b.path("submittedCouncilCount").asInt()).as("submittedCouncilCount").isEqualTo(submitted);
        assertThat(isEmpty(b.path("councilScore")) ? null : (Double) b.path("councilScore").asDouble()).as("council score").isEqualTo(council);
        assertThat(isEmpty(b.path("finalScore")) ? null : (Double) b.path("finalScore").asDouble()).as("final score").isEqualTo(fin);
        assertThat(b.path("result").asText()).as("result").isEqualTo(result);
    }

    private List<Double> examinerScores(JsonNode b) {
        List<Double> list = new ArrayList<>();
        b.path("examiners").forEach(e -> list.add(isEmpty(e.path("score")) ? null : (Double) e.path("score").asDouble()));
        return list;
    }

    // Điểm Hội đồng đang hiện, theo họ tên; người chưa có điểm bị bỏ qua
    private Map<String, Double> councilScores(JsonNode b) {
        Map<String, Double> map = new LinkedHashMap<>();
        b.path("council").forEach(e -> {
            if (!isEmpty(e.path("score"))) map.put(e.path("teacherName").asText(), e.path("score").asDouble());
        });
        return map;
    }

    private List<JsonNode> flagged(JsonNode b) {
        List<JsonNode> all = new ArrayList<>();
        all.add(b.path("advisor"));
        b.path("examiners").forEach(all::add);
        b.path("council").forEach(all::add);
        return all.stream().filter(e -> e.path("deviated").asBoolean(false)).toList();
    }

    private void assertEntry(JsonNode e, String teacher, double score, double deviation, String step) {
        assertThat(e.path("teacherName").asText()).isEqualTo(teacher);
        assertThat(e.path("score").asDouble()).isEqualTo(score);
        assertThat(e.path("deviation").asDouble()).isEqualTo(deviation);
        assertThat(e.path("deviationStep").asText()).isEqualTo(step);
    }

    private double round1(List<Double> values) {
        BigDecimal sum = values.stream().map(BigDecimal::valueOf).reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(values.size()), java.math.MathContext.DECIMAL128).setScale(1, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    // Phiếu đã nộp của sinh viên, đọc thẳng DB: họ tên người chấm -> điểm
    private Map<String, Double> sheets(String studentCode, String type) {
        Map<String, Double> map = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT CONCAT(a.first_name, ' ', a.last_name) AS n, es.total_score AS s FROM evaluation_sheet es "
                + "JOIN teacher t ON t.id = es.evaluator_id JOIN account a ON a.id = t.account_id JOIN thesis_topic tt ON tt.id = es.thesis_topic_id "
                + "JOIN student st ON st.id = tt.student_id WHERE st.student_code = ? AND es.type = ? AND es.status = 'SUBMITTED'",
                rs -> { map.put(rs.getString("n"), rs.getDouble("s")); }, studentCode, type);
        return map;
    }

    private List<Map<String, Object>> allSheets() {
        return jdbcTemplate.queryForList("SELECT es.id, es.status, es.total_score, es.deviation, es.valid_for_final, es.updated_at FROM evaluation_sheet es "
                + "JOIN thesis_topic tt ON tt.id = es.thesis_topic_id JOIN student st ON st.id = tt.student_id "
                + "WHERE st.student_code IN (?, ?, ?) ORDER BY es.id", PASS_CODE, FAIL_CODE, NEW_CODE);
    }

    // Kết quả chính thức đã lưu: [điểm Hội đồng, điểm tổng kết]; chưa có thì "null"
    private List<String> officialScores(String studentCode) {
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT ts.council_score, ts.final_score FROM thesis_score ts "
                + "JOIN thesis_topic tt ON tt.id = ts.thesis_topic_id JOIN student st ON st.id = tt.student_id WHERE st.student_code = ?", studentCode);
        return List.of(String.valueOf(row.get("council_score")), String.valueOf(row.get("final_score")));
    }

    private Long topicId() {
        return jdbcTemplate.queryForObject("SELECT tt.id FROM thesis_topic tt JOIN student st ON st.id = tt.student_id WHERE st.student_code = ?", Long.class, NEW_CODE);
    }

    private Long teacherId(String fullName) {
        return jdbcTemplate.queryForObject("SELECT m.teacher_id FROM defense_council_member m JOIN defense_council dc ON dc.id = m.council_id "
                + "JOIN teacher t ON t.id = m.teacher_id JOIN account a ON a.id = t.account_id "
                + "WHERE dc.code = 'KTPM202601' AND CONCAT(a.first_name, ' ', a.last_name) = ?", Long.class, fullName);
    }

    private String assignmentId(String studentCode) {
        return uuid(jdbcTemplate.queryForObject("SELECT HEX(d.public_id) FROM defense_assignment d JOIN thesis_topic tt ON tt.id = d.thesis_topic_id "
                + "JOIN student st ON st.id = tt.student_id WHERE st.student_code = ?", String.class, studentCode));
    }

    private String uuid(String hex) {
        return hex.toLowerCase().replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5");
    }

    // Phiếu chấm của 99B14003 chèn trong transaction test (tự rollback); score = null là phiếu nháp
    private void insertSheet(String type, String evaluator, String score) {
        int rows = jdbcTemplate.update("INSERT INTO evaluation_sheet (public_id, created_at, status, submitted_at, total_score, type, evaluator_id, template_id, thesis_topic_id) "
                        + "SELECT UNHEX(REPLACE(UUID(), '-', '')), NOW(6), ?, IF(? IS NULL, NULL, NOW(6)), ?, ?, ?, MIN(es.template_id), ? "
                        + "FROM evaluation_sheet es JOIN thesis_topic tt ON tt.id = es.thesis_topic_id JOIN student st ON st.id = tt.student_id "
                        + "WHERE st.student_code = ? AND es.type = ?",
                score == null ? "DRAFT" : "SUBMITTED", score, score, type, teacherId(evaluator), topicId(), PASS_CODE, type);
        assertThat(rows).isEqualTo(1);
    }

    private void insertCouncil(String chair, String sec, String khoa, String yen, String thao) {
        insertSheet("COUNCIL", CHAIR, chair);
        insertSheet("COUNCIL", SECRETARY, sec);
        insertSheet("COUNCIL", KHOA, khoa);
        insertSheet("COUNCIL", YEN, yen);
        insertSheet("COUNCIL", THAO, thao);
    }

    // Phiếu nháp của GVHD 99B14003 chuyển thành đã nộp
    private void submitAdvisor(String score) {
        assertThat(jdbcTemplate.update("UPDATE evaluation_sheet SET status = 'SUBMITTED', submitted_at = NOW(6), total_score = ? "
                + "WHERE thesis_topic_id = ? AND type = 'ADVISOR'", score, topicId())).isEqualTo(1);
    }

    private void setExaminers(String score) {
        assertThat(jdbcTemplate.update("UPDATE evaluation_sheet SET total_score = ? WHERE thesis_topic_id = ? AND type = 'EXAMINER'",
                score, topicId())).isEqualTo(2);
    }

    private Cookie cookieOfMember(String fullName) {
        return cookieOf(jdbcTemplate.queryForObject("SELECT account_id FROM teacher WHERE id = ?", Long.class, teacherId(fullName)));
    }

    private Cookie cookieOfRole(String role) {
        return cookieOf(jdbcTemplate.queryForObject("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = ? AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class, role));
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode expect(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = body(result);
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }
}
