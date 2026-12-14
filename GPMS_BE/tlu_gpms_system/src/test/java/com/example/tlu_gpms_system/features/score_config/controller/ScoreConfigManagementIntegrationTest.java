package com.example.tlu_gpms_system.features.score_config.controller;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.InvalidateTokenRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaGroupRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateSemesterRangeRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaGroupRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationTemplateRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.testreport.IntegrationTestCase;
import com.example.tlu_gpms_system.testreport.IntegrationTestFeature;
import com.example.tlu_gpms_system.testreport.ItcReportExtension;
import com.example.tlu_gpms_system.testreport.SecurityTestCase;
import com.example.tlu_gpms_system.testreport.SecurityTestCase.Technique;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jwt.SignedJWT;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(ItcReportExtension.class)
@IntegrationTestFeature(
        name = "Score Configuration Management for Head of Major",
        sheet = "ScoreConfigManagement",
        requirement = "Verify viewing rubric lists and semester assignments, creating, editing, cloning, deleting rubrics, optimistic locking, applying/changing/cancelling semester ranges, and RBAC enforcement for Head of Major",
        description = "Integration tests covering /evaluation-template CRUD, clone, apply-preview, cancel-apply-preview, apply, semester-range, cancel-apply, GET /semester/{id}/evaluation-template, tree validation, R2/R3 rules, optimistic lock 3109, and 401/403 security controls",
        precondition = "Active accounts exist for Head of Major, Admin, Supervisor, and Student along with ongoing and upcoming semesters"
)
class ScoreConfigManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private EvaluationTemplateRepository evaluationTemplateRepository;

    @Autowired
    private EvaluationCriteriaGroupRepository evaluationCriteriaGroupRepository;

    @Autowired
    private EvaluationCriteriaRepository evaluationCriteriaRepository;

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private InvalidateTokenRepository invalidateTokenRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Account headAccount;
    private Account adminAccount;
    private Account supervisorAccount;
    private Account studentAccount;

    private Semester ongoingSemester;
    private Semester upcomingSemester;

    private String headToken;
    private Cookie headCookie;
    private Cookie adminCookie;
    private Cookie supervisorCookie;
    private Cookie studentCookie;

    @BeforeEach
    void setUp() {
        Role headRole = getOrCreateRole("HEAD_OF_MAJOR", "Trưởng ngành");
        Role adminRole = getOrCreateRole("ADMIN", "Quản trị viên");
        Role supervisorRole = getOrCreateRole("SUPERVISOR", "Giảng viên hướng dẫn");
        Role studentRole = getOrCreateRole("STUDENT", "Sinh viên");

        headAccount = saveAccount("itc.score.tbm@tlu.edu.vn", "Nguyễn Văn", "Trưởng", "0995000001", Set.of(headRole, supervisorRole));
        adminAccount = saveAccount("itc.score.admin@tlu.edu.vn", "Trần Thị", "Quản", "0995000002", Set.of(adminRole));
        supervisorAccount = saveAccount("itc.score.gvhd@tlu.edu.vn", "Lê Minh", "Giảng", "0995000003", Set.of(supervisorRole));
        studentAccount = saveAccount("itc.score.sv@gmail.com", "Phạm Văn", "Sinh", "0995000004", Set.of(studentRole));

        LocalDate today = LocalDate.now();
        List<Semester> allSemesters = semesterRepository.findAll();

        // Luôn tạo học kỳ đang diễn ra riêng cho test (rollback sau mỗi test): học kỳ thật trong DB dùng chung
        // có thể đã có phiếu chấm / gán sẵn rubric, khi đó hệ thống giữ nguyên rubric cũ và không gán rubric mới
        ongoingSemester = semesterRepository.saveAndFlush(Semester.builder()
                .name("Học kỳ kiểm thử rubric ITC")
                .academicYear("2026-2027")
                .term("Học kỳ ITC")
                .startDate(today.minusDays(20))
                .endDate(today.plusDays(40))
                .status(SemesterStatus.ONGOING)
                .build());

        upcomingSemester = allSemesters.stream()
                .filter(s -> s.getStartDate().isAfter(today))
                .min(Comparator.comparing(Semester::getStartDate))
                .orElseGet(() -> semesterRepository.saveAndFlush(Semester.builder()
                        .name("Học kỳ 2 năm học 2026-2027 ITC")
                        .academicYear("2026-2027")
                        .term("Học kỳ 2")
                        .startDate(ongoingSemester.getEndDate().plusDays(10))
                        .endDate(ongoingSemester.getEndDate().plusDays(120))
                        .status(SemesterStatus.UPCOMING)
                        .build()));

        headToken = authenticationService.createToken(headAccount);
        headCookie = new Cookie("access_token", headToken);
        adminCookie = new Cookie("access_token", authenticationService.createToken(adminAccount));
        supervisorCookie = new Cookie("access_token", authenticationService.createToken(supervisorAccount));
        studentCookie = new Cookie("access_token", authenticationService.createToken(studentAccount));
    }

    private Role getOrCreateRole(String name, String description) {
        return roleRepository.findById(name).orElseGet(() -> {
            Role role = new Role();
            role.setName(name);
            role.setDescription(description);
            return roleRepository.save(role);
        });
    }

    private Account saveAccount(String email, String firstName, String lastName, String phone, Set<Role> roles) {
        return accountRepository.saveAndFlush(Account.builder()
                .email(email)
                .firstName(firstName)
                .lastName(lastName)
                .phone(phone)
                .status(true)
                .roles(new HashSet<>(roles))
                .build());
    }

    private EvaluationTemplate seedDraftTemplate(EvaluationType type, String name, boolean withValidTree) {
        EvaluationTemplate template = evaluationTemplateRepository.saveAndFlush(EvaluationTemplate.builder()
                .type(type)
                .name(name)
                .createdBy(headAccount)
                .updatedBy(headAccount)
                .build());

        if (withValidTree) {
            EvaluationCriteriaGroup g1 = evaluationCriteriaGroupRepository.saveAndFlush(EvaluationCriteriaGroup.builder()
                    .template(template)
                    .displayOrder(1)
                    .name("Nội dung chuyên môn")
                    .build());
            evaluationCriteriaRepository.saveAndFlush(EvaluationCriteria.builder()
                    .criteriaGroup(g1)
                    .displayOrder(1)
                    .name("Phân tích và thiết kế hệ thống")
                    .weight(new BigDecimal("60.00"))
                    .build());

            EvaluationCriteriaGroup g2 = evaluationCriteriaGroupRepository.saveAndFlush(EvaluationCriteriaGroup.builder()
                    .template(template)
                    .displayOrder(2)
                    .name("Trình bày báo cáo")
                    .build());
            evaluationCriteriaRepository.saveAndFlush(EvaluationCriteria.builder()
                    .criteriaGroup(g2)
                    .displayOrder(1)
                    .name("Hình thức và bố cục quyển báo cáo")
                    .weight(new BigDecimal("40.00"))
                    .build());
        }
        return template;
    }

    private EvaluationTemplateUpdateRequest buildValidUpdateRequest(String name, Long version,
                                                                    BigDecimal weight1, BigDecimal weight2) {
        return EvaluationTemplateUpdateRequest.builder()
                .name(name)
                .version(version)
                .groups(List.of(
                        EvaluationCriteriaGroupRequest.builder()
                                .name("Chuyên môn kỹ thuật")
                                .criteria(List.of(EvaluationCriteriaRequest.builder()
                                        .name("Xây dựng và cài đặt hệ thống")
                                        .weight(weight1)
                                        .build()))
                                .build(),
                        EvaluationCriteriaGroupRequest.builder()
                                .name("Báo cáo và thái độ")
                                .criteria(List.of(EvaluationCriteriaRequest.builder()
                                        .name("Chất lượng quyển báo cáo")
                                        .weight(weight2)
                                        .build()))
                                .build()
                ))
                .build();
    }

    // =========================================================================
    // FUNCTIONAL TEST CASES (ITC001 .. ITC016)
    // =========================================================================

    @Test
    @IntegrationTestCase(
            id = "ITC001",
            function = "View Rubric Repository And Semester Assignment",
            description = "Verify that a Head of Major opens the Score Configuration page, switches across the 3 rubric role tabs, and loads rubric lists and semester assignments matching the database",
            procedure = "1. Log in as a Head of Major.\n"
                    + "2. Navigate to \"/department/grading-config\".\n"
                    + "3. Switch to the \"Phản biện\" tab and then the \"Hội đồng\" tab.",
            expected = "1. The APIs GET /evaluation-template?type=ADVISOR and GET /semester/{semesterId}/evaluation-template return HTTP 200 with code = 1000.\n"
                    + "2. Switching to \"Phản biện\" calls GET /evaluation-template?type=EXAMINER and switching to \"Hội đồng\" calls GET /evaluation-template?type=COUNCIL, both returning HTTP 200 with code = 1000.\n"
                    + "3. Each list length matches the number of rubrics of that evaluation type in the database, and the page displays the 3 role tabs, semester selectors (\"Năm học\", \"Học kỳ\"), and \"Tạo mới\" button.",
            precondition = "1. An active Head of Major account exists in the system.\n"
                    + "2. At least one ongoing semester exists in the system."
    )
    void ITC001_viewRubricRepositoryAndSemesterAssignment() throws Exception {
        seedDraftTemplate(EvaluationType.ADVISOR, "ITC Rubric Hướng dẫn 001", false);
        seedDraftTemplate(EvaluationType.EXAMINER, "ITC Rubric Phản biện 001", false);
        seedDraftTemplate(EvaluationType.COUNCIL, "ITC Rubric Hội đồng 001", false);

        int advisorCount = evaluationTemplateRepository.findAllByTypeForList(EvaluationType.ADVISOR).size();
        int examinerCount = evaluationTemplateRepository.findAllByTypeForList(EvaluationType.EXAMINER).size();
        int councilCount = evaluationTemplateRepository.findAllByTypeForList(EvaluationType.COUNCIL).size();

        mockMvc.perform(get("/evaluation-template").param("type", "ADVISOR").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(advisorCount)));

        mockMvc.perform(get("/semester/{id}/evaluation-template", ongoingSemester.getPublicId()).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(3)));

        mockMvc.perform(get("/evaluation-template").param("type", "EXAMINER").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(examinerCount)));

        mockMvc.perform(get("/evaluation-template").param("type", "COUNCIL").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(councilCount)));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC002",
            function = "Create Draft Rubric",
            description = "Verify that a Head of Major creates a new Draft rubric via the inline row with surrounding spaces normalized and immediately opens its detail dialog",
            procedure = "1. Log in as a Head of Major and open \"/department/grading-config\".\n"
                    + "2. Click \"Tạo mới\", enter a rubric name with leading and trailing spaces in \"Tên mẫu rubric mới\", and click \"Lưu\".",
            expected = "1. The API POST /evaluation-template returns HTTP 200 with code = 1000, message \"Thêm mới thành công\", and a new publicId.\n"
                    + "2. The UI displays toast \"Đã tạo bản nháp <trimmed name>\" and automatically loads GET /evaluation-template/{publicId} to open the detail dialog.\n"
                    + "3. The database stores the new rubric with trimmed name, type ADVISOR, null from_semester_id and to_semester_id, version = 0, and created_by / updated_by set to the Head of Major.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC002_createDraftRubric_normalizesNameAndPersists() throws Exception {
        EvaluationTemplateCreationRequest req = EvaluationTemplateCreationRequest.builder()
                .type(EvaluationType.ADVISOR)
                .name("   ITC Rubric Nháp Mới   ")
                .build();

        MvcResult result = mockMvc.perform(post("/evaluation-template")
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Thêm mới thành công"))
                .andExpect(jsonPath("$.data").isNotEmpty())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        UUID createdPublicId = UUID.fromString(body.get("data").asText());

        mockMvc.perform(get("/evaluation-template/{publicId}", createdPublicId).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value("ITC Rubric Nháp Mới"))
                .andExpect(jsonPath("$.data.displayStatus").value("DRAFT"))
                .andExpect(jsonPath("$.data.version").value(0));

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate saved = evaluationTemplateRepository.findByPublicId(createdPublicId).orElseThrow();
        assertThat(saved.getName()).isEqualTo("ITC Rubric Nháp Mới");
        assertThat(saved.getType()).isEqualTo(EvaluationType.ADVISOR);
        assertThat(saved.getFromSemester()).isNull();
        assertThat(saved.getToSemester()).isNull();
        assertThat(saved.getVersion()).isEqualTo(0L);
        assertThat(saved.getCreatedBy().getId()).isEqualTo(headAccount.getId());
        assertThat(saved.getUpdatedBy().getId()).isEqualTo(headAccount.getId());
    }

    @Test
    @IntegrationTestCase(
            id = "ITC003",
            function = "Create Draft Rubric",
            description = "Verify that creating a rubric rejects empty or whitespace-only names, names exceeding 255 characters, and null evaluation type without writing to the database",
            procedure = "1. Log in as a Head of Major and open \"/department/grading-config\".\n"
                    + "2. Click \"Tạo mới\", leave \"Tên mẫu rubric mới\" blank (and then enter whitespace only), and click \"Lưu\".\n"
                    + "3. Send POST /evaluation-template with blank name, a 256-character name, and null type.",
            expected = "1. The inline form displays \"Tên rubric không được để trống\" and prevents creating an empty rubric.\n"
                    + "2. The API POST /evaluation-template returns HTTP 400 with code = 4000 and exact messages \"Tên rubric không được để trống\", \"Tên rubric tối đa 255 ký tự\", and \"Vui lòng chọn loại phiếu chấm\".\n"
                    + "3. No new rubric record is inserted into the database.",
            precondition = "1. An active Head of Major account exists in the system."
    )
    void ITC003_createDraftRubric_validationRejectsInvalidInputs() throws Exception {
        long countBefore = evaluationTemplateRepository.count();

        EvaluationTemplateCreationRequest blankName = EvaluationTemplateCreationRequest.builder()
                .type(EvaluationType.ADVISOR).name("   ").build();
        mockMvc.perform(post("/evaluation-template").cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blankName)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Tên rubric không được để trống"));

        EvaluationTemplateCreationRequest longName = EvaluationTemplateCreationRequest.builder()
                .type(EvaluationType.ADVISOR).name("A".repeat(256)).build();
        mockMvc.perform(post("/evaluation-template").cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(longName)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Tên rubric tối đa 255 ký tự"));

        EvaluationTemplateCreationRequest nullType = EvaluationTemplateCreationRequest.builder()
                .type(null).name("Rubric thiếu loại").build();
        mockMvc.perform(post("/evaluation-template").cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nullType)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn loại phiếu chấm"));

        assertThat(evaluationTemplateRepository.count()).isEqualTo(countBefore);
    }

    @Test
    @IntegrationTestCase(
            id = "ITC004",
            function = "Edit Rubric Criteria Tree",
            description = "Verify that a Head of Major edits a Draft rubric name and criteria tree totaling 100% weight and persists groups, criteria, display order, and bumped version to the database",
            procedure = "1. Log in as a Head of Major and open an empty Draft rubric on \"/department/grading-config\".\n"
                    + "2. Update \"Tên mẫu rubric\", add 2 criteria groups with criteria weights 60% and 40% (total 100%), and click \"Lưu\".",
            expected = "1. The API PUT /evaluation-template/{publicId} returns HTTP 200 with code = 1000 and message \"Cập nhật thành công\".\n"
                    + "2. The UI displays toast \"Đã lưu các thay đổi của rubric\", shows \"Tổng trọng số: 100%\", computes max scores (6 điểm, 4 điểm, 10 điểm), and enables the \"Áp dụng\" button.\n"
                    + "3. The database stores the updated rubric name with version = 1 and saves 2 criteria groups and 2 criteria with matching display_order and weight.",
            precondition = "1. An active Head of Major account and an empty Draft rubric exist in the system."
    )
    void ITC004_editDraftCriteriaTree_persistsGroupsCriteriaAndBumpsVersion() throws Exception {
        EvaluationTemplate draft = seedDraftTemplate(EvaluationType.ADVISOR, "ITC Draft Tree Init", false);
        EvaluationTemplateUpdateRequest req = buildValidUpdateRequest(
                "ITC Draft Tree Updated", draft.getVersion(), new BigDecimal("60"), new BigDecimal("40")
        );

        mockMvc.perform(put("/evaluation-template/{publicId}", draft.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        mockMvc.perform(get("/evaluation-template/{publicId}", draft.getPublicId()).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalWeight").value(100))
                .andExpect(jsonPath("$.data.canApply").value(true))
                .andExpect(jsonPath("$.data.groups[0].maxScore").value(6))
                .andExpect(jsonPath("$.data.groups[1].maxScore").value(4));

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate updated = evaluationTemplateRepository.findByPublicId(draft.getPublicId()).orElseThrow();
        assertThat(updated.getName()).isEqualTo("ITC Draft Tree Updated");
        assertThat(updated.getVersion()).isEqualTo(1L);

        List<EvaluationCriteriaGroup> groups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(updated.getId());
        assertThat(groups).extracting(EvaluationCriteriaGroup::getDisplayOrder, EvaluationCriteriaGroup::getName)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(1, "Chuyên môn kỹ thuật"),
                        org.assertj.core.groups.Tuple.tuple(2, "Báo cáo và thái độ")
                );
        List<EvaluationCriteria> criteria = evaluationCriteriaRepository.findByTemplateId(updated.getId());
        assertThat(criteria).hasSize(2);
        assertThat(criteria.get(0).getWeight()).isEqualByComparingTo("60.00");
        assertThat(criteria.get(1).getWeight()).isEqualByComparingTo("40.00");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC005",
            function = "Edit Rubric Criteria Tree",
            description = "Verify that a Draft rubric can be saved incomplete (weight under 100% or after deleting criteria/groups), blocks applying with a clear reason, and removes deleted items from the database",
            procedure = "1. Log in as a Head of Major and open a Draft rubric that has 2 groups totaling 100%.\n"
                    + "2. Delete a criterion via \"Xóa tiêu chí 2.1\" and delete the second group via \"Xóa nhóm 2\", change the remaining criterion weight to 70%, and click \"Lưu\".\n"
                    + "3. Attempt to apply the incomplete Draft via POST /evaluation-template/{publicId}/apply.",
            expected = "1. The API PUT /evaluation-template/{publicId} returns HTTP 200 with code = 1000 and reloads the detail with totalWeight = 70, canApply = false, and applyBlockedReason \"Tổng trọng số hiện là 70%, cần đúng 100%\".\n"
                    + "2. The \"Áp dụng\" button is disabled in the detail dialog and the table row shows a warning indicator; deleted group and criterion are removed from the database.\n"
                    + "3. Direct POST /evaluation-template/{publicId}/apply returns HTTP 400 with code = 3103 and message \"Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí\".",
            precondition = "1. An active Head of Major account and a Draft rubric with 2 groups exist in the system."
    )
    void ITC005_saveIncompleteDraft_deletesRemovedItemsAndBlocksApply() throws Exception {
        EvaluationTemplate draft = seedDraftTemplate(EvaluationType.ADVISOR, "ITC Draft Incomplete", true);
        List<EvaluationCriteriaGroup> existingGroups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(draft.getId());
        List<EvaluationCriteria> existingCriteria = evaluationCriteriaRepository.findByTemplateId(draft.getId());

        EvaluationTemplateUpdateRequest partialReq = EvaluationTemplateUpdateRequest.builder()
                .name(draft.getName())
                .version(draft.getVersion())
                .groups(List.of(EvaluationCriteriaGroupRequest.builder()
                        .publicId(existingGroups.get(0).getPublicId())
                        .name(existingGroups.get(0).getName())
                        .criteria(List.of(EvaluationCriteriaRequest.builder()
                                .publicId(existingCriteria.get(0).getPublicId())
                                .name(existingCriteria.get(0).getName())
                                .weight(new BigDecimal("70"))
                                .build()))
                        .build()))
                .build();

        mockMvc.perform(put("/evaluation-template/{publicId}", draft.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(partialReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        mockMvc.perform(get("/evaluation-template/{publicId}", draft.getPublicId()).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalWeight").value(70))
                .andExpect(jsonPath("$.data.canApply").value(false))
                .andExpect(jsonPath("$.data.applyBlockedReason").value("Tổng trọng số hiện là 70%, cần đúng 100%"));

        entityManager.flush();
        entityManager.clear();
        assertThat(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(draft.getId())).hasSize(1);
        assertThat(evaluationCriteriaRepository.findByTemplateId(draft.getId())).hasSize(1);

        EvaluationTemplateSemesterRangeRequest applyReq = EvaluationTemplateSemesterRangeRequest.builder()
                .fromSemesterId(ongoingSemester.getPublicId())
                .toSemesterId(null)
                .build();
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3103))
                .andExpect(jsonPath("$.message").value(
                        "Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC006",
            function = "Edit Rubric Criteria Tree",
            description = "Verify that saving a rubric rejects empty group/criterion names, invalid criterion weights, foreign or duplicate tree item IDs, and non-existent rubric IDs without altering the database",
            procedure = "1. Log in as a Head of Major and open a Draft rubric detail dialog.\n"
                    + "2. Add a group with a criterion of weight 0 and click \"Lưu\", then enter weight 105 (over 100%) and click \"Lưu\".\n"
                    + "3. Send PUT /evaluation-template/{publicId} with invalid weights (0 and 12.345), empty group name, a foreign group publicId, and a non-existent rubric publicId.",
            expected = "1. The UI blocks saving with inline errors \"Trọng số tiêu chí phải lớn hơn 0%\" and \"Trọng số tiêu chí tối đa 100%\".\n"
                    + "2. The API PUT /evaluation-template/{publicId} returns HTTP 400 code = 4000 for invalid weights (\"Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân\") and empty group name (\"Tên nhóm tiêu chí không được để trống\"), HTTP 400 code = 3113 for invalid tree item IDs (\"Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng\"), and HTTP 404 code = 3101 for a non-existent rubric (\"Không tìm thấy rubric chấm điểm\").\n"
                    + "3. The rubric version and criteria tree in the database remain unchanged.",
            precondition = "1. An active Head of Major account and a Draft rubric exist in the system."
    )
    void ITC006_editRubricTreeValidation_rejectsInvalidWeightsForeignItemsAndNotFound() throws Exception {
        EvaluationTemplate draft = seedDraftTemplate(EvaluationType.ADVISOR, "ITC Validation Tree", false);

        EvaluationTemplateUpdateRequest zeroWeight = EvaluationTemplateUpdateRequest.builder()
                .name(draft.getName()).version(0L)
                .groups(List.of(EvaluationCriteriaGroupRequest.builder()
                        .name("Nhóm 1")
                        .criteria(List.of(EvaluationCriteriaRequest.builder()
                                .name("TC 1").weight(BigDecimal.ZERO).build()))
                        .build()))
                .build();
        mockMvc.perform(put("/evaluation-template/{publicId}", draft.getPublicId())
                        .cookie(headCookie).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zeroWeight)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân"));

        EvaluationTemplateUpdateRequest threeDecimals = EvaluationTemplateUpdateRequest.builder()
                .name(draft.getName()).version(0L)
                .groups(List.of(EvaluationCriteriaGroupRequest.builder()
                        .name("Nhóm 1")
                        .criteria(List.of(EvaluationCriteriaRequest.builder()
                                .name("TC 1").weight(new BigDecimal("12.345")).build()))
                        .build()))
                .build();
        mockMvc.perform(put("/evaluation-template/{publicId}", draft.getPublicId())
                        .cookie(headCookie).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(threeDecimals)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value(
                        "Trọng số tiêu chí phải lớn hơn 0%, tối đa 100% và tối đa 2 chữ số thập phân"));

        EvaluationTemplateUpdateRequest blankGroup = EvaluationTemplateUpdateRequest.builder()
                .name(draft.getName()).version(0L)
                .groups(List.of(EvaluationCriteriaGroupRequest.builder().name("   ").build()))
                .build();
        mockMvc.perform(put("/evaluation-template/{publicId}", draft.getPublicId())
                        .cookie(headCookie).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blankGroup)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Tên nhóm tiêu chí không được để trống"));

        EvaluationTemplateUpdateRequest foreignGroup = EvaluationTemplateUpdateRequest.builder()
                .name(draft.getName()).version(0L)
                .groups(List.of(EvaluationCriteriaGroupRequest.builder()
                        .publicId(UUID.randomUUID()).name("Nhóm lạ").build()))
                .build();
        mockMvc.perform(put("/evaluation-template/{publicId}", draft.getPublicId())
                        .cookie(headCookie).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(foreignGroup)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3113))
                .andExpect(jsonPath("$.message").value(
                        "Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng"));

        EvaluationTemplateUpdateRequest notFoundReq = EvaluationTemplateUpdateRequest.builder()
                .name("Missing").version(0L).groups(List.of()).build();
        mockMvc.perform(put("/evaluation-template/{publicId}", UUID.randomUUID())
                        .cookie(headCookie).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(notFoundReq)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3101))
                .andExpect(jsonPath("$.message").value("Không tìm thấy rubric chấm điểm"));

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate persisted = evaluationTemplateRepository.findByPublicId(draft.getPublicId()).orElseThrow();
        assertThat(persisted.getVersion()).isEqualTo(0L);
        assertThat(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(persisted.getId())).isEmpty();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC007",
            function = "Edit Rubric Criteria Tree",
            description = "Verify optimistic locking returns HTTP 409 code 3109 when saving a stale rubric version and prompts the user to reload the latest server data",
            procedure = "1. Log in as a Head of Major and open a Draft rubric detail dialog (loaded at version = 0).\n"
                    + "2. Concurrently update the same rubric via PUT /evaluation-template/{publicId} so its database version increments to 1.\n"
                    + "3. Edit the rubric name in the still-open UI dialog and click \"Lưu\", then click \"Tải lại\" in the conflict confirmation dialog.",
            expected = "1. The stale PUT /evaluation-template/{publicId} returns HTTP 409 with code = 3109 and message \"Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu\".\n"
                    + "2. The UI opens the confirmation dialog \"Rubric vừa được người khác cập nhật\" without overwriting the database.\n"
                    + "3. Clicking \"Tải lại\" refetches GET /evaluation-template/{publicId} and displays the latest saved rubric name from the database.",
            precondition = "1. An active Head of Major account and a Draft rubric exist in the system."
    )
    void ITC007_optimisticLockConflict_returns409AndPreservesLatestVersion() throws Exception {
        EvaluationTemplate draft = seedDraftTemplate(EvaluationType.ADVISOR, "ITC Conflict Orig", false);

        EvaluationTemplateUpdateRequest firstSave = buildValidUpdateRequest(
                "ITC Conflict Server", 0L, new BigDecimal("60"), new BigDecimal("40")
        );
        mockMvc.perform(put("/evaluation-template/{publicId}", draft.getPublicId())
                        .cookie(headCookie).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstSave)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));

        entityManager.flush();
        entityManager.clear();

        // Gửi lại version cũ = 0 -> 409 code 3109
        EvaluationTemplateUpdateRequest staleSave = EvaluationTemplateUpdateRequest.builder()
                .name("ITC Conflict Stale")
                .version(0L)
                .groups(List.of())
                .build();
        mockMvc.perform(put("/evaluation-template/{publicId}", draft.getPublicId())
                        .cookie(headCookie).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staleSave)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3109))
                .andExpect(jsonPath("$.message").value(
                        "Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu"));

        mockMvc.perform(get("/evaluation-template/{publicId}", draft.getPublicId()).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("ITC Conflict Server"))
                .andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC008",
            function = "Clone Rubric",
            description = "Verify that cloning a rubric creates a new Draft copy with \"(bản sao)\" suffix and identical criteria tree, and cloning a non-existent ID returns HTTP 404 code 3101",
            procedure = "1. Log in as a Head of Major and open \"/department/grading-config\".\n"
                    + "2. Open the \"Thao tác khác\" menu on a rubric containing groups and criteria, and click \"Nhân bản\".\n"
                    + "3. Call POST /evaluation-template/{publicId}/clone with a non-existent UUID.",
            expected = "1. The API POST /evaluation-template/{publicId}/clone returns HTTP 200 with code = 1000, message \"Nhân bản thành công\", and the cloned rubric publicId.\n"
                    + "2. The UI displays toast \"Đã nhân bản <source name> thành bản nháp mới\" and opens the cloned rubric detail popup named \"<source name> (bản sao)\".\n"
                    + "3. The database contains the new Draft rubric (null semester range) with copied groups and criteria matching the source order and weights.\n"
                    + "4. Cloning a non-existent UUID returns HTTP 404 with code = 3101 and message \"Không tìm thấy rubric chấm điểm\".",
            precondition = "1. An active Head of Major account and a source rubric with groups and criteria exist in the system."
    )
    void ITC008_cloneRubric_copiesTreeAsDraftAndMissingReturns404() throws Exception {
        EvaluationTemplate source = seedDraftTemplate(EvaluationType.ADVISOR, "ITC Source Clone", true);

        MvcResult result = mockMvc.perform(post("/evaluation-template/{publicId}/clone", source.getPublicId())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Nhân bản thành công"))
                .andExpect(jsonPath("$.data").isNotEmpty())
                .andReturn();

        UUID clonePublicId = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("data").asText());

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate cloned = evaluationTemplateRepository.findByPublicId(clonePublicId).orElseThrow();
        assertThat(cloned.getName()).isEqualTo("ITC Source Clone (bản sao)");
        assertThat(cloned.getType()).isEqualTo(EvaluationType.ADVISOR);
        assertThat(cloned.getFromSemester()).isNull();
        assertThat(cloned.getToSemester()).isNull();

        List<EvaluationCriteriaGroup> clonedGroups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(cloned.getId());
        List<EvaluationCriteria> clonedCriteria = evaluationCriteriaRepository.findByTemplateId(cloned.getId());
        assertThat(clonedGroups).hasSize(2);
        assertThat(clonedCriteria).hasSize(2);
        assertThat(clonedCriteria.get(0).getWeight()).isEqualByComparingTo("60.00");
        assertThat(clonedCriteria.get(1).getWeight()).isEqualByComparingTo("40.00");

        mockMvc.perform(post("/evaluation-template/{publicId}/clone", UUID.randomUUID()).cookie(headCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3101))
                .andExpect(jsonPath("$.message").value("Không tìm thấy rubric chấm điểm"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC009",
            function = "Delete Draft Rubric",
            description = "Verify that deleting a Draft rubric removes the rubric and its criteria tree from the database, and deleting a non-existent ID returns HTTP 404 code 3101",
            procedure = "1. Log in as a Head of Major and open \"/department/grading-config\".\n"
                    + "2. Open the \"Thao tác khác\" menu on a Draft rubric, click \"Xóa\", and confirm \"Xóa\" in the \"Xóa bản nháp rubric\" dialog.\n"
                    + "3. Call DELETE /evaluation-template/{publicId} with the deleted UUID.",
            expected = "1. The API DELETE /evaluation-template/{publicId} returns HTTP 200 with code = 1000 and message \"Xóa thành công\".\n"
                    + "2. The UI displays toast \"Đã xóa <rubric name>\", closes the confirmation dialog, and removes the row from the table.\n"
                    + "3. The database removes the rubric along with all its groups and criteria.\n"
                    + "4. Calling DELETE on a non-existent UUID returns HTTP 404 with code = 3101 and message \"Không tìm thấy rubric chấm điểm\".",
            precondition = "1. An active Head of Major account and a Draft rubric with groups and criteria exist in the system."
    )
    void ITC009_deleteDraftRubric_removesTreeAndMissingReturns404() throws Exception {
        EvaluationTemplate draft = seedDraftTemplate(EvaluationType.ADVISOR, "ITC Delete Draft", true);
        Long draftId = draft.getId();
        UUID draftPublicId = draft.getPublicId();

        mockMvc.perform(delete("/evaluation-template/{publicId}", draftPublicId).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Xóa thành công"));

        entityManager.flush();
        entityManager.clear();
        assertThat(evaluationTemplateRepository.findByPublicId(draftPublicId)).isEmpty();
        assertThat(evaluationCriteriaGroupRepository.findByTemplateIdOrderByDisplayOrderAsc(draftId)).isEmpty();
        assertThat(evaluationCriteriaRepository.findByTemplateId(draftId)).isEmpty();

        mockMvc.perform(delete("/evaluation-template/{publicId}", draftPublicId).cookie(headCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(3101))
                .andExpect(jsonPath("$.message").value("Không tìm thấy rubric chấm điểm"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC010",
            function = "Apply Draft Rubric",
            description = "Verify applying a valid Draft rubric from an ongoing semester with open-ended end semester previews affected semesters, activates the rubric, and syncs semester foreign keys",
            procedure = "1. Log in as a Head of Major, open a valid Draft ADVISOR rubric (total weight 100%), and click \"Áp dụng\".\n"
                    + "2. Click \"Xác nhận áp dụng\" without selecting \"Từ kỳ\" to verify validation.\n"
                    + "3. Select the ongoing semester in \"Từ kỳ\", keep \"Đến kỳ\" as \"Chưa xác định\", review the preview, and click \"Xác nhận áp dụng\".",
            expected = "1. Submitting without \"Từ kỳ\" shows inline error \"Vui lòng chọn Từ kỳ\".\n"
                    + "2. Selecting \"Từ kỳ\" calls GET /evaluation-template/{publicId}/apply-preview returning HTTP 200 with code = 1000 and listing the ongoing and upcoming semesters in assignedSemesters.\n"
                    + "3. Confirming calls POST /evaluation-template/{publicId}/apply returning HTTP 200 with code = 1000 and message \"Áp dụng thành công\"; the UI shows toast \"Đã áp dụng <rubric name>\" and updates status to \"Đang áp dụng\".\n"
                    + "4. The database sets from_semester_id, leaves to_semester_id null, and assigns advisor_template_id on the ongoing and upcoming semesters; the semester rubric card displays \"Đang áp dụng: <rubric name>\".",
            precondition = "1. An active Head of Major account, an ongoing semester, an upcoming semester, and a valid Draft ADVISOR rubric exist with no overlapping applied ADVISOR rubric."
    )
    void ITC010_applyDraftOpenEnded_activatesAndSyncsSemesters() throws Exception {
        EvaluationTemplate draft = seedDraftTemplate(EvaluationType.ADVISOR, "ITC Apply Active", true);

        // Thiếu Từ kỳ -> 400 code 4000
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                EvaluationTemplateSemesterRangeRequest.builder().fromSemesterId(null).build())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4000))
                .andExpect(jsonPath("$.message").value("Vui lòng chọn \"Từ kỳ\""));

        // Xem trước áp dụng [ongoing, null]
        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", draft.getPublicId())
                        .param("fromSemesterId", ongoingSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.assignedSemesters[*].name", hasItem(ongoingSemester.getName())))
                .andExpect(jsonPath("$.data.assignedSemesters[*].name", hasItem(upcomingSemester.getName())));

        // Áp dụng chính thức
        EvaluationTemplateSemesterRangeRequest applyReq = EvaluationTemplateSemesterRangeRequest.builder()
                .fromSemesterId(ongoingSemester.getPublicId())
                .toSemesterId(null)
                .build();
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Áp dụng thành công"));

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate applied = evaluationTemplateRepository.findByPublicId(draft.getPublicId()).orElseThrow();
        Semester reloadedOngoing = semesterRepository.findById(ongoingSemester.getId()).orElseThrow();
        Semester reloadedUpcoming = semesterRepository.findById(upcomingSemester.getId()).orElseThrow();
        assertThat(applied.getFromSemester().getId()).isEqualTo(ongoingSemester.getId());
        assertThat(applied.getToSemester()).isNull();
        assertThat(reloadedOngoing.getAdvisorTemplate().getId()).isEqualTo(applied.getId());
        assertThat(reloadedUpcoming.getAdvisorTemplate().getId()).isEqualTo(applied.getId());

        mockMvc.perform(get("/semester/{id}/evaluation-template", ongoingSemester.getPublicId()).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].evaluationType").value("ADVISOR"))
                .andExpect(jsonPath("$.data[0].templateName").value("ITC Apply Active"))
                .andExpect(jsonPath("$.data[0].displayStatus").value("ACTIVE"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC011",
            function = "Apply Draft Rubric",
            description = "Verify applying a valid Draft rubric solely to an upcoming semester sets status to SCHEDULED, links only that semester, and prevents deletion",
            procedure = "1. Log in as a Head of Major, switch to the \"Phản biện\" tab, open a valid Draft EXAMINER rubric, and click \"Áp dụng\".\n"
                    + "2. Select the upcoming semester for both \"Từ kỳ\" and \"Đến kỳ\", review the preview, and click \"Xác nhận áp dụng\".\n"
                    + "3. Close the detail dialog, inspect the \"Thao tác khác\" menu on the applied row, and send DELETE /evaluation-template/{publicId}.",
            expected = "1. The APIs GET /apply-preview and POST /apply return HTTP 200 with code = 1000 and message \"Áp dụng thành công\".\n"
                    + "2. The rubric status becomes \"Sắp áp dụng\" (SCHEDULED); in the database only the upcoming semester has examiner_template_id linked while the ongoing semester stays null.\n"
                    + "3. The \"Xóa\" item is not shown in the \"Thao tác khác\" menu, and direct DELETE returns HTTP 409 with code = 3107 and message \"Chỉ được xóa hoặc áp dụng rubric Nháp\".",
            precondition = "1. An active Head of Major account, an ongoing semester, an upcoming semester, and a valid Draft EXAMINER rubric exist."
    )
    void ITC011_applyDraftUpcomingOnly_setsScheduledAndPreventsDelete() throws Exception {
        EvaluationTemplate draft = seedDraftTemplate(EvaluationType.EXAMINER, "ITC Apply Scheduled", true);

        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", draft.getPublicId())
                        .param("fromSemesterId", upcomingSemester.getPublicId().toString())
                        .param("toSemesterId", upcomingSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.assignedSemesters[*].name", hasItem(upcomingSemester.getName())));

        EvaluationTemplateSemesterRangeRequest applyReq = EvaluationTemplateSemesterRangeRequest.builder()
                .fromSemesterId(upcomingSemester.getPublicId())
                .toSemesterId(upcomingSemester.getPublicId())
                .build();
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", draft.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Áp dụng thành công"));

        mockMvc.perform(get("/evaluation-template/{publicId}", draft.getPublicId()).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayStatus").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.displayStatusName").value("Sắp áp dụng"))
                .andExpect(jsonPath("$.data.canDelete").value(false));

        entityManager.flush();
        entityManager.clear();
        Semester reloadedOngoing = semesterRepository.findById(ongoingSemester.getId()).orElseThrow();
        Semester reloadedUpcoming = semesterRepository.findById(upcomingSemester.getId()).orElseThrow();
        assertThat(reloadedUpcoming.getExaminerTemplate().getId()).isEqualTo(draft.getId());
        assertThat(reloadedOngoing.getExaminerTemplate()).isNull();

        mockMvc.perform(delete("/evaluation-template/{publicId}", draft.getPublicId()).cookie(headCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3107))
                .andExpect(jsonPath("$.message").value("Chỉ được xóa hoặc áp dụng rubric Nháp"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC012",
            function = "Apply Draft Rubric",
            description = "Verify applying a Draft rubric rejects overlapping semester ranges (R3) with HTTP 409 code 3125 and rejects toSemester before fromSemester (R2) with HTTP 400 code 3124",
            procedure = "1. Seed an applied COUNCIL rubric covering the ongoing and upcoming semesters, plus a second valid Draft COUNCIL rubric.\n"
                    + "2. Open the second Draft COUNCIL rubric on \"/department/grading-config\", click \"Áp dụng\", and select the ongoing semester in \"Từ kỳ\".\n"
                    + "3. Send direct POST /evaluation-template/{publicId}/apply with the overlapping range, and with toSemester earlier than fromSemester.",
            expected = "1. The preview API GET /apply-preview returns HTTP 409 with code = 3125 and message containing \"Khoảng học kỳ bị trùng với rubric\", displayed inline in the dialog with \"Xác nhận áp dụng\" disabled.\n"
                    + "2. Direct POST /apply with the overlapping range returns HTTP 409 with code = 3125; direct POST /apply with toSemester earlier than fromSemester returns HTTP 400 with code = 3124 and message \"\\\"Đến kỳ\\\" không được bắt đầu trước \\\"Từ kỳ\\\"\".\n"
                    + "3. The second rubric remains a Draft (from_semester_id null) in the database.",
            precondition = "1. An active Head of Major account, an ongoing semester, an upcoming semester, one applied COUNCIL rubric, and one valid Draft COUNCIL rubric exist."
    )
    void ITC012_applyDraftConflicts_rejectsOverlap3125AndInvalidOrder3124() throws Exception {
        EvaluationTemplate first = seedDraftTemplate(EvaluationType.COUNCIL, "ITC Council Base", true);
        EvaluationTemplate second = seedDraftTemplate(EvaluationType.COUNCIL, "ITC Council Overlap", true);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", first.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(ongoingSemester.getPublicId()).toSemesterId(null).build())))
                .andExpect(status().isOk());

        // Preview trùng kỳ (R3) -> 409 code 3125
        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", second.getPublicId())
                        .param("fromSemesterId", ongoingSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3125))
                .andExpect(jsonPath("$.message", containsString("Khoảng học kỳ bị trùng với rubric \"ITC Council Base\"")));

        // Apply trực tiếp trùng kỳ (R3) -> 409 code 3125
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", second.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(ongoingSemester.getPublicId()).toSemesterId(null).build())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3125));

        // Apply với Đến kỳ bắt đầu trước Từ kỳ (R2) -> 400 code 3124
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", second.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(upcomingSemester.getPublicId())
                                .toSemesterId(ongoingSemester.getPublicId()).build())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3124))
                .andExpect(jsonPath("$.message").value("\"Đến kỳ\" không được bắt đầu trước \"Từ kỳ\""));

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate persistedSecond = evaluationTemplateRepository.findByPublicId(second.getPublicId()).orElseThrow();
        assertThat(persistedSecond.getFromSemester()).isNull();
    }

    @Test
    @IntegrationTestCase(
            id = "ITC013",
            function = "Edit Applied Rubric Without Sheets",
            description = "Verify an applied rubric without evaluation sheets blocks saving invalid weights (not 100%) and succeeds when saving valid edits totaling 100%",
            procedure = "1. Seed an applied SCHEDULED or ACTIVE rubric with zero evaluation sheets.\n"
                    + "2. Open its detail dialog, change a criterion weight so total weight becomes 90% instead of 100%, and click \"Lưu\".\n"
                    + "3. Call PUT /evaluation-template/{publicId} directly with total weight 90%.\n"
                    + "4. Update the rubric name and adjust criteria weights to 50% + 50% = 100%, then click \"Lưu\".",
            expected = "1. The UI blocks saving 90% with inline error \"Tổng trọng số (90%) phải bằng 100%\", and direct PUT returns HTTP 400 with code = 3103 and message \"Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí\".\n"
                    + "2. Saving valid edits totaling 100% calls PUT /evaluation-template/{publicId} returning HTTP 200 with code = 1000 and message \"Cập nhật thành công\", showing toast \"Đã lưu các thay đổi của rubric\".\n"
                    + "3. The database stores the new rubric name and 50%/50% weights with an incremented version.",
            precondition = "1. An active Head of Major account and an applied rubric with zero evaluation sheets exist."
    )
    void ITC013_editAppliedRubricWithoutSheets_blocksInvalidAndSavesValid100() throws Exception {
        EvaluationTemplate tpl = seedDraftTemplate(EvaluationType.EXAMINER, "ITC Edit Applied", true);
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", tpl.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(upcomingSemester.getPublicId())
                                .toSemesterId(upcomingSemester.getPublicId()).build())))
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate applied = evaluationTemplateRepository.findByPublicId(tpl.getPublicId()).orElseThrow();
        Long currentVersion = applied.getVersion();

        // Lưu tổng 90% trên rubric đã áp dụng -> 400 code 3103
        EvaluationTemplateUpdateRequest invalidTotal = buildValidUpdateRequest(
                "ITC Edit Applied", currentVersion, new BigDecimal("50"), new BigDecimal("40")
        );
        mockMvc.perform(put("/evaluation-template/{publicId}", applied.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidTotal)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3103))
                .andExpect(jsonPath("$.message").value(
                        "Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí"));

        // Lưu hợp lệ 50% + 50% = 100% -> 200 code 1000
        EvaluationTemplateUpdateRequest validEdit = buildValidUpdateRequest(
                "ITC Edit Applied Saved", currentVersion, new BigDecimal("50"), new BigDecimal("50")
        );
        mockMvc.perform(put("/evaluation-template/{publicId}", applied.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEdit)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate saved = evaluationTemplateRepository.findByPublicId(applied.getPublicId()).orElseThrow();
        assertThat(saved.getName()).isEqualTo("ITC Edit Applied Saved");
        assertThat(saved.getVersion()).isGreaterThan(currentVersion);
        List<EvaluationCriteria> criteria = evaluationCriteriaRepository.findByTemplateId(saved.getId());
        assertThat(criteria).hasSize(2);
        assertThat(criteria.get(0).getWeight()).isEqualByComparingTo("50.00");
        assertThat(criteria.get(1).getWeight()).isEqualByComparingTo("50.00");
    }

    @Test
    @IntegrationTestCase(
            id = "ITC014",
            function = "Change Applied Semester Range",
            description = "Verify narrowing the applied semester range previews released semesters, clears the released semester link in the database, and rejects invalid status or overlapping ranges",
            procedure = "1. Seed an ACTIVE ADVISOR rubric applied from the ongoing semester with open-ended end semester (covering both ongoing and upcoming semesters).\n"
                    + "2. Open the rubric detail dialog, click \"Sửa kỳ áp dụng\", select the ongoing semester in \"Đến kỳ\", review the preview, and click \"Lưu kỳ áp dụng\".\n"
                    + "3. Send PATCH /evaluation-template/{draftId}/semester-range on a Draft rubric.",
            expected = "1. Selecting the ongoing semester as \"Đến kỳ\" calls GET /apply-preview returning HTTP 200 with the upcoming semester in releasedSemesters, and the dialog displays \"Các học kỳ sẽ không còn rubric: <upcoming semester>\".\n"
                    + "2. Confirming calls PATCH /evaluation-template/{publicId}/semester-range returning HTTP 200 with code = 1000 and message \"Cập nhật thành công\"; the UI displays toast \"Đã cập nhật kỳ áp dụng của <rubric name>\".\n"
                    + "3. The database sets to_semester_id to the ongoing semester, clears advisor_template_id to null on the upcoming semester, and keeps the ongoing semester linked.\n"
                    + "4. Calling PATCH /semester-range on a Draft rubric returns HTTP 409 with code = 3127 and message \"Chỉ được sửa kỳ áp dụng hoặc hủy áp dụng rubric Sắp áp dụng / Đang áp dụng\".",
            precondition = "1. An active Head of Major account, an ongoing semester, an upcoming semester, and an open-ended ACTIVE rubric with zero sheets exist."
    )
    void ITC014_changeSemesterRange_narrowsRangeReleasesSemesterAndBlocksDraft() throws Exception {
        EvaluationTemplate active = seedDraftTemplate(EvaluationType.ADVISOR, "ITC ChangeRange Active", true);
        EvaluationTemplate draft = seedDraftTemplate(EvaluationType.ADVISOR, "ITC ChangeRange Draft", true);

        mockMvc.perform(post("/evaluation-template/{publicId}/apply", active.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(ongoingSemester.getPublicId()).toSemesterId(null).build())))
                .andExpect(status().isOk());

        // Xem trước thu hẹp Đến kỳ = ongoingSemester -> releasedSemesters chứa upcomingSemester
        mockMvc.perform(get("/evaluation-template/{publicId}/apply-preview", active.getPublicId())
                        .param("fromSemesterId", ongoingSemester.getPublicId().toString())
                        .param("toSemesterId", ongoingSemester.getPublicId().toString())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.releasedSemesters[*].name", hasItem(upcomingSemester.getName())));

        // Cập nhật khoảng học kỳ
        mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", active.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(ongoingSemester.getPublicId())
                                .toSemesterId(ongoingSemester.getPublicId()).build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thành công"));

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate updated = evaluationTemplateRepository.findByPublicId(active.getPublicId()).orElseThrow();
        Semester reloadedOngoing = semesterRepository.findById(ongoingSemester.getId()).orElseThrow();
        Semester reloadedUpcoming = semesterRepository.findById(upcomingSemester.getId()).orElseThrow();
        assertThat(updated.getToSemester().getId()).isEqualTo(ongoingSemester.getId());
        assertThat(reloadedOngoing.getAdvisorTemplate().getId()).isEqualTo(updated.getId());
        assertThat(reloadedUpcoming.getAdvisorTemplate()).isNull();

        // Sửa kỳ trên rubric Nháp -> 409 code 3127
        mockMvc.perform(patch("/evaluation-template/{publicId}/semester-range", draft.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(ongoingSemester.getPublicId()).toSemesterId(null).build())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3127))
                .andExpect(jsonPath("$.message").value(
                        "Chỉ được sửa kỳ áp dụng hoặc hủy áp dụng rubric Sắp áp dụng / Đang áp dụng"));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC015",
            function = "Cancel Apply Rubric",
            description = "Verify cancelling an applied rubric without sheets previews released semesters, reverts the rubric to Draft, clears semester links, and rejects cancelling a Draft rubric",
            procedure = "1. Seed an applied rubric without sheets covering the ongoing semester.\n"
                    + "2. Open its detail dialog on \"/department/grading-config\", click \"Hủy áp dụng\", verify the preview message in \"Hủy áp dụng rubric\", and click confirm \"Hủy áp dụng\".\n"
                    + "3. Send POST /evaluation-template/{publicId}/cancel-apply again while the rubric is now Draft.",
            expected = "1. Opening the dialog calls GET /cancel-apply-preview returning HTTP 200 listing affected semesters in releasedSemesters and displays them in the confirmation text.\n"
                    + "2. Confirming calls POST /cancel-apply returning HTTP 200 with code = 1000 and message \"Hủy áp dụng thành công\"; the UI displays toast \"Đã hủy áp dụng <rubric name>, rubric trở về bản nháp\" and status changes to \"Nháp\".\n"
                    + "3. The database clears from_semester_id and to_semester_id to null and clears the corresponding semester template foreign key to null; the semester card displays \"Học kỳ này chưa có rubric ...\".\n"
                    + "4. Calling POST /cancel-apply on a Draft rubric returns HTTP 409 with code = 3127.",
            precondition = "1. An active Head of Major account and an applied rubric with zero evaluation sheets exist."
    )
    void ITC015_cancelApplyRubric_revertsToDraftClearsSemestersAndRejectsDraft() throws Exception {
        EvaluationTemplate tpl = seedDraftTemplate(EvaluationType.ADVISOR, "ITC Cancel Apply", true);
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", tpl.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(ongoingSemester.getPublicId())
                                .toSemesterId(ongoingSemester.getPublicId()).build())))
                .andExpect(status().isOk());

        // Xem trước hủy áp dụng (A7')
        mockMvc.perform(get("/evaluation-template/{publicId}/cancel-apply-preview", tpl.getPublicId())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.releasedSemesters[*].name", hasItem(ongoingSemester.getName())));

        // Hủy áp dụng (A10)
        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", tpl.getPublicId())
                        .cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Hủy áp dụng thành công"));

        entityManager.flush();
        entityManager.clear();
        EvaluationTemplate reverted = evaluationTemplateRepository.findByPublicId(tpl.getPublicId()).orElseThrow();
        Semester reloadedOngoing = semesterRepository.findById(ongoingSemester.getId()).orElseThrow();
        assertThat(reverted.getFromSemester()).isNull();
        assertThat(reverted.getToSemester()).isNull();
        assertThat(reloadedOngoing.getAdvisorTemplate()).isNull();

        // Hủy áp dụng lần nữa khi đã là Nháp -> 409 code 3127
        mockMvc.perform(post("/evaluation-template/{publicId}/cancel-apply", tpl.getPublicId())
                        .cookie(headCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3127));
    }

    @Test
    @IntegrationTestCase(
            id = "ITC016",
            function = "View Rubric Applied To Semester",
            description = "Verify the semester rubric card displays applied rubrics per evaluation type, opens the detail popup when clicked, and handles non-existent semester IDs with HTTP 404 code 4041",
            procedure = "1. Seed an applied ADVISOR rubric for the ongoing semester while keeping EXAMINER unassigned.\n"
                    + "2. Open \"/department/grading-config\", verify the \"Rubric áp dụng cho học kỳ\" card shows the applied ADVISOR rubric, click its name to open the detail popup, then switch to \"Phản biện\" to verify the unassigned notice.\n"
                    + "3. Call GET /semester/{nonExistentId}/evaluation-template.",
            expected = "1. The API GET /semester/{semesterId}/evaluation-template returns HTTP 200 with code = 1000 containing all 3 evaluation types (ADVISOR with template info, EXAMINER and COUNCIL null).\n"
                    + "2. Clicking the rubric name in the card calls GET /evaluation-template/{publicId} and opens the detail dialog; switching to \"Phản biện\" displays \"Học kỳ này chưa có rubric Phản biện. Hãy áp dụng một rubric có khoảng kỳ chứa học kỳ này.\".\n"
                    + "3. Calling GET /semester/{nonExistentId}/evaluation-template returns HTTP 404 with code = 4041 and message \"Không tìm thấy học kỳ yêu cầu\".",
            precondition = "1. An active Head of Major account, an ongoing semester, and an applied ADVISOR rubric exist."
    )
    void ITC016_viewSemesterAppliedRubrics_andMissingSemester404() throws Exception {
        EvaluationTemplate advisor = seedDraftTemplate(EvaluationType.ADVISOR, "ITC SemCard Advisor", true);
        mockMvc.perform(post("/evaluation-template/{publicId}/apply", advisor.getPublicId())
                        .cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(EvaluationTemplateSemesterRangeRequest.builder()
                                .fromSemesterId(ongoingSemester.getPublicId())
                                .toSemesterId(ongoingSemester.getPublicId()).build())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/semester/{id}/evaluation-template", ongoingSemester.getPublicId()).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[0].evaluationType").value("ADVISOR"))
                .andExpect(jsonPath("$.data[0].templatePublicId").value(advisor.getPublicId().toString()))
                .andExpect(jsonPath("$.data[0].templateName").value("ITC SemCard Advisor"))
                .andExpect(jsonPath("$.data[1].evaluationType").value("EXAMINER"))
                .andExpect(jsonPath("$.data[1].templatePublicId").value(nullValue()));

        mockMvc.perform(get("/evaluation-template/{publicId}", advisor.getPublicId()).cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.name").value("ITC SemCard Advisor"));

        mockMvc.perform(get("/semester/{id}/evaluation-template", UUID.randomUUID()).cookie(headCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(4041))
                .andExpect(jsonPath("$.message").value("Không tìm thấy học kỳ yêu cầu"));
    }

    // =========================================================================
    // SECURITY TEST CASES (TC-SEC-086 .. TC-SEC-091)
    // =========================================================================

    @Test
    @SecurityTestCase(
            id = "TC-SEC-086",
            scenario = "An unauthenticated user opens the Score Configuration page and calls rubric configuration APIs",
            roleSession = "Unauthenticated (Anonymous)",
            technique = Technique.EP,
            given = "The browser has no active login session (no access_token cookie)",
            when = "Open \"/department/grading-config\" and call GET /evaluation-template, GET /evaluation-template/{id}, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /clone, GET /apply-preview, GET /cancel-apply-preview, POST /apply, PATCH /semester-range, POST /cancel-apply, and GET /semester/{id}/evaluation-template",
            then = "All API endpoints return HTTP 401 with code = 2000 and leak no rubric data; the browser redirects to \"/login\" and displays no rubric management UI"
    )
    void TC_SEC_086_unauthenticatedRequests_return401() throws Exception {
        UUID fakeId = UUID.randomUUID();
        String createBody = objectMapper.writeValueAsString(
                EvaluationTemplateCreationRequest.builder().type(EvaluationType.ADVISOR).name("Anon").build());
        String updateBody = objectMapper.writeValueAsString(
                EvaluationTemplateUpdateRequest.builder().name("Anon").version(0L).groups(List.of()).build());
        String rangeBody = objectMapper.writeValueAsString(
                EvaluationTemplateSemesterRangeRequest.builder().fromSemesterId(fakeId).build());

        mockMvc.perform(get("/evaluation-template").param("type", "ADVISOR"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000))
                .andExpect(jsonPath("$.data").doesNotExist());
        mockMvc.perform(get("/evaluation-template/{id}", fakeId))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/evaluation-template").contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(put("/evaluation-template/{id}", fakeId).contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(delete("/evaluation-template/{id}", fakeId))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/evaluation-template/{id}/clone", fakeId))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(get("/evaluation-template/{id}/apply-preview", fakeId).param("fromSemesterId", fakeId.toString()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(get("/evaluation-template/{id}/cancel-apply-preview", fakeId))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/evaluation-template/{id}/apply", fakeId).contentType(MediaType.APPLICATION_JSON).content(rangeBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(patch("/evaluation-template/{id}/semester-range", fakeId).contentType(MediaType.APPLICATION_JSON).content(rangeBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/evaluation-template/{id}/cancel-apply", fakeId))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(get("/semester/{id}/evaluation-template", fakeId))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-087",
            scenario = "A logged-out Head of Major token is reused to access rubric configuration endpoints",
            roleSession = "Head of Major (HEAD_OF_MAJOR), logged-out token",
            technique = Technique.STATE_TRANSITION,
            given = "The Head of Major has logged out via POST /log-out so the access_token jti is stored in invalidate_token",
            when = "Call GET /evaluation-template, POST /evaluation-template, DELETE /evaluation-template/{id}, POST /evaluation-template/{id}/apply, and GET /semester/{id}/evaluation-template with the logged-out access_token cookie",
            then = "All endpoints return HTTP 401 with code = 2000 and neither return nor modify rubric data in the database"
    )
    void TC_SEC_087_loggedOutToken_returns401() throws Exception {
        long countBefore = evaluationTemplateRepository.count();
        String jti = SignedJWT.parse(headToken).getJWTClaimsSet().getJWTID();

        mockMvc.perform(post("/log-out").cookie(headCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000));
        assertThat(invalidateTokenRepository.existsById(jti)).isTrue();

        UUID fakeId = UUID.randomUUID();
        String createBody = objectMapper.writeValueAsString(
                EvaluationTemplateCreationRequest.builder().type(EvaluationType.ADVISOR).name("After Logout").build());
        String rangeBody = objectMapper.writeValueAsString(
                EvaluationTemplateSemesterRangeRequest.builder().fromSemesterId(ongoingSemester.getPublicId()).build());

        mockMvc.perform(get("/evaluation-template").param("type", "ADVISOR").cookie(headCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/evaluation-template").cookie(headCookie).contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(delete("/evaluation-template/{id}", fakeId).cookie(headCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/evaluation-template/{id}/apply", fakeId).cookie(headCookie)
                        .contentType(MediaType.APPLICATION_JSON).content(rangeBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(get("/semester/{id}/evaluation-template", ongoingSemester.getPublicId()).cookie(headCookie))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));

        assertThat(evaluationTemplateRepository.count()).isEqualTo(countBefore);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-088",
            scenario = "A forged or tampered access_token cookie is sent to rubric configuration endpoints",
            roleSession = "Tampered token (Invalid JWT signature)",
            technique = Technique.ERROR_GUESSING,
            given = "The client holds a malformed access_token cookie with an invalid JWT signature",
            when = "Call GET /evaluation-template, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /apply, and GET /semester/{id}/evaluation-template with the tampered token",
            then = "All endpoints return HTTP 401 with code = 2000 and return no rubric data"
    )
    void TC_SEC_088_tamperedToken_returns401() throws Exception {
        Cookie tampered = new Cookie("access_token", "invalid.tampered.jwt.token");
        UUID fakeId = UUID.randomUUID();
        String createBody = objectMapper.writeValueAsString(
                EvaluationTemplateCreationRequest.builder().type(EvaluationType.ADVISOR).name("Forged").build());
        String updateBody = objectMapper.writeValueAsString(
                EvaluationTemplateUpdateRequest.builder().name("Forged").version(0L).groups(List.of()).build());
        String rangeBody = objectMapper.writeValueAsString(
                EvaluationTemplateSemesterRangeRequest.builder().fromSemesterId(ongoingSemester.getPublicId()).build());

        mockMvc.perform(get("/evaluation-template").param("type", "ADVISOR").cookie(tampered))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/evaluation-template").cookie(tampered).contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(put("/evaluation-template/{id}", fakeId).cookie(tampered).contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(delete("/evaluation-template/{id}", fakeId).cookie(tampered))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(post("/evaluation-template/{id}/apply", fakeId).cookie(tampered).contentType(MediaType.APPLICATION_JSON).content(rangeBody))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
        mockMvc.perform(get("/semester/{id}/evaluation-template", ongoingSemester.getPublicId()).cookie(tampered))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2000));
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-089",
            scenario = "A Student attempts to open \"/department/grading-config\" or call rubric configuration APIs",
            roleSession = "Student (STUDENT), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Student without role HEAD_OF_MAJOR",
            when = "Call GET /evaluation-template, GET /evaluation-template/{id}, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /clone, POST /apply, PATCH /semester-range, POST /cancel-apply, and GET /semester/{id}/evaluation-template as Student, and open \"/department/grading-config\"",
            then = "All API endpoints return HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"), database remains unchanged, and UI displays no rubric management screen"
    )
    void TC_SEC_089_studentForbidden_returns403() throws Exception {
        EvaluationTemplate sample = seedDraftTemplate(EvaluationType.ADVISOR, "ITC SecStu Sample", true);
        assertAllEndpointsForbiddenFor(studentCookie, sample);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-090",
            scenario = "A Supervisor without HEAD_OF_MAJOR role attempts to open \"/department/grading-config\" or call rubric configuration APIs",
            roleSession = "Supervisor (SUPERVISOR), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Supervisor without role HEAD_OF_MAJOR",
            when = "Call GET /evaluation-template, GET /evaluation-template/{id}, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /clone, POST /apply, PATCH /semester-range, POST /cancel-apply, and GET /semester/{id}/evaluation-template as Supervisor, and open \"/department/grading-config\"",
            then = "All API endpoints return HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"), database remains unchanged, and UI redirects away from \"/department/grading-config\" without displaying rubric controls"
    )
    void TC_SEC_090_supervisorForbidden_returns403() throws Exception {
        EvaluationTemplate sample = seedDraftTemplate(EvaluationType.ADVISOR, "ITC SecSup Sample", true);
        assertAllEndpointsForbiddenFor(supervisorCookie, sample);
    }

    @Test
    @SecurityTestCase(
            id = "TC-SEC-091",
            scenario = "An Admin without HEAD_OF_MAJOR role opens \"/department/grading-config\" and calls rubric configuration APIs",
            roleSession = "Admin (ADMIN), logged in",
            technique = Technique.EP,
            given = "Logged in as an active Admin without role HEAD_OF_MAJOR",
            when = "Open \"/department/grading-config\" and call GET /evaluation-template, GET /evaluation-template/{id}, POST /evaluation-template, PUT /evaluation-template/{id}, DELETE /evaluation-template/{id}, POST /apply, and GET /semester/{id}/evaluation-template as Admin",
            then = "All API endpoints return HTTP 403 with code = 2001 (\"Bạn không có quyền truy cập (access denied)\"), database remains unchanged, and the UI displays no rubric data (shows \"Không tải được danh sách rubric.\" and \"Không tải được rubric của học kỳ.\")"
    )
    void TC_SEC_091_adminForbidden_returns403() throws Exception {
        EvaluationTemplate sample = seedDraftTemplate(EvaluationType.ADVISOR, "ITC SecAdmin Sample", true);
        assertAllEndpointsForbiddenFor(adminCookie, sample);
    }

    private void assertAllEndpointsForbiddenFor(Cookie roleCookie, EvaluationTemplate sample) throws Exception {
        long countBefore = evaluationTemplateRepository.count();
        UUID sampleId = sample.getPublicId();
        String createBody = objectMapper.writeValueAsString(
                EvaluationTemplateCreationRequest.builder().type(EvaluationType.ADVISOR).name("Unauthorized").build());
        String updateBody = objectMapper.writeValueAsString(
                EvaluationTemplateUpdateRequest.builder().name("Unauthorized").version(0L).groups(List.of()).build());
        String rangeBody = objectMapper.writeValueAsString(
                EvaluationTemplateSemesterRangeRequest.builder().fromSemesterId(ongoingSemester.getPublicId()).build());

        mockMvc.perform(get("/evaluation-template").param("type", "ADVISOR").cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001))
                .andExpect(jsonPath("$.message").value("Bạn không có quyền truy cập (access denied)"));
        mockMvc.perform(get("/evaluation-template/{id}", sampleId).cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(post("/evaluation-template").cookie(roleCookie).contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(put("/evaluation-template/{id}", sampleId).cookie(roleCookie).contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(delete("/evaluation-template/{id}", sampleId).cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(post("/evaluation-template/{id}/clone", sampleId).cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(post("/evaluation-template/{id}/apply", sampleId).cookie(roleCookie).contentType(MediaType.APPLICATION_JSON).content(rangeBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(patch("/evaluation-template/{id}/semester-range", sampleId).cookie(roleCookie).contentType(MediaType.APPLICATION_JSON).content(rangeBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(post("/evaluation-template/{id}/cancel-apply", sampleId).cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));
        mockMvc.perform(get("/semester/{id}/evaluation-template", ongoingSemester.getPublicId()).cookie(roleCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2001));

        assertThat(evaluationTemplateRepository.count()).isEqualTo(countBefore);
    }
}
