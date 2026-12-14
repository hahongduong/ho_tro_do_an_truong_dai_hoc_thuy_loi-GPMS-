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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) chức năng Chấm điểm phản biện của Giảng viên phản biện (/lecturer/defense/reviews).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/ChamDiemPhanBien.lecturer.spec.ts
 * (ITC386–ITC403, TC-SEC-123–TC-SEC-126); case mà Playwright kiểm tra ở giao diện thì ở đây kiểm tra API / dữ liệu tương ứng.
 * ITC404 trở đi CHỈ chạy ở đây: ghi thành công (phiếu, quyết định, mốc thời hạn) không có API hoàn tác nên không dọn được
 * khi chạy qua giao diện. Mỗi test nằm trong 1 transaction và tự rollback; Cloudinary được giả lập để không upload file thật.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Examiner Review Grading",
        sheet = "ChamDiemPhanBien",
        requirement = "Verify that an examiner views the rubric sheet, grades, saves drafts, submits the sheet, decides whether the student is eligible to defend and exports the grading sheet",
        description = "\"Phản biện\" screen (/lecturer/defense/reviews)",
        precondition = "An examiner assigned to review both a student not graded yet and a student with a submitted sheet exists in the current semester")
class ChamDiemPhanBienIntegrationTest {

    private static final String FN_VIEW = "View Examiner Grading Sheet";
    private static final String FN_SCORE = "Enter Rubric Scores";
    private static final String FN_DRAFT = "Save Draft Examiner Sheet";
    private static final String FN_SUBMIT = "Submit Examiner Sheet";
    private static final String FN_DECIDE = "Decide Defense Eligibility";
    private static final String FN_EXPORT = "Export Examiner Sheet";
    private static final String FN_RESULT = "Evaluate Review Result";
    private static final String FN_DEFENSE = "Edit Examiner Sheet During Defense";

    private static final String MSG_NOT_CONFIGURED = "Chưa thiết lập mốc 'Hạn nộp phiếu chấm phản biện' cho học kỳ của Hội đồng";
    private static final String MSG_SCORE = "Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân";
    private static final String MSG_INCOMPLETE = "Phải chấm đủ mọi tiêu chí trước khi nộp phiếu";
    private static final String MSG_COMMENT = "Vui lòng nhập nhận xét trước khi nộp phiếu";
    private static final String MSG_QUESTIONS = "Vui lòng nhập đủ Câu hỏi 1 và Câu hỏi 2 trước khi nộp phiếu phản biện";
    private static final String MSG_CRITERIA = "Tiêu chí chấm không thuộc Rubric của phiếu hoặc bị trùng";
    private static final String MSG_DECISION_INVALID = "Quyết định phản biện chỉ được là Đồng ý (APPROVED) hoặc Không đồng ý (REJECTED)";
    private static final String MSG_DECISION_NULL = "Quyết định phản biện không được để trống";
    private static final String MSG_LOCKED = "Sinh viên đã được xếp ca bảo vệ, đã hoàn tất hoặc không còn thực hiện đồ án, không thể thay đổi phản biện";
    private static final String MSG_DEFENSE_EDIT = "Trong buổi bảo vệ, Giảng viên phản biện chỉ được sửa điểm và nộp lại phiếu, không đổi quyết định phản biện";
    private static final String MSG_NOT_MINE = "Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này";
    private static final String MSG_DRAFT_OK = "Lưu nháp phiếu chấm phản biện thành công";
    private static final String MSG_SUBMIT_OK = "Nộp phiếu chấm phản biện thành công";
    private static final String MSG_DECIDE_OK = "Cập nhật quyết định phản biện thành công";

    private static final String COMMENT = "ITC Đồ án đạt yêu cầu, trình bày rõ ràng";
    private static final String Q1 = "ITC Vì sao chọn kiến trúc này?";
    private static final String Q2 = "ITC Hệ thống mở rộng như thế nào?";

    private static final String PRE_ASSIGNED = "1. The lecturer is assigned as an examiner of students in the ongoing semester.\n";
    private static final String PRE_CLOSED = PRE_ASSIGNED + "2. The \"Hạn nộp phiếu chấm phản biện\" milestone is not configured for the semester.\n";
    private static final String PRE_OPEN = PRE_ASSIGNED + "2. The examiner grading window is open.\n";
    private static final String NEW_STATE = "3. One assigned student has no examiner sheet from either examiner and both decisions are still PENDING.";
    private static final String DONE_STATE = "3. One assigned student already has a SUBMITTED examiner sheet from this lecturer.";
    private static final String PRE_NEW = PRE_CLOSED + NEW_STATE;
    private static final String PRE_DONE = PRE_CLOSED + DONE_STATE;
    private static final String PRE_OPEN_NEW = PRE_OPEN + NEW_STATE;
    private static final String PRE_OPEN_DONE = PRE_OPEN + DONE_STATE;
    private static final String PRE_SCHEDULED = PRE_ASSIGNED + "2. The student \"99B14003\" is scheduled for defense, and both examiners have submitted their sheets with 7.5 points.\n";

    private static final String OPEN_NEW = "1. Log in as an Examiner.\n2. Open the grading sheet of the student who has not been graded.\n";
    private static final String OPEN_DONE = "1. Log in as an Examiner.\n2. Open the grading sheet of the student whose sheet has been submitted.\n";
    private static final String OPEN_BOTH = "1. Log in as each of the 2 examiners of the student who has not been graded and open the grading sheet.\n";
    private static final String FULL_TEXT = "the comment \"" + COMMENT + "\", question 1 \"" + Q1 + "\", question 2 \"" + Q2 + "\"";
    private static final String NOT_STORED = "The database is unchanged: no examiner sheet, questions or decision is stored for the student.";
    private static final String DONE_KEPT = "The database keeps the submitted sheet, its status and scores unchanged.";
    private static final String PUT_OK = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 200 with code = 1000.\n2. The response message is \"";
    private static final String REJ_NOT_CONFIGURED = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 3064.\n"
            + "2. The response message is \"" + MSG_NOT_CONFIGURED + "\".\n3. ";
    private static final String REJ_SCORE = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 4000.\n"
            + "2. The response message is \"" + MSG_SCORE + "\".\n3. " + NOT_STORED;

    private static final String GVPB = "GVPB_NOP_BAN_MEM_NHAN_XET";
    private static final String DEFENSE = "TO_CHUC_HOI_DONG_BAO_VE";
    private static final String SCHEDULED_CODE = "99B14003";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    // Không upload / xóa file thật trên Cloudinary khi nộp phiếu
    @MockBean private CloudinaryFunction cloudinaryFunction;

    private Cookie examiner;
    private String semesterPublicId;
    private Slot fresh;
    private Slot other; // suất của GVPB còn lại, cùng sinh viên với fresh
    private Slot done;

    /** Một suất phản biện và GVPB giữ suất đó */
    private record Slot(String id, Long assignmentId, Long topicId, Long teacherId, Cookie cookie) {
    }

