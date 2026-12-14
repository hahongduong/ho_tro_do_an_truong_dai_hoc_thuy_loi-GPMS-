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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) màn hình Phản biện của Giảng viên phản biện (/lecturer/defense/reviews).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/QuanLySVPhanBien.lecturer.spec.ts.
 * Các case mà bộ Playwright kiểm tra ở giao diện (lọc, tìm kiếm, giao diện khóa chấm / xếp lịch)
 * ở đây kiểm tra API / dữ liệu tương ứng.
 * Tài khoản GVPB: Trưởng bộ môn ngành Kỹ thuật phần mềm (đồng thời có role EXAMINER, đang được phân công phản biện).
 * Chạy trên DB local thật với các suất phản biện đang có; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Review Student Management (Examiner)",
        sheet = "QuanLySVPhanBien",
        requirement = "Verify that an examiner views the assigned student list, views / grades review sheets, makes decisions, schedules review sessions and exports grading sheets",
        description = "\"Phản biện\" screen (/lecturer/defense/reviews)",
        precondition = "An examiner account assigned to review students in the current semester and an active Student account exist")
class QuanLySVPhanBienIntegrationTest {

    private static final String FN_LIST = "View Review Student List";
    private static final String FN_SHEET = "View Review Grading Sheet";
    private static final String FN_SCHEDULE = "Schedule Review Session";
    private static final String FN_EXPORT = "Export Review Grading Sheet";

    private static final String PRE_GVPB = "The examiner is logged in (a Head of Major account who is also an examiner); the lecturer is assigned to review students in the current semester, with both students whose sheet is submitted and students not graded yet";
    private static final String PRE_CLOSED = PRE_GVPB + "; the \"Hạn nộp phiếu chấm phản biện\" deadline of the semester is not configured";
    private static final String GRADING_MSG = "Chưa thiết lập mốc 'Hạn nộp phiếu chấm phản biện' hoặc 'Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN' cho học kỳ của Hội đồng";
    private static final String SCHEDULE_MSG = "Thời hạn 'Hạn nộp phiếu chấm phản biện' chưa được thiết lập cho học kỳ này";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie examiner;
    private Long examinerTeacherId;
    private String semesterPublicId;

    @BeforeEach
    void setUp() throws Exception {
        Long accountId = firstLong("SELECT m.head_account_id FROM major m JOIN account a ON a.id = m.head_account_id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE m.name = 'Kỹ thuật phần mềm' AND a.status = 1 AND ur.role_name = 'EXAMINER'");
        examiner = cookieOf(accountId);
        examinerTeacherId = firstLong("SELECT id FROM teacher WHERE account_id = " + accountId);
        JsonNode cur = expect(mockMvc.perform(get("/semester/current").cookie(examiner)).andReturn(), 200, 1000).path("data");
        semesterPublicId = cur.has("publicId") ? cur.path("publicId").asText() : cur.path("id").asText();
    }

    // ================================================================ Danh sách

