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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Integration test (MockMvc) chức năng Quản lý biên bản bảo vệ của Thư ký hội đồng
 * (/lecturer/defense/councils/{hội đồng}?tab=grading → "Lập & Nộp biên bản", ?tab=summary → cột Biên bản).
 * Cùng danh sách case với bộ Playwright FE/Frontend/e2e/tests/integration/defense/QuanLyBienBanBaoVe.lecturer.spec.ts
 * (ITC328–ITC332, TC-SEC-109–TC-SEC-111). ITC333–ITC340 và TC-SEC-112 CHỈ chạy ở đây: lưu nháp / chốt biên bản
 * thành công tạo bản ghi không có API xóa (không dọn được bằng API), và .env.e2e chưa có tài khoản Chủ tịch
 * của "HD KTPM 01". MockMvc tự rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Defense Minutes Management",
        sheet = "QuanLyBienBanBaoVe",
        requirement = "Verify that the council Secretary creates, saves as draft and finalizes the defense minutes of each student, and that council members view the minutes",
        description = "\"Hội đồng của tôi\" screen → \"Chấm điểm\" / \"Tổng hợp\" tab → \"Biên bản bảo vệ\" dialog (/lecturer/defense/councils)",
        precondition = "\"HD KTPM 01\" is published; \"SV3 Test Mới\" (99B14003) has a defense slot and no minutes; \"SV1 Test Đạt\" (99B14001) completed the defense and the minutes are finalized")
class QuanLyBienBanBaoVeIntegrationTest {

    private static final String FN_VIEW = "View Defense Minutes";
    private static final String FN_SAVE = "Save Draft Defense Minutes";
    private static final String FN_FINALIZE = "Finalize Defense Minutes";

    private static final String SECRETARY = "Nguyễn Kỹ thuật phần mềm";
    private static final String CHAIR = "Lê Hoàng Nam";
    private static final String NEW_CODE = "99B14003";
    private static final String DONE_CODE = "99B14001";

    private static final String SUMMARY = "ITC Sinh viên trình bày kiến trúc hệ thống và demo chức năng chính";
    private static final String QA = "ITC Câu hỏi 1: Vì sao chọn Spring Boot? – Trả lời: dễ triển khai";
    private static final String CONCLUSION = "ITC Hội đồng đánh giá đồ án đạt yêu cầu";
    private static final String REQUIREMENT = "ITC Bổ sung chương kiểm thử";

    private static final String COUNCIL_STATE = "\"HD KTPM 01\" is published with Chairperson \"Lê Hoàng Nam\", Secretary \"Nguyễn Kỹ thuật phần mềm\" and Members \"Lê Văn Khoa\", \"Hoàng Thị Yến\", \"Lý Thị Thanh Thảo\"";
    private static final String PRE_BASE = "The lecturer \"Nguyễn Kỹ thuật phần mềm\" (Secretary) is logged in. " + COUNCIL_STATE;
    private static final String NEW_STATE = "student \"SV3 Test Mới\" (99B14003) passed the review, has a defense slot and has no minutes yet";
    private static final String PRE_NEW = PRE_BASE + "; " + NEW_STATE;
    private static final String PRE_DONE = PRE_BASE + "; student \"SV1 Test Đạt\" (99B14001) completed the defense and the Secretary finalized the minutes";
    private static final String PRE_CHAIR = "The lecturer \"Lê Hoàng Nam\" (Chairperson) is logged in. " + COUNCIL_STATE + "; " + NEW_STATE;

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccountRepository accountRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private EntityManager entityManager;