    @BeforeEach
    void setUp() throws Exception {
        when(cloudinaryFunction.uploadFile(any(byte[].class), anyString(), anyString()))
                .thenReturn(new CloudinaryUploadResult("https://itc.example/phieu.docx", "itc/phieu", 1L));
        when(cloudinaryFunction.deleteFile(anyString())).thenReturn(true);

        examiner = cookieOf(firstLong("SELECT m.head_account_id FROM major m JOIN account a ON a.id = m.head_account_id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE m.name = 'Kỹ thuật phần mềm' AND a.status = 1 AND ur.role_name = 'EXAMINER'"));
        JsonNode cur = expect(send(get("/semester/current"), examiner), 200, 1000).path("data");
        semesterPublicId = cur.has("publicId") ? cur.path("publicId").asText() : cur.path("id").asText();

        JsonNode mine = expect(send(get("/examiner-assignment/my").param("semesterId", semesterPublicId), examiner), 200, 1000).path("data");
        for (JsonNode a : mine) {
            boolean editable = a.path("editable").asBoolean();
            String sheet = a.path("sheetStatus").asText();
            JsonNode co = a.path("coExaminer");
            if (fresh == null && editable && a.path("sheetStatus").isNull() && "PENDING".equals(a.path("decision").asText())
                    && co.isObject() && co.path("sheetStatus").isNull() && "PENDING".equals(co.path("decision").asText())) {
                fresh = slot(a.path("examinerAssignmentPublicId").asText());
                other = slot(co.path("examinerAssignmentPublicId").asText());
            }
            if (done == null && editable && "SUBMITTED".equals(sheet)) done = slot(a.path("examinerAssignmentPublicId").asText());
        }
        assertThat(fresh).as("Cần sinh viên chưa chấm, có 2 GVPB đang chờ quyết định").isNotNull();
        assertThat(done).as("Cần sinh viên đã nộp phiếu, chưa xếp ca bảo vệ").isNotNull();
        assertThat(count("SELECT COUNT(*) FROM semester_deadlines sd JOIN deadline_templates t ON t.id = sd.template_id "
                + "JOIN semester s ON s.id = sd.semester_id WHERE t.code = ? AND s.public_id = UUID_TO_BIN(?)", GVPB, semesterPublicId))
                .as("Tiền điều kiện: chưa thiết lập mốc Hạn nộp phiếu chấm phản biện").isZero();
    }

    // ================================================================ Xem phiếu

