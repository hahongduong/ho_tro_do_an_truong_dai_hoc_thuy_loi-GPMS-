package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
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
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) chức năng Chấm điểm hội đồng của Chủ tịch, Thư ký, Ủy viên
 * (/lecturer/defense/councils/{hội đồng}?tab=grading và ?tab=summary).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/ChamDiemHoiDong.lecturer.spec.ts
 * (ITC341–ITC357, TC-SEC-113–TC-SEC-117). ITC358–ITC385, TC-SEC-118–TC-SEC-122 CHỈ chạy ở đây: lưu / nộp phiếu thành công
 * không có API xóa để dọn, hoặc cần đổi mốc thời gian / trạng thái dùng chung. MockMvc tự rollback.
 * ITC353, ITC357 chỉ kiểm tra được trên giao diện: ghi Pending, lấy kết quả từ Playwright.
 * Cloudinary được mock nên không tải file phiếu chấm lên thật.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Council Grading",
        sheet = "ChamDiemHoiDong",
        requirement = "The Chairperson, the Secretary and the Council Members grade the defense of each student by the council rubric; the system calculates the council score and the final score and warns about deviated scores",
        description = "\"Hội đồng của tôi\" → tab \"Chấm điểm\" / \"Tổng hợp\" (/lecturer/defense/councils)",
        precondition = "\"HD KTPM 01\" is published; \"SV3 Test Mới\" (99B14003) is scheduled and not graded; \"SV1 Test Đạt\" (99B14001) has completed the defense")
class ChamDiemHoiDongIntegrationTest {

    private static final String FN_BOARD = "View Council Grading List";
    private static final String FN_SHEET = "View Council Grading Sheet";
    private static final String FN_DRAFT = "Save Draft Council Grading Sheet";
    private static final String FN_SUBMIT = "Submit Council Grading Sheet";
    private static final String FN_SUMMARY = "View Council Score Summary";
    private static final String FN_EXPORT = "Export Council Grading Sheet";
    private static final String FN_CALC = "Calculate Council Score And Final Score";
    private static final String FN_VISIBLE = "View Council Score Board";
    private static final String FN_TRIAL = "Try Council Scores";

    private static final String COUNCIL_CODE = "KTPM202601";
    private static final String CHAIR = "Lê Hoàng Nam";
    private static final String SECRETARY = "Nguyễn Kỹ thuật phần mềm";
    private static final String MEMBER_1 = "Lê Văn Khoa";
    private static final String MEMBER_2 = "Hoàng Thị Yến";
    private static final String MEMBER_3 = "Lý Thị Thanh Thảo";
    private static final String NEW_CODE = "99B14003";
    private static final String DONE_CODE = "99B14001";
    private static final String FAIL_CODE = "99B14002";
    private static final String NOT_REVIEWED_CODE = "2251190001";
    private static final String TIME_CRITERION = "Thời gian trình bày";
    private static final String DEMO_CRITERION = "Demo chương trình, sản phẩm thực nghiệm hoạt động ổn định";
    private static final String COMMENT = "ITC Đồ án đạt yêu cầu, cần bổ sung phần kiểm thử";

    private static final String MSG_DRAFT = "Lưu nháp phiếu chấm Hội đồng thành công";
    private static final String MSG_SUBMIT = "Nộp phiếu chấm Hội đồng thành công";
    private static final String MSG_SCORE_INVALID = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân";
    private static final String MSG_INCOMPLETE = "Phải chấm đủ mọi tiêu chí trước khi nộp phiếu";
    private static final String MSG_CRITERIA_INVALID = "Tiêu chí chấm không thuộc Rubric của phiếu hoặc bị trùng";
    private static final String MSG_NOT_ALLOWED = "Sinh viên chưa đạt phản biện, đã hoàn tất bảo vệ hoặc không còn thực hiện đồ án, "
            + "không thể thao tác chấm điểm / biên bản bảo vệ";
    private static final String MSG_TRIAL_INVALID = "Bảng thử điểm phải đủ điểm từng GVHD, 2 GVPB, từ 3 đến 5 thành viên Hội đồng và mỗi điểm trong khoảng 0 - 10";
    private static final String MSG_FORBIDDEN = "Bạn không có quyền truy cập (access denied)";

    private static final String PRE_COUNCIL = "1. \"HD KTPM 01\" is published, with Chairperson \"Lê Hoàng Nam\", Secretary \"Nguyễn Kỹ thuật phần mềm\" "
            + "and members \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\".\n"
            + "2. The semester has a council rubric with 12 criteria, total weight 100%.\n";
    private static final String PRE_BOARD = PRE_COUNCIL + "3. Students \"SV1 Test Đạt\" (99B14001) and \"SV2 Test Trượt\" (99B14002) have completed the defense "
            + "and were graded by all 5 members; student \"SV3 Test Mới\" (99B14003) passed the review, is scheduled, and has no council grading sheet; "
            + "student 2251190001 has not passed the review.";
    private static final String NEW_STATE = "3. The period for organizing the defense council is open.\n"
            + "4. Student \"SV3 Test Mới\" (99B14003) passed the review, is scheduled, has no council grading sheet, and both examiners gave 7.5.";
    private static final String PRE_NEW = PRE_COUNCIL + NEW_STATE;
    private static final String PRE_DONE = PRE_COUNCIL + "3. Student \"SV1 Test Đạt\" (99B14001) has completed the defense; the Secretary gave 8.0 for every criterion.";
    private static final String PRE_CALC = PRE_NEW + "\n5. The supervisor submitted a sheet of 8.0 for 99B14003.";

    private static final String LOGIN_CHAIR = "1. Log in as the Chairperson of the council (\"Lê Hoàng Nam\").\n";
    private static final String LOGIN_SEC = "1. Log in as the Secretary of the council.\n";
    private static final String LOGIN_MEMBER = "1. Log in as a Council Member (\"Lê Văn Khoa\").\n";
    private static final String LOGIN_MEMBERS = "1. Log in as each council member in turn.\n";
    private static final String PUT_NEW = "PUT /defense-assignment/{assignment of 99B14003}/council-evaluation";
    private static final String NO_WRITE = "The database still has no council grading sheet of 99B14003.";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    @MockBean private CloudinaryFunction cloudinaryFunction;