    @Test
    @IntegrationTestCase(id = "ITC313", function = FN_LIST,
            description = "Verify that an examiner can load the list of students assigned for review",
            procedure = "1. Log in as the Examiner.\n"
                    + "2. Call GET /examiner-assignment/my with the current semester.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The number of returned review assignments equals the number of stored assignments of the lecturer; each has a student code, student name and council code.",
            precondition = PRE_GVPB)
    void ITC313_listMyAssignments() throws Exception {
        JsonNode data = myAssignments();
        assertThat((long) data.size()).isEqualTo(count("SELECT COUNT(*) FROM examiner_assignment ea "
                + "JOIN defense_council_member m ON m.id = ea.council_member_id WHERE m.teacher_id = ?", examinerTeacherId)).isPositive();
        for (JsonNode a : data) {
            assertThat(a.path("studentCode").asText()).isNotBlank();
            assertThat(a.path("studentName").asText()).isNotBlank();
            assertThat(a.path("councilCode").asText()).isNotBlank();
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC314", function = FN_LIST,
            description = "Verify that the number of students shown as \"Chưa chấm\" matches the review sheets not submitted yet",
            procedure = "1. Log in as the Examiner.\n"
                    + "2. Call GET /examiner-assignment/my and take the assignments whose sheet is not submitted.",
            expected = "1. The API returns HTTP 200 with code = 1000; at least 1 student is not graded and 1 student is graded.\n"
                    + "2. Data: the number of graded students equals the number of review sheets submitted by the lecturer; the rest are not graded.",
            precondition = PRE_GVPB)
    void ITC314_unsubmittedCount() throws Exception {
        JsonNode data = myAssignments();
        long submitted = 0;
        for (JsonNode a : data) if ("SUBMITTED".equals(a.path("sheetStatus").asText())) submitted++;
        assertThat(submitted).isPositive().isLessThan(data.size());
        assertThat(submitted).isEqualTo(count("SELECT COUNT(*) FROM evaluation_sheet WHERE evaluator_id = ? AND type = 'EXAMINER' AND status = 'SUBMITTED'",
                examinerTeacherId));
    }

    @Test
    @IntegrationTestCase(id = "ITC315", function = FN_LIST,
            description = "Verify that a review student can be found by student code in the list",
            procedure = "1. Log in as the Examiner.\n"
                    + "2. Call GET /examiner-assignment/my and search by the student code of an assigned student.",
            expected = "1. The API returns HTTP 200 with code = 1000; exactly 1 review assignment has the searched student code, and the student name matches the stored data.",
            precondition = PRE_GVPB)
    void ITC315_findByStudentCode() throws Exception {
        JsonNode data = myAssignments();
        String code = data.get(0).path("studentCode").asText();
        int found = 0;
        for (JsonNode a : data) if (code.equals(a.path("studentCode").asText())) found++;
        assertThat(found).isEqualTo(1);
        Map<String, Object> acc = jdbcTemplate.queryForMap("SELECT a.first_name, a.last_name FROM student s JOIN account a ON a.id = s.account_id "
                + "WHERE s.student_code = ?", code);
        assertThat(data.get(0).path("studentName").asText()).isEqualTo((acc.get("first_name") + " " + acc.get("last_name")).trim());
    }

    @Test
    @IntegrationTestCase(id = "ITC316", function = FN_LIST,
            description = "Verify that no review student matches a keyword that does not exist",
            procedure = "1. Log in as the Examiner.\n"
                    + "2. Call GET /examiner-assignment/my and compare with the keyword \"KHONGTONTAI9999\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. No assignment has a student code, name or thesis containing \"KHONGTONTAI9999\".",
            precondition = PRE_GVPB)
    void ITC316_noMatch() throws Exception {
        for (JsonNode a : myAssignments()) {
            String text = (a.path("studentCode").asText() + " " + a.path("studentName").asText() + " " + a.path("topicName").asText()).toLowerCase();
            assertThat(text).doesNotContain("khongtontai9999");
        }
    }

    // ================================================================ Phiếu chấm

    @Test
    @IntegrationTestCase(id = "ITC317", function = FN_SHEET,
            description = "Verify that an examiner can view the submitted review sheet of a student",
            procedure = "1. Log in as the Examiner.\n"
                    + "2. Call GET /examiner-assignment/{assignment id of a student with a submitted sheet}/evaluation.",
            expected = "1. The API returns HTTP 200 with code = 1000 for the correct student code.\n"
                    + "2. The sheet is submitted; the comment, question 1, question 2 and the score of each criterion match the stored data.",
            precondition = PRE_GVPB)
    void ITC317_viewSubmittedSheet() throws Exception {
        JsonNode a = pick(true);
        JsonNode ev = expect(mockMvc.perform(get("/examiner-assignment/" + a.path("examinerAssignmentPublicId").asText() + "/evaluation")
                .cookie(examiner)).andReturn(), 200, 1000).path("data");
        assertThat(ev.path("studentCode").asText()).isEqualTo(a.path("studentCode").asText());
        assertThat(ev.path("sheet").path("status").asText()).isEqualTo("SUBMITTED");
        Map<String, Object> ea = eaRow(a.path("examinerAssignmentPublicId").asText());
        assertThat(ev.path("question1").asText(null)).isEqualTo(ea.get("question_1"));
        assertThat(ev.path("question2").asText(null)).isEqualTo(ea.get("question_2"));
        String comment = jdbcTemplate.queryForObject("SELECT general_comment FROM evaluation_sheet WHERE public_id = UUID_TO_BIN(?)",
                String.class, ev.path("sheet").path("sheetPublicId").asText());
        assertThat(ev.path("sheet").path("generalComment").asText(null)).isEqualTo(comment);
        int criteria = 0;
        for (JsonNode g : ev.path("sheet").path("groups")) for (JsonNode c : g.path("criteria")) {
            assertThat(c.path("score").isNull()).isFalse();
            criteria++;
        }
        assertThat(criteria).isPositive();
    }

    @Test
    @IntegrationTestCase(id = "ITC318", function = FN_SHEET,
            description = "Verify that a review decision is rejected when the \"Hạn nộp phiếu chấm phản biện\" deadline is not configured",
            procedure = "1. Log in as the Examiner.\n"
                    + "2. Call PATCH /examiner-assignment/{assignment id of a student not graded yet}/decision with the approve decision.",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"" + GRADING_MSG + "\".\n"
                    + "2. Data: the review decision of the student is still \"Chờ quyết định\".",
            precondition = PRE_CLOSED)
    void ITC318_decide_gradingNotConfigured() throws Exception {
        JsonNode a = pick(false);
        String id = a.path("examinerAssignmentPublicId").asText();
        JsonNode res = expect(mockMvc.perform(patch("/examiner-assignment/" + id + "/decision").cookie(examiner)
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"APPROVED\"}")).andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(GRADING_MSG);
        assertThat(eaRow(id).get("review_decision")).isEqualTo("PENDING");
    }

    // ================================================================ Lịch phản biện

    @Test
    @IntegrationTestCase(id = "ITC319", function = FN_SCHEDULE,
            description = "Verify that scheduling a review session is rejected when the \"Hạn nộp phiếu chấm phản biện\" deadline is not configured",
            procedure = "1. Log in as the Examiner.\n"
                    + "2. Call PUT /defense-council/{council id}/examiner-schedule (common schedule) for 1 student with date 26/11/2026, 08:00 - 09:00, location \"P.301\".",
            expected = "1. The API returns HTTP 400 with code = 3064 and message \"" + SCHEDULE_MSG + "\".\n"
                    + "2. Data: the review schedule is unchanged.",
            precondition = PRE_CLOSED)
    void ITC319_schedule_deadlineNotConfigured() throws Exception {
        JsonNode a = pick(false);
        String id = a.path("examinerAssignmentPublicId").asText();
        Map<String, Object> before = eaRow(id);
        JsonNode res = expect(mockMvc.perform(put("/defense-council/" + a.path("councilPublicId").asText() + "/examiner-schedule")
                .cookie(examiner).contentType(MediaType.APPLICATION_JSON)
                .content(scheduleBody(id)))
                .andReturn(), 400, 3064);
        assertThat(res.path("message").asText()).isEqualTo(SCHEDULE_MSG);
        assertThat(eaRow(id)).isEqualTo(before);
    }

    // ================================================================ Xuất phiếu

    @Test
    @IntegrationTestCase(id = "ITC320", function = FN_EXPORT,
            description = "Verify that the review grading sheet can be exported as a .docx file",
            procedure = "1. Log in as the Examiner.\n"
                    + "2. Call GET /examiner-assignment/{assignment id of a student with a submitted sheet}/evaluation/export.",
            expected = "1. The API returns HTTP 200 with the Word (.docx) content type and a download file name ending with \".docx\".\n"
                    + "2. The file content is not empty.",
            precondition = PRE_GVPB)
    void ITC320_exportDocx() throws Exception {
        JsonNode a = pick(true);
        MvcResult result = mockMvc.perform(get("/examiner-assignment/" + a.path("examinerAssignmentPublicId").asText() + "/evaluation/export")
                .cookie(examiner)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentType())
                .contains("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        assertThat(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).containsIgnoringCase(".docx");
        assertThat(result.getResponse().getContentAsByteArray()).isNotEmpty();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-103", scenario = "A student calls the review list API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "GET /examiner-assignment/my",
            then = "HTTP 403, code = 2001, the list is not returned")
    void TC_SEC_103_student_listAssignments() throws Exception {
        Cookie student = cookieOf(firstLong("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode res = expect(mockMvc.perform(get("/examiner-assignment/my").cookie(student)).andReturn(), 403, 2001);
        assertThat(res.path("data").isMissingNode() || res.path("data").isNull()).isTrue();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-104", scenario = "An examiner calls the review decision API on another lecturer's review assignment",
            roleSession = "Examiner (EXAMINER), logged in", technique = Technique.ERROR_GUESSING,
            given = "Logged in with an examiner account; the student has 2 examiners and the other assignment belongs to a different lecturer",
            when = "PATCH /examiner-assignment/{assignment id of the other examiner}/decision with the reject decision",
            then = "HTTP 403, code = 3128, message \"Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này\"; the decision of that assignment is unchanged")
    void TC_SEC_104_examiner_decideOthersSlot() throws Exception {
        String otherId = null;
        for (JsonNode a : myAssignments()) {
            if (a.path("coExaminer").isObject()) {
                otherId = a.path("coExaminer").path("examinerAssignmentPublicId").asText();
                break;
            }
        }
        assertThat(otherId).as("Cần sinh viên có 2 GVPB").isNotNull();
        Object before = eaRow(otherId).get("review_decision");
        JsonNode res = expect(mockMvc.perform(patch("/examiner-assignment/" + otherId + "/decision").cookie(examiner)
                .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"REJECTED\"}")).andReturn(), 403, 3128);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không phải là Giảng viên phản biện được phân công cho sinh viên này");
        assertThat(eaRow(otherId).get("review_decision")).isEqualTo(before);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-105", scenario = "An unauthenticated user calls the review scheduling API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent",
            when = "PUT /defense-council/{council id}/examiner-schedule (common schedule)",
            then = "HTTP 401, code = 2000; the review schedule is unchanged")
    void TC_SEC_105_anonymous_schedule() throws Exception {
        JsonNode a = myAssignments().get(0);
        String id = a.path("examinerAssignmentPublicId").asText();
        Map<String, Object> before = eaRow(id);
        expect(mockMvc.perform(put("/defense-council/" + a.path("councilPublicId").asText() + "/examiner-schedule")
                .contentType(MediaType.APPLICATION_JSON).content(scheduleBody(id)))
                .andReturn(), 401, 2000);
        assertThat(eaRow(id)).isEqualTo(before);
    }

    // ================================================================ helpers

    /** Body xếp lịch chung cho 1 sinh viên: 26/11/2026, 08:00 - 09:00, phòng P.301 */
    private static String scheduleBody(String examinerAssignmentPublicId) {
        return "{\"examinerAssignmentPublicIds\":[\"" + examinerAssignmentPublicId + "\"],"
                + "\"reviewDate\":\"2026-11-26\",\"reviewStartTime\":\"08:00\",\"reviewEndTime\":\"09:00\",\"reviewLocation\":\"P.301\"}";
    }

    private JsonNode myAssignments() throws Exception {
        return expect(mockMvc.perform(get("/examiner-assignment/my").param("semesterId", semesterPublicId).cookie(examiner)).andReturn(), 200, 1000)
                .path("data");
    }

    /** submitted = true: suất đã nộp phiếu; false: suất chưa chấm, còn chờ quyết định */
    private JsonNode pick(boolean submitted) throws Exception {
        for (JsonNode a : myAssignments()) {
            boolean s = "SUBMITTED".equals(a.path("sheetStatus").asText());
            if (submitted && s) return a;
            if (!submitted && !s && "PENDING".equals(a.path("decision").asText())) return a;
        }
        throw new AssertionError("Không tìm thấy suất phản biện phù hợp cho test");
    }

    private Map<String, Object> eaRow(String publicId) {
        entityManager.flush();
        return jdbcTemplate.queryForMap("SELECT review_decision, review_date, review_start_time, review_end_time, review_location, "
                + "question_1, question_2 FROM examiner_assignment WHERE public_id = UUID_TO_BIN(?)", publicId);
    }

    private long count(String sql, Object... args) {
        entityManager.flush();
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