    @Test
    @IntegrationTestCase(id = "ITC386", function = FN_VIEW,
            description = "Verify that an examiner can open the blank grading sheet of an assigned student who has not been graded",
            procedure = "1. Log in as an Examiner.\n2. Open the grading sheet page of the student who has not been graded.",
            expected = "1. The API GET /examiner-assignment/{id}/evaluation returns HTTP 200 with code = 1000, the correct student code, decision PENDING and no examiner score.\n"
                    + "2. Every Rubric criterion is returned without a score and the total weight is 100.\n3. " + NOT_STORED,
            precondition = PRE_NEW)
    void ITC386_viewBlankSheet() throws Exception {
        JsonNode ev = evaluation(fresh);
        assertThat(ev.path("studentCode").asText()).isEqualTo(studentCode(fresh));
        assertThat(ev.path("decision").asText()).isEqualTo("PENDING");
        assertThat(ev.path("examinerScore").isNumber()).isFalse();
        BigDecimal weight = BigDecimal.ZERO;
        for (JsonNode c : criteria(ev)) {
            assertThat(c.path("score").isNumber()).isFalse();
            weight = weight.add(c.path("weight").decimalValue());
        }
        assertThat(weight).isEqualByComparingTo("100");
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC387", function = FN_VIEW,
            description = "Verify that an examiner can review a submitted grading sheet with the saved scores, comment and questions",
            procedure = "1. Log in as an Examiner.\n2. Open the grading sheet page of the student whose sheet has been submitted.",
            expected = "1. The API GET /examiner-assignment/{id}/evaluation returns HTTP 200 with code = 1000 and sheet status SUBMITTED.\n"
                    + "2. The total score, each criterion score, the comment and the 2 questions match the database.\n3. " + DONE_KEPT,
            precondition = PRE_DONE)
    void ITC387_viewSubmittedSheet() throws Exception {
        Object before = state(done);
        JsonNode ev = evaluation(done);
        Map<String, Object> sheet = sheetRow(done);
        Map<String, Object> ea = slotRow(done);
        assertThat(ev.path("sheet").path("status").asText()).isEqualTo("SUBMITTED");
        assertThat(ev.path("sheet").path("totalScore").decimalValue()).isEqualByComparingTo((BigDecimal) sheet.get("total_score"));
        assertThat(ev.path("sheet").path("generalComment").asText(null)).isEqualTo(sheet.get("general_comment"));
        assertThat(ev.path("question1").asText(null)).isEqualTo(ea.get("question_1"));
        assertThat(ev.path("question2").asText(null)).isEqualTo(ea.get("question_2"));
        Map<String, BigDecimal> saved = scoresOf(done);
        assertThat(saved).isNotEmpty();
        for (JsonNode c : criteria(ev)) {
            assertThat(c.path("score").decimalValue()).isEqualByComparingTo(saved.get(c.path("criteriaPublicId").asText()));
        }
        assertThat(state(done)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC388", function = FN_VIEW,
            description = "Verify that the grading sheet is returned as not open when the grading window is not configured",
            procedure = "1. Log in as an Examiner.\n2. Open the grading sheet page of the student who has not been graded.",
            expected = "1. The API GET /examiner-assignment/{id}/evaluation returns HTTP 200 with code = 1000, with grading not open.\n2. " + NOT_STORED,
            precondition = PRE_NEW)
    void ITC388_viewWindowClosed() throws Exception {
        assertThat(evaluation(fresh).path("gradingOpen").asBoolean(true)).isFalse();
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC389", function = FN_VIEW,
            description = "Verify that opening the grading sheet of a non-existent examiner assignment shows an error",
            procedure = "1. Log in as an Examiner.\n2. Open the grading sheet page with an examiner assignment code that does not exist.",
            expected = "1. The API GET /examiner-assignment/{id}/evaluation returns HTTP 404 with code = 3127.\n"
                    + "2. The response message is \"Không tìm thấy phân công phản biện\".",
            precondition = PRE_ASSIGNED)
    void ITC389_viewNotFound() throws Exception {
        JsonNode res = expect(send(get("/examiner-assignment/00000000-0000-7000-8000-000000009999/evaluation"), examiner), 404, 3127);
        assertThat(res.path("message").asText()).isEqualTo("Không tìm thấy phân công phản biện");
    }

    // ================================================================ Nhập điểm

    @Test
    @IntegrationTestCase(id = "ITC390", function = FN_SCORE,
            description = "Verify that the total score follows the Rubric weights and is rounded to 1 decimal place",
            procedure = OPEN_NEW + "3. Enter \"8.5\" and \"7\" for the two criteria (weights 50% and 50%), " + FULL_TEXT + " and click \"Lưu\".",
            expected = PUT_OK + MSG_SUBMIT_OK + "\".\n3. The database stores the total score 7.75 for the sheet.\n"
                    + "4. The API GET /examiner-assignment/{id}/evaluation returns the rounded total score 7.8.",
            precondition = PRE_OPEN_NEW)
    void ITC390_totalByWeight() throws Exception {
        openGrading();
        saveOk(fresh, body(scores(fresh, "8.5", "7"), COMMENT, Q1, Q2, null, true), MSG_SUBMIT_OK);
        assertThat((BigDecimal) sheetRow(fresh).get("total_score")).isEqualByComparingTo("7.75");
        assertThat(evaluation(fresh).path("sheet").path("roundedTotalScore").decimalValue()).isEqualByComparingTo("7.8");
    }

    @Test
    @IntegrationTestCase(id = "ITC391", function = FN_SCORE,
            description = "Verify that a criterion score just above the maximum (10.1) is rejected when saving a draft",
            procedure = OPEN_NEW + "3. Enter \"10.1\" for the first criterion and click \"Lưu nháp\".",
            expected = REJ_SCORE, precondition = PRE_OPEN_NEW)
    void ITC391_scoreAboveMax() throws Exception {
        assertInvalidScore("10.1");
    }

    @Test
    @IntegrationTestCase(id = "ITC392", function = FN_SCORE,
            description = "Verify that a criterion score just below the minimum (-0.1) is rejected when saving a draft",
            procedure = OPEN_NEW + "3. Enter \"-0.1\" for the first criterion and click \"Lưu nháp\".",
            expected = REJ_SCORE, precondition = PRE_OPEN_NEW)
    void ITC392_scoreBelowMin() throws Exception {
        assertInvalidScore("-0.1");
    }

    @Test
    @IntegrationTestCase(id = "ITC393", function = FN_SCORE,
            description = "Verify that a criterion score with 2 decimal places (8.55) is rejected when saving a draft",
            procedure = OPEN_NEW + "3. Enter \"8.55\" for the first criterion and click \"Lưu nháp\".",
            expected = REJ_SCORE, precondition = PRE_OPEN_NEW)
    void ITC393_scoreTwoDecimals() throws Exception {
        assertInvalidScore("8.55");
    }

    // ================================================================ Lưu nháp

    @Test
    @IntegrationTestCase(id = "ITC394", function = FN_DRAFT,
            description = "Verify that saving a draft with the boundary scores 0 and 10 is rejected when the grading window is not configured",
            procedure = OPEN_NEW + "3. Enter \"0\" and \"10\" for the two criteria, enter the comment \"" + COMMENT + "\", leave both questions empty and click \"Lưu nháp\".",
            expected = REJ_NOT_CONFIGURED + NOT_STORED, precondition = PRE_NEW)
    void ITC394_draft_notConfigured() throws Exception {
        assertNotConfigured(fresh, body(scores(fresh, "0", "10"), COMMENT, null, null, null, false));
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC395", function = FN_DRAFT,
            description = "Verify that a submitted sheet stays submitted when the conversion to a draft is cancelled",
            procedure = OPEN_DONE + "3. Cancel the conversion to a draft and open the grading sheet again.",
            expected = "1. The API GET /examiner-assignment/{id}/evaluation returns HTTP 200 with code = 1000 and sheet status SUBMITTED.\n2. " + DONE_KEPT,
            precondition = PRE_DONE)
    void ITC395_cancelConversion() throws Exception {
        Object before = state(done);
        assertThat(evaluation(done).path("sheet").path("status").asText()).isEqualTo("SUBMITTED");
        assertThat(state(done)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC396", function = FN_DRAFT,
            description = "Verify that converting a submitted sheet to a draft is rejected when the grading window is not configured",
            procedure = OPEN_DONE + "3. Click \"Lưu nháp\" and confirm with \"Chuyển về nháp\".",
            expected = REJ_NOT_CONFIGURED + DONE_KEPT, precondition = PRE_DONE)
    void ITC396_convert_notConfigured() throws Exception {
        Object before = state(done);
        assertNotConfigured(done, body(scores(done, "7", "7"), COMMENT, Q1, Q2, "APPROVED", false));
        assertThat(state(done)).isEqualTo(before);
    }

    // ================================================================ Nộp phiếu

    @Test
    @IntegrationTestCase(id = "ITC397", function = FN_SUBMIT,
            description = "Verify that a sheet with an ungraded criterion cannot be submitted",
            procedure = OPEN_NEW + "3. Enter \"8\" for the first criterion only, " + FULL_TEXT + " and click \"Lưu\".",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 3119.\n"
                    + "2. The response message is \"" + MSG_INCOMPLETE + "\".\n3. " + NOT_STORED,
            precondition = PRE_OPEN_NEW)
    void ITC397_submit_missingCriterion() throws Exception {
        openGrading();
        saveFail(fresh, body(scores(fresh, "8"), COMMENT, Q1, Q2, null, true), 400, 3119, MSG_INCOMPLETE);
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC398", function = FN_SUBMIT,
            description = "Verify that a sheet cannot be submitted without the comment and the 2 questions",
            procedure = OPEN_NEW + "3. Enter \"8\" and \"7\" for the two criteria, leave the comment and both questions empty and click \"Lưu\".",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 3120.\n"
                    + "2. The response message is \"" + MSG_COMMENT + "\".\n3. " + NOT_STORED,
            precondition = PRE_OPEN_NEW)
    void ITC398_submit_missingTexts() throws Exception {
        openGrading();
        saveFail(fresh, body(scores(fresh, "8", "7"), null, null, null, null, true), 400, 3120, MSG_COMMENT);
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC399", function = FN_SUBMIT,
            description = "Verify that a sheet cannot be submitted when question 2 contains only whitespace",
            procedure = OPEN_NEW + "3. Enter \"8\" and \"7\" for the two criteria, the comment \"" + COMMENT + "\", question 1 \"" + Q1 + "\", question 2 \"   \" and click \"Lưu\".",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 3182.\n"
                    + "2. The response message is \"" + MSG_QUESTIONS + "\".\n3. " + NOT_STORED,
            precondition = PRE_OPEN_NEW)
    void ITC399_submit_blankQuestion2() throws Exception {
        openGrading();
        saveFail(fresh, body(scores(fresh, "8", "7"), COMMENT, Q1, "   ", null, true), 400, 3182, MSG_QUESTIONS);
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC400", function = FN_SUBMIT,
            description = "Verify that submitting a complete sheet is rejected when the grading window is not configured",
            procedure = OPEN_NEW + "3. Enter \"8\" and \"7\" for the two criteria, " + FULL_TEXT + ", choose \"Đủ điều kiện bảo vệ\" and click \"Lưu\".",
            expected = REJ_NOT_CONFIGURED + NOT_STORED, precondition = PRE_NEW)
    void ITC400_submit_notConfigured() throws Exception {
        assertNotConfigured(fresh, body(scores(fresh, "8", "7"), COMMENT, Q1, Q2, "APPROVED", true));
        assertFreshUntouched();
    }

    // ================================================================ Quyết định

    @Test
    @IntegrationTestCase(id = "ITC401", function = FN_DECIDE,
            description = "Verify that the decision \"Không đủ điều kiện bảo vệ\" sent with a draft is rejected when the grading window is not configured",
            procedure = OPEN_NEW + "3. Choose \"Không đủ điều kiện bảo vệ\" and click \"Lưu nháp\".",
            expected = REJ_NOT_CONFIGURED + "The database keeps the decision PENDING and the defense status of the student unchanged.",
            precondition = PRE_NEW)
    void ITC401_reject_notConfigured() throws Exception {
        assertNotConfigured(fresh, body(scores(fresh), null, null, null, "REJECTED", false));
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC402", function = FN_DECIDE,
            description = "Verify that the last chosen decision \"Đủ điều kiện bảo vệ\" sent with a draft is rejected when the grading window is not configured",
            procedure = OPEN_NEW + "3. Choose \"Không đủ điều kiện bảo vệ\", then choose \"Đủ điều kiện bảo vệ\" and click \"Lưu nháp\".",
            expected = REJ_NOT_CONFIGURED + "The database keeps the decision PENDING and the defense status of the student unchanged.",
            precondition = PRE_NEW)
    void ITC402_approve_notConfigured() throws Exception {
        assertNotConfigured(fresh, body(scores(fresh), null, null, null, "APPROVED", false));
        assertFreshUntouched();
    }

    // ================================================================ Xuất phiếu

    @Test
    @IntegrationTestCase(id = "ITC403", function = FN_EXPORT,
            description = "Verify that an examiner can export the blank sheet of a student who has not been graded",
            procedure = OPEN_NEW + "3. Click \"Xuất phiếu chấm (.docx)\".",
            expected = "1. The API GET /examiner-assignment/{id}/evaluation/export returns HTTP 200 with a Word (.docx) file.\n"
                    + "2. The file is not empty.\n3. " + NOT_STORED,
            precondition = PRE_NEW)
    void ITC403_exportBlank() throws Exception {
        MvcResult res = send(get("/examiner-assignment/" + fresh.id() + "/evaluation/export"), examiner);
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(res.getResponse().getContentType()).contains("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        assertThat(res.getResponse().getContentAsByteArray()).isNotEmpty();
        assertFreshUntouched();
    }

    // ================================================================ CHỈ CHẠY Ở MOCKMVC (ghi dữ liệu, tự rollback)

    @Test
    @IntegrationTestCase(id = "ITC404", function = FN_DRAFT,
            description = "Verify that an examiner can save a partially graded sheet as a draft",
            procedure = OPEN_NEW + "3. Enter \"8.5\" for the first criterion only, the comment \"  " + COMMENT + "  \", question 1 \"  " + Q1 + "  \" and click \"Lưu nháp\".",
            expected = PUT_OK + MSG_DRAFT_OK + "\".\n"
                    + "3. The database stores a DRAFT sheet without a total score, 1 criterion score 8.5, and the trimmed comment and question 1; the decision stays PENDING.\n"
                    + "4. The student has no examiner score and the defense status stays ASSIGNED_TO_COUNCIL.",
            precondition = PRE_OPEN_NEW)
    void ITC404_draft_success() throws Exception {
        openGrading();
        saveOk(fresh, body(scores(fresh, "8.5"), "  " + COMMENT + "  ", "  " + Q1 + "  ", null, null, false), MSG_DRAFT_OK);
        Map<String, Object> sheet = sheetRow(fresh);
        assertThat(sheet.get("status")).isEqualTo("DRAFT");
        assertThat(sheet.get("total_score")).isNull();
        assertThat(sheet.get("general_comment")).isEqualTo(COMMENT);
        assertThat(scoresOf(fresh).values()).singleElement().satisfies(s -> assertThat(s).isEqualByComparingTo("8.5"));
        assertThat(slotRow(fresh).get("question_1")).isEqualTo(Q1);
        assertThat(slotRow(fresh).get("question_2")).isNull();
        assertThat(slotRow(fresh).get("review_decision")).isEqualTo("PENDING");
        assertResult(fresh, null, null, "ASSIGNED_TO_COUNCIL", "STAGE_4_REPORT_APPROVED");
    }

    @Test
    @IntegrationTestCase(id = "ITC405", function = FN_SUBMIT,
            description = "Verify that an examiner can submit a complete sheet while the other examiner has not submitted",
            procedure = OPEN_NEW + "3. Enter \"8\" and \"7\" for the two criteria, " + FULL_TEXT + ", choose \"Đủ điều kiện bảo vệ\" and click \"Lưu\".",
            expected = PUT_OK + MSG_SUBMIT_OK + "\".\n"
                    + "3. The database stores a SUBMITTED sheet with the total score 7.5 and the rubric file, the 2 questions and the decision APPROVED.\n"
                    + "4. The student has no examiner score yet and the defense status stays ASSIGNED_TO_COUNCIL.",
            precondition = PRE_OPEN_NEW)
    void ITC405_submit_oneSheet() throws Exception {
        openGrading();
        submit(fresh, "8", "7", "APPROVED");
        Map<String, Object> sheet = sheetRow(fresh);
        assertThat(sheet.get("status")).isEqualTo("SUBMITTED");
        assertThat((BigDecimal) sheet.get("total_score")).isEqualByComparingTo("7.5");
        assertThat(sheet.get("submitted_at")).isNotNull();
        assertThat(sheet.get("sheet_file_public_id")).isEqualTo("itc/phieu");
        assertThat(slotRow(fresh).get("question_1")).isEqualTo(Q1);
        assertThat(slotRow(fresh).get("question_2")).isEqualTo(Q2);
        assertThat(slotRow(fresh).get("review_decision")).isEqualTo("APPROVED");
        assertResult(fresh, null, null, "ASSIGNED_TO_COUNCIL", "STAGE_4_REPORT_APPROVED");
    }

    @Test
    @IntegrationTestCase(id = "ITC406", function = FN_SUBMIT,
            description = "Verify that an examiner can change the scores and resubmit the sheet within the grading window",
            procedure = OPEN_NEW + "3. Submit the sheet with \"8\" and \"7\", " + FULL_TEXT + ".\n4. Change the scores to \"9\" and \"8\" and click \"Lưu\" again.",
            expected = PUT_OK + MSG_SUBMIT_OK + "\".\n3. The database keeps exactly 1 sheet of this examiner for the student, SUBMITTED, with the total score changed from 7.5 to 8.5.",
            precondition = PRE_OPEN_NEW)
    void ITC406_resubmit() throws Exception {
        openGrading();
        submit(fresh, "8", "7", null);
        assertThat((BigDecimal) sheetRow(fresh).get("total_score")).isEqualByComparingTo("7.5");
        submit(fresh, "9", "8", null);
        assertThat((BigDecimal) sheetRow(fresh).get("total_score")).isEqualByComparingTo("8.5");
        assertThat(sheetRow(fresh).get("status")).isEqualTo("SUBMITTED");
        assertThat(scoresOf(fresh)).hasSize(2);
    }

    @Test
    @IntegrationTestCase(id = "ITC407", function = FN_DRAFT,
            description = "Verify that an examiner can convert a submitted sheet back to a draft within the grading window",
            procedure = OPEN_DONE + "3. Click \"Lưu nháp\" and confirm with \"Chuyển về nháp\".",
            expected = PUT_OK + MSG_DRAFT_OK + "\".\n3. The database changes the sheet from SUBMITTED to DRAFT, without a total score and submission time; the criterion scores are kept.",
            precondition = PRE_OPEN_DONE)
    void ITC407_convertToDraft() throws Exception {
        openGrading();
        assertThat(sheetRow(done).get("status")).isEqualTo("SUBMITTED");
        saveOk(done, body(scores(done, "7", "7"), COMMENT, Q1, Q2, null, false), MSG_DRAFT_OK);
        Map<String, Object> sheet = sheetRow(done);
        assertThat(sheet.get("status")).isEqualTo("DRAFT");
        assertThat(sheet.get("total_score")).isNull();
        assertThat(sheet.get("submitted_at")).isNull();
        assertThat(scoresOf(done)).hasSize(2);
    }

    @Test
    @IntegrationTestCase(id = "ITC408", function = FN_SCORE,
            description = "Verify that a criterion that does not belong to the Rubric is rejected",
            procedure = OPEN_NEW + "3. Save a draft with the score \"8\" for a criterion that does not belong to the Rubric of the sheet.",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 3134.\n"
                    + "2. The response message is \"" + MSG_CRITERIA + "\".\n3. " + NOT_STORED,
            precondition = PRE_OPEN_NEW)
    void ITC408_criterionNotInRubric() throws Exception {
        openGrading();
        List<Map<String, Object>> scores = List.of(Map.of("criteriaPublicId", UUID.randomUUID().toString(), "score", new BigDecimal("8")));
        saveFail(fresh, body(scores, COMMENT, null, null, null, false), 400, 3134, MSG_CRITERIA);
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC409", function = FN_SCORE,
            description = "Verify that sending the same criterion twice is rejected",
            procedure = OPEN_NEW + "3. Save a draft in which the first criterion is sent twice with the scores \"8\" and \"7\".",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 3134.\n"
                    + "2. The response message is \"" + MSG_CRITERIA + "\".\n3. " + NOT_STORED,
            precondition = PRE_OPEN_NEW)
    void ITC409_criterionDuplicated() throws Exception {
        openGrading();
        List<Map<String, Object>> scores = new ArrayList<>(scores(fresh, "8"));
        Map<String, Object> second = new LinkedHashMap<>(scores.get(0));
        second.put("score", new BigDecimal("7"));
        scores.add(second);
        saveFail(fresh, body(scores, COMMENT, null, null, null, false), 400, 3134, MSG_CRITERIA);
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC410", function = FN_SUBMIT,
            description = "Verify that submitting is rejected after the review marking period has ended",
            procedure = OPEN_NEW + "3. The \"Hạn nộp phiếu chấm phản biện\" milestone has ended. Enter \"8\" and \"7\" for the two criteria, " + FULL_TEXT + " and click \"Lưu\".",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 409 with code = 3131.\n"
                    + "2. The response message starts with \"Chỉ được chấm / quyết định phản biện từ\" and ends with the end time of the milestone.\n3. " + NOT_STORED,
            precondition = PRE_ASSIGNED + "2. The \"Hạn nộp phiếu chấm phản biện\" milestone ended 1 day ago.\n" + NEW_STATE)
    void ITC410_submit_windowClosed() throws Exception {
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        LocalDateTime gvpbEnd = now.minusDays(1);
        setDeadlines(now.minusDays(5), gvpbEnd, now.plusDays(10), now.plusDays(12));
        JsonNode res = expect(save(fresh, body(scores(fresh, "8", "7"), COMMENT, Q1, Q2, "APPROVED", true)), 409, 3131);
        assertThat(res.path("message").asText()).startsWith("Chỉ được chấm / quyết định phản biện từ ")
                .endsWith("đến " + gvpbEnd.format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")));
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC411", function = FN_DECIDE,
            description = "Verify that an examiner can approve the student for defense before grading",
            procedure = OPEN_NEW + "3. Choose \"Đủ điều kiện bảo vệ\" without grading.",
            expected = "1. The API PATCH /examiner-assignment/{id}/decision returns HTTP 200 with code = 1000.\n2. The response message is \"" + MSG_DECIDE_OK + "\".\n"
                    + "3. The database stores the decision APPROVED with the decision time; the student has no examiner score and the defense status stays ASSIGNED_TO_COUNCIL.",
            precondition = PRE_OPEN_NEW)
    void ITC411_decideApproved() throws Exception {
        openGrading();
        JsonNode res = expect(decide(fresh, "{\"decision\":\"APPROVED\"}"), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo(MSG_DECIDE_OK);
        assertThat(slotRow(fresh).get("review_decision")).isEqualTo("APPROVED");
        assertThat(slotRow(fresh).get("decided_at")).isNotNull();
        assertResult(fresh, null, null, "ASSIGNED_TO_COUNCIL", "STAGE_4_REPORT_APPROVED");
    }

    @Test
    @IntegrationTestCase(id = "ITC412", function = FN_DECIDE,
            description = "Verify that the decision cannot be set back to PENDING",
            procedure = OPEN_NEW + "3. Send the decision PENDING.",
            expected = "1. The API PATCH /examiner-assignment/{id}/decision returns HTTP 400 with code = 3137.\n"
                    + "2. The response message is \"" + MSG_DECISION_INVALID + "\".\n3. " + NOT_STORED,
            precondition = PRE_OPEN_NEW)
    void ITC412_decidePending() throws Exception {
        openGrading();
        JsonNode res = expect(decide(fresh, "{\"decision\":\"PENDING\"}"), 400, 3137);
        assertThat(res.path("message").asText()).isEqualTo(MSG_DECISION_INVALID);
        assertFreshUntouched();
    }

    @Test
    @IntegrationTestCase(id = "ITC413", function = FN_DECIDE,
            description = "Verify that an empty decision is rejected",
            procedure = OPEN_NEW + "3. Send the request without a decision.",
            expected = "1. The API PATCH /examiner-assignment/{id}/decision returns HTTP 400 with code = 4000.\n"
                    + "2. The response message is \"" + MSG_DECISION_NULL + "\".\n3. " + NOT_STORED,
            precondition = PRE_OPEN_NEW)
    void ITC413_decideNull() throws Exception {
        openGrading();
        JsonNode res = expect(decide(fresh, "{}"), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo(MSG_DECISION_NULL);
        assertFreshUntouched();
    }

    // ================================================================ Xét kết quả phản biện

    @Test
    @IntegrationTestCase(id = "ITC414", function = FN_RESULT,
            description = "Verify that the student passes the review when both examiners approve and the average score is at least 5.5",
            procedure = OPEN_BOTH + "2. Examiner 1 submits \"8\" and \"7\", examiner 2 submits \"7\" and \"6\"; both enter " + FULL_TEXT + " and choose \"Đủ điều kiện bảo vệ\".",
            expected = PUT_OK + MSG_SUBMIT_OK + "\".\n"
                    + "3. The database stores the examiner score 7.0 as passed, the defense status READY_FOR_DEFENSE and the stage STAGE_5_REVIEW_PASSED.\n"
                    + "4. The student receives a notification starting with \"Chúc mừng! Bạn đã đạt phản biện (điểm phản biện 7.0)\".",
            precondition = PRE_OPEN_NEW)
    void ITC414_bothApproved_pass() throws Exception {
        openGrading();
        submit(fresh, "8", "7", "APPROVED");
        submit(other, "7", "6", "APPROVED");
        assertResult(fresh, "7.0", true, "READY_FOR_DEFENSE", "STAGE_5_REVIEW_PASSED");
        assertThat(studentNotifications("Chúc mừng! Bạn đã đạt phản biện (điểm phản biện 7.0)%")).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(id = "ITC415", function = FN_RESULT,
            description = "Verify that the average 5.45 is rounded to the pass boundary 5.5 and the student passes",
            procedure = OPEN_BOTH + "2. Examiner 1 submits \"5.4\" and \"5.4\", examiner 2 submits \"5.5\" and \"5.5\"; both enter " + FULL_TEXT + " and choose \"Đủ điều kiện bảo vệ\".",
            expected = PUT_OK + MSG_SUBMIT_OK + "\".\n3. The database stores the examiner score 5.5 as passed, the defense status READY_FOR_DEFENSE and the stage STAGE_5_REVIEW_PASSED.",
            precondition = PRE_OPEN_NEW)
    void ITC415_boundaryPass() throws Exception {
        openGrading();
        submit(fresh, "5.4", "5.4", "APPROVED");
        submit(other, "5.5", "5.5", "APPROVED");
        assertResult(fresh, "5.5", true, "READY_FOR_DEFENSE", "STAGE_5_REVIEW_PASSED");
    }

    @Test
    @IntegrationTestCase(id = "ITC416", function = FN_RESULT,
            description = "Verify that the student fails the review with the average score 5.4 although both examiners approve",
            procedure = OPEN_BOTH + "2. Both examiners submit \"5.4\" and \"5.4\", enter " + FULL_TEXT + " and choose \"Đủ điều kiện bảo vệ\".",
            expected = PUT_OK + MSG_SUBMIT_OK + "\".\n3. The database stores the examiner score 5.4 as failed, the defense status FAILED_REVIEW and the stage STAGE_4_REPORT_APPROVED.\n"
                    + "4. The student receives the notification \"Đồ án của bạn hiện chưa đạt yêu cầu phản biện. Vui lòng liên hệ Giảng viên phản biện / GVHD.\".",
            precondition = PRE_OPEN_NEW)
    void ITC416_boundaryFail() throws Exception {
        openGrading();
        submit(fresh, "5.4", "5.4", "APPROVED");
        submit(other, "5.4", "5.4", "APPROVED");
        assertResult(fresh, "5.4", false, "FAILED_REVIEW", "STAGE_4_REPORT_APPROVED");
        assertThat(studentNotifications("Đồ án của bạn hiện chưa đạt yêu cầu phản biện. Vui lòng liên hệ Giảng viên phản biện / GVHD.")).isEqualTo(1);
    }

    @Test
    @IntegrationTestCase(id = "ITC417", function = FN_RESULT,
            description = "Verify that the student fails the review when one examiner rejects although the average score is at least 5.5",
            procedure = OPEN_BOTH + "2. Examiner 1 submits \"8\" and \"8\" with \"Không đủ điều kiện bảo vệ\", examiner 2 submits \"8\" and \"8\" with \"Đủ điều kiện bảo vệ\"; both enter " + FULL_TEXT + ".",
            expected = PUT_OK + MSG_SUBMIT_OK + "\".\n3. The database stores the decision REJECTED of examiner 1, the examiner score 8.0 as failed, the defense status FAILED_REVIEW and the stage STAGE_4_REPORT_APPROVED.",
            precondition = PRE_OPEN_NEW)
    void ITC417_oneRejected_fail() throws Exception {
        openGrading();
        submit(fresh, "8", "8", "REJECTED");
        submit(other, "8", "8", "APPROVED");
        assertThat(slotRow(fresh).get("review_decision")).isEqualTo("REJECTED");
        assertResult(fresh, "8.0", false, "FAILED_REVIEW", "STAGE_4_REPORT_APPROVED");
    }

    @Test
    @IntegrationTestCase(id = "ITC418", function = FN_RESULT,
            description = "Verify that changing the decision from rejected to approved puts the student back to waiting for the review result",
            procedure = OPEN_NEW + "3. Choose \"Không đủ điều kiện bảo vệ\", then change the decision to \"Đủ điều kiện bảo vệ\".",
            expected = "1. The API PATCH /examiner-assignment/{id}/decision returns HTTP 200 with code = 1000 for both decisions.\n2. The response message is \"" + MSG_DECIDE_OK + "\".\n"
                    + "3. The database changes the defense status to FAILED_REVIEW, then back to ASSIGNED_TO_COUNCIL with the decision APPROVED.\n"
                    + "4. The student receives the notification \"Kết quả phản biện đồ án của bạn đã được Giảng viên phản biện điều chỉnh, đang chờ xét lại.\".",
            precondition = PRE_OPEN_NEW)
    void ITC418_rejectThenApprove() throws Exception {
        openGrading();
        assertThat(expect(decide(fresh, "{\"decision\":\"REJECTED\"}"), 200, 1000).path("message").asText()).isEqualTo(MSG_DECIDE_OK);
        assertResult(fresh, null, false, "FAILED_REVIEW", "STAGE_4_REPORT_APPROVED");
        assertThat(expect(decide(fresh, "{\"decision\":\"APPROVED\"}"), 200, 1000).path("message").asText()).isEqualTo(MSG_DECIDE_OK);
        assertThat(slotRow(fresh).get("review_decision")).isEqualTo("APPROVED");
        assertResult(fresh, null, null, "ASSIGNED_TO_COUNCIL", "STAGE_4_REPORT_APPROVED");
        assertThat(studentNotifications("Kết quả phản biện đồ án của bạn đã được Giảng viên phản biện điều chỉnh, đang chờ xét lại.")).isEqualTo(1);
    }

    // ================================================================ Sinh viên đã xếp ca bảo vệ

    @Test
    @IntegrationTestCase(id = "ITC419", function = FN_DEFENSE,
            description = "Verify that the sheet of a student scheduled for defense is locked before the defense period",
            procedure = "1. Log in as an Examiner of the student \"99B14003\".\n2. Change the scores to \"8\" and \"8\", enter " + FULL_TEXT + " and click \"Lưu\".",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 409 with code = 3132.\n"
                    + "2. The response message is \"" + MSG_LOCKED + "\".\n3. The database keeps the sheet, the decision and the examiner score of the student unchanged.",
            precondition = PRE_SCHEDULED + "3. The examiner grading window is open and the defense period has not started.")
    void ITC419_scheduled_locked() throws Exception {
        openGrading();
        Slot s = scheduledSlot();
        Object before = state(s);
        saveFail(s, body(scores(s, "8", "8"), COMMENT, Q1, Q2, null, true), 409, 3132, MSG_LOCKED);
        assertThat(state(s)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC420", function = FN_DEFENSE,
            description = "Verify that an examiner can change the scores and resubmit the sheet during the defense period",
            procedure = "1. Log in as an Examiner of the student \"99B14003\".\n2. Change both scores to \"8.5\", enter the comment \"" + COMMENT + "\" and click \"Lưu\".",
            expected = PUT_OK + MSG_SUBMIT_OK + "\".\n3. The database stores the total score 8.5 of the sheet and the examiner score 8.0 (average of 8.5 and 7.5) as passed.\n"
                    + "4. The decision APPROVED and the defense status SCHEDULED are unchanged.",
            precondition = PRE_SCHEDULED + "3. The defense period is open.")
    void ITC420_defense_resubmit() throws Exception {
        openDefense();
        Slot s = scheduledSlot();
        saveOk(s, body(scores(s, "8.5", "8.5"), COMMENT, null, null, null, true), MSG_SUBMIT_OK);
        assertThat((BigDecimal) sheetRow(s).get("total_score")).isEqualByComparingTo("8.5");
        assertThat(slotRow(s).get("review_decision")).isEqualTo("APPROVED");
        assertResult(s, "8.0", true, "SCHEDULED", "STAGE_5_REVIEW_PASSED");
    }

    @Test
    @IntegrationTestCase(id = "ITC421", function = FN_DEFENSE,
            description = "Verify that an examiner cannot convert the sheet to a draft during the defense period",
            procedure = "1. Log in as an Examiner of the student \"99B14003\".\n2. Save the sheet as a draft with both scores \"8.5\".",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 3180.\n"
                    + "2. The response message is \"" + MSG_DEFENSE_EDIT + "\".\n3. The database keeps the sheet, the decision and the examiner score of the student unchanged.",
            precondition = PRE_SCHEDULED + "3. The defense period is open.")
    void ITC421_defense_draft() throws Exception {
        openDefense();
        Slot s = scheduledSlot();
        Object before = state(s);
        saveFail(s, body(scores(s, "8.5", "8.5"), COMMENT, null, null, null, false), 400, 3180, MSG_DEFENSE_EDIT);
        assertThat(state(s)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC422", function = FN_DEFENSE,
            description = "Verify that an examiner cannot change the decision during the defense period",
            procedure = "1. Log in as an Examiner of the student \"99B14003\".\n2. Submit the sheet with both scores \"8.5\" and the decision changed to \"Không đủ điều kiện bảo vệ\".",
            expected = "1. The API PUT /examiner-assignment/{id}/evaluation returns HTTP 400 with code = 3180.\n"
                    + "2. The response message is \"" + MSG_DEFENSE_EDIT + "\".\n3. The database keeps the sheet, the decision and the examiner score of the student unchanged.",
            precondition = PRE_SCHEDULED + "3. The defense period is open.")
    void ITC422_defense_changeDecision() throws Exception {
        openDefense();
        Slot s = scheduledSlot();
        Object before = state(s);
        saveFail(s, body(scores(s, "8.5", "8.5"), COMMENT, null, null, "REJECTED", true), 400, 3180, MSG_DEFENSE_EDIT);
        assertThat(state(s)).isEqualTo(before);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-123", scenario = "A student calls the API to save the examiner sheet",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "PUT /examiner-assignment/{id}/evaluation with the Student session",
            then = "HTTP 403, code = 2001; the sheet and decision are unchanged")
    void TC_SEC_123_student() throws Exception {
        Cookie student = cookieOf(firstLong("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        expect(saveAs(student, fresh, fullBody()), 403, 2001);
        assertFreshUntouched();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-124", scenario = "An unauthenticated user calls the API to save the examiner sheet",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login session",
            when = "PUT /examiner-assignment/{id}/evaluation without a session",
            then = "HTTP 401, code = 2000; the sheet and decision are unchanged")
    void TC_SEC_124_anonymous() throws Exception {
        expect(saveAs(null, fresh, fullBody()), 401, 2000);
        assertFreshUntouched();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-125", scenario = "An examiner views and submits the grading sheet of the other examiner of the same student",
            roleSession = "Examiner (EXAMINER), logged in", technique = Technique.ERROR_GUESSING,
            given = "Logged in as an Examiner; the student has another examiner",
            when = "GET and PUT /examiner-assignment/{id}/evaluation on the other examiner's sheet",
            then = "GET and PUT return HTTP 403, code = 3128, message \"" + MSG_NOT_MINE + "\"; the other examiner's sheet and decision are unchanged")
    void TC_SEC_125_otherExaminer() throws Exception {
        openGrading();
        JsonNode view = expect(send(get("/examiner-assignment/" + other.id() + "/evaluation"), examiner), 403, 3128);
        assertThat(view.path("message").asText()).isEqualTo(MSG_NOT_MINE);
        JsonNode res = expect(saveAs(examiner, other, fullBody()), 403, 3128);
        assertThat(res.path("message").asText()).isEqualTo(MSG_NOT_MINE);
        assertFreshUntouched();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-126", scenario = "An administrator calls the API to save the examiner sheet",
            roleSession = "Administrator (ADMIN), logged in", technique = Technique.EP,
            given = "Logged in with an Administrator account that has no lecturer role",
            when = "PUT /examiner-assignment/{id}/evaluation with the Administrator session",
            then = "HTTP 403, code = 2001; the sheet and decision are unchanged")
    void TC_SEC_126_admin() throws Exception {
        Cookie admin = cookieOf(firstLong("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'ADMIN' AND a.status = 1 AND (SELECT COUNT(*) FROM user_role x WHERE x.user_id = a.id) = 1 ORDER BY a.id LIMIT 1"));
        expect(saveAs(admin, fresh, fullBody()), 403, 2001);
        assertFreshUntouched();
    }

    // ================================================================ helpers: kiểm tra

    private void assertInvalidScore(String score) throws Exception {
        openGrading();
        saveFail(fresh, body(scores(fresh, score), null, null, null, null, false), 400, 4000, MSG_SCORE);
        assertFreshUntouched();
    }

    private void assertNotConfigured(Slot slot, Map<String, Object> body) throws Exception {
        saveFail(slot, body, 400, 3064, MSG_NOT_CONFIGURED);
    }

    /** Sinh viên chưa chấm: cả 2 GVPB chưa có phiếu, chưa có câu hỏi, còn chờ quyết định, trạng thái bảo vệ không đổi */
    private void assertFreshUntouched() {
        assertThat(count("SELECT COUNT(*) FROM evaluation_sheet WHERE type = 'EXAMINER' AND thesis_topic_id = ?", fresh.topicId())).isZero();
        for (Slot s : List.of(fresh, other)) {
            Map<String, Object> ea = slotRow(s);
            assertThat(ea.get("review_decision")).isEqualTo("PENDING");
            assertThat(ea.get("question_1")).isNull();
            assertThat(ea.get("question_2")).isNull();
        }
        assertResult(fresh, null, null, "ASSIGNED_TO_COUNCIL", "STAGE_4_REPORT_APPROVED");
    }

    /** Kết quả phản biện của sinh viên: điểm, đạt / không đạt, trạng thái bảo vệ, giai đoạn đồ án */
    private void assertResult(Slot slot, String score, Boolean passed, String defenseStatus, String stage) {
        sync();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT examiner_score, CAST(examiner_passed AS UNSIGNED) AS passed FROM thesis_score WHERE thesis_topic_id = ?", slot.topicId());
        Object dbScore = rows.isEmpty() ? null : rows.get(0).get("examiner_score");
        Object dbPassed = rows.isEmpty() ? null : rows.get(0).get("passed");
        if (score == null) assertThat(dbScore).isNull();
        else assertThat((BigDecimal) dbScore).isEqualByComparingTo(score);
        if (passed == null) assertThat(dbPassed).isNull();
        else assertThat(((Number) dbPassed).intValue()).isEqualTo(passed ? 1 : 0);
        Map<String, Object> st = jdbcTemplate.queryForMap("SELECT d.defense_status, t.current_stage FROM defense_assignment d "
                + "JOIN thesis_topic t ON t.id = d.thesis_topic_id WHERE d.id = ?", slot.assignmentId());
        assertThat(st.get("defense_status")).isEqualTo(defenseStatus);
        assertThat(st.get("current_stage")).isEqualTo(stage);
    }

    private long studentNotifications(String like) {
        return count("SELECT COUNT(*) FROM notification n JOIN student s ON s.account_id = n.account_id "
                + "JOIN thesis_topic t ON t.student_id = s.id WHERE t.id = ? AND n.content LIKE ? AND n.created_at >= ?",
                fresh.topicId(), like, LocalDateTime.now().minusMinutes(1));
    }

    // ================================================================ helpers: gọi API

    private void submit(Slot slot, String score1, String score2, String decision) throws Exception {
        saveOk(slot, body(scores(slot, score1, score2), COMMENT, Q1, Q2, decision, true), MSG_SUBMIT_OK);
    }

    private void saveOk(Slot slot, Map<String, Object> body, String message) throws Exception {
        assertThat(expect(save(slot, body), 200, 1000).path("message").asText()).isEqualTo(message);
    }

    private void saveFail(Slot slot, Map<String, Object> body, int status, int code, String message) throws Exception {
        assertThat(expect(save(slot, body), status, code).path("message").asText()).isEqualTo(message);
    }

    private MvcResult save(Slot slot, Map<String, Object> body) throws Exception {
        return saveAs(slot.cookie(), slot, body);
    }

    private MvcResult saveAs(Cookie cookie, Slot slot, Map<String, Object> body) throws Exception {
        return send(put("/examiner-assignment/" + slot.id() + "/evaluation").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)), cookie);
    }

    private MvcResult decide(Slot slot, String json) throws Exception {
        return send(patch("/examiner-assignment/" + slot.id() + "/decision").contentType(MediaType.APPLICATION_JSON).content(json), slot.cookie());
    }

    private JsonNode evaluation(Slot slot) throws Exception {
        return expect(send(get("/examiner-assignment/" + slot.id() + "/evaluation"), slot.cookie()), 200, 1000).path("data");
    }

    private Map<String, Object> fullBody() throws Exception {
        return body(scores(fresh, "8", "7"), COMMENT, Q1, Q2, "APPROVED", true);
    }

    private Map<String, Object> body(List<Map<String, Object>> scores, String comment, String q1, String q2, String decision, boolean submit) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("criteriaScores", scores);
        m.put("generalComment", comment);
        m.put("question1", q1);
        m.put("question2", q2);
        m.put("decision", decision);
        m.put("submit", submit);
        return m;
    }

    /** Điểm lần lượt cho các tiêu chí của phiếu; thiếu thì tiêu chí sau để trống (null) như FE gửi */
    private List<Map<String, Object>> scores(Slot slot, String... values) throws Exception {
        List<Map<String, Object>> result = new ArrayList<>();
        int i = 0;
        for (JsonNode c : criteria(evaluation(slot))) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("criteriaPublicId", c.path("criteriaPublicId").asText());
            m.put("score", i < values.length ? new BigDecimal(values[i]) : null);
            result.add(m);
            i++;
        }
        assertThat(result).as("Rubric phản biện gồm 2 tiêu chí").hasSize(2);
        return result;
    }

    private List<JsonNode> criteria(JsonNode evaluation) {
        List<JsonNode> list = new ArrayList<>();
        for (JsonNode g : evaluation.path("sheet").path("groups")) g.path("criteria").forEach(list::add);
        return list;
    }

    /** Khung chấm đang mở: mốc phản biện đang diễn ra, buổi bảo vệ còn 10 ngày */
    private void openGrading() throws Exception {
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        setDeadlines(now.minusDays(1), now.plusDays(5), now.plusDays(10), now.plusDays(12));
    }

    /** Đang trong thời gian tổ chức Hội đồng bảo vệ */
    private void openDefense() throws Exception {
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        setDeadlines(now.minusDays(10), now.minusDays(5), now.minusDays(1), now.plusDays(1));
    }

    // Trưởng bộ môn (cùng tài khoản GVPB) thiết lập mốc qua API, nằm trong transaction của test nên tự rollback
    private void setDeadlines(LocalDateTime gvpbStart, LocalDateTime gvpbEnd, LocalDateTime defenseStart, LocalDateTime defenseEnd) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("semesterId", semesterPublicId);
        req.put("deadlines", List.of(deadline(GVPB, gvpbStart, gvpbEnd), deadline(DEFENSE, defenseStart, defenseEnd)));
        expect(send(put("/api/v1/deadlines/batch-update").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)), examiner), 200, 1000);
    }

    private Map<String, Object> deadline(String code, LocalDateTime start, LocalDateTime end) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("templateId", jdbcTemplate.queryForObject("SELECT BIN_TO_UUID(public_id) FROM deadline_templates WHERE code = ?", String.class, code));
        m.put("startDate", start.toString().length() == 16 ? start + ":00" : start.toString());
        m.put("endDate", end.toString().length() == 16 ? end + ":00" : end.toString());
        return m;
    }

    // ================================================================ helpers: dữ liệu

    private Slot slot(String publicId) {
        Map<String, Object> r = jdbcTemplate.queryForMap("SELECT d.id AS assignment_id, d.thesis_topic_id, m.teacher_id, t.account_id "
                + "FROM examiner_assignment e JOIN defense_assignment d ON d.id = e.defense_assignment_id "
                + "JOIN defense_council_member m ON m.id = e.council_member_id JOIN teacher t ON t.id = m.teacher_id "
                + "WHERE e.public_id = UUID_TO_BIN(?)", publicId);
        return new Slot(publicId, (Long) r.get("assignment_id"), (Long) r.get("thesis_topic_id"), (Long) r.get("teacher_id"),
                cookieOf((Long) r.get("account_id")));
    }

    /** Suất phản biện 1 của sinh viên đã xếp ca bảo vệ, 2 phiếu đã nộp 7.5 điểm */
    private Slot scheduledSlot() {
        List<String> ids = jdbcTemplate.queryForList("SELECT BIN_TO_UUID(e.public_id) FROM examiner_assignment e "
                + "JOIN defense_assignment d ON d.id = e.defense_assignment_id JOIN thesis_topic t ON t.id = d.thesis_topic_id "
                + "JOIN student s ON s.id = t.student_id WHERE s.student_code = ? AND d.defense_status = 'SCHEDULED' ORDER BY e.examiner_order",
                String.class, SCHEDULED_CODE);
        assertThat(ids).as("Cần sinh viên 99B14003 đã xếp ca bảo vệ, có 2 GVPB").hasSize(2);
        Slot s = slot(ids.get(0));
        assertThat(count("SELECT COUNT(*) FROM evaluation_sheet WHERE type = 'EXAMINER' AND status = 'SUBMITTED' AND total_score = 7.5 AND thesis_topic_id = ?",
                s.topicId())).isEqualTo(2);
        return s;
    }

    private String studentCode(Slot slot) {
        return jdbcTemplate.queryForObject("SELECT s.student_code FROM student s JOIN thesis_topic t ON t.student_id = s.id WHERE t.id = ?",
                String.class, slot.topicId());
    }

    private Map<String, Object> slotRow(Slot slot) {
        sync();
        return jdbcTemplate.queryForMap("SELECT review_decision, decided_at, question_1, question_2 FROM examiner_assignment "
                + "WHERE public_id = UUID_TO_BIN(?)", slot.id());
    }

    /** Phiếu phản biện của GVPB giữ suất; luôn phải có đúng 1 phiếu */
    private Map<String, Object> sheetRow(Slot slot) {
        sync();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT id, status, total_score, general_comment, submitted_at, sheet_file_public_id "
                + "FROM evaluation_sheet WHERE type = 'EXAMINER' AND thesis_topic_id = ? AND evaluator_id = ?", slot.topicId(), slot.teacherId());
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    private Map<String, BigDecimal> scoresOf(Slot slot) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        for (Map<String, Object> r : jdbcTemplate.queryForList("SELECT BIN_TO_UUID(c.public_id) AS pid, d.score FROM evaluation_detail d "
                + "JOIN evaluation_criteria c ON c.id = d.criteria_id WHERE d.sheet_id = ?", sheetRow(slot).get("id"))) {
            result.put((String) r.get("pid"), (BigDecimal) r.get("score"));
        }
        return result;
    }

    /** Ảnh chụp dữ liệu phản biện của sinh viên để so sánh trước / sau */
    private Object state(Slot slot) {
        sync();
        List<Object> all = new ArrayList<>();
        all.add(jdbcTemplate.queryForList("SELECT id, review_decision, decided_at, question_1, question_2 FROM examiner_assignment "
                + "WHERE defense_assignment_id = ? ORDER BY id", slot.assignmentId()));
        all.add(jdbcTemplate.queryForList("SELECT id, status, total_score, general_comment, submitted_at, sheet_file_public_id FROM evaluation_sheet "
                + "WHERE type = 'EXAMINER' AND thesis_topic_id = ? ORDER BY id", slot.topicId()));
        all.add(jdbcTemplate.queryForList("SELECT d.id, d.criteria_id, d.score FROM evaluation_detail d JOIN evaluation_sheet s ON s.id = d.sheet_id "
                + "WHERE s.type = 'EXAMINER' AND s.thesis_topic_id = ? ORDER BY d.id", slot.topicId()));
        all.add(jdbcTemplate.queryForList("SELECT examiner_score, CAST(examiner_passed AS UNSIGNED) AS passed FROM thesis_score WHERE thesis_topic_id = ?", slot.topicId()));
        all.add(jdbcTemplate.queryForList("SELECT defense_status FROM defense_assignment WHERE id = ?", slot.assignmentId()));
        return all;
    }

    private void sync() {
        entityManager.flush();
        entityManager.clear();
    }

    private long count(String sql, Object... args) {
        sync();
        Long n = jdbcTemplate.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private Long firstLong(String sql) {
        List<Long> ids = jdbcTemplate.queryForList(sql, Long.class);
        assertThat(ids).as("Không tìm thấy dữ liệu phù hợp cho test: %s", sql).isNotEmpty();
        return ids.get(0);
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private MvcResult send(MockHttpServletRequestBuilder request, Cookie cookie) throws Exception {
        sync();
        if (cookie != null) request.cookie(cookie);
        return mockMvc.perform(request).andReturn();
    }

    private JsonNode expect(MvcResult result, int httpStatus, int code) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(result.getResponse().getStatus()).as("HTTP status, body = %s", json).isEqualTo(httpStatus);
        assertThat(json.path("code").asInt()).as("code, body = %s", json).isEqualTo(code);
        return json;
    }
}