    private String councilId;
    private final Map<String, String> assignmentIds = new HashMap<>();
    // Tên tiêu chí -> mã tiêu chí, giữ thứ tự trên phiếu
    private final Map<String, String> criteria = new LinkedHashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        when(cloudinaryFunction.uploadFile(any(byte[].class), anyString(), anyString()))
                .thenReturn(new CloudinaryUploadResult("https://example.test/itc.docx", "itc-sheet", 1L));
        // Mở mốc tổ chức Hội đồng trong transaction (rollback) để không phụ thuộc ngày chạy
        setPeriod(LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));

        councilId = jdbcTemplate.queryForObject("SELECT BIN_TO_UUID(public_id) FROM defense_council WHERE code = ?", String.class, COUNCIL_CODE);
        for (String code : List.of(NEW_CODE, DONE_CODE, FAIL_CODE, NOT_REVIEWED_CODE)) {
            assignmentIds.put(code, jdbcTemplate.queryForObject("SELECT BIN_TO_UUID(d.public_id) FROM defense_assignment d "
                    + "JOIN thesis_topic tt ON tt.id = d.thesis_topic_id JOIN student s ON s.id = tt.student_id WHERE s.student_code = ?",
                    String.class, code));
        }
        assertThat(countSheets(NEW_CODE)).as("Tiền điều kiện: 99B14003 chưa có phiếu Hội đồng").isZero();
        JsonNode sheet = expect(getEvaluation(cookieOfTeacher(SECRETARY), NEW_CODE), 200, 1000).path("data").path("sheet");
        for (JsonNode g : sheet.path("groups")) {
            for (JsonNode c : g.path("criteria")) criteria.put(c.path("name").asText(), c.path("criteriaPublicId").asText());
        }
        assertThat(criteria).as("Tiền điều kiện: Rubric Hội đồng có 12 tiêu chí").hasSize(12).containsKeys(TIME_CRITERION, DEMO_CRITERION);
        entityManager.clear();
    }

    // ================================================================ Danh sách chấm

    @Test
    @IntegrationTestCase(id = "ITC341", function = FN_BOARD,
            description = "Verify that the Secretary can view the list of students to be graded by the council",
            procedure = LOGIN_SEC + "2. Call GET /defense-council/{HD KTPM 01}/council-evaluation.",
            expected = "1. The API GET /defense-council/{council}/council-evaluation returns HTTP 200 with code = 1000; the role is SECRETARY, all scores and minutes can be viewed, the minutes can be edited.\n"
                    + "2. The list has 3 students: 99B14001 SUBMITTED with 8.0, 99B14002 SUBMITTED with 5.0, 99B14003 not graded; student 2251190001 is not in the list.\n"
                    + "3. The scores match the grading sheets of the Secretary stored in the database.",
            precondition = PRE_BOARD)
    void ITC341_secretaryBoard() throws Exception {
        JsonNode d = expect(getBoard(cookieOfTeacher(SECRETARY)), 200, 1000).path("data");
        assertThat(d.path("myRole").asText()).isEqualTo("SECRETARY");
        assertThat(d.path("canViewAllScores").asBoolean()).isTrue();
        assertThat(d.path("canViewMinutes").asBoolean()).isTrue();
        assertThat(d.path("canEditMinutes").asBoolean()).isTrue();
        Map<String, JsonNode> students = byCode(d.path("students"));
        assertThat(students.keySet()).containsExactlyInAnyOrder(DONE_CODE, FAIL_CODE, NEW_CODE);
        assertThat(students.get(DONE_CODE).path("myScore").asDouble()).isEqualTo(8.0);
        assertThat(students.get(FAIL_CODE).path("myScore").asDouble()).isEqualTo(5.0);
        assertThat(students.get(NEW_CODE).path("mySheetStatus").isNull()).isTrue();
        for (String code : List.of(DONE_CODE, FAIL_CODE)) {
            assertThat(students.get(code).path("mySheetStatus").asText()).isEqualTo("SUBMITTED");
            assertThat((BigDecimal) sheetOf(code, SECRETARY).get("total_score"))
                    .isEqualByComparingTo(students.get(code).path("myScore").decimalValue());
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC342", function = FN_BOARD,
            description = "Verify that the Chairperson can view the list of students to be graded by the council",
            procedure = LOGIN_CHAIR + "2. Call GET /defense-council/{HD KTPM 01}/council-evaluation.",
            expected = "1. The API GET /defense-council/{council}/council-evaluation returns HTTP 200 with code = 1000; the role is CHAIRPERSON (\"Lê Hoàng Nam\"), all scores can be viewed, the minutes are view only.\n"
                    + "2. The list has 3 students, 99B14003 is not graded.",
            precondition = PRE_BOARD)
    void ITC342_chairBoard() throws Exception {
        JsonNode d = expect(getBoard(cookieOfTeacher(CHAIR)), 200, 1000).path("data");
        assertThat(d.path("myRole").asText()).isEqualTo("CHAIRPERSON");
        assertThat(d.path("myName").asText()).isEqualTo(CHAIR);
        assertThat(d.path("canViewAllScores").asBoolean()).isTrue();
        assertThat(d.path("canViewMinutes").asBoolean()).isTrue();
        assertThat(d.path("canEditMinutes").asBoolean()).isFalse();
        Map<String, JsonNode> students = byCode(d.path("students"));
        assertThat(students.keySet()).containsExactlyInAnyOrder(DONE_CODE, FAIL_CODE, NEW_CODE);
        assertThat(students.get(NEW_CODE).path("mySheetStatus").isNull()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC343", function = FN_BOARD,
            description = "Verify that a Council Member can view the list of students to be graded, with view-only minutes and without permission on all scores",
            procedure = LOGIN_MEMBER + "2. Call GET /defense-council/{HD KTPM 01}/council-evaluation.",
            expected = "1. The API GET /defense-council/{council}/council-evaluation returns HTTP 200 with code = 1000; the role is COUNCIL_MEMBER, the minutes are view only, all scores cannot be viewed, the defense cannot be completed.\n"
                    + "2. The list has 3 students, 99B14003 is not graded.",
            precondition = PRE_BOARD)
    void ITC343_memberBoard() throws Exception {
        JsonNode d = expect(getBoard(cookieOfTeacher(MEMBER_1)), 200, 1000).path("data");
        assertThat(d.path("myRole").asText()).isEqualTo("COUNCIL_MEMBER");
        assertThat(d.path("canViewAllScores").asBoolean()).isFalse();
        assertThat(d.path("canViewMinutes").asBoolean()).isTrue();
        assertThat(d.path("canEditMinutes").asBoolean()).isFalse();
        assertThat(d.path("canCompleteDefense").asBoolean()).isFalse();
        Map<String, JsonNode> students = byCode(d.path("students"));
        assertThat(students.keySet()).containsExactlyInAnyOrder(DONE_CODE, FAIL_CODE, NEW_CODE);
        assertThat(students.get(NEW_CODE).path("mySheetStatus").isNull()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC344", function = FN_BOARD,
            description = "Verify that the Secretary can filter students by grading status",
            procedure = LOGIN_SEC + "2. Call GET /defense-council/{HD KTPM 01}/council-evaluation and split the students by the status of the own sheet.",
            expected = "1. The API GET /defense-council/{council}/council-evaluation returns HTTP 200 with code = 1000.\n"
                    + "2. The only student without a submitted sheet is 99B14003.\n3. The students with a submitted sheet are 99B14001 and 99B14002.",
            precondition = PRE_BOARD)
    void ITC344_statusForFilter() throws Exception {
        Map<String, JsonNode> students = byCode(expect(getBoard(cookieOfTeacher(SECRETARY)), 200, 1000).path("data").path("students"));
        List<String> graded = new ArrayList<>();
        List<String> ungraded = new ArrayList<>();
        students.forEach((code, s) -> ("SUBMITTED".equals(s.path("mySheetStatus").asText()) ? graded : ungraded).add(code));
        assertThat(ungraded).containsExactly(NEW_CODE);
        assertThat(graded).containsExactlyInAnyOrder(DONE_CODE, FAIL_CODE);
    }

    // ================================================================ Xem phiếu

    @Test
    @IntegrationTestCase(id = "ITC345", function = FN_SHEET,
            description = "Verify that the Secretary can open a blank grading sheet of a student who has not been graded",
            procedure = LOGIN_SEC + "2. Call GET /defense-assignment/{assignment of 99B14003}/council-evaluation.",
            expected = "1. The API GET /defense-assignment/{assignment of 99B14003}/council-evaluation returns HTTP 200 with code = 1000; grading is open and the sheet is editable.\n"
                    + "2. The sheet has not been created, 12 criteria with total weight 100% have no score.\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC345_blankSheet() throws Exception {
        JsonNode d = expect(getEvaluation(cookieOfTeacher(SECRETARY), NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("studentCode").asText()).isEqualTo(NEW_CODE);
        assertThat(d.path("myRole").asText()).isEqualTo("SECRETARY");
        assertThat(d.path("gradingOpen").asBoolean()).isTrue();
        assertThat(d.path("editable").asBoolean()).isTrue();
        assertThat(d.path("sheet").path("sheetPublicId").isNull()).isTrue();
        BigDecimal weight = BigDecimal.ZERO;
        int count = 0;
        for (JsonNode g : d.path("sheet").path("groups")) {
            for (JsonNode c : g.path("criteria")) {
                assertThat(c.path("score").isNull()).isTrue();
                weight = weight.add(c.path("weight").decimalValue());
                count++;
            }
        }
        assertThat(count).isEqualTo(12);
        assertThat(weight).isEqualByComparingTo("100");
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC346", function = FN_SHEET,
            description = "Verify that the grading sheet of a student who has completed the defense is read only",
            procedure = LOGIN_SEC + "2. Call GET /defense-assignment/{assignment of 99B14001}/council-evaluation.",
            expected = "1. The API GET /defense-assignment/{assignment of 99B14001}/council-evaluation returns HTTP 200 with code = 1000; the sheet is SUBMITTED and not editable.\n"
                    + "2. The comment matches the database, 12 scores are 8 and the total is 8.0.",
            precondition = PRE_DONE)
    void ITC346_completedSheet() throws Exception {
        JsonNode d = expect(getEvaluation(cookieOfTeacher(SECRETARY), DONE_CODE), 200, 1000).path("data");
        assertThat(d.path("editable").asBoolean()).isFalse();
        JsonNode sheet = d.path("sheet");
        assertThat(sheet.path("status").asText()).isEqualTo("SUBMITTED");
        assertThat(sheet.path("roundedTotalScore").asDouble()).isEqualTo(8.0);
        assertThat(sheet.path("generalComment").asText()).isEqualTo(sheetOf(DONE_CODE, SECRETARY).get("general_comment"));
        List<Double> scores = new ArrayList<>();
        for (JsonNode g : sheet.path("groups")) for (JsonNode c : g.path("criteria")) scores.add(c.path("score").asDouble());
        assertThat(scores).hasSize(12).containsOnly(8.0);
    }

    @Test
    @IntegrationTestCase(id = "ITC347", function = FN_SHEET,
            description = "Verify that the total score is calculated by criterion weight while entering scores",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit 10 for \"" + DEMO_CRITERION + "\" (weight 15%) and 9 for the other 11 criteria.\n"
                    + "3. Call GET /defense-assignment/{assignment of 99B14003}/council-evaluation.",
            expected = "1. Both APIs return HTTP 200 with code = 1000.\n"
                    + "2. The database stores the total 9.15 (9 × 85% + 10 × 15%); the sheet returns the rounded total 9.2.",
            precondition = PRE_NEW)
    void ITC347_weightedTotal() throws Exception {
        Map<String, BigDecimal> scores = all("9");
        scores.put(DEMO_CRITERION, new BigDecimal("10"));
        expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, scores, COMMENT, true), 200, 1000);
        assertThat((BigDecimal) sheetOf(NEW_CODE, SECRETARY).get("total_score")).isEqualByComparingTo("9.15");
        JsonNode sheet = expect(getEvaluation(cookieOfTeacher(SECRETARY), NEW_CODE), 200, 1000).path("data").path("sheet");
        assertThat(sheet.path("roundedTotalScore").asDouble()).isEqualTo(9.2);
    }

    // ================================================================ Lưu nháp

    @Test
    @IntegrationTestCase(id = "ITC348", function = FN_DRAFT,
            description = "Verify that a draft with a score greater than 10 is rejected",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to save a draft with 10.1 for \"" + TIME_CRITERION + "\".",
            expected = "1. The API returns HTTP 400 with code = 4000.\n2. The response message is \"" + MSG_SCORE_INVALID + "\".\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC348_draft_over10() throws Exception {
        assertInvalidDraftScore("10.1");
    }

    @Test
    @IntegrationTestCase(id = "ITC349", function = FN_DRAFT,
            description = "Verify that a draft with a negative score is rejected",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to save a draft with -0.1 for \"" + TIME_CRITERION + "\".",
            expected = "1. The API returns HTTP 400 with code = 4000.\n2. The response message is \"" + MSG_SCORE_INVALID + "\".\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC349_draft_negative() throws Exception {
        assertInvalidDraftScore("-0.1");
    }

    @Test
    @IntegrationTestCase(id = "ITC350", function = FN_DRAFT,
            description = "Verify that a draft with a score of 2 decimal places is rejected",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to save a draft with 8.25 for \"" + TIME_CRITERION + "\".",
            expected = "1. The API returns HTTP 400 with code = 4000.\n2. The response message is \"" + MSG_SCORE_INVALID + "\".\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC350_draft_twoDecimals() throws Exception {
        assertInvalidDraftScore("8.25");
    }

    @Test
    @IntegrationTestCase(id = "ITC358", function = FN_DRAFT,
            description = "Verify that the Secretary can save a draft with only some criteria graded (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to save a draft with 8.5 for \"" + TIME_CRITERION + "\" and the comment \"  " + COMMENT + "  \".\n"
                    + "3. Call GET /defense-assignment/{assignment of 99B14003}/council-evaluation.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n2. The response message is \"" + MSG_DRAFT + "\".\n"
                    + "3. The database stores a DRAFT sheet of the Secretary without total score, with 1 graded criterion and the trimmed comment.\n"
                    + "4. The sheet returns DRAFT with 8.5 for \"" + TIME_CRITERION + "\".",
            precondition = PRE_NEW)
    void ITC358_secretaryDraft() throws Exception {
        assertDraft(SECRETARY);
        JsonNode sheet = expect(getEvaluation(cookieOfTeacher(SECRETARY), NEW_CODE), 200, 1000).path("data").path("sheet");
        assertThat(sheet.path("status").asText()).isEqualTo("DRAFT");
        assertThat(scoreOf(sheet, TIME_CRITERION)).isEqualTo(8.5);
    }

    @Test
    @IntegrationTestCase(id = "ITC359", function = FN_DRAFT,
            description = "Verify that the Chairperson can save a draft with only some criteria graded (MockMvc only)",
            procedure = LOGIN_CHAIR + "2. Call " + PUT_NEW + " to save a draft with 8.5 for \"" + TIME_CRITERION + "\" and the comment \"  " + COMMENT + "  \".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n2. The response message is \"" + MSG_DRAFT + "\".\n"
                    + "3. The database stores a DRAFT sheet of the Chairperson without total score, with 1 graded criterion and the trimmed comment.",
            precondition = PRE_NEW)
    void ITC359_chairDraft() throws Exception {
        assertDraft(CHAIR);
    }

    @Test
    @IntegrationTestCase(id = "ITC360", function = FN_DRAFT,
            description = "Verify that a Council Member can save a draft with only some criteria graded (MockMvc only)",
            procedure = LOGIN_MEMBER + "2. Call " + PUT_NEW + " to save a draft with 8.5 for \"" + TIME_CRITERION + "\" and the comment \"  " + COMMENT + "  \".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n2. The response message is \"" + MSG_DRAFT + "\".\n"
                    + "3. The database stores a DRAFT sheet of the Council Member without total score, with 1 graded criterion and the trimmed comment.",
            precondition = PRE_NEW)
    void ITC360_memberDraft() throws Exception {
        assertDraft(MEMBER_1);
    }

    @Test
    @IntegrationTestCase(id = "ITC361", function = FN_DRAFT,
            description = "Verify that saving a draft after submitting turns the sheet back to draft and removes its score (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit 8 for every criterion.\n"
                    + "3. Call " + PUT_NEW + " to save a draft with 7 for \"" + TIME_CRITERION + "\" only.",
            expected = "1. Both APIs return HTTP 200 with code = 1000.\n2. The response message of step 3 is \"" + MSG_DRAFT + "\".\n"
                    + "3. The database stores 1 DRAFT sheet of the Secretary without total score and submission time, with 1 graded criterion.",
            precondition = PRE_NEW)
    void ITC361_submitThenDraft() throws Exception {
        Cookie c = cookieOfTeacher(SECRETARY);
        expect(save(c, NEW_CODE, all("8"), COMMENT, true), 200, 1000);
        JsonNode res = expect(save(c, NEW_CODE, one(TIME_CRITERION, "7"), COMMENT, false), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo(MSG_DRAFT);
        Map<String, Object> db = sheetOf(NEW_CODE, SECRETARY);
        assertThat(db.get("status")).isEqualTo("DRAFT");
        assertThat(db.get("total_score")).isNull();
        assertThat(db.get("submitted_at")).isNull();
        assertThat(((Number) db.get("details")).intValue()).isEqualTo(1);
        assertThat(countSheets(NEW_CODE)).isEqualTo(1);
    }

    // ================================================================ Nộp phiếu

    @Test
    @IntegrationTestCase(id = "ITC351", function = FN_SUBMIT,
            description = "Verify that a sheet without any score and comment cannot be submitted",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit without any score and comment.",
            expected = "1. The API returns HTTP 400 with code = 3119.\n2. The response message is \"" + MSG_INCOMPLETE + "\".\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC351_submit_empty() throws Exception {
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, Collections.emptyMap(), null, true), 400, 3119);
        assertThat(res.path("message").asText()).isEqualTo(MSG_INCOMPLETE);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC352", function = FN_SUBMIT,
            description = "Verify that a sheet with one criterion left blank cannot be submitted",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit the comment \"" + COMMENT + "\" and 8 for every criterion except \"" + TIME_CRITERION + "\".",
            expected = "1. The API returns HTTP 400 with code = 3119.\n2. The response message is \"" + MSG_INCOMPLETE + "\".\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC352_submit_oneBlank() throws Exception {
        Map<String, BigDecimal> scores = all("8");
        scores.put(TIME_CRITERION, null);
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, scores, COMMENT, true), 400, 3119);
        assertThat(res.path("message").asText()).isEqualTo(MSG_INCOMPLETE);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC353", function = FN_SUBMIT,
            description = "Verify that choosing to review again in the confirmation dialog does not submit the sheet",
            procedure = "1. Log in as the Secretary of the council.\n2. Open the council \"HD KTPM 01\" and select the \"Chấm điểm\" tab.\n"
                    + "3. Select the student \"SV3 Test Mới\" (99B14003).\n4. Enter the comment \"" + COMMENT + "\" and 8 for every criterion, click \"Lưu & Gửi điểm chính thức\".\n5. Click \"Xem lại\".",
            expected = "1. The dialog \"Xác nhận gửi điểm bảo vệ\" shows \"SV3 Test Mới (99B14003)\", \"KTPM202601 · Thư ký\", the score 8.0 and the average of the examiners \"7.5 điểm\"; no deviation warning is displayed.\n"
                    + "2. After clicking \"Xem lại\", the dialog is closed and the entered comment and scores are kept.\n"
                    + "3. The API PUT /defense-assignment/{assignment of 99B14003}/council-evaluation is not called.\n4. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC353_uiOnly_confirmDialog() {
        uiOnly();
    }

    @Test
    @IntegrationTestCase(id = "ITC354", function = FN_SUBMIT,
            description = "Verify that a score deviating by 1.5 or more is only warned and still counted (backend calculation; the warning text on screen is checked by Playwright)",
            procedure = LOGIN_MEMBERS + "2. Call " + PUT_NEW + " to submit 8 for every criterion (Chairperson), 5 (Secretary), 8 (Council Member \"Lê Văn Khoa\").\n"
                    + "3. Log in as the Secretary and call GET /defense-score/{assignment of 99B14003}.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n"
                    + "2. The score 5.0 of the Secretary is marked as deviated by 2.00 (step COUNCIL).\n"
                    + "3. The council score is 7.0 and the final score is 7.3, both count the deviated score; the database stores the same scores.",
            precondition = PRE_CALC)
    void ITC354_deviationCounted() throws Exception {
        submitAdvisor("8");
        submit(CHAIR, "8");
        submit(SECRETARY, "5");
        submit(MEMBER_1, "8");
        JsonNode board = scoreBoard(SECRETARY, NEW_CODE);
        JsonNode mine = entry(board, SECRETARY);
        assertThat(mine.path("deviated").asBoolean()).isTrue();
        assertThat(mine.path("deviation").asDouble()).isEqualTo(2.0);
        assertThat(mine.path("deviationStep").asText()).isEqualTo("COUNCIL");
        // TB HĐ = (8+5+8)/3 = 7.0; Tổng kết = (8 + 7.5 + 7.5 + 8 + 5 + 8)/6 = 7.33
        assertScores(board, "7.0", "7.3", "PASSED");
    }

    @Test
    @IntegrationTestCase(id = "ITC362", function = FN_SUBMIT,
            description = "Verify that the Chairperson can submit a fully graded council grading sheet (MockMvc only)",
            procedure = LOGIN_CHAIR + "2. Call " + PUT_NEW + " to submit the comment \"" + COMMENT + "\" and 8 for every criterion.\n"
                    + "3. Call GET /defense-council/{HD KTPM 01}/council-evaluation.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. The response message of step 2 is \"" + MSG_SUBMIT + "\".\n"
                    + "3. The database stores a SUBMITTED sheet of the Chairperson with 12 scores, total 8.0, the comment, the submission time and the sheet file.\n"
                    + "4. The list shows 99B14003 as SUBMITTED with 8.0.",
            precondition = PRE_NEW)
    void ITC362_chairSubmit() throws Exception {
        assertSubmit(CHAIR);
    }

    @Test
    @IntegrationTestCase(id = "ITC363", function = FN_SUBMIT,
            description = "Verify that the Secretary can submit a fully graded council grading sheet (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit the comment \"" + COMMENT + "\" and 8 for every criterion.\n"
                    + "3. Call GET /defense-council/{HD KTPM 01}/council-evaluation.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. The response message of step 2 is \"" + MSG_SUBMIT + "\".\n"
                    + "3. The database stores a SUBMITTED sheet of the Secretary with 12 scores, total 8.0, the comment, the submission time and the sheet file.\n"
                    + "4. The list shows 99B14003 as SUBMITTED with 8.0.",
            precondition = PRE_NEW)
    void ITC363_secretarySubmit() throws Exception {
        assertSubmit(SECRETARY);
    }

    @Test
    @IntegrationTestCase(id = "ITC364", function = FN_SUBMIT,
            description = "Verify that a Council Member can submit a fully graded council grading sheet (MockMvc only)",
            procedure = LOGIN_MEMBER + "2. Call " + PUT_NEW + " to submit the comment \"" + COMMENT + "\" and 8 for every criterion.\n"
                    + "3. Call GET /defense-council/{HD KTPM 01}/council-evaluation.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. The response message of step 2 is \"" + MSG_SUBMIT + "\".\n"
                    + "3. The database stores a SUBMITTED sheet of the Council Member with 12 scores, total 8.0, the comment, the submission time and the sheet file.\n"
                    + "4. The list shows 99B14003 as SUBMITTED with 8.0.",
            precondition = PRE_NEW)
    void ITC364_memberSubmit() throws Exception {
        assertSubmit(MEMBER_1);
    }

    @Test
    @IntegrationTestCase(id = "ITC365", function = FN_SUBMIT,
            description = "Verify that a submitted sheet can be changed and submitted again while the defense is not completed (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit 8 for every criterion.\n3. Call " + PUT_NEW + " to submit 6.5 for every criterion.",
            expected = "1. Both APIs return HTTP 200 with code = 1000.\n2. The response message of step 3 is \"" + MSG_SUBMIT + "\".\n"
                    + "3. The database still has 1 SUBMITTED sheet of the Secretary, with 12 scores and total 6.5.",
            precondition = PRE_NEW)
    void ITC365_resubmit() throws Exception {
        submit(SECRETARY, "8");
        JsonNode res = submit(SECRETARY, "6.5");
        assertThat(res.path("message").asText()).isEqualTo(MSG_SUBMIT);
        Map<String, Object> db = sheetOf(NEW_CODE, SECRETARY);
        assertThat(db.get("status")).isEqualTo("SUBMITTED");
        assertThat((BigDecimal) db.get("total_score")).isEqualByComparingTo("6.5");
        assertThat(((Number) db.get("details")).intValue()).isEqualTo(12);
        assertThat(countSheets(NEW_CODE)).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(id = "ITC366", function = FN_SUBMIT,
            description = "Verify that the minimum score 0 is accepted for every criterion (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit 0 for every criterion.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n2. The response message is \"" + MSG_SUBMIT + "\".\n"
                    + "3. The database stores a SUBMITTED sheet with 12 scores and total 0.",
            precondition = PRE_NEW)
    void ITC366_submit_min() throws Exception {
        assertThat(submit(SECRETARY, "0").path("message").asText()).isEqualTo(MSG_SUBMIT);
        assertSubmittedTotal("0");
    }

    @Test
    @IntegrationTestCase(id = "ITC367", function = FN_SUBMIT,
            description = "Verify that the maximum score 10 is accepted for every criterion (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit 10 for every criterion.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n2. The response message is \"" + MSG_SUBMIT + "\".\n"
                    + "3. The database stores a SUBMITTED sheet with 12 scores and total 10.",
            precondition = PRE_NEW)
    void ITC367_submit_max() throws Exception {
        assertThat(submit(SECRETARY, "10").path("message").asText()).isEqualTo(MSG_SUBMIT);
        assertSubmittedTotal("10");
    }

    @Test
    @IntegrationTestCase(id = "ITC368", function = FN_SUBMIT,
            description = "Verify that a criterion outside the council rubric is rejected (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " with 8 for a criterion that does not belong to the council rubric.",
            expected = "1. The API returns HTTP 400 with code = 3134.\n2. The response message is \"" + MSG_CRITERIA_INVALID + "\".\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC368_unknownCriterion() throws Exception {
        JsonNode res = expect(saveRaw(cookieOfTeacher(SECRETARY), assignmentIds.get(NEW_CODE),
                List.of(item(UUID.randomUUID().toString(), "8")), false), 400, 3134);
        assertThat(res.path("message").asText()).isEqualTo(MSG_CRITERIA_INVALID);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC369", function = FN_SUBMIT,
            description = "Verify that a criterion graded twice in one request is rejected (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " with 8 and 9 for the same criterion \"" + TIME_CRITERION + "\".",
            expected = "1. The API returns HTTP 400 with code = 3134.\n2. The response message is \"" + MSG_CRITERIA_INVALID + "\".\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC369_duplicatedCriterion() throws Exception {
        String id = criteria.get(TIME_CRITERION);
        JsonNode res = expect(saveRaw(cookieOfTeacher(SECRETARY), assignmentIds.get(NEW_CODE),
                List.of(item(id, "8"), item(id, "9")), false), 400, 3134);
        assertThat(res.path("message").asText()).isEqualTo(MSG_CRITERIA_INVALID);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC370", function = FN_SUBMIT,
            description = "Verify that a score without the criterion is rejected (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " with the score 8 but without the criterion.",
            expected = "1. The API returns HTTP 400 with code = 4000.\n2. The response message is \"Mã tiêu chí chấm không được để trống\".\n3. " + NO_WRITE,
            precondition = PRE_NEW)
    void ITC370_missingCriterionId() throws Exception {
        JsonNode res = expect(saveRaw(cookieOfTeacher(SECRETARY), assignmentIds.get(NEW_CODE),
                List.of(item(null, "8")), false), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Mã tiêu chí chấm không được để trống");
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC371", function = FN_SUBMIT,
            description = "Verify that a sheet of a student who has completed the defense cannot be changed (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call PUT /defense-assignment/{assignment of 99B14001}/council-evaluation to submit 10 for every criterion.",
            expected = "1. The API returns HTTP 409 with code = 3149.\n2. The response message is \"" + MSG_NOT_ALLOWED + "\".\n"
                    + "3. The sheet of the Secretary for 99B14001 is unchanged in the database.",
            precondition = PRE_DONE)
    void ITC371_completedStudent() throws Exception {
        Map<String, Object> before = sheetOf(DONE_CODE, SECRETARY);
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), DONE_CODE, all("10"), COMMENT, true), 409, 3149);
        assertThat(res.path("message").asText()).isEqualTo(MSG_NOT_ALLOWED);
        assertThat(sheetOf(DONE_CODE, SECRETARY)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC372", function = FN_SUBMIT,
            description = "Verify that a student who has not passed the review cannot be graded by the council (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call PUT /defense-assignment/{assignment of 2251190001}/council-evaluation to submit 8 for every criterion.",
            expected = "1. The API returns HTTP 409 with code = 3149.\n2. The response message is \"" + MSG_NOT_ALLOWED + "\".\n"
                    + "3. The database has no council grading sheet of 2251190001.",
            precondition = PRE_COUNCIL + "3. Student 2251190001 is assigned to the council but has not passed the review.")
    void ITC372_notReviewedStudent() throws Exception {
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NOT_REVIEWED_CODE, all("8"), COMMENT, true), 409, 3149);
        assertThat(res.path("message").asText()).isEqualTo(MSG_NOT_ALLOWED);
        assertThat(countSheets(NOT_REVIEWED_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC373", function = FN_SUBMIT,
            description = "Verify that grading is rejected when the council has not been published (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit 8 for every criterion.",
            expected = "1. The API returns HTTP 409 with code = 3121.\n2. The response message is \"Hội đồng chưa được công bố\".\n3. " + NO_WRITE,
            precondition = PRE_NEW + "\n5. \"HD KTPM 01\" is in DRAFT status (instead of published).")
    void ITC373_councilNotPublished() throws Exception {
        assertThat(jdbcTemplate.update("UPDATE defense_council SET status = 'DRAFT' WHERE code = ?", COUNCIL_CODE)).isEqualTo(1);
        entityManager.clear();
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, all("8"), COMMENT, true), 409, 3121);
        assertThat(res.path("message").asText()).isEqualTo("Hội đồng chưa được công bố");
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC374", function = FN_SUBMIT,
            description = "Verify that grading is rejected when the semester has no council rubric (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit 8 for every criterion.",
            expected = "1. The API returns HTTP 409 with code = 3147.\n2. The response message is \"Học kỳ chưa được cấu hình Rubric phiếu Hội đồng\".\n3. " + NO_WRITE,
            precondition = PRE_NEW + "\n5. The semester has no council rubric (instead of a rubric with 12 criteria).")
    void ITC374_noRubric() throws Exception {
        assertThat(jdbcTemplate.update("UPDATE semester SET council_template_id = NULL "
                + "WHERE id = (SELECT semester_id FROM defense_council WHERE code = ?)", COUNCIL_CODE)).isEqualTo(1);
        entityManager.clear();
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, all("8"), COMMENT, true), 409, 3147);
        assertThat(res.path("message").asText()).isEqualTo("Học kỳ chưa được cấu hình Rubric phiếu Hội đồng");
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC375", function = FN_SUBMIT,
            description = "Verify that grading is rejected when the period for organizing the defense council has not been configured (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call " + PUT_NEW + " to submit 8 for every criterion.",
            expected = "1. The API returns HTTP 400 with code = 3064.\n"
                    + "2. The response message states that the period \"chưa được thiết lập cho học kỳ này\".\n3. " + NO_WRITE,
            precondition = PRE_NEW + "\n5. The period for organizing the defense council has no start and end time (instead of open).")
    void ITC375_periodNotConfigured() throws Exception {
        assertThat(jdbcTemplate.update("DELETE sd FROM semester_deadlines sd JOIN deadline_templates t ON t.id = sd.template_id "
                + "WHERE t.code = 'TO_CHUC_HOI_DONG_BAO_VE' AND sd.semester_id = (SELECT semester_id FROM defense_council WHERE code = ?)",
                COUNCIL_CODE)).isEqualTo(1);
        entityManager.clear();
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, all("8"), COMMENT, true), 400, 3064);
        assertThat(res.path("message").asText()).endsWith("chưa được thiết lập cho học kỳ này");
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @IntegrationTestCase(id = "ITC376", function = FN_SUBMIT,
            description = "Verify that grading a student assignment that does not exist is rejected (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call PUT /defense-assignment/{assignment that does not exist}/council-evaluation.",
            expected = "1. The API returns HTTP 404 with code = 3111.\n2. The response message is \"Không tìm thấy phân công sinh viên trong Hội đồng\".",
            precondition = PRE_COUNCIL + "3. The assignment in the request does not exist.")
    void ITC376_assignmentNotFound() throws Exception {
        JsonNode res = expect(saveRaw(cookieOfTeacher(SECRETARY), UUID.randomUUID().toString(), List.of(), false), 404, 3111);
        assertThat(res.path("message").asText()).isEqualTo("Không tìm thấy phân công sinh viên trong Hội đồng");
    }

    // ================================================================ Xuất phiếu

    @Test
    @IntegrationTestCase(id = "ITC355", function = FN_EXPORT,
            description = "Verify that the Secretary can export the submitted council grading sheet to a .docx file",
            procedure = LOGIN_SEC + "2. Call GET /defense-assignment/{assignment of 99B14001}/council-evaluation/export.",
            expected = "1. The API GET /defense-assignment/{assignment of 99B14001}/council-evaluation/export returns HTTP 200 with a Word (.docx) file.\n"
                    + "2. The file is named \"Phiếu chấm tóm tắt Rubric - TVHĐ - 99B14001.docx\" and is a valid .docx file.",
            precondition = PRE_DONE)
    void ITC355_export() throws Exception {
        MvcResult result = mockMvc.perform(get(evaluationPath(DONE_CODE) + "/export").cookie(cookieOfTeacher(SECRETARY))).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentType()).startsWith("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        String name = org.springframework.http.ContentDisposition.parse(result.getResponse().getHeader("Content-Disposition")).getFilename();
        assertThat(Normalizer.normalize(name, Normalizer.Form.NFC)).isEqualTo("Phiếu chấm tóm tắt Rubric - TVHĐ - 99B14001.docx");
        // File .docx là zip: 2 byte đầu "PK"
        assertThat(new String(result.getResponse().getContentAsByteArray(), 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");
    }

    // ================================================================ Tổng hợp

    @Test
    @IntegrationTestCase(id = "ITC356", function = FN_SUMMARY,
            description = "Verify that the Secretary can view the scores of all graders and the calculated council score and final score",
            procedure = LOGIN_SEC + "2. Call GET /defense-council/{HD KTPM 01}/defense-score.",
            expected = "1. The API GET /defense-council/{council}/defense-score returns HTTP 200 with code = 1000 and 3 students.\n"
                    + "2. 99B14001 has supervisor 8.0, examiners 7.0 and 5.6, council scores 8.0 (Chairperson), 8.0 (Secretary) and 9.0, 8.0, 6.0 (members), council average 7.8, final score 7.5 and PASSED; the scores 5.6 and 6.0 are marked as deviated but still counted.\n"
                    + "3. 99B14003 has 5 council members not graded and the result PENDING.\n"
                    + "4. The council scores match the submitted sheets stored in the database.",
            precondition = PRE_BOARD)
    void ITC356_summary() throws Exception {
        Map<String, JsonNode> items = summary(SECRETARY);
        assertThat(items.keySet()).containsExactlyInAnyOrder(DONE_CODE, FAIL_CODE, NEW_CODE);
        JsonNode board = items.get(DONE_CODE).path("board");
        assertThat(board.path("advisor").path("score").asDouble()).isEqualTo(8.0);
        assertThat(board.path("examiners").get(0).path("score").asDouble()).isEqualTo(7.0);
        assertThat(board.path("examiners").get(1).path("score").asDouble()).isEqualTo(5.6);
        assertThat(board.path("examiners").get(1).path("deviated").asBoolean()).isTrue();
        assertThat(board.path("council").get(0).path("teacherName").asText()).isEqualTo(CHAIR);
        assertThat(board.path("council").get(1).path("teacherName").asText()).isEqualTo(SECRETARY);
        Map<String, Double> expected = Map.of(CHAIR, 8.0, SECRETARY, 8.0, MEMBER_1, 9.0, MEMBER_2, 8.0, MEMBER_3, 6.0);
        for (Map.Entry<String, Double> e : expected.entrySet()) {
            JsonNode entry = entry(board, e.getKey());
            assertThat(entry.path("score").asDouble()).as(e.getKey()).isEqualTo(e.getValue());
            assertThat((BigDecimal) sheetOf(DONE_CODE, e.getKey()).get("total_score")).isEqualByComparingTo(entry.path("score").decimalValue());
            assertThat(entry.path("deviated").asBoolean()).as(e.getKey()).isEqualTo(MEMBER_3.equals(e.getKey()));
        }
        assertThat(board.path("councilScore").asDouble()).isEqualTo(7.8);
        assertThat(board.path("finalScore").asDouble()).isEqualTo(7.5);
        assertThat(board.path("result").asText()).isEqualTo("PASSED");
        JsonNode fresh = items.get(NEW_CODE).path("board");
        assertThat(fresh.path("council")).hasSize(5).allSatisfy(c -> assertThat(c.path("status").asText()).isEqualTo("NOT_STARTED"));
        assertThat(fresh.path("result").asText()).isEqualTo("PENDING");
    }

    @Test
    @IntegrationTestCase(id = "ITC357", function = FN_SUMMARY,
            description = "Verify that the score summary describes a deviated score as warned and still counted",
            procedure = "1. Log in as the Secretary of the council.\n2. Open the council \"HD KTPM 01\" and select the \"Tổng hợp\" tab.",
            expected = "1. The API GET /defense-council/{council}/defense-score returns HTTP 200 with code = 1000; 99B14001 has a deviated score and the council average 7.8 counts all 5 scores.\n"
                    + "2. The description of the summary does not state that the deviated score is removed from the average.",
            precondition = PRE_BOARD)
    void ITC357_uiOnly_summaryNote() {
        uiOnly();
    }

    // ================================================================ Tính điểm

    @Test
    @IntegrationTestCase(id = "ITC377", function = FN_CALC,
            description = "Verify that the council score and the final score are not calculated with fewer than 3 council sheets (MockMvc only)",
            procedure = LOGIN_MEMBERS + "2. Call " + PUT_NEW + " to submit 8 for every criterion (Chairperson) and 8 (Secretary).\n"
                    + "3. Log in as the Secretary and call GET /defense-score/{assignment of 99B14003}.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. 2 sheets are submitted, the result is PENDING, no council score and final score is returned.\n"
                    + "3. The database stores no council score and no final score for 99B14003.",
            precondition = PRE_CALC)
    void ITC377_twoSheets() throws Exception {
        submitAdvisor("8");
        submit(CHAIR, "8");
        submit(SECRETARY, "8");
        JsonNode board = scoreBoard(SECRETARY, NEW_CODE);
        assertThat(board.path("submittedCouncilCount").asInt()).isEqualTo(2);
        assertThat(board.path("result").asText()).isEqualTo("PENDING");
        assertThat(board.path("councilScore").isNull()).isTrue();
        assertThat(board.path("finalScore").isNull()).isTrue();
        Map<String, Object> db = thesisScore(NEW_CODE);
        assertThat(db.get("council_score")).isNull();
        assertThat(db.get("final_score")).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC378", function = FN_CALC,
            description = "Verify that the council score and the final score are calculated with exactly 3 council sheets (MockMvc only)",
            procedure = LOGIN_MEMBERS + "2. Call " + PUT_NEW + " to submit 8 for every criterion (Chairperson), 7 (Secretary), 9 (Council Member \"Lê Văn Khoa\").\n"
                    + "3. Log in as the Secretary and call GET /defense-score/{assignment of 99B14003}.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. The council score is 8.0, the final score is 7.8 (average of 1 supervisor, 2 examiner and 3 council scores) and the result is PASSED; absent members are not counted.\n"
                    + "3. The database stores the council score 8.0 and the final score 7.8.",
            precondition = PRE_CALC)
    void ITC378_threeSheets() throws Exception {
        submitAdvisor("8");
        submit(CHAIR, "8");
        submit(SECRETARY, "7");
        submit(MEMBER_1, "9");
        // (8 + 7.5 + 7.5 + 8 + 7 + 9) / 6 = 7.83
        assertScores(scoreBoard(SECRETARY, NEW_CODE), "8.0", "7.8", "PASSED");
    }

    @Test
    @IntegrationTestCase(id = "ITC379", function = FN_CALC,
            description = "Verify that all 5 council scores, including a deviated one, are counted in the council score and the final score (MockMvc only)",
            procedure = LOGIN_MEMBERS + "2. Call " + PUT_NEW + " to submit 8 for every criterion (Chairperson), 8 (Secretary), 9, 8 and 6 (3 Council Members).\n"
                    + "3. Log in as the Chairperson and call GET /defense-score/{assignment of 99B14003}.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. 5 sheets are submitted, a deviation is warned, only the score 6.0 is deviated (1.80).\n"
                    + "3. The council score is 7.8, the final score is 7.8 and the result is PASSED; the database stores the same scores.",
            precondition = PRE_CALC)
    void ITC379_fiveSheetsWithDeviation() throws Exception {
        submitAdvisor("8");
        submitFive("8", "8", "9", "8", "6");
        JsonNode board = scoreBoard(CHAIR, NEW_CODE);
        assertThat(board.path("submittedCouncilCount").asInt()).isEqualTo(5);
        assertThat(board.path("hasDeviation").asBoolean()).isTrue();
        assertThat(entry(board, MEMBER_3).path("deviation").asDouble()).isEqualTo(1.8);
        for (String name : List.of(CHAIR, SECRETARY, MEMBER_1, MEMBER_2, MEMBER_3)) {
            assertThat(entry(board, name).path("deviated").asBoolean()).as(name).isEqualTo(MEMBER_3.equals(name));
        }
        // TB HĐ = 39/5 = 7.8; Tổng kết = (8 + 7.5 + 7.5 + 39) / 8 = 7.75 -> 7.8
        assertScores(board, "7.8", "7.8", "PASSED");
    }

    @Test
    @IntegrationTestCase(id = "ITC380", function = FN_CALC,
            description = "Verify that the result is failed when the council score is below 5.5 even if the final score is 5.5 or more (MockMvc only)",
            procedure = LOGIN_MEMBERS + "2. Call " + PUT_NEW + " to submit 5 for every criterion (Chairperson), 5 (Secretary), 5 (Council Member \"Lê Văn Khoa\").\n"
                    + "3. Log in as the Secretary and call GET /defense-score/{assignment of 99B14003}.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. The council score is 5.0, the final score is 6.3 and the result is FAILED.\n"
                    + "3. The database stores the council score 5.0 and the final score 6.3.",
            precondition = PRE_CALC)
    void ITC380_councilBelowPass() throws Exception {
        submitAdvisor("8");
        submit(CHAIR, "5");
        submit(SECRETARY, "5");
        submit(MEMBER_1, "5");
        // (8 + 7.5 + 7.5 + 15) / 6 = 6.33
        assertScores(scoreBoard(SECRETARY, NEW_CODE), "5.0", "6.3", "FAILED");
    }

    // ================================================================ Bảng điểm theo vai trò

    @Test
    @IntegrationTestCase(id = "ITC381", function = FN_VISIBLE,
            description = "Verify that a Council Member only sees the own score before all 5 council sheets are submitted (MockMvc only)",
            procedure = LOGIN_MEMBERS + "2. Call " + PUT_NEW + " to submit 8 for every criterion (Chairperson) and 7 (Council Member \"Lý Thị Thanh Thảo\", not an examiner of the student).\n"
                    + "3. Log in as \"Lý Thị Thanh Thảo\" and call GET /defense-score/{assignment of 99B14003}.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. The own score 7.0 is returned; the score of the Chairperson is hidden and only the status SUBMITTED is returned.\n"
                    + "3. The scores of the examiners, the council score, the final score and the result are hidden.",
            precondition = PRE_NEW)
    void ITC381_memberLimited() throws Exception {
        submit(CHAIR, "8");
        submit(MEMBER_3, "7");
        JsonNode board = scoreBoard(MEMBER_3, NEW_CODE);
        assertThat(board.path("scoreHidden").asBoolean()).isTrue();
        assertThat(entry(board, MEMBER_3).path("score").asDouble()).isEqualTo(7.0);
        assertThat(entry(board, MEMBER_3).path("mine").asBoolean()).isTrue();
        assertThat(entry(board, CHAIR).path("status").asText()).isEqualTo("SUBMITTED");
        assertThat(entry(board, CHAIR).has("score")).isFalse();
        assertThat(board.path("examiners")).hasSize(2).allSatisfy(e -> assertThat(e.has("score")).isFalse());
        assertThat(board.path("councilScore").isNull()).isTrue();
        assertThat(board.path("finalScore").isNull()).isTrue();
        assertThat(board.path("result").isNull()).isTrue();
    }

    @Test
    @IntegrationTestCase(id = "ITC382", function = FN_VISIBLE,
            description = "Verify that a Council Member sees all scores when all 5 council sheets are submitted (MockMvc only)",
            procedure = LOGIN_MEMBERS + "2. Call " + PUT_NEW + " to submit 8, 8, 8, 8, 7 (5 council members).\n"
                    + "3. Log in as \"Lê Văn Khoa\" and call GET /defense-score/{assignment of 99B14003}.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. No score is hidden; the scores of all 5 council members are returned, the council score is 7.8.",
            precondition = PRE_CALC)
    void ITC382_memberFullAfterFive() throws Exception {
        submitAdvisor("8");
        submitFive("8", "8", "8", "8", "7");
        JsonNode board = scoreBoard(MEMBER_1, NEW_CODE);
        assertThat(board.path("scoreHidden").asBoolean()).isFalse();
        assertThat(board.path("council")).hasSize(5).allSatisfy(e -> assertThat(e.has("score")).isTrue());
        assertThat(entry(board, MEMBER_3).path("score").asDouble()).isEqualTo(7.0);
        assertThat(board.path("councilScore").asDouble()).isEqualTo(7.8);
    }

    @Test
    @IntegrationTestCase(id = "ITC383", function = FN_VISIBLE,
            description = "Verify that the Chairperson sees a submitted score immediately while a draft score stays hidden (MockMvc only)",
            procedure = LOGIN_MEMBERS + "2. Call " + PUT_NEW + " to submit 7 for every criterion (\"Lê Văn Khoa\") and to save a draft of 9 for every criterion (\"Hoàng Thị Yến\").\n"
                    + "3. Log in as the Chairperson and call GET /defense-score/{assignment of 99B14003}.",
            expected = "1. The APIs return HTTP 200 with code = 1000.\n2. The score 7.0 of \"Lê Văn Khoa\" is returned; \"Hoàng Thị Yến\" has the status DRAFT without score; 1 sheet is submitted.",
            precondition = PRE_NEW)
    void ITC383_chairFull() throws Exception {
        submit(MEMBER_1, "7");
        expect(save(cookieOfTeacher(MEMBER_2), NEW_CODE, all("9"), COMMENT, false), 200, 1000);
        JsonNode board = scoreBoard(CHAIR, NEW_CODE);
        assertThat(board.path("scoreHidden").asBoolean()).isFalse();
        assertThat(entry(board, MEMBER_1).path("score").asDouble()).isEqualTo(7.0);
        assertThat(entry(board, MEMBER_2).path("status").asText()).isEqualTo("DRAFT");
        assertThat(entry(board, MEMBER_2).has("score")).isFalse();
        assertThat(board.path("submittedCouncilCount").asInt()).isEqualTo(1);
    }

    // ================================================================ Bảng thử điểm

    @Test
    @IntegrationTestCase(id = "ITC384", function = FN_TRIAL,
            description = "Verify that the Chairperson can try a set of scores without saving it (MockMvc only)",
            procedure = LOGIN_CHAIR + "2. Call POST /defense-assignment/{assignment of 99B14003}/defense-score/trial with supervisor 8, examiners 7 and 5.6, council 8, 8, 9, 8, 6.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n2. The supervisor score is 8.0, the examiner score 6.3, the council score 7.8, the final score 7.5, the result PASSED with a deviation warning; "
                    + "only the examiner score 5.6 and the council score 6 are deviated.\n3. The sheets and the scores of 99B14003 are unchanged in the database.",
            precondition = PRE_NEW)
    void ITC384_trial() throws Exception {
        Map<String, Object> before = thesisScore(NEW_CODE);
        JsonNode d = expect(trial(cookieOfTeacher(CHAIR), List.of("8"), List.of("7", "5.6"), List.of("8", "8", "9", "8", "6")), 200, 1000).path("data");
        assertThat(d.path("advisorScore").asDouble()).isEqualTo(8.0);
        assertThat(d.path("examinerScore").asDouble()).isEqualTo(6.3);
        assertThat(d.path("councilScore").asDouble()).isEqualTo(7.8);
        assertThat(d.path("finalScore").asDouble()).isEqualTo(7.5);
        assertThat(d.path("result").asText()).isEqualTo("PASSED");
        assertThat(d.path("hasDeviation").asBoolean()).isTrue();
        assertThat(deviatedFlags(d.path("advisors"))).containsExactly(false);
        assertThat(deviatedFlags(d.path("examiners"))).containsExactly(false, true);
        assertThat(deviatedFlags(d.path("council"))).containsExactly(false, false, false, false, true);
        assertThat(countSheets(NEW_CODE)).isZero();
        assertThat(thesisScore(NEW_CODE)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC385", function = FN_TRIAL,
            description = "Verify that a trial with fewer than 3 council scores or a score greater than 10 is rejected (MockMvc only)",
            procedure = LOGIN_SEC + "2. Call POST /defense-assignment/{assignment of 99B14003}/defense-score/trial with supervisor 8, examiners 7 and 7, council 8, 8.\n"
                    + "3. Call the same API with council 8, 8, 10.1.",
            expected = "1. Both calls return HTTP 400 with code = 3181.\n2. The response message is \"" + MSG_TRIAL_INVALID + "\".",
            precondition = PRE_NEW)
    void ITC385_trialInvalid() throws Exception {
        Cookie c = cookieOfTeacher(SECRETARY);
        JsonNode few = expect(trial(c, List.of("8"), List.of("7", "7"), List.of("8", "8")), 400, 3181);
        assertThat(few.path("message").asText()).isEqualTo(MSG_TRIAL_INVALID);
        JsonNode over = expect(trial(c, List.of("8"), List.of("7", "7"), List.of("8", "8", "10.1")), 400, 3181);
        assertThat(over.path("message").asText()).isEqualTo(MSG_TRIAL_INVALID);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-113", scenario = "A student saves a council grading sheet",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = PUT_NEW + " with the Student session",
            then = "HTTP 403 with code = 2001 and message \"" + MSG_FORBIDDEN + "\"; 99B14003 still has no council grading sheet")
    void TC_SEC_113_student() throws Exception {
        JsonNode res = expect(save(cookieOfRole("STUDENT"), NEW_CODE, all("8"), COMMENT, false), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo(MSG_FORBIDDEN);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-114", scenario = "An anonymous user saves a council grading sheet",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No session cookie is sent",
            when = PUT_NEW,
            then = "HTTP 401 with code = 2000; 99B14003 still has no council grading sheet")
    void TC_SEC_114_anonymous() throws Exception {
        expect(save(null, NEW_CODE, all("8"), COMMENT, false), 401, 2000);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-115", scenario = "A lecturer outside the council saves a council grading sheet",
            roleSession = "Supervisor (SUPERVISOR) who is not a member of \"HD KTPM 01\", logged in", technique = Technique.EP,
            given = "Logged in with the account of a lecturer who is not a member of \"HD KTPM 01\"",
            when = PUT_NEW + " with that session",
            then = "HTTP 403 with code = 3120 and message \"Bạn không phải là thành viên của Hội đồng này\"; 99B14003 still has no council grading sheet")
    void TC_SEC_115_outsider() throws Exception {
        JsonNode res = expect(save(cookieOfOutsider(), NEW_CODE, all("8"), COMMENT, false), 403, 3120);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không phải là thành viên của Hội đồng này");
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-116", scenario = "A lecturer outside the council reads the score board of a student",
            roleSession = "Supervisor (SUPERVISOR) who is not a member of \"HD KTPM 01\", logged in", technique = Technique.ERROR_GUESSING,
            given = "Logged in with the account of a lecturer who is not a member of \"HD KTPM 01\"",
            when = "GET /defense-score/{assignment of 99B14001} with that session",
            then = "HTTP 403 with code = 2001 and message \"Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này\"; no score is returned")
    void TC_SEC_116_outsiderScoreBoard() throws Exception {
        JsonNode res = expect(getScoreBoard(cookieOfOutsider(), DONE_CODE), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền xem bảng điểm bảo vệ của sinh viên này");
        assertThat(res.hasNonNull("data")).isFalse();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-117", scenario = "A user with a tampered token saves a council grading sheet",
            roleSession = "Tampered token of the Secretary", technique = Technique.ERROR_GUESSING,
            given = "The session cookie of the Secretary has its signature modified",
            when = PUT_NEW + " with the tampered token",
            then = "HTTP 401 with code = 2000; 99B14003 still has no council grading sheet")
    void TC_SEC_117_tamperedToken() throws Exception {
        String[] p = cookieOfTeacher(SECRETARY).getValue().split("\\.");
        char replaced = p[2].charAt(10) == 'A' ? 'B' : 'A';
        String tampered = p[0] + "." + p[1] + "." + p[2].substring(0, 10) + replaced + p[2].substring(11);
        expect(save(new Cookie("access_token", tampered), NEW_CODE, all("8"), COMMENT, false), 401, 2000);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-118", scenario = "An administrator saves a council grading sheet (MockMvc only)",
            roleSession = "Administrator (ADMIN), logged in", technique = Technique.EP,
            given = "Logged in with an Administrator account",
            when = PUT_NEW + " with the Administrator session",
            then = "HTTP 403 with code = 2001 and message \"" + MSG_FORBIDDEN + "\"; 99B14003 still has no council grading sheet")
    void TC_SEC_118_admin() throws Exception {
        JsonNode res = expect(save(cookieOfRole("ADMIN"), NEW_CODE, all("8"), COMMENT, false), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo(MSG_FORBIDDEN);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-119", scenario = "A Council Member uses the trial of council scores (MockMvc only)",
            roleSession = "Council Member of \"HD KTPM 01\" (\"Lê Văn Khoa\"), logged in", technique = Technique.DECISION_TABLE,
            given = "Logged in with the account of a Council Member of \"HD KTPM 01\"",
            when = "POST /defense-assignment/{assignment of 99B14003}/defense-score/trial with valid scores",
            then = "HTTP 403 with code = 3146 and message \"Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này\"; no calculated score is returned")
    void TC_SEC_119_memberTrial() throws Exception {
        JsonNode res = expect(trial(cookieOfTeacher(MEMBER_1), List.of("8"), List.of("7", "7"), List.of("8", "8", "8")), 403, 3146);
        assertThat(res.path("message").asText()).isEqualTo("Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này");
        assertThat(res.hasNonNull("data")).isFalse();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-120", scenario = "The Secretary grades before the period for organizing the defense council opens (MockMvc only)",
            roleSession = "Secretary of \"HD KTPM 01\", logged in", technique = Technique.STATE_TRANSITION,
            given = "The period for organizing the defense council starts tomorrow",
            when = PUT_NEW + " to submit 8 for every criterion",
            then = "HTTP 403 with code = 3065 and a message stating that the period \"chưa bắt đầu\"; 99B14003 still has no council grading sheet")
    void TC_SEC_120_beforePeriod() throws Exception {
        setPeriod(LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2));
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, all("8"), COMMENT, true), 403, 3065);
        assertThat(res.path("message").asText()).contains("chưa bắt đầu");
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-121", scenario = "The Secretary grades after the period for organizing the defense council ends (MockMvc only)",
            roleSession = "Secretary of \"HD KTPM 01\", logged in", technique = Technique.STATE_TRANSITION,
            given = "The period for organizing the defense council ended yesterday",
            when = PUT_NEW + " to submit 8 for every criterion",
            then = "HTTP 403 with code = 3066 and a message stating that the period \"đã kết thúc\"; 99B14003 still has no council grading sheet")
    void TC_SEC_121_afterPeriod() throws Exception {
        setPeriod(LocalDateTime.now().minusDays(2), LocalDateTime.now().minusDays(1));
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, all("8"), COMMENT, true), 403, 3066);
        assertThat(res.path("message").asText()).contains("đã kết thúc");
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-122", scenario = "A student reads the council score board (MockMvc only)",
            roleSession = "Student (STUDENT), logged in", technique = Technique.ERROR_GUESSING,
            given = "Logged in with a Student account",
            when = "GET /defense-score/{assignment of 99B14001} with the Student session",
            then = "HTTP 403 with code = 2001 and message \"" + MSG_FORBIDDEN + "\"; no score is returned")
    void TC_SEC_122_studentScoreBoard() throws Exception {
        JsonNode res = expect(getScoreBoard(cookieOfRole("STUDENT"), DONE_CODE), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo(MSG_FORBIDDEN);
        assertThat(res.hasNonNull("data")).isFalse();
    }

    // ================================================================ kiểm tra dùng chung

    // Case chỉ có ý nghĩa trên giao diện: báo cáo ghi Pending, kết quả lấy từ Playwright
    private void uiOnly() {
        Assumptions.abort("UI-only case, take the result from the Playwright run");
    }

    private void assertInvalidDraftScore(String score) throws Exception {
        JsonNode res = expect(save(cookieOfTeacher(SECRETARY), NEW_CODE, one(TIME_CRITERION, score), COMMENT, false), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo(MSG_SCORE_INVALID);
        assertThat(countSheets(NEW_CODE)).isZero();
    }

    private void assertDraft(String teacher) throws Exception {
        JsonNode res = expect(save(cookieOfTeacher(teacher), NEW_CODE, one(TIME_CRITERION, "8.5"), "  " + COMMENT + "  ", false), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo(MSG_DRAFT);
        Map<String, Object> db = sheetOf(NEW_CODE, teacher);
        assertThat(db.get("status")).isEqualTo("DRAFT");
        assertThat(db.get("total_score")).isNull();
        assertThat(db.get("general_comment")).isEqualTo(COMMENT);
        assertThat(((Number) db.get("details")).intValue()).isEqualTo(1);
        assertThat(countSheets(NEW_CODE)).isEqualTo(1);
    }

    private void assertSubmit(String teacher) throws Exception {
        JsonNode res = submit(teacher, "8");
        assertThat(res.path("message").asText()).isEqualTo(MSG_SUBMIT);
        Map<String, Object> db = sheetOf(NEW_CODE, teacher);
        assertThat(db.get("status")).isEqualTo("SUBMITTED");
        assertThat((BigDecimal) db.get("total_score")).isEqualByComparingTo("8");
        assertThat(db.get("general_comment")).isEqualTo(COMMENT);
        assertThat(db.get("submitted_at")).isNotNull();
        assertThat(db.get("sheet_file_name")).isNotNull();
        assertThat(((Number) db.get("details")).intValue()).isEqualTo(12);
        JsonNode item = byCode(expect(getBoard(cookieOfTeacher(teacher)), 200, 1000).path("data").path("students")).get(NEW_CODE);
        assertThat(item.path("mySheetStatus").asText()).isEqualTo("SUBMITTED");
        assertThat(item.path("myScore").asDouble()).isEqualTo(8.0);
    }

    private void assertSubmittedTotal(String total) {
        Map<String, Object> db = sheetOf(NEW_CODE, SECRETARY);
        assertThat(db.get("status")).isEqualTo("SUBMITTED");
        assertThat((BigDecimal) db.get("total_score")).isEqualByComparingTo(total);
        assertThat(((Number) db.get("details")).intValue()).isEqualTo(12);
    }

    private void assertScores(JsonNode board, String council, String finalScore, String result) {
        assertThat(board.path("councilScore").decimalValue()).isEqualByComparingTo(council);
        assertThat(board.path("finalScore").decimalValue()).isEqualByComparingTo(finalScore);
        assertThat(board.path("result").asText()).isEqualTo(result);
        Map<String, Object> db = thesisScore(NEW_CODE);
        assertThat((BigDecimal) db.get("council_score")).isEqualByComparingTo(council);
        assertThat((BigDecimal) db.get("final_score")).isEqualByComparingTo(finalScore);
    }

    // ================================================================ gọi API

    private MvcResult getBoard(Cookie cookie) throws Exception {
        return mockMvc.perform(get("/defense-council/" + councilId + "/council-evaluation").cookie(cookie)).andReturn();
    }

    private MvcResult getEvaluation(Cookie cookie, String code) throws Exception {
        return mockMvc.perform(get(evaluationPath(code)).cookie(cookie)).andReturn();
    }

    private MvcResult getScoreBoard(Cookie cookie, String code) throws Exception {
        return mockMvc.perform(get("/defense-score/" + assignmentIds.get(code)).cookie(cookie)).andReturn();
    }

    private JsonNode scoreBoard(String teacher, String code) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return expect(getScoreBoard(cookieOfTeacher(teacher), code), 200, 1000).path("data");
    }

    private Map<String, JsonNode> summary(String teacher) throws Exception {
        MvcResult r = mockMvc.perform(get("/defense-council/" + councilId + "/defense-score").cookie(cookieOfTeacher(teacher))).andReturn();
        return byCode(expect(r, 200, 1000).path("data"));
    }

    private MvcResult save(Cookie cookie, String code, Map<String, BigDecimal> scores, String comment, boolean submit) throws Exception {
        List<Map<String, Object>> items = new ArrayList<>();
        scores.forEach((name, score) -> items.add(item(criteria.get(name), score == null ? null : score.toPlainString())));
        return saveRaw(cookie, assignmentIds.get(code), items, comment, submit);
    }

    private MvcResult saveRaw(Cookie cookie, String assignmentId, List<Map<String, Object>> items, boolean submit) throws Exception {
        return saveRaw(cookie, assignmentId, items, COMMENT, submit);
    }

    private MvcResult saveRaw(Cookie cookie, String assignmentId, List<Map<String, Object>> items, String comment, boolean submit) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("criteriaScores", items);
        req.put("generalComment", comment);
        req.put("submit", submit);
        return mockMvc.perform(withCookie(put("/defense-assignment/" + assignmentId + "/council-evaluation")
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(req)), cookie)).andReturn();
    }

    private JsonNode submit(String teacher, String score) throws Exception {
        return expect(save(cookieOfTeacher(teacher), NEW_CODE, all(score), COMMENT, true), 200, 1000);
    }

    private void submitFive(String chair, String secretary, String member1, String member2, String member3) throws Exception {
        submit(CHAIR, chair);
        submit(SECRETARY, secretary);
        submit(MEMBER_1, member1);
        submit(MEMBER_2, member2);
        submit(MEMBER_3, member3);
    }

    private MvcResult trial(Cookie cookie, List<String> advisors, List<String> examiners, List<String> council) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("advisorScores", advisors.stream().map(BigDecimal::new).toList());
        req.put("examinerScores", examiners.stream().map(BigDecimal::new).toList());
        req.put("councilScores", council.stream().map(BigDecimal::new).toList());
        return mockMvc.perform(post("/defense-assignment/" + assignmentIds.get(NEW_CODE) + "/defense-score/trial").cookie(cookie)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(req))).andReturn();
    }

    private String evaluationPath(String code) {
        return "/defense-assignment/" + assignmentIds.get(code) + "/council-evaluation";
    }

    private MockHttpServletRequestBuilder withCookie(MockHttpServletRequestBuilder req, Cookie cookie) {
        return cookie == null ? req : req.cookie(cookie);
    }

    // ================================================================ dữ liệu

    private Map<String, Object> item(String criterionId, String score) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("criteriaPublicId", criterionId);
        m.put("score", score == null ? null : new BigDecimal(score));
        return m;
    }

    private Map<String, BigDecimal> all(String score) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        criteria.keySet().forEach(name -> m.put(name, new BigDecimal(score)));
        return m;
    }

    private Map<String, BigDecimal> one(String criterion, String score) {
        Map<String, BigDecimal> m = new LinkedHashMap<>();
        m.put(criterion, new BigDecimal(score));
        return m;
    }

    // Đổi mốc TO_CHUC_HOI_DONG_BAO_VE trong transaction của test (rollback)
    private void setPeriod(LocalDateTime start, LocalDateTime end) {
        int updated = jdbcTemplate.update("UPDATE semester_deadlines sd JOIN deadline_templates t ON t.id = sd.template_id "
                + "SET sd.start_date = ?, sd.end_date = ? WHERE t.code = 'TO_CHUC_HOI_DONG_BAO_VE' "
                + "AND sd.semester_id = (SELECT semester_id FROM defense_council WHERE code = ?)", start, end, COUNCIL_CODE);
        assertThat(updated).as("Tiền điều kiện: học kỳ có mốc tổ chức Hội đồng bảo vệ").isEqualTo(1);
        entityManager.clear();
    }

    // Đặt phiếu GVHD của 99B14003 thành đã nộp trong transaction của test (rollback)
    private void submitAdvisor(String score) {
        int updated = jdbcTemplate.update("UPDATE evaluation_sheet e JOIN thesis_topic tt ON tt.id = e.thesis_topic_id "
                + "JOIN student s ON s.id = tt.student_id SET e.status = 'SUBMITTED', e.total_score = ?, e.submitted_at = NOW() "
                + "WHERE s.student_code = ? AND e.type = 'ADVISOR' AND e.evaluator_id = tt.lecturer_id", new BigDecimal(score), NEW_CODE);
        assertThat(updated).as("Tiền điều kiện: GVHD của 99B14003 có phiếu hướng dẫn").isEqualTo(1);
        entityManager.clear();
    }

    private int countSheets(String studentCode) {
        entityManager.flush();
        Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM evaluation_sheet e JOIN thesis_topic tt ON tt.id = e.thesis_topic_id "
                + "JOIN student s ON s.id = tt.student_id WHERE s.student_code = ? AND e.type = 'COUNCIL'", Integer.class, studentCode);
        return n == null ? 0 : n;
    }

    // Phiếu Hội đồng của một thành viên, đọc thẳng DB sau khi đẩy thay đổi JPA (vẫn rollback)
    private Map<String, Object> sheetOf(String studentCode, String teacher) {
        entityManager.flush();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT e.status, e.total_score, e.general_comment, e.submitted_at, "
                + "e.sheet_file_name, (SELECT COUNT(*) FROM evaluation_detail d WHERE d.sheet_id = e.id) AS details "
                + "FROM evaluation_sheet e JOIN thesis_topic tt ON tt.id = e.thesis_topic_id JOIN student s ON s.id = tt.student_id "
                + "JOIN teacher t ON t.id = e.evaluator_id JOIN account a ON a.id = t.account_id "
                + "WHERE s.student_code = ? AND e.type = 'COUNCIL' AND CONCAT(a.first_name, ' ', a.last_name) = ?", studentCode, teacher);
        assertThat(rows).as("Phiếu Hội đồng của " + teacher).hasSize(1);
        return rows.get(0);
    }

    private Map<String, Object> thesisScore(String studentCode) {
        entityManager.flush();
        return jdbcTemplate.queryForMap("SELECT ts.advisor_score, ts.examiner_score, ts.council_score, ts.final_score FROM thesis_score ts "
                + "JOIN thesis_topic tt ON tt.id = ts.thesis_topic_id JOIN student s ON s.id = tt.student_id WHERE s.student_code = ?", studentCode);
    }

    // ================================================================ đăng nhập

    private Cookie cookieOfTeacher(String fullName) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN teacher t ON t.account_id = a.id "
                + "JOIN defense_council_member m ON m.teacher_id = t.id JOIN defense_council dc ON dc.id = m.council_id "
                + "WHERE dc.code = ? AND CONCAT(a.first_name, ' ', a.last_name) = ?", Long.class, COUNCIL_CODE, fullName);
        assertThat(ids).as("Không có thành viên " + fullName).hasSize(1);
        return cookieOf(ids.get(0));
    }

    private Cookie cookieOfRole(String role) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = ? AND a.status = 1 AND (SELECT COUNT(*) FROM user_role x WHERE x.user_id = a.id) = 1 "
                + "ORDER BY a.id LIMIT 1", Long.class, role);
        assertThat(ids).as("Không có tài khoản chỉ có role " + role).hasSize(1);
        return cookieOf(ids.get(0));
    }

    private Cookie cookieOfOutsider() {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN teacher t ON t.account_id = a.id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = 'SUPERVISOR' AND a.status = 1 "
                + "AND NOT EXISTS (SELECT 1 FROM user_role x WHERE x.user_id = a.id AND x.role_name IN ('HEAD_OF_MAJOR', 'ADMIN')) "
                + "AND t.id NOT IN (SELECT m.teacher_id FROM defense_council_member m JOIN defense_council dc ON dc.id = m.council_id "
                + "WHERE dc.code = ?) ORDER BY a.id LIMIT 1", Long.class, COUNCIL_CODE);
        assertThat(ids).as("Không có giảng viên ngoài HD KTPM 01").hasSize(1);
        return cookieOf(ids.get(0));
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    // ================================================================ đọc JSON

    private Map<String, JsonNode> byCode(JsonNode list) {
        Map<String, JsonNode> m = new LinkedHashMap<>();
        for (JsonNode s : list) m.put(s.path("studentCode").asText(), s);
        return m;
    }

    private JsonNode entry(JsonNode board, String teacher) {
        for (JsonNode e : board.path("council")) if (teacher.equals(e.path("teacherName").asText())) return e;
        throw new AssertionError("Không có thành viên " + teacher + " trên bảng điểm");
    }

    private double scoreOf(JsonNode sheet, String criterion) {
        for (JsonNode g : sheet.path("groups")) {
            for (JsonNode c : g.path("criteria")) if (criterion.equals(c.path("name").asText())) return c.path("score").asDouble();
        }
        throw new AssertionError("Không có tiêu chí " + criterion);
    }

    private List<Boolean> deviatedFlags(JsonNode entries) {
        List<Boolean> flags = new ArrayList<>();
        for (JsonNode e : entries) flags.add(e.path("deviated").asBoolean());
        return flags;
    }

    private JsonNode expect(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }
}
