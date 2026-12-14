package com.example.tlu_gpms_system.features.outline.controller;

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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Integration test (MockMvc) màn hình Phân công GV nhận xét của Trưởng bộ môn (/department/reviewers).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/outline/PhanCongGVNX.lecturer.spec.ts.
 * Các case mà bộ Playwright kiểm tra ở giao diện (tìm kiếm, giao diện chặn trước khi gọi API)
 * ở đây kiểm tra API / dữ liệu tương ứng.
 * Chạy trên DB local thật với dữ liệu phân công đang có của học kỳ hiện tại; mỗi test nằm trong 1 transaction và tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Commenting Lecturer Assignment (Head of Major)",
        sheet = "PhanCongGVNX",
        requirement = "Verify that a Head of Major views the student list and commenting lecturers, and assigns a commenting lecturer to a thesis (the commenting lecturer differs from the supervisor)",
        description = "\"Phân công GV nhận xét\" screen (/department/reviewers)",
        precondition = "Active Head of Major of \"Kỹ thuật phần mềm\" and Student accounts exist; the current semester has students already assigned to a supervisor and a commenting lecturer")
class PhanCongGVNXIntegrationTest {

    private static final String FN_VIEW = "View Commenting Lecturer Assignment List";
    private static final String FN_MANUAL = "Assign Commenting Lecturer Manually";
    private static final String BASE = "/api/v1/assignments/commenting-lecturers";
    private static final Set<String> ELIGIBLE_STAGES = Set.of("STAGE_2_TOPIC_CONFIRMED", "STAGE_3_OUTLINE_APPROVED",
            "STAGE_4_REPORT_APPROVED", "STAGE_5_REVIEW_PASSED", "STAGE_6_DEFENSE_COMPLETED");
    private static final String PRE_TBM = "The Head of Major of \"Kỹ thuật phần mềm\" is logged in; the current semester has students already assigned to a supervisor and a commenting lecturer";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie hom;
    private String semesterPublicId;
    private Long semesterId;

    @BeforeEach
    void setUp() throws Exception {
        hom = cookieOf(firstLong("SELECT m.head_account_id FROM major m JOIN account a ON a.id = m.head_account_id "
                + "WHERE m.name = 'Kỹ thuật phần mềm' AND a.status = 1"));
        JsonNode cur = expect(mockMvc.perform(get("/semester/current").cookie(hom)).andReturn(), 200, 1000).path("data");
        semesterPublicId = cur.has("publicId") ? cur.path("publicId").asText() : cur.path("id").asText();
        semesterId = firstLong("SELECT id FROM semester WHERE name = '" + cur.path("name").asText().replace("'", "''") + "'");
    }

    // ================================================================ Xem danh sách

    @Test
    @IntegrationTestCase(id = "ITC306", function = FN_VIEW,
            description = "Verify that the student list and the commenting lecturer list of the semester can be loaded",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /api/v1/assignments/commenting-lecturers/students with the current semester and status ALL.\n"
                    + "3. Call GET /api/v1/assignments/commenting-lecturers with the current semester.",
            expected = "1. Student list: HTTP 200, code = 1000, message \"Lấy danh sách sinh viên phân công thành công\"; the number of students with a commenting lecturer equals the number of outlines with a commenting lecturer in the semester.\n"
                    + "2. Lecturer list: HTTP 200, code = 1000, message \"Lấy danh sách giảng viên nhận xét thành công\"; it contains only supervisors who are supervising students in the semester.",
            precondition = PRE_TBM)
    void ITC306_listStudentsAndLecturers() throws Exception {
        JsonNode st = expect(mockMvc.perform(get(BASE + "/students").param("semesterId", semesterPublicId).param("status", "ALL")
                .cookie(hom)).andReturn(), 200, 1000);
        assertThat(st.path("message").asText()).isEqualTo("Lấy danh sách sinh viên phân công thành công");
        int assigned = 0;
        for (JsonNode s : st.path("data")) if (!s.path("commentingLecturerId").isNull() && s.path("commentingLecturerId").asLong() != 0) assigned++;
        assertThat((long) assigned).isEqualTo(count("SELECT COUNT(*) FROM thesis_outline o JOIN thesis_topic t ON t.id = o.thesis_topic_id "
                + "WHERE t.semester_id = ? AND o.commenting_lecture_id IS NOT NULL", semesterId));

        JsonNode cl = expect(mockMvc.perform(get(BASE).param("semesterId", semesterPublicId).cookie(hom)).andReturn(), 200, 1000);
        assertThat(cl.path("message").asText()).isEqualTo("Lấy danh sách giảng viên nhận xét thành công");
        assertThat(cl.path("data")).isNotEmpty();
        for (JsonNode l : cl.path("data")) {
            assertThat(count("SELECT COUNT(*) FROM thesis_topic WHERE semester_id = ? AND (lecturer_id = ? OR co_lecturer_id = ?)",
                    semesterId, l.path("id").asLong(), l.path("id").asLong())).isPositive();
        }
    }