    private Cookie secretary;
    private final Map<String, String> assignmentIds = new HashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        secretary = cookieOfTeacher(SECRETARY);
        String councilId = null;
        for (JsonNode c : body(mockMvc.perform(get("/defense-council/my").cookie(secretary)).andReturn()).path("data")) {
            if ("HD KTPM 01".equals(c.path("name").asText())) councilId = c.path("councilPublicId").asText();
        }
        assertThat(councilId).isNotBlank();
        JsonNode board = body(mockMvc.perform(get("/defense-council/" + councilId + "/council-evaluation").cookie(secretary)).andReturn()).path("data");
        for (JsonNode s : board.path("students")) assignmentIds.put(s.path("studentCode").asText(), s.path("defenseAssignmentPublicId").asText());
        assertThat(assignmentIds).containsKeys(NEW_CODE, DONE_CODE);
        assertThat(minutesOf(NEW_CODE)).as("Tiền điều kiện: 99B14003 chưa có biên bản").isNull();
        assertThat(minutesOf(DONE_CODE).get("status")).isEqualTo("FINALIZED");
    }

    // ================================================================ Xem

    @Test
    @IntegrationTestCase(id = "ITC328", function = FN_VIEW,
            description = "Verify that the Secretary can open the minutes of a student whose minutes have not been created",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-assignment/{assignment id of 99B14003}/defense-minutes.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The minutes of \"SV3 Test Mới\" (99B14003) are not created and the Secretary is allowed to edit them.\n"
                    + "3. Data: student 99B14003 still has no minutes.",
            precondition = PRE_NEW)
    void ITC328_viewNewMinutes() throws Exception {
        JsonNode d = expect(getMinutes(secretary, NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("studentCode").asText()).isEqualTo(NEW_CODE);
        assertThat(d.path("studentName").asText()).isEqualTo("SV3 Test Mới");
        assertThat(d.path("minutesPublicId").isMissingNode() || d.path("minutesPublicId").isNull()).isTrue();
        assertThat(d.path("editable").asBoolean()).isTrue();
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC329", function = FN_VIEW,
            description = "Verify that the Secretary can view the finalized minutes of a student who completed the defense",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call GET /defense-assignment/{assignment id of 99B14001}/defense-minutes.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The minutes of \"SV1 Test Đạt\" (99B14001) are finalized, created by \"Nguyễn Kỹ thuật phần mềm\" and not editable; the presentation content matches the stored data.\n"
                    + "3. Data: the minutes of 99B14001 are still finalized.",
            precondition = PRE_DONE)
    void ITC329_viewFinalizedMinutes() throws Exception {
        JsonNode d = expect(getMinutes(secretary, DONE_CODE), 200, 1000).path("data");
        assertThat(d.path("status").asText()).isEqualTo("FINALIZED");
        assertThat(d.path("secretaryName").asText()).isEqualTo(SECRETARY);
        assertThat(d.path("editable").asBoolean()).isFalse();
        Map<String, Object> db = minutesOf(DONE_CODE);
        assertThat(d.path("presentationSummary").asText()).isEqualTo(db.get("presentation_summary"));
        assertThat(db.get("status")).isEqualTo("FINALIZED");
    }

    @Test
    @IntegrationTestCase(id = "ITC340", function = FN_VIEW,
            description = "Verify that the Chairperson can only view the minutes in read-only mode (MockMvc only)",
            procedure = "1. Log in as the Council Chairperson (\"Lê Hoàng Nam\").\n"
                    + "2. Call GET /defense-assignment/{assignment id of 99B14003}/defense-minutes.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The minutes of \"SV3 Test Mới\" (99B14003) are not created and the Chairperson is not allowed to edit them.",
            precondition = PRE_CHAIR)
    void ITC340_chairViewOnly() throws Exception {
        JsonNode d = expect(getMinutes(cookieOfTeacher(CHAIR), NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("studentCode").asText()).isEqualTo(NEW_CODE);
        assertThat(d.path("editable").asBoolean()).isFalse();
    }

    // ================================================================ Lưu nháp

    @Test
    @IntegrationTestCase(id = "ITC333", function = FN_SAVE,
            description = "Verify that the Secretary can save the draft minutes for the first time (MockMvc only)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with defense content \"" + SUMMARY + "\", questions and answers \"" + QA + "\", conclusion \"" + CONCLUSION + "\" and a required revision \"" + REQUIREMENT + "\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lưu nháp biên bản bảo vệ thành công\".\n"
                    + "2. Student 99B14003 has draft minutes created by \"Nguyễn Kỹ thuật phần mềm\", storing the 3 entered contents and the required revision.",
            precondition = PRE_NEW)
    void ITC333_saveDraft() throws Exception {
        JsonNode res = expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, true, REQUIREMENT), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lưu nháp biên bản bảo vệ thành công");
        Map<String, Object> db = minutesOf(NEW_CODE);
        assertThat(db.get("status")).isEqualTo("DRAFT");
        assertThat(db.get("secretary_name")).isEqualTo(SECRETARY);
        assertThat(db.get("presentation_summary")).isEqualTo(SUMMARY);
        assertThat(db.get("qa_content")).isEqualTo(QA);
        assertThat(db.get("council_conclusion")).isEqualTo(CONCLUSION);
        assertThat(db.get("revision_required")).isEqualTo(true);
        assertThat(db.get("revision_requirement")).isEqualTo(REQUIREMENT);
    }

    @Test
    @IntegrationTestCase(id = "ITC334", function = FN_SAVE,
            description = "Verify saving a draft when no revision is required but a revision content is still sent (MockMvc only)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with all 3 contents, no revision required, and revision content \"" + REQUIREMENT + "\".",
            expected = "1. The API returns HTTP 200 with code = 1000 and message \"Lưu nháp biên bản bảo vệ thành công\".\n"
                    + "2. The minutes of 99B14003 record that no revision is required and store no revision content.",
            precondition = PRE_NEW)
    void ITC334_saveDraft_noRevisionDropsRequirement() throws Exception {
        JsonNode res = expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, false, REQUIREMENT), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Lưu nháp biên bản bảo vệ thành công");
        Map<String, Object> db = minutesOf(NEW_CODE);
        assertThat(db.get("revision_required")).isEqualTo(false);
        assertThat(db.get("revision_requirement")).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC338", function = FN_SAVE,
            description = "Verify that finalized minutes cannot be edited (MockMvc only)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with all contents and no revision required, then call PATCH .../defense-minutes/finalize.\n"
                    + "3. Call PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes again with conclusion \"ITC Kết luận sửa sau khi chốt\".",
            expected = "1. Step 2 succeeds and the minutes are finalized.\n"
                    + "2. Step 3 returns HTTP 409 with code = 3151 and message \"Biên bản bảo vệ đã được chốt, không thể chỉnh sửa\".\n"
                    + "3. The conclusion in the minutes is still \"" + CONCLUSION + "\".",
            precondition = PRE_NEW)
    void ITC338_editFinalized() throws Exception {
        expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, false, null), 200, 1000);
        expect(finalize(secretary, NEW_CODE), 200, 1000);
        JsonNode res = expect(save(secretary, NEW_CODE, SUMMARY, QA, "ITC Kết luận sửa sau khi chốt", false, null), 409, 3151);
        assertThat(res.path("message").asText()).isEqualTo("Biên bản bảo vệ đã được chốt, không thể chỉnh sửa");
        assertThat(minutesOf(NEW_CODE).get("council_conclusion")).isEqualTo(CONCLUSION);
    }

    @Test
    @IntegrationTestCase(id = "ITC339", function = FN_SAVE,
            description = "Verify that the minutes of a student who completed the defense cannot be saved (MockMvc only)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-assignment/{assignment id of 99B14001}/defense-minutes with conclusion \"ITC Kết luận mới\".",
            expected = "1. The API returns HTTP 409 with code = 3149 and message \"Sinh viên chưa đạt phản biện, đã hoàn tất bảo vệ hoặc không còn thực hiện đồ án, không thể thao tác chấm điểm / biên bản bảo vệ\".\n"
                    + "2. The minutes of 99B14001 are unchanged.",
            precondition = PRE_DONE)
    void ITC339_saveCompletedStudent() throws Exception {
        Map<String, Object> before = minutesOf(DONE_CODE);
        JsonNode res = expect(save(secretary, DONE_CODE, SUMMARY, QA, "ITC Kết luận mới", false, null), 409, 3149);
        assertThat(res.path("message").asText()).isEqualTo("Sinh viên chưa đạt phản biện, đã hoàn tất bảo vệ hoặc không còn thực hiện đồ án, "
                + "không thể thao tác chấm điểm / biên bản bảo vệ");
        assertThat(minutesOf(DONE_CODE)).isEqualTo(before);
    }

    // ================================================================ Nộp (chốt)

    @Test
    @IntegrationTestCase(id = "ITC330", function = FN_FINALIZE,
            description = "Verify that minutes with no content cannot be finalized",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with every content empty and without choosing whether a revision is required.\n"
                    + "3. Call PATCH /defense-assignment/{assignment id of 99B14003}/defense-minutes/finalize.",
            expected = "1. Step 2 returns HTTP 200 with code = 1000.\n"
                    + "2. Step 3 returns HTTP 400 with code = 3152 and message \"Biên bản phải có đủ tóm tắt trình bày, nội dung hỏi đáp và kết luận của Hội đồng trước khi chốt\".\n"
                    + "3. The minutes of 99B14003 are still a draft.",
            precondition = PRE_NEW)
    void ITC330_finalize_empty() throws Exception {
        expect(save(secretary, NEW_CODE, null, null, null, null, null), 200, 1000);
        JsonNode res = expect(finalize(secretary, NEW_CODE), 400, 3152);
        assertThat(res.path("message").asText())
                .isEqualTo("Biên bản phải có đủ tóm tắt trình bày, nội dung hỏi đáp và kết luận của Hội đồng trước khi chốt");
        assertThat(minutesOf(NEW_CODE).get("status")).isEqualTo("DRAFT");
    }

    @Test
    @IntegrationTestCase(id = "ITC331", function = FN_FINALIZE,
            description = "Verify that minutes requiring a revision without revision content cannot be finalized",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with defense content \"" + SUMMARY + "\", questions and answers \"" + QA + "\", conclusion \"" + CONCLUSION + "\", revision required and an empty revision content.\n"
                    + "3. Call PATCH /defense-assignment/{assignment id of 99B14003}/defense-minutes/finalize.",
            expected = "1. Step 2 returns HTTP 200 with code = 1000.\n"
                    + "2. Step 3 returns HTTP 400 with code = 3154 and message \"Phải nhập nội dung Hội đồng yêu cầu chỉnh sửa khi chọn sinh viên phải nộp lại báo cáo\".\n"
                    + "3. The minutes of 99B14003 are still a draft.",
            precondition = PRE_NEW)
    void ITC331_finalize_revisionRequirementMissing() throws Exception {
        expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, true, null), 200, 1000);
        JsonNode res = expect(finalize(secretary, NEW_CODE), 400, 3154);
        assertThat(res.path("message").asText())
                .isEqualTo("Phải nhập nội dung Hội đồng yêu cầu chỉnh sửa khi chọn sinh viên phải nộp lại báo cáo");
        assertThat(minutesOf(NEW_CODE).get("status")).isEqualTo("DRAFT");
    }

    @Test
    @IntegrationTestCase(id = "ITC332", function = FN_FINALIZE,
            description = "Verify that the minutes are not saved when the submission is not confirmed",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Do not call the save / finalize API; call GET /defense-assignment/{assignment id of 99B14003}/defense-minutes again.",
            expected = "1. The API returns HTTP 200 with code = 1000.\n"
                    + "2. The minutes of 99B14003 are still not created and the Secretary is still allowed to edit them.\n"
                    + "3. Data: student 99B14003 still has no minutes.",
            precondition = PRE_NEW)
    void ITC332_noConfirmKeepsNothing() throws Exception {
        JsonNode d = expect(getMinutes(secretary, NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("minutesPublicId").isMissingNode() || d.path("minutesPublicId").isNull()).isTrue();
        assertThat(d.path("editable").asBoolean()).isTrue();
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC335", function = FN_FINALIZE,
            description = "Verify that finalizing is rejected when the Secretary has not created the minutes (MockMvc only)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PATCH /defense-assignment/{assignment id of 99B14003}/defense-minutes/finalize.",
            expected = "1. The API returns HTTP 404 with code = 3150 and message \"Thư ký chưa lập biên bản bảo vệ cho sinh viên này\".\n"
                    + "2. Student 99B14003 still has no minutes.",
            precondition = PRE_NEW)
    void ITC335_finalize_notCreated() throws Exception {
        JsonNode res = expect(finalize(secretary, NEW_CODE), 404, 3150);
        assertThat(res.path("message").asText()).isEqualTo("Thư ký chưa lập biên bản bảo vệ cho sinh viên này");
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @IntegrationTestCase(id = "ITC336", function = FN_FINALIZE,
            description = "Verify that finalizing is rejected when it has not been chosen whether a revision is required (MockMvc only)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with all 3 contents and without choosing whether a revision is required.\n"
                    + "3. Call PATCH /defense-assignment/{assignment id of 99B14003}/defense-minutes/finalize.",
            expected = "1. Step 2 returns HTTP 200 with code = 1000.\n"
                    + "2. Step 3 returns HTTP 400 with code = 3153 and message \"Phải chọn sinh viên có phải chỉnh sửa và nộp lại báo cáo sau bảo vệ hay không trước khi chốt biên bản\".\n"
                    + "3. The minutes of 99B14003 are still a draft.",
            precondition = PRE_NEW)
    void ITC336_finalize_revisionFlagMissing() throws Exception {
        expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, null, null), 200, 1000);
        JsonNode res = expect(finalize(secretary, NEW_CODE), 400, 3153);
        assertThat(res.path("message").asText())
                .isEqualTo("Phải chọn sinh viên có phải chỉnh sửa và nộp lại báo cáo sau bảo vệ hay không trước khi chốt biên bản");
        assertThat(minutesOf(NEW_CODE).get("status")).isEqualTo("DRAFT");
    }

    @Test
    @IntegrationTestCase(id = "ITC337", function = FN_FINALIZE,
            description = "Verify that the Secretary can finalize complete minutes (MockMvc only)",
            procedure = "1. Log in as the Council Secretary.\n"
                    + "2. Call PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with defense content \"" + SUMMARY + "\", questions and answers \"" + QA + "\", conclusion \"" + CONCLUSION + "\" and a required revision \"" + REQUIREMENT + "\".\n"
                    + "3. Call PATCH /defense-assignment/{assignment id of 99B14003}/defense-minutes/finalize.\n"
                    + "4. Call GET /defense-assignment/{assignment id of 99B14003}/defense-minutes.",
            expected = "1. Step 2 returns HTTP 200 with code = 1000.\n"
                    + "2. Step 3 returns HTTP 200 with code = 1000 and message \"Chốt biên bản bảo vệ thành công\".\n"
                    + "3. Step 4: the minutes are finalized, have a finalization time and are no longer editable.\n"
                    + "4. Data: the minutes of 99B14003 are finalized and have a finalization time.",
            precondition = PRE_NEW)
    void ITC337_finalize_success() throws Exception {
        expect(save(secretary, NEW_CODE, SUMMARY, QA, CONCLUSION, true, REQUIREMENT), 200, 1000);
        JsonNode res = expect(finalize(secretary, NEW_CODE), 200, 1000);
        assertThat(res.path("message").asText()).isEqualTo("Chốt biên bản bảo vệ thành công");
        JsonNode d = expect(getMinutes(secretary, NEW_CODE), 200, 1000).path("data");
        assertThat(d.path("status").asText()).isEqualTo("FINALIZED");
        assertThat(d.path("finalizedAt").isNull() || d.path("finalizedAt").isMissingNode()).isFalse();
        assertThat(d.path("editable").asBoolean()).isFalse();
        Map<String, Object> db = minutesOf(NEW_CODE);
        assertThat(db.get("status")).isEqualTo("FINALIZED");
        assertThat(db.get("finalized_at")).isNotNull();
    }

    // ================================================================ SecurityTest

    @Test
    @SecurityTestCase(id = "TC-SEC-109", scenario = "A student calls the save defense minutes API",
            roleSession = "Student (STUDENT), logged in", technique = Technique.EP,
            given = "Logged in with a Student account",
            when = "PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with the Student session",
            then = "HTTP 403, code = 2001, message \"Bạn không có quyền truy cập (access denied)\"; student 99B14003 still has no minutes")
    void TC_SEC_109_student_saveMinutes() throws Exception {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN user_role ur ON ur.user_id = a.id "
                + "WHERE ur.role_name = 'STUDENT' AND a.status = 1 ORDER BY a.id LIMIT 1", Long.class);
        JsonNode res = expect(save(cookieOf(ids.get(0)), NEW_CODE, SUMMARY, QA, CONCLUSION, false, null), 403, 2001);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không có quyền truy cập (access denied)");
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-110", scenario = "An unauthenticated user calls the finalize defense minutes API",
            roleSession = "Not logged in (no session cookie)", technique = Technique.EP,
            given = "No login cookie is sent",
            when = "PATCH /defense-assignment/{assignment id of 99B14003}/defense-minutes/finalize",
            then = "HTTP 401, code = 2000; student 99B14003 still has no minutes")
    void TC_SEC_110_anonymous_finalize() throws Exception {
        expect(finalize(null, NEW_CODE), 401, 2000);
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-111", scenario = "A lecturer outside the council calls the save defense minutes API",
            roleSession = "Supervisor (SUPERVISOR) who is not a member of \"HD KTPM 01\", logged in", technique = Technique.EP,
            given = "Logged in with a lecturer account that does not belong to \"HD KTPM 01\"",
            when = "PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with that lecturer session",
            then = "HTTP 403, code = 3120, message \"Bạn không phải là thành viên của Hội đồng này\"; student 99B14003 still has no minutes")
    void TC_SEC_111_outsider_saveMinutes() throws Exception {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN teacher t ON t.account_id = a.id "
                + "JOIN user_role ur ON ur.user_id = a.id WHERE ur.role_name = 'SUPERVISOR' AND a.status = 1 "
                + "AND t.id NOT IN (SELECT m.teacher_id FROM defense_council_member m JOIN defense_council dc ON dc.id = m.council_id "
                + "WHERE dc.code = 'KTPM202601') ORDER BY a.id LIMIT 1", Long.class);
        assertThat(ids).as("Không có giảng viên ngoài HD KTPM 01").hasSize(1);
        JsonNode res = expect(save(cookieOf(ids.get(0)), NEW_CODE, SUMMARY, QA, CONCLUSION, false, null), 403, 3120);
        assertThat(res.path("message").asText()).isEqualTo("Bạn không phải là thành viên của Hội đồng này");
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    @Test
    @SecurityTestCase(id = "TC-SEC-112", scenario = "The council Chairperson calls the save defense minutes API (MockMvc only)",
            roleSession = "Chairperson of council \"HD KTPM 01\" (\"Lê Hoàng Nam\"), logged in", technique = Technique.DECISION_TABLE,
            given = "Logged in with the Chairperson account of \"HD KTPM 01\"",
            when = "PUT /defense-assignment/{assignment id of 99B14003}/defense-minutes with the Chairperson session",
            then = "HTTP 403, code = 3146, message \"Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này\"; student 99B14003 still has no minutes")
    void TC_SEC_112_chair_saveMinutes() throws Exception {
        JsonNode res = expect(save(cookieOfTeacher(CHAIR), NEW_CODE, SUMMARY, QA, CONCLUSION, false, null), 403, 3146);
        assertThat(res.path("message").asText()).isEqualTo("Vai trò của bạn trong Hội đồng không có quyền thực hiện thao tác này");
        assertThat(minutesOf(NEW_CODE)).isNull();
    }

    // ================================================================ helpers

    private Cookie cookieOfTeacher(String fullName) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT a.id FROM account a JOIN teacher t ON t.account_id = a.id "
                + "JOIN defense_council_member m ON m.teacher_id = t.id JOIN defense_council dc ON dc.id = m.council_id "
                + "WHERE dc.code = 'KTPM202601' AND CONCAT(a.first_name, ' ', a.last_name) = ?", Long.class, fullName);
        assertThat(ids).as("Không có thành viên " + fullName).hasSize(1);
        return cookieOf(ids.get(0));
    }

    private Cookie cookieOf(Long accountId) {
        Account account = accountRepository.findByIdAndStatus(accountId).orElseThrow();
        return new Cookie("access_token", authenticationService.createToken(account));
    }

    private MvcResult getMinutes(Cookie cookie, String studentCode) throws Exception {
        return mockMvc.perform(withCookie(get(minutesPath(studentCode)), cookie)).andReturn();
    }

    private MvcResult save(Cookie cookie, String studentCode, String summary, String qa, String conclusion,
                           Boolean revisionRequired, String requirement) throws Exception {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("presentationSummary", summary);
        req.put("qaContent", qa);
        req.put("councilConclusion", conclusion);
        req.put("revisionRequired", revisionRequired);
        req.put("revisionRequirement", requirement);
        return mockMvc.perform(withCookie(put(minutesPath(studentCode)).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)), cookie)).andReturn();
    }

    private MvcResult finalize(Cookie cookie, String studentCode) throws Exception {
        return mockMvc.perform(withCookie(patch(minutesPath(studentCode) + "/finalize"), cookie)).andReturn();
    }

    private MockHttpServletRequestBuilder withCookie(MockHttpServletRequestBuilder req, Cookie cookie) {
        return cookie == null ? req : req.cookie(cookie);
    }

    private String minutesPath(String studentCode) {
        return "/defense-assignment/" + assignmentIds.get(studentCode) + "/defense-minutes";
    }

    // Biên bản của sinh viên đọc thẳng DB sau khi đẩy thay đổi JPA (vẫn rollback); null = chưa có biên bản
    private Map<String, Object> minutesOf(String studentCode) {
        entityManager.flush();
        entityManager.clear();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT dm.status, dm.presentation_summary, dm.qa_content, "
                + "dm.council_conclusion, dm.revision_required, dm.revision_requirement, dm.finalized_at, "
                + "CONCAT(sa.first_name, ' ', sa.last_name) AS secretary_name FROM defense_minutes dm "
                + "JOIN teacher st ON st.id = dm.secretary_id JOIN account sa ON sa.id = st.account_id "
                + "JOIN defense_assignment d ON d.id = dm.defense_assignment_id JOIN thesis_topic tt ON tt.id = d.thesis_topic_id "
                + "JOIN student s ON s.id = tt.student_id WHERE s.student_code = ?", studentCode);
        return rows.isEmpty() ? null : rows.get(0);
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