    @Test
    @IntegrationTestCase(id = "ITC307", function = FN_VIEW,
            description = "Verify the supervisor and commenting lecturer information of a student in the list",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /api/v1/assignments/commenting-lecturers/students with the current semester and find the student by student code.",
            expected = "1. The API returns HTTP 200 with code = 1000; exactly 1 student has the searched student code.\n"
                    + "2. The supervisor and commenting lecturer of the student match the data stored on the thesis and the outline.",
            precondition = PRE_TBM)
    void ITC307_studentLecturerInfo() throws Exception {
        JsonNode data = expect(mockMvc.perform(get(BASE + "/students").param("semesterId", semesterPublicId).param("status", "ALL")
                .cookie(hom)).andReturn(), 200, 1000).path("data");
        JsonNode s = null;
        for (JsonNode x : data) if (!x.path("commentingLecturerId").isNull()) { s = x; break; }
        assertThat(s).isNotNull();
        String code = s.path("studentCode").asText();
        int found = 0;
        for (JsonNode x : data) if (code.equals(x.path("studentCode").asText())) found++;
        assertThat(found).isEqualTo(1);
        assertThat(s.path("supervisorId").asLong()).isEqualTo(
                firstLong("SELECT lecturer_id FROM thesis_topic WHERE id = " + s.path("topicId").asLong()));
        assertThat(s.path("commentingLecturerId").asLong()).isEqualTo(reviewerOf(s.path("topicId").asLong()));
    }

    @Test
    @IntegrationTestCase(id = "ITC308", function = FN_VIEW,
            description = "Verify that no student matches a keyword that does not exist",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call GET /api/v1/assignments/commenting-lecturers/students with the current semester and compare with the keyword \"KHONGTONTAI9999\".",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. No student has a student code, name or thesis containing \"KHONGTONTAI9999\".",
            precondition = PRE_TBM)
    void ITC308_noStudentMatchesKeyword() throws Exception {
        JsonNode data = expect(mockMvc.perform(get(BASE + "/students").param("semesterId", semesterPublicId).param("status", "ALL")
                .cookie(hom)).andReturn(), 200, 1000).path("data");
        for (JsonNode x : data) {
            String text = (x.path("studentCode").asText() + " " + x.path("studentName").asText() + " " + x.path("topicTitle").asText()).toLowerCase();
            assertThat(text).doesNotContain("khongtontai9999");
        }
    }

    // ================================================================ Phân công thủ công

    @Test
    @IntegrationTestCase(id = "ITC309", function = FN_MANUAL,
            description = "Verify that the supervisor of a student cannot be assigned as the commenting lecturer",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /api/v1/assignments/commenting-lecturers/manual with the supervisor of a student whose thesis is in progress and has a confirmed title.",
            expected = "1. The API returns HTTP 400 with code = 3067 and message \"Giảng viên nhận xét không được trùng với giảng viên hướng dẫn của sinh viên\".\n"
                    + "2. Data: the commenting lecturer of the student is unchanged.",
            precondition = PRE_TBM + "; a student has a thesis in progress with a confirmed title")
    void ITC309_assignSupervisorAsReviewer() throws Exception {
        JsonNode s = pickStudent(true, false);
        Long before = reviewerOf(s.path("topicId").asLong());
        JsonNode res = expect(manual(s.path("supervisorId").asLong(), s.path("topicId").asLong(), hom), 400, 3067);
        assertThat(res.path("message").asText()).isEqualTo("Giảng viên nhận xét không được trùng với giảng viên hướng dẫn của sinh viên");
        assertThat(reviewerOf(s.path("topicId").asLong())).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC310", function = FN_MANUAL,
            description = "Verify reassigning the current commenting lecturer to a student",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /api/v1/assignments/commenting-lecturers/manual with the current commenting lecturer and the thesis id of a student whose thesis is in progress.",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Phân công giảng viên nhận xét thành công\".\n"
                    + "2. Data: the commenting lecturer of the student is unchanged.",
            precondition = PRE_TBM + "; a student has a thesis in progress with a confirmed title and a commenting lecturer")
    void ITC310_reassignSameReviewer() throws Exception {
        JsonNode s = pickStudent(true, true);
        Long reviewer = s.path("commentingLecturerId").asLong();
        JsonNode res = expect(manual(reviewer, s.path("topicId").asLong(), hom), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Phân công giảng viên nhận xét thành công");
        assertThat(reviewerOf(s.path("topicId").asLong())).isEqualTo(reviewer);
    }

    @Test
    @IntegrationTestCase(id = "ITC311", function = FN_MANUAL,
            description = "Verify that a commenting lecturer cannot be assigned to a disqualified thesis",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /api/v1/assignments/commenting-lecturers/manual with a lecturer other than the supervisor and the current commenting lecturer, and the id of a disqualified thesis.",
            expected = "1. The API returns HTTP 409 with code = 3057 and message \"Đề tài không ở trạng thái đang thực hiện\".\n"
                    + "2. Data: the commenting lecturer of the student is unchanged.",
            precondition = PRE_TBM + "; a student has a disqualified thesis that already has a commenting lecturer")
    void ITC311_assignDisqualifiedTopic() throws Exception {
        JsonNode s = pickStudent(false, true);
        long topicId = s.path("topicId").asLong();
        Long before = reviewerOf(topicId);
        Long other = firstLong("SELECT sa.teacher_id FROM semester_advisor sa WHERE sa.semester_id = " + semesterId
                + " AND sa.teacher_id NOT IN (" + s.path("supervisorId").asLong() + ", " + before + ") ORDER BY sa.teacher_id LIMIT 1");
        JsonNode res = expect(manual(other, topicId, hom), 409, 3057);
        assertThat(res.path("message").asText()).isEqualTo("Đề tài không ở trạng thái đang thực hiện");
        assertThat(reviewerOf(topicId)).isEqualTo(before);
    }

    @Test
    @IntegrationTestCase(id = "ITC312", function = FN_MANUAL,
            description = "Verify that assigning a commenting lecturer without selecting any student is rejected",
            procedure = "1. Log in as the Head of Major.\n"
                    + "2. Call POST /api/v1/assignments/commenting-lecturers/manual with a lecturer and an empty student list.",
            expected = "1. The API returns HTTP 400 with code = 4000 and message \"Danh sách sinh viên hoặc đề tài không được để trống\".\n"
                    + "2. Data: the number of outlines with a commenting lecturer in the semester is unchanged.",
            precondition = PRE_TBM)
    void ITC312_assignWithoutStudents() throws Exception {
        long before = reviewedCount();
        Long lecturer = firstLong("SELECT teacher_id FROM semester_advisor WHERE semester_id = " + semesterId + " ORDER BY teacher_id LIMIT 1");
        JsonNode res = expect(mockMvc.perform(post(BASE + "/manual").cookie(hom).contentType(MediaType.APPLICATION_JSON)
                .content("{\"commentingLecturerId\":" + lecturer + ",\"studentOrTopicIds\":[]}")).andReturn(), 400, 4000);
        assertThat(res.path("message").asText()).isEqualTo("Danh sách sinh viên hoặc đề tài không được để trống");
        assertThat(reviewedCount()).isEqualTo(before);
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-065", scenario = "A student calls the commenting lecturer assignment API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "POST /api/v1/assignments/commenting-lecturers/manual (change the commenting lecturer of 1 student)",
            then = "HTTP 403, code = 2001; the commenting lecturer of the student is unchanged")
    void TC_SEC_065_student_assignReviewer() throws Exception {
        Cookie student = cookieOf(firstLong("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1"));
        JsonNode s = pickStudent(true, true);
        long topicId = s.path("topicId").asLong();
        Long before = reviewerOf(topicId);
        Long other = firstLong("SELECT sa.teacher_id FROM semester_advisor sa WHERE sa.semester_id = " + semesterId
                + " AND sa.teacher_id NOT IN (" + s.path("supervisorId").asLong() + ", " + before + ") ORDER BY sa.teacher_id LIMIT 1");
        expect(manual(other, topicId, student), 403, 2001);
        assertThat(reviewerOf(topicId)).isEqualTo(before);
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-102", scenario = "An unauthenticated user calls the commenting lecturer auto-distribution API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent",
            when = "POST /api/v1/assignments/commenting-lecturers/auto-distribute (without preview)",
            then = "HTTP 401, code = 2000; the number of outlines with a commenting lecturer in the semester is unchanged")
    void TC_SEC_102_anonymous_autoDistribute() throws Exception {
        long before = reviewedCount();
        expect(mockMvc.perform(post(BASE + "/auto-distribute").contentType(MediaType.APPLICATION_JSON)
                .content("{\"semesterId\":\"" + semesterPublicId + "\",\"preview\":false}")).andReturn(), 401, 2000);
        assertThat(reviewedCount()).isEqualTo(before);
    }

    // ================================================================ helpers

    /** inProgress = true: đề tài đang thực hiện, đã chốt tên; false: đề tài đã bị loại. needReviewer: đã có GV nhận xét khác GVHD */
    private JsonNode pickStudent(boolean inProgress, boolean needReviewer) throws Exception {
        JsonNode data = expect(mockMvc.perform(get(BASE + "/students").param("semesterId", semesterPublicId).param("status", "ALL")
                .cookie(hom)).andReturn(), 200, 1000).path("data");
        for (JsonNode s : data) {
            boolean ip = "IN_PROGRESS".equals(s.path("topicStatus").asText()) && ELIGIBLE_STAGES.contains(s.path("currentStage").asText());
            boolean hasReviewer = !s.path("commentingLecturerId").isNull() && s.path("commentingLecturerId").asLong() != 0
                    && s.path("commentingLecturerId").asLong() != s.path("supervisorId").asLong();
            if (s.path("supervisorId").isNull()) continue;
            if (inProgress != ip) continue;
            if (!inProgress && !"IN_PROGRESS".equals(s.path("topicStatus").asText()) && hasReviewer) return s;
            if (inProgress && (!needReviewer || hasReviewer)) return s;
        }
        throw new AssertionError("Không tìm thấy sinh viên phù hợp cho test");
    }

    private MvcResult manual(Long lecturerId, Long topicId, Cookie cookie) throws Exception {
        return mockMvc.perform(post(BASE + "/manual").cookie(cookie).contentType(MediaType.APPLICATION_JSON)
                .content("{\"commentingLecturerId\":" + lecturerId + ",\"studentOrTopicIds\":[" + topicId + "]}")).andReturn();
    }

    private Long reviewerOf(long topicId) {
        entityManager.flush();
        List<Long> r = jdbcTemplate.queryForList("SELECT commenting_lecture_id FROM thesis_outline WHERE thesis_topic_id = ?", Long.class, topicId);
        return r.isEmpty() ? null : r.get(0);
    }

    private long reviewedCount() {
        return count("SELECT COUNT(*) FROM thesis_outline o JOIN thesis_topic t ON t.id = o.thesis_topic_id "
                + "WHERE t.semester_id = ? AND o.commenting_lecture_id IS NOT NULL", semesterId);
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
