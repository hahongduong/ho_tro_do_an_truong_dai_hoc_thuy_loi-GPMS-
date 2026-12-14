package com.example.tlu_gpms_system.features.score_config.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.grade_capstone.service.evaluation_sheet.EvaluationSheetService;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaGroupRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationCriteriaRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateCreationRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateSemesterRangeRequest;
import com.example.tlu_gpms_system.features.score_config.dto.request.EvaluationTemplateUpdateRequest;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationCriteriaGroupResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateSummaryResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.TemplateSemesterResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.score_config.mapper.EvaluationTemplateMapping;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaGroupRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationTemplateRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class EvaluationTemplateServiceImplTest {

    private static final LocalDate TODAY = LocalDate.now();
    private static final Long TEMPLATE_ID = 1L;
    private static final Long VERSION = 3L;
    private static final String TEMPLATE_NAME = "Rubric hướng dẫn 2026";
    private static final EvaluationType TYPE = EvaluationType.ADVISOR;

    // Message nguyên văn của ErrorCode, dùng cho cả annotation lẫn assert
    private static final String MSG_TYPE_NULL = "Vui lòng chọn loại phiếu chấm";
    private static final String MSG_NOT_FOUND = "Không tìm thấy rubric chấm điểm";
    private static final String MSG_NAME_EMPTY = "Tên rubric không được để trống";
    private static final String MSG_GROUP_NAME_EMPTY = "Tên nhóm tiêu chí không được để trống";
    private static final String MSG_CRITERIA_NAME_EMPTY = "Tên tiêu chí không được để trống";
    private static final String MSG_NOT_EDITABLE = "Chỉ được sửa nội dung rubric Nháp, hoặc rubric đã áp dụng (chưa hết áp dụng) mà chưa có phiếu chấm. Muốn thay đổi, hãy nhân bản để tạo rubric mới";
    private static final String MSG_NOT_READY = "Rubric chưa đủ điều kiện áp dụng: tổng trọng số phải đúng 100% và mỗi nhóm có ít nhất 1 tiêu chí";
    private static final String MSG_HAS_SHEETS = "Rubric đã có phiếu chấm sử dụng, không thể thay đổi";
    private static final String MSG_NOT_DRAFT = "Chỉ được xóa hoặc áp dụng rubric Nháp";
    private static final String MSG_IN_USE = "Rubric đang được học kỳ hoặc phiếu chấm sử dụng, không thể xóa";
    private static final String MSG_VERSION_CONFLICT = "Rubric đã được người khác cập nhật, vui lòng tải lại trang trước khi lưu";
    private static final String MSG_TREE_INVALID = "Nhóm tiêu chí hoặc tiêu chí không thuộc rubric này, hoặc bị gửi trùng";
    private static final String MSG_FROM_ENDED = "\"Từ kỳ\" phải là học kỳ chưa kết thúc";
    private static final String MSG_RANGE_INVALID = "\"Đến kỳ\" không được bắt đầu trước \"Từ kỳ\"";
    private static final String MSG_SHEETS_EXCLUDED = "Không thể bỏ học kỳ đã có phiếu chấm ra khỏi khoảng áp dụng của rubric";
    private static final String MSG_NOT_APPLIED = "Chỉ được sửa kỳ áp dụng hoặc hủy áp dụng rubric Sắp áp dụng / Đang áp dụng";
    private static final String MSG_FROM_NULL = "Vui lòng chọn \"Từ kỳ\"";
    private static final String MSG_OVERLAP = "Khoảng học kỳ bị trùng với rubric \"Rubric hướng dẫn 2027\" "
            + "(Học kỳ 1 2026-2027 → Học kỳ 2 2026-2027). Hãy sửa \"Đến kỳ\" của rubric đó trước";

    @Mock
    EvaluationTemplateRepository templateRepository;
    @Mock
    EvaluationCriteriaGroupRepository groupRepository;
    @Mock
    EvaluationCriteriaRepository criteriaRepository;
    @Mock
    EvaluationTemplateMapping mapping;
    @Mock
    EvaluationSheetService evaluationSheetService;
    @Mock
    AuthenticationService authenticationService;
    @Mock
    ObjectProvider<SemesterService> semesterServiceProvider;
    @Mock
    SemesterService semesterService;

    @InjectMocks
    EvaluationTemplateServiceImpl service;

    @Captor
    ArgumentCaptor<List<EvaluationCriteria>> criteriaCaptor;

    // ===== Helper dựng dữ liệu =====

    // Học kỳ tính theo ngày chạy test để trạng thái rubric luôn đúng
    private Semester semester(Long id, String name, int startOffset, int endOffset) {
        return Semester.builder().id(id).name(name)
                .startDate(TODAY.plusDays(startOffset)).endDate(TODAY.plusDays(endOffset)).build();
    }

    private final Semester pastSem = semester(1L, "Học kỳ 1 2024-2025", -300, -150);
    private final Semester currentSem = semester(2L, "Học kỳ 2 2025-2026", -30, 60);
    private final Semester nextSem = semester(3L, "Học kỳ 1 2026-2027", 90, 200);
    private final Semester laterSem = semester(4L, "Học kỳ 2 2026-2027", 240, 360);

    private final Account account = Account.builder().id(5L).firstName("Lê Trung").lastName("Đức").build();

    private EvaluationTemplate template(Semester from, Semester to) {
        return EvaluationTemplate.builder().id(TEMPLATE_ID).name(TEMPLATE_NAME).type(TYPE)
                .fromSemester(from).toSemester(to).version(VERSION).build();
    }

    private EvaluationTemplate draft() {
        return template(null, null);
    }

    private EvaluationTemplate scheduled() {
        return template(nextSem, null);
    }

    private EvaluationTemplate active() {
        return template(currentSem, null);
    }

    private EvaluationTemplate expired() {
        return template(pastSem, pastSem);
    }

    private final EvaluationTemplate templateRef = EvaluationTemplate.builder().id(TEMPLATE_ID).build();

    private EvaluationCriteriaGroup group(Long id, String name, int order) {
        return EvaluationCriteriaGroup.builder().id(id).template(templateRef).name(name).displayOrder(order).build();
    }

    private EvaluationCriteria criteria(Long id, EvaluationCriteriaGroup group, int order, String name, String weight) {
        return EvaluationCriteria.builder().id(id).criteriaGroup(group).displayOrder(order).name(name)
                .weight(new BigDecimal(weight)).build();
    }

    // Cây mặc định 100%: nhóm "Nội dung" 70% (40 + 30), nhóm "Hình thức" 30%
    private final EvaluationCriteriaGroup gA = group(10L, "Nội dung", 1);
    private final EvaluationCriteriaGroup gB = group(20L, "Hình thức", 2);
    private final EvaluationCriteria cA1 = criteria(11L, gA, 1, "Thực hiện đúng đề cương", "40");
    private final EvaluationCriteria cA2 = criteria(12L, gA, 2, "Kết quả đạt được", "30");
    private final EvaluationCriteria cB1 = criteria(21L, gB, 1, "Trình bày báo cáo", "30");

    private EvaluationCriteriaRequest criteriaRequest(UUID publicId, String name, String weight) {
        return EvaluationCriteriaRequest.builder().publicId(publicId).name(name).weight(new BigDecimal(weight)).build();
    }

    private EvaluationCriteriaGroupRequest groupRequest(UUID publicId, String name, EvaluationCriteriaRequest... criteria) {
        return EvaluationCriteriaGroupRequest.builder().publicId(publicId).name(name)
                .criteria(new ArrayList<>(Arrays.asList(criteria))).build();
    }

    // Request giữ nguyên cây mặc định (100%)
    private List<EvaluationCriteriaGroupRequest> sameTreeRequest() {
        return List.of(
                groupRequest(gA.getPublicId(), "Nội dung",
                        criteriaRequest(cA1.getPublicId(), "Thực hiện đúng đề cương", "40"),
                        criteriaRequest(cA2.getPublicId(), "Kết quả đạt được", "30")),
                groupRequest(gB.getPublicId(), "Hình thức",
                        criteriaRequest(cB1.getPublicId(), "Trình bày báo cáo", "30")));
    }

    private EvaluationTemplateUpdateRequest updateRequest(String name, Long version,
                                                          List<EvaluationCriteriaGroupRequest> groups) {
        return EvaluationTemplateUpdateRequest.builder().name(name).version(version)
                .groups(groups == null ? null : new ArrayList<>(groups)).build();
    }

    private EvaluationTemplateSemesterRangeRequest rangeRequest(Semester from, Semester to) {
        return EvaluationTemplateSemesterRangeRequest.builder()
                .fromSemesterId(from == null ? null : from.getPublicId())
                .toSemesterId(to == null ? null : to.getPublicId()).build();
    }

    private void found(EvaluationTemplate template) {
        given(templateRepository.findByPublicId(template.getPublicId())).willReturn(Optional.of(template));
    }

    private void notFound(UUID publicId) {
        given(templateRepository.findByPublicId(publicId)).willReturn(Optional.empty());
    }

    // Cây hiện có của rubric trong DB
    private void treeInDb(List<EvaluationCriteriaGroup> groups, List<EvaluationCriteria> criteria) {
        given(groupRepository.findByTemplateIdOrderByDisplayOrderAsc(TEMPLATE_ID)).willReturn(groups);
        given(criteriaRepository.findByTemplateId(TEMPLATE_ID)).willReturn(criteria);
    }

    private void validTreeInDb() {
        treeInDb(List.of(gA, gB), List.of(cA1, cA2, cB1));
    }

    private List<Object[]> semesterCountRows(Long templateId, Long count) {
        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[]{templateId, count});
        return rows;
    }

    private void semesterServiceReady() {
        given(semesterServiceProvider.getObject()).willReturn(semesterService);
    }

    private void semesterLookup(Semester... semesters) {
        for (Semester s : semesters) {
            given(semesterService.getSemesterEntity(s.getPublicId())).willReturn(s);
        }
    }

    private void semestersFrom(Semester from, Semester... result) {
        given(semesterService.findSemesterEntitiesStartingFrom(from.getStartDate())).willReturn(Arrays.asList(result));
    }

    private TemplateSemesterResponse toSemesterResponse(Semester s) {
        return s == null ? null : TemplateSemesterResponse.builder().publicId(s.getPublicId()).name(s.getName()).build();
    }

    @SuppressWarnings("unchecked")
    private void mapSemesters() {
        lenient().when(mapping.toSemesterResponse(any())).thenAnswer(inv -> toSemesterResponse(inv.getArgument(0)));
        lenient().when(mapping.toListSemesterResponse(any())).thenAnswer(inv ->
                ((List<Semester>) inv.getArgument(0)).stream().map(this::toSemesterResponse).toList());
    }

    private List<String> names(List<TemplateSemesterResponse> semesters) {
        return semesters.stream().map(TemplateSemesterResponse::getName).toList();
    }

    // Stub cho getDetail
    private void detailOf(EvaluationTemplate template, List<EvaluationCriteriaGroup> groups,
                          List<EvaluationCriteria> criteria, List<Object[]> semesterRows, Map<Long, Long> sheetCounts) {
        given(templateRepository.findDetailByPublicId(template.getPublicId())).willReturn(Optional.of(template));
        treeInDb(groups, criteria);
        given(templateRepository.countSemestersByTemplateIds(List.of(TEMPLATE_ID))).willReturn(semesterRows);
        given(evaluationSheetService.countByTemplateIds(List.of(TEMPLATE_ID))).willReturn(sheetCounts);
        given(mapping.toResponse(template)).willReturn(new EvaluationTemplateResponse());
        lenient().when(mapping.toGroupResponse(any())).thenAnswer(inv -> {
            EvaluationCriteriaGroup g = inv.getArgument(0);
            return EvaluationCriteriaGroupResponse.builder().publicId(g.getPublicId()).name(g.getName())
                    .displayOrder(g.getDisplayOrder()).build();
        });
        lenient().when(mapping.toListCriteriaResponse(any())).thenReturn(List.of());
    }

    // Stub cho getAll
    private void listOf(EvaluationTemplate template, List<EvaluationCriteriaGroup> groups,
                        List<EvaluationCriteria> criteria, List<Object[]> semesterRows, Map<Long, Long> sheetCounts) {
        given(templateRepository.findAllByTypeForList(TYPE)).willReturn(List.of(template));
        given(groupRepository.findByTemplateIdInOrderByDisplayOrderAsc(List.of(TEMPLATE_ID))).willReturn(groups);
        given(criteriaRepository.findByTemplateIds(List.of(TEMPLATE_ID))).willReturn(criteria);
        given(templateRepository.countSemestersByTemplateIds(List.of(TEMPLATE_ID))).willReturn(semesterRows);
        given(evaluationSheetService.countByTemplateIds(List.of(TEMPLATE_ID))).willReturn(sheetCounts);
        given(mapping.toSummaryResponse(template)).willReturn(new EvaluationTemplateSummaryResponse());
    }

    // Lưu nhóm thì giả lập DB cấp id cho nhóm mới
    private void saveGroupReturnsArgument() {
        given(groupRepository.save(any(EvaluationCriteriaGroup.class))).willAnswer(inv -> {
            EvaluationCriteriaGroup g = inv.getArgument(0);
            if (g.getId() == null) {
                g.setId(30L);
            }
            return g;
        });
    }

    private void assertAppException(Runnable action, ErrorCode errorCode, String message) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .hasMessage(message)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }

    // ===== getAll =====

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAll", type = Type.ABNORMAL,
            precondition = "The head of major opens the rubric list without choosing an evaluation type",
            input = "type = null",
            exception = MSG_TYPE_NULL)
    void UTC001_getAll_typeNull_throwAppException() {
        assertAppException(() -> service.getAll(null), ErrorCode.EVALUATION_TYPE_NULL, MSG_TYPE_NULL);
        verifyNoInteractions(templateRepository);
    }

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC002", method = "getAll", type = Type.BOUNDARY,
            precondition = "No rubric of type ADVISOR exists yet",
            input = "type = ADVISOR",
            returns = "An empty list; groups, criteria, semester counts and sheet counts are not queried")
    void UTC002_getAll_noTemplate_returnEmptyList() {
        given(templateRepository.findAllByTypeForList(TYPE)).willReturn(List.of());

        List<EvaluationTemplateSummaryResponse> result = service.getAll(TYPE);

        assertThat(result).isEmpty();
        verifyNoInteractions(groupRepository, criteriaRepository, evaluationSheetService);
        verify(templateRepository, never()).countSemestersByTemplateIds(any());
    }

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC003", method = "getAll", type = Type.NORMAL,
            precondition = "Draft rubric \"Rubric hướng dẫn 2026\" has 2 groups, 3 criteria with total weight 100%, "
                    + "no semester or sheet uses it, last updated by \"Lê Trung Đức\"",
            input = "type = ADVISOR",
            returns = "1 item: status DRAFT \"Nháp\", totalWeight = 100, criteriaCount = 3, isValid = true, "
                    + "canDelete = true, semesterCount = 0, sheetCount = 0, updatedByName = \"Lê Trung Đức\"")
    void UTC003_getAll_draftValid_returnSummary() {
        EvaluationTemplate template = draft();
        template.setUpdatedBy(account);
        listOf(template, List.of(gA, gB), List.of(cA1, cA2, cB1), List.of(), Map.of());

        List<EvaluationTemplateSummaryResponse> result = service.getAll(TYPE);

        assertThat(result).hasSize(1);
        EvaluationTemplateSummaryResponse item = result.get(0);
        assertThat(item.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.DRAFT);
        assertThat(item.getDisplayStatusName()).isEqualTo("Nháp");
        assertThat(item.getTotalWeight()).isEqualByComparingTo("100");
        assertThat(item.getCriteriaCount()).isEqualTo(3);
        assertThat(item.getIsValid()).isTrue();
        assertThat(item.getCanDelete()).isTrue();
        assertThat(item.getSemesterCount()).isZero();
        assertThat(item.getSheetCount()).isZero();
        assertThat(item.getUpdatedByName()).isEqualTo("Lê Trung Đức");
    }

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC004", method = "getAll", type = Type.NORMAL,
            precondition = "Active rubric (from \"Học kỳ 2 2025-2026\") has total weight 90%, "
                    + "is used by 2 semesters and 5 sheets, has no updater",
            input = "type = ADVISOR",
            returns = "1 item: status ACTIVE \"Đang áp dụng\", totalWeight = 90, isValid = false, canDelete = false, "
                    + "semesterCount = 2, sheetCount = 5, updatedByName = null")
    void UTC004_getAll_activeInvalid_returnSummary() {
        EvaluationTemplate template = active();
        cA2.setWeight(new BigDecimal("20"));
        listOf(template, List.of(gA, gB), List.of(cA1, cA2, cB1), semesterCountRows(TEMPLATE_ID, 2L),
                Map.of(TEMPLATE_ID, 5L));

        EvaluationTemplateSummaryResponse item = service.getAll(TYPE).get(0);

        assertThat(item.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.ACTIVE);
        assertThat(item.getDisplayStatusName()).isEqualTo("Đang áp dụng");
        assertThat(item.getTotalWeight()).isEqualByComparingTo("90");
        assertThat(item.getIsValid()).isFalse();
        assertThat(item.getCanDelete()).isFalse();
        assertThat(item.getSemesterCount()).isEqualTo(2L);
        assertThat(item.getSheetCount()).isEqualTo(5L);
        assertThat(item.getUpdatedByName()).isNull();
    }

    // getAll(EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC005", method = "getAll", type = Type.BOUNDARY,
            precondition = "Draft rubric has no criteria group yet",
            input = "type = ADVISOR",
            returns = "1 item: totalWeight = 0, criteriaCount = 0, isValid = false")
    void UTC005_getAll_noGroup_returnInvalidSummary() {
        listOf(draft(), List.of(), List.of(), List.of(), Map.of());

        EvaluationTemplateSummaryResponse item = service.getAll(TYPE).get(0);

        assertThat(item.getTotalWeight()).isEqualByComparingTo("0");
        assertThat(item.getCriteriaCount()).isZero();
        assertThat(item.getIsValid()).isFalse();
    }

    // ===== getDetail =====

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getDetail", type = Type.ABNORMAL,
            precondition = "No rubric has the given publicId",
            input = "publicId = a random UUID",
            exception = MSG_NOT_FOUND)
    void UTC006_getDetail_notFound_throwAppException() {
        UUID publicId = UUID.randomUUID();
        given(templateRepository.findDetailByPublicId(publicId)).willReturn(Optional.empty());

        assertAppException(() -> service.getDetail(publicId), ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND, MSG_NOT_FOUND);
    }

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getDetail", type = Type.NORMAL,
            precondition = "Draft rubric created by \"Lê Trung Đức\", groups \"Nội dung\" (40% + 30%) and "
                    + "\"Hình thức\" (30%), no sheet",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "canEdit, canApply, canDelete = true; canChangeFromSemester, canChangeToSemester, "
                    + "canCancelApply = false; applyBlockedReason = null; group \"Nội dung\" totalWeight 70 / maxScore 7, "
                    + "group \"Hình thức\" totalWeight 30 / maxScore 3; createdByName = \"Lê Trung Đức\"")
    void UTC007_getDetail_draftValid_returnDetail() {
        EvaluationTemplate template = draft();
        template.setCreatedBy(account);
        detailOf(template, List.of(gA, gB), List.of(cA1, cA2, cB1), List.of(), Map.of());

        EvaluationTemplateResponse result = service.getDetail(template.getPublicId());

        assertThat(result.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.DRAFT);
        assertThat(result.getCanEdit()).isTrue();
        assertThat(result.getCanApply()).isTrue();
        assertThat(result.getCanDelete()).isTrue();
        assertThat(result.getCanChangeFromSemester()).isFalse();
        assertThat(result.getCanChangeToSemester()).isFalse();
        assertThat(result.getCanCancelApply()).isFalse();
        assertThat(result.getApplyBlockedReason()).isNull();
        assertThat(result.getTotalWeight()).isEqualByComparingTo("100");
        assertThat(result.getCriteriaCount()).isEqualTo(3);
        assertThat(result.getCreatedByName()).isEqualTo("Lê Trung Đức");
        assertThat(result.getGroups()).hasSize(2);
        assertThat(result.getGroups().get(0).getName()).isEqualTo("Nội dung");
        assertThat(result.getGroups().get(0).getTotalWeight()).isEqualByComparingTo("70");
        assertThat(result.getGroups().get(0).getMaxScore()).isEqualByComparingTo("7");
        assertThat(result.getGroups().get(1).getTotalWeight()).isEqualByComparingTo("30");
        assertThat(result.getGroups().get(1).getMaxScore()).isEqualByComparingTo("3");
    }

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getDetail", type = Type.ABNORMAL,
            precondition = "Draft rubric: group \"Hình thức\" has no criterion",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "canApply = false, applyBlockedReason = \"Nhóm \\\"Hình thức\\\" chưa có tiêu chí\"")
    void UTC008_getDetail_groupWithoutCriteria_returnBlockedReason() {
        EvaluationTemplate template = draft();
        detailOf(template, List.of(gA, gB), List.of(cA1, cA2), List.of(), Map.of());

        EvaluationTemplateResponse result = service.getDetail(template.getPublicId());

        assertThat(result.getCanApply()).isFalse();
        assertThat(result.getApplyBlockedReason()).isEqualTo("Nhóm \"Hình thức\" chưa có tiêu chí");
    }

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC009", method = "getDetail", type = Type.NORMAL,
            precondition = "Active rubric (from \"Học kỳ 2 2025-2026\"), no sheet uses it",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "canEdit, canChangeFromSemester, canChangeToSemester, canCancelApply = true; "
                    + "canApply, canDelete = false; applyBlockedReason = null")
    void UTC009_getDetail_activeNoSheet_returnFlags() {
        EvaluationTemplate template = active();
        detailOf(template, List.of(gA, gB), List.of(cA1, cA2, cB1), semesterCountRows(TEMPLATE_ID, 1L), Map.of());

        EvaluationTemplateResponse result = service.getDetail(template.getPublicId());

        assertThat(result.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.ACTIVE);
        assertThat(result.getCanEdit()).isTrue();
        assertThat(result.getCanChangeFromSemester()).isTrue();
        assertThat(result.getCanChangeToSemester()).isTrue();
        assertThat(result.getCanCancelApply()).isTrue();
        assertThat(result.getCanApply()).isFalse();
        assertThat(result.getCanDelete()).isFalse();
        assertThat(result.getApplyBlockedReason()).isNull();
        assertThat(result.getSemesterCount()).isEqualTo(1L);
    }

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC010", method = "getDetail", type = Type.NORMAL,
            precondition = "Scheduled rubric (from \"Học kỳ 1 2026-2027\") already has 4 sheets",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "canEdit, canChangeFromSemester, canCancelApply = false; canChangeToSemester = true; sheetCount = 4")
    void UTC010_getDetail_scheduledWithSheets_returnFlags() {
        EvaluationTemplate template = scheduled();
        detailOf(template, List.of(gA, gB), List.of(cA1, cA2, cB1), List.of(), Map.of(TEMPLATE_ID, 4L));

        EvaluationTemplateResponse result = service.getDetail(template.getPublicId());

        assertThat(result.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.SCHEDULED);
        assertThat(result.getCanEdit()).isFalse();
        assertThat(result.getCanChangeFromSemester()).isFalse();
        assertThat(result.getCanCancelApply()).isFalse();
        assertThat(result.getCanChangeToSemester()).isTrue();
        assertThat(result.getSheetCount()).isEqualTo(4L);
    }

    // getDetail(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getDetail", type = Type.BOUNDARY,
            precondition = "Expired rubric (from and to \"Học kỳ 1 2024-2025\", already ended)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "Status EXPIRED; every action flag (canEdit, canApply, canChangeFromSemester, "
                    + "canChangeToSemester, canCancelApply, canDelete) = false")
    void UTC011_getDetail_expired_returnAllFlagsFalse() {
        EvaluationTemplate template = expired();
        detailOf(template, List.of(gA, gB), List.of(cA1, cA2, cB1), List.of(), Map.of());

        EvaluationTemplateResponse result = service.getDetail(template.getPublicId());

        assertThat(result.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.EXPIRED);
        assertThat(result.getCanEdit()).isFalse();
        assertThat(result.getCanApply()).isFalse();
        assertThat(result.getCanChangeFromSemester()).isFalse();
        assertThat(result.getCanChangeToSemester()).isFalse();
        assertThat(result.getCanCancelApply()).isFalse();
        assertThat(result.getCanDelete()).isFalse();
    }

    // ===== create =====

    private EvaluationTemplateCreationRequest creationRequest(String name) {
        return EvaluationTemplateCreationRequest.builder().type(TYPE).name(name).build();
    }

    private void toEntityFrom(EvaluationTemplateCreationRequest request) {
        given(mapping.toEntity(request)).willReturn(
                EvaluationTemplate.builder().type(request.getType()).name(request.getName()).build());
    }

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "create", type = Type.NORMAL,
            precondition = "The head of major \"Lê Trung Đức\" is logged in",
            input = "type = ADVISOR\n" +
                    "name = \"  Rubric   hướng dẫn 2026  \"",
            returns = "A draft rubric named \"Rubric hướng dẫn 2026\" is saved with createdBy = updatedBy = "
                    + "\"Lê Trung Đức\"; its publicId is returned")
    void UTC012_create_validName_saveDraft() {
        EvaluationTemplateCreationRequest request = creationRequest("  Rubric   hướng dẫn 2026  ");
        given(authenticationService.getAccountInfo()).willReturn(account);
        toEntityFrom(request);
        given(templateRepository.save(any(EvaluationTemplate.class))).willAnswer(inv -> inv.getArgument(0));

        UUID result = service.create(request);

        ArgumentCaptor<EvaluationTemplate> captor = ArgumentCaptor.forClass(EvaluationTemplate.class);
        verify(templateRepository).save(captor.capture());
        EvaluationTemplate saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Rubric hướng dẫn 2026");
        assertThat(saved.getType()).isEqualTo(TYPE);
        assertThat(saved.getFromSemester()).isNull();
        assertThat(saved.getCreatedBy()).isSameAs(account);
        assertThat(saved.getUpdatedBy()).isSameAs(account);
        assertThat(result).isEqualTo(saved.getPublicId());
    }

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "create", type = Type.ABNORMAL,
            precondition = "The head of major is logged in",
            input = "type = ADVISOR\n" +
                    "name = \"   \" (only spaces)",
            exception = MSG_NAME_EMPTY)
    void UTC013_create_blankName_throwAppException() {
        EvaluationTemplateCreationRequest request = creationRequest("   ");
        given(authenticationService.getAccountInfo()).willReturn(account);
        toEntityFrom(request);

        assertAppException(() -> service.create(request), ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY, MSG_NAME_EMPTY);
        verify(templateRepository, never()).save(any());
    }

    // create(EvaluationTemplateCreationRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "create", type = Type.ABNORMAL,
            precondition = "The head of major is logged in",
            input = "type = ADVISOR\n" +
                    "name = null",
            exception = MSG_NAME_EMPTY)
    void UTC014_create_nullName_throwAppException() {
        EvaluationTemplateCreationRequest request = creationRequest(null);
        given(authenticationService.getAccountInfo()).willReturn(account);
        toEntityFrom(request);

        assertAppException(() -> service.create(request), ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY, MSG_NAME_EMPTY);
        verify(templateRepository, never()).save(any());
    }

    // ===== clone =====

    private ArgumentCaptor<EvaluationTemplate> saveTemplateCaptor() {
        given(templateRepository.save(any(EvaluationTemplate.class))).willAnswer(inv -> inv.getArgument(0));
        return ArgumentCaptor.forClass(EvaluationTemplate.class);
    }

    // clone(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "clone", type = Type.ABNORMAL,
            precondition = "No rubric has the given publicId",
            input = "publicId = a random UUID",
            exception = MSG_NOT_FOUND)
    void UTC015_clone_notFound_throwAppException() {
        UUID publicId = UUID.randomUUID();
        notFound(publicId);

        assertAppException(() -> service.clone(publicId), ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND, MSG_NOT_FOUND);
        verify(templateRepository, never()).save(any());
    }

    // clone(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC016", method = "clone", type = Type.NORMAL,
            precondition = "Active rubric \"Rubric hướng dẫn 2026\" has groups \"Nội dung\" (2 criteria) and "
                    + "\"Hình thức\" (1 criterion)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "A draft copy \"Rubric hướng dẫn 2026 (bản sao)\" of type ADVISOR is saved with 2 groups and "
                    + "3 criteria (same names, orders, weights); the copy's publicId is returned")
    void UTC016_clone_withTree_copyAll() {
        EvaluationTemplate source = active();
        found(source);
        given(authenticationService.getAccountInfo()).willReturn(account);
        ArgumentCaptor<EvaluationTemplate> templateCaptor = saveTemplateCaptor();
        validTreeInDb();
        saveGroupReturnsArgument();

        UUID result = service.clone(source.getPublicId());

        verify(templateRepository).save(templateCaptor.capture());
        EvaluationTemplate copy = templateCaptor.getValue();
        assertThat(copy.getName()).isEqualTo("Rubric hướng dẫn 2026 (bản sao)");
        assertThat(copy.getType()).isEqualTo(TYPE);
        assertThat(copy.getFromSemester()).isNull();
        assertThat(copy.getToSemester()).isNull();
        assertThat(copy.getCreatedBy()).isSameAs(account);
        assertThat(copy.getUpdatedBy()).isSameAs(account);
        assertThat(result).isEqualTo(copy.getPublicId()).isNotEqualTo(source.getPublicId());

        ArgumentCaptor<EvaluationCriteriaGroup> groupCaptor = ArgumentCaptor.forClass(EvaluationCriteriaGroup.class);
        verify(groupRepository, times(2)).save(groupCaptor.capture());
        assertThat(groupCaptor.getAllValues()).extracting(EvaluationCriteriaGroup::getName)
                .containsExactly("Nội dung", "Hình thức");
        assertThat(groupCaptor.getAllValues()).extracting(EvaluationCriteriaGroup::getDisplayOrder)
                .containsExactly(1, 2);
        assertThat(groupCaptor.getAllValues()).allMatch(g -> g.getTemplate() == copy);

        verify(criteriaRepository).saveAll(criteriaCaptor.capture());
        List<EvaluationCriteria> copied = criteriaCaptor.getValue();
        assertThat(copied).extracting(EvaluationCriteria::getName)
                .containsExactly("Thực hiện đúng đề cương", "Kết quả đạt được", "Trình bày báo cáo");
        assertThat(copied).extracting(EvaluationCriteria::getDisplayOrder).containsExactly(1, 2, 1);
        assertThat(copied).extracting(c -> c.getWeight().intValue()).containsExactly(40, 30, 30);
        assertThat(copied).extracting(c -> c.getCriteriaGroup().getName())
                .containsExactly("Nội dung", "Nội dung", "Hình thức");
        assertThat(copied).noneMatch(c -> c.getPublicId().equals(cA1.getPublicId()));
    }

    // clone(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC017", method = "clone", type = Type.BOUNDARY,
            precondition = "Source rubric name has 255 characters (maximum of the column), no group",
            input = "publicId = publicId of the rubric with a 255-character name",
            returns = "Copy name = first 245 characters of the source name + \" (bản sao)\" = 255 characters")
    void UTC017_clone_maxLengthName_truncateName() {
        EvaluationTemplate source = draft();
        source.setName("R".repeat(255));
        found(source);
        given(authenticationService.getAccountInfo()).willReturn(account);
        ArgumentCaptor<EvaluationTemplate> templateCaptor = saveTemplateCaptor();
        treeInDb(List.of(), List.of());

        service.clone(source.getPublicId());

        verify(templateRepository).save(templateCaptor.capture());
        String name = templateCaptor.getValue().getName();
        assertThat(name).isEqualTo("R".repeat(245) + " (bản sao)");
        assertThat(name).hasSize(255);
    }

    // clone(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC018", method = "clone", type = Type.BOUNDARY,
            precondition = "Source draft rubric has no criteria group",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "The copy is saved, no group is saved, criteria saveAll is called with an empty list")
    void UTC018_clone_noGroup_saveEmptyCriteria() {
        EvaluationTemplate source = draft();
        found(source);
        given(authenticationService.getAccountInfo()).willReturn(account);
        saveTemplateCaptor();
        treeInDb(List.of(), List.of());

        service.clone(source.getPublicId());

        verify(groupRepository, never()).save(any());
        verify(criteriaRepository).saveAll(criteriaCaptor.capture());
        assertThat(criteriaCaptor.getValue()).isEmpty();
    }

    // ===== update =====

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric \"Rubric hướng dẫn 2026\" exists",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.groups = [group \"Nội dung\", null]",
            exception = MSG_TREE_INVALID)
    void UTC019_update_nullGroupItem_throwAppException() {
        List<EvaluationCriteriaGroupRequest> groups = new ArrayList<>();
        groups.add(groupRequest(null, "Nội dung", criteriaRequest(null, "Thực hiện đúng đề cương", "100")));
        groups.add(null);
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, groups);

        assertAppException(() -> service.update(UUID.randomUUID(), request),
                ErrorCode.EVALUATION_TREE_ITEM_INVALID, MSG_TREE_INVALID);
        verifyNoInteractions(templateRepository);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric \"Rubric hướng dẫn 2026\" exists",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.groups = 2 groups sent with the same publicId (group \"Nội dung\")",
            exception = MSG_TREE_INVALID)
    void UTC020_update_duplicateGroupId_throwAppException() {
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, List.of(
                groupRequest(gA.getPublicId(), "Nội dung", criteriaRequest(null, "Thực hiện đúng đề cương", "50")),
                groupRequest(gA.getPublicId(), "Nội dung 2", criteriaRequest(null, "Kết quả đạt được", "50"))));

        assertAppException(() -> service.update(UUID.randomUUID(), request),
                ErrorCode.EVALUATION_TREE_ITEM_INVALID, MSG_TREE_INVALID);
        verifyNoInteractions(templateRepository);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric \"Rubric hướng dẫn 2026\" exists",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.name = \"   \"\n" +
                    "request.groups = the current tree",
            exception = MSG_NAME_EMPTY)
    void UTC021_update_blankName_throwAppException() {
        EvaluationTemplateUpdateRequest request = updateRequest("   ", VERSION, sameTreeRequest());

        assertAppException(() -> service.update(UUID.randomUUID(), request),
                ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY, MSG_NAME_EMPTY);
        verifyNoInteractions(templateRepository);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "update", type = Type.ABNORMAL,
            precondition = "No rubric has the given publicId",
            input = "publicId = a random UUID\n" +
                    "request.name = \"Rubric hướng dẫn 2026\"",
            exception = MSG_NOT_FOUND)
    void UTC022_update_notFound_throwAppException() {
        UUID publicId = UUID.randomUUID();
        notFound(publicId);
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, sameTreeRequest());

        assertAppException(() -> service.update(publicId, request),
                ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND, MSG_NOT_FOUND);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "update", type = Type.ABNORMAL,
            precondition = "Active rubric already has sheets",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = name \"Rubric hướng dẫn 2026\", version 3, the current tree",
            exception = MSG_NOT_EDITABLE)
    void UTC023_update_activeWithSheets_throwAppException() {
        EvaluationTemplate template = active();
        found(template);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(true);

        assertAppException(() -> service.update(template.getPublicId(),
                        updateRequest(TEMPLATE_NAME, VERSION, sameTreeRequest())),
                ErrorCode.EVALUATION_TEMPLATE_NOT_EDITABLE, MSG_NOT_EDITABLE);
        verify(templateRepository, never()).flush();
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "update", type = Type.ABNORMAL,
            precondition = "Expired rubric (\"Học kỳ 1 2024-2025\" already ended), no sheet",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = name \"Rubric hướng dẫn 2026\", version 3, the current tree",
            exception = MSG_NOT_EDITABLE)
    void UTC024_update_expired_throwAppException() {
        EvaluationTemplate template = expired();
        found(template);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(false);

        assertAppException(() -> service.update(template.getPublicId(),
                        updateRequest(TEMPLATE_NAME, VERSION, sameTreeRequest())),
                ErrorCode.EVALUATION_TEMPLATE_NOT_EDITABLE, MSG_NOT_EDITABLE);
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric in DB has version 3 (another user saved after the page was loaded)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.version = 2",
            exception = MSG_VERSION_CONFLICT)
    void UTC025_update_versionMismatch_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);

        assertAppException(() -> service.update(template.getPublicId(),
                        updateRequest(TEMPLATE_NAME, 2L, sameTreeRequest())),
                ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT, MSG_VERSION_CONFLICT);
        verify(groupRepository, never()).findByTemplateIdOrderByDisplayOrderAsc(any());
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "update", type = Type.ABNORMAL,
            precondition = "Scheduled rubric (from \"Học kỳ 1 2026-2027\"), no sheet",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.version = 3\n" +
                    "request.groups = \"Nội dung\" (40% + 30%), \"Hình thức\" (20%) -> total 90%",
            exception = MSG_NOT_READY)
    void UTC026_update_scheduledTreeNot100_throwAppException() {
        EvaluationTemplate template = scheduled();
        found(template);
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, List.of(
                groupRequest(gA.getPublicId(), "Nội dung",
                        criteriaRequest(cA1.getPublicId(), "Thực hiện đúng đề cương", "40"),
                        criteriaRequest(cA2.getPublicId(), "Kết quả đạt được", "30")),
                groupRequest(gB.getPublicId(), "Hình thức",
                        criteriaRequest(cB1.getPublicId(), "Trình bày báo cáo", "20"))));

        assertAppException(() -> service.update(template.getPublicId(), request),
                ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY, MSG_NOT_READY);
        verify(groupRepository, never()).findByTemplateIdOrderByDisplayOrderAsc(any());
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric has groups \"Nội dung\" and \"Hình thức\"",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.groups[0].publicId = a group publicId not belonging to this rubric",
            exception = MSG_TREE_INVALID)
    void UTC027_update_foreignGroupId_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, List.of(
                groupRequest(UUID.randomUUID(), "Nội dung", criteriaRequest(null, "Thực hiện đúng đề cương", "100"))));

        assertAppException(() -> service.update(template.getPublicId(), request),
                ErrorCode.EVALUATION_TREE_ITEM_INVALID, MSG_TREE_INVALID);
        verify(criteriaRepository, never()).deleteAllInBatch(anyList());
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric has groups \"Nội dung\" and \"Hình thức\"",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.groups[0] = group \"Nội dung\" with a criterion publicId not belonging to this rubric",
            exception = MSG_TREE_INVALID)
    void UTC028_update_foreignCriteriaId_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, List.of(
                groupRequest(gA.getPublicId(), "Nội dung",
                        criteriaRequest(UUID.randomUUID(), "Thực hiện đúng đề cương", "100"))));

        assertAppException(() -> service.update(template.getPublicId(), request),
                ErrorCode.EVALUATION_TREE_ITEM_INVALID, MSG_TREE_INVALID);
        verify(criteriaRepository, never()).deleteAllInBatch(anyList());
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "update", type = Type.NORMAL,
            precondition = "Draft rubric: \"Nội dung\" (\"Thực hiện đúng đề cương\" 40%, \"Kết quả đạt được\" 30%), "
                    + "\"Hình thức\" (\"Trình bày báo cáo\" 30%); \"Lê Trung Đức\" is logged in",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.name = \"Rubric hướng dẫn 2026 (sửa)\", version = 3\n" +
                    "request.groups[0] = \"Hình thức\" renamed \"  Hình thức trình bày \": "
                    + "\"Trình bày báo cáo\" 30%, \"Thực hiện đúng đề cương\" 40% (moved in)\n" +
                    "request.groups[1] = new group \"Thái độ làm việc\": new criterion \"Chuyên cần\" 30%",
            returns = "\"Kết quả đạt được\" and group \"Nội dung\" are deleted; \"Hình thức trình bày\" order 1 holds "
                    + "\"Trình bày báo cáo\" (1), \"Thực hiện đúng đề cương\" (2); \"Thái độ làm việc\" order 2 holds "
                    + "\"Chuyên cần\" (1); rubric name, updatedBy, updatedAt are updated; flush is called 2 times")
    void UTC029_update_draftChangeTree_rebuildTree() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        saveGroupReturnsArgument();
        given(authenticationService.getAccountInfo()).willReturn(account);
        EvaluationTemplateUpdateRequest request = updateRequest("Rubric hướng dẫn 2026 (sửa)", VERSION, List.of(
                groupRequest(gB.getPublicId(), "  Hình thức trình bày ",
                        criteriaRequest(cB1.getPublicId(), "Trình bày báo cáo", "30"),
                        criteriaRequest(cA1.getPublicId(), "Thực hiện đúng đề cương", "40")),
                groupRequest(null, "Thái độ làm việc", criteriaRequest(null, "Chuyên cần", "30"))));

        service.update(template.getPublicId(), request);

        InOrder order = inOrder(criteriaRepository, templateRepository, groupRepository);
        order.verify(criteriaRepository).deleteAllInBatch(List.of(cA2));
        order.verify(templateRepository).flush();
        order.verify(criteriaRepository).saveAll(criteriaCaptor.capture());
        order.verify(templateRepository).flush();
        order.verify(groupRepository).deleteAllInBatch(List.of(gA));

        assertThat(gB.getDisplayOrder()).isEqualTo(1);
        assertThat(gB.getName()).isEqualTo("Hình thức trình bày");
        List<EvaluationCriteria> saved = criteriaCaptor.getValue();
        assertThat(saved).hasSize(3);
        assertThat(saved.get(0)).isSameAs(cB1);
        assertThat(saved.get(1)).isSameAs(cA1);
        assertThat(cB1.getCriteriaGroup()).isSameAs(gB);
        assertThat(cB1.getDisplayOrder()).isEqualTo(1);
        assertThat(cA1.getCriteriaGroup()).isSameAs(gB);
        assertThat(cA1.getDisplayOrder()).isEqualTo(2);
        EvaluationCriteria created = saved.get(2);
        assertThat(created.getName()).isEqualTo("Chuyên cần");
        assertThat(created.getDisplayOrder()).isEqualTo(1);
        assertThat(created.getWeight()).isEqualByComparingTo("30");
        assertThat(created.getCriteriaGroup().getName()).isEqualTo("Thái độ làm việc");
        assertThat(created.getCriteriaGroup().getDisplayOrder()).isEqualTo(2);
        assertThat(created.getCriteriaGroup().getTemplate()).isSameAs(template);

        assertThat(template.getName()).isEqualTo("Rubric hướng dẫn 2026 (sửa)");
        assertThat(template.getUpdatedBy()).isSameAs(account);
        assertThat(template.getUpdatedAt()).isNotNull();
        verify(templateRepository, times(2)).flush();
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "update", type = Type.NORMAL,
            precondition = "Draft rubric with the default tree (100%)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.version = 3\n" +
                    "request.groups = \"Nội dung\" (40% + 30%), \"Hình thức\" (20%) -> total 90%",
            returns = "The draft is still saved (a draft does not need to be ready to apply); "
                    + "\"Trình bày báo cáo\" weight becomes 20")
    void UTC030_update_draftNot100_saveAnyway() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        saveGroupReturnsArgument();
        given(authenticationService.getAccountInfo()).willReturn(account);
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, List.of(
                groupRequest(gA.getPublicId(), "Nội dung",
                        criteriaRequest(cA1.getPublicId(), "Thực hiện đúng đề cương", "40"),
                        criteriaRequest(cA2.getPublicId(), "Kết quả đạt được", "30")),
                groupRequest(gB.getPublicId(), "Hình thức",
                        criteriaRequest(cB1.getPublicId(), "Trình bày báo cáo", "20"))));

        service.update(template.getPublicId(), request);

        verify(criteriaRepository).saveAll(criteriaCaptor.capture());
        assertThat(criteriaCaptor.getValue()).containsExactly(cA1, cA2, cB1);
        assertThat(cB1.getWeight()).isEqualByComparingTo("20");
        verify(templateRepository, times(2)).flush();
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "update", type = Type.BOUNDARY,
            precondition = "Draft rubric with groups \"Nội dung\", \"Hình thức\" and 3 criteria",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.version = 3\n" +
                    "request.groups = null",
            returns = "groups = null is treated as empty: all 3 criteria and both groups are deleted, "
                    + "criteria saveAll is called with an empty list")
    void UTC031_update_groupsNull_deleteWholeTree() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        given(authenticationService.getAccountInfo()).willReturn(account);

        service.update(template.getPublicId(), updateRequest(TEMPLATE_NAME, VERSION, null));

        verify(criteriaRepository).deleteAllInBatch(List.of(cA1, cA2, cB1));
        verify(groupRepository).deleteAllInBatch(List.of(gA, gB));
        verify(criteriaRepository).saveAll(criteriaCaptor.capture());
        assertThat(criteriaCaptor.getValue()).isEmpty();
        verify(groupRepository, never()).save(any());
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric with the default tree",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.groups = \"Nội dung\" with criterion name \"   \" (100%)",
            exception = MSG_CRITERIA_NAME_EMPTY)
    void UTC032_update_blankCriteriaName_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        saveGroupReturnsArgument();
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, List.of(
                groupRequest(gA.getPublicId(), "Nội dung", criteriaRequest(cA1.getPublicId(), "   ", "100"))));

        assertAppException(() -> service.update(template.getPublicId(), request),
                ErrorCode.EVALUATION_CRITERIA_NAME_EMPTY, MSG_CRITERIA_NAME_EMPTY);
        verify(criteriaRepository, never()).saveAll(anyList());
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric with the default tree",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request.groups = group \"\" (empty name) with criterion \"Thực hiện đúng đề cương\" 100%",
            exception = MSG_GROUP_NAME_EMPTY)
    void UTC033_update_blankGroupName_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        EvaluationTemplateUpdateRequest request = updateRequest(TEMPLATE_NAME, VERSION, List.of(
                groupRequest(gA.getPublicId(), "",
                        criteriaRequest(cA1.getPublicId(), "Thực hiện đúng đề cương", "100"))));

        assertAppException(() -> service.update(template.getPublicId(), request),
                ErrorCode.EVALUATION_GROUP_NAME_EMPTY, MSG_GROUP_NAME_EMPTY);
        verify(groupRepository, never()).save(any());
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "update", type = Type.ABNORMAL,
            precondition = "Draft rubric; another user saves the same rubric at the same time "
                    + "(flush throws optimistic lock failure)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = name \"Rubric hướng dẫn 2026\", version 3, the current tree",
            exception = MSG_VERSION_CONFLICT)
    void UTC034_update_optimisticLockOnFlush_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        willThrow(new ObjectOptimisticLockingFailureException(EvaluationTemplate.class, TEMPLATE_ID))
                .given(templateRepository).flush();

        assertAppException(() -> service.update(template.getPublicId(),
                        updateRequest(TEMPLATE_NAME, VERSION, sameTreeRequest())),
                ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT, MSG_VERSION_CONFLICT);
        verify(criteriaRepository, never()).saveAll(anyList());
    }

    // update(UUID publicId, EvaluationTemplateUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "update", type = Type.BOUNDARY,
            precondition = "Active rubric (from \"Học kỳ 2 2025-2026\"), no sheet, default tree (100%)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = name \"Rubric hướng dẫn 2026\", version 3, the same tree (nothing removed)",
            returns = "The tree is saved; deleteAllInBatch is not called for criteria or groups")
    void UTC035_update_nothingRemoved_noDelete() {
        EvaluationTemplate template = active();
        found(template);
        validTreeInDb();
        saveGroupReturnsArgument();
        given(authenticationService.getAccountInfo()).willReturn(account);

        service.update(template.getPublicId(), updateRequest(TEMPLATE_NAME, VERSION, sameTreeRequest()));

        verify(criteriaRepository, never()).deleteAllInBatch(anyList());
        verify(groupRepository, never()).deleteAllInBatch(anyList());
        verify(criteriaRepository).saveAll(criteriaCaptor.capture());
        assertThat(criteriaCaptor.getValue()).containsExactly(cA1, cA2, cB1);
    }

    // ===== delete =====

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC036", method = "delete", type = Type.ABNORMAL,
            precondition = "No rubric has the given publicId",
            input = "publicId = a random UUID",
            exception = MSG_NOT_FOUND)
    void UTC036_delete_notFound_throwAppException() {
        UUID publicId = UUID.randomUUID();
        notFound(publicId);

        assertAppException(() -> service.delete(publicId), ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND, MSG_NOT_FOUND);
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC037", method = "delete", type = Type.ABNORMAL,
            precondition = "Rubric is active (from \"Học kỳ 2 2025-2026\")",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            exception = MSG_NOT_DRAFT)
    void UTC037_delete_notDraft_throwAppException() {
        EvaluationTemplate template = active();
        found(template);

        assertAppException(() -> service.delete(template.getPublicId()),
                ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT, MSG_NOT_DRAFT);
        verify(criteriaRepository, never()).deleteByTemplateId(any());
        verify(templateRepository, never()).delete(any());
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC038", method = "delete", type = Type.ABNORMAL,
            precondition = "Draft rubric is still referenced by 1 semester",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            exception = MSG_IN_USE)
    void UTC038_delete_usedBySemester_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        given(templateRepository.countSemestersByTemplateIds(List.of(TEMPLATE_ID)))
                .willReturn(semesterCountRows(TEMPLATE_ID, 1L));

        assertAppException(() -> service.delete(template.getPublicId()),
                ErrorCode.EVALUATION_TEMPLATE_IN_USE, MSG_IN_USE);
        verify(evaluationSheetService, never()).existsByTemplate(any());
        verify(templateRepository, never()).delete(any());
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC039", method = "delete", type = Type.ABNORMAL,
            precondition = "Draft rubric, no semester references it but a sheet uses it",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            exception = MSG_IN_USE)
    void UTC039_delete_usedBySheet_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        given(templateRepository.countSemestersByTemplateIds(List.of(TEMPLATE_ID))).willReturn(List.of());
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(true);

        assertAppException(() -> service.delete(template.getPublicId()),
                ErrorCode.EVALUATION_TEMPLATE_IN_USE, MSG_IN_USE);
        verify(templateRepository, never()).delete(any());
    }

    // delete(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC040", method = "delete", type = Type.NORMAL,
            precondition = "Draft rubric is not used by any semester or sheet",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "Criteria, then groups, then the rubric are deleted in that order")
    void UTC040_delete_unusedDraft_deleteChildrenFirst() {
        EvaluationTemplate template = draft();
        found(template);
        given(templateRepository.countSemestersByTemplateIds(List.of(TEMPLATE_ID))).willReturn(List.of());
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(false);

        service.delete(template.getPublicId());

        InOrder order = inOrder(criteriaRepository, groupRepository, templateRepository);
        order.verify(criteriaRepository).deleteByTemplateId(TEMPLATE_ID);
        order.verify(groupRepository).deleteByTemplateId(TEMPLATE_ID);
        order.verify(templateRepository).delete(template);
    }

    // ===== previewApply =====

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC041", method = "previewApply", type = Type.ABNORMAL,
            precondition = "Rubric is expired (\"Học kỳ 1 2024-2025\" already ended)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "fromSemesterId = \"Học kỳ 2 2025-2026\"\n" +
                    "toSemesterId = null",
            exception = MSG_NOT_APPLIED)
    void UTC041_previewApply_expired_throwAppException() {
        EvaluationTemplate template = expired();
        found(template);

        assertAppException(() -> service.previewApply(template.getPublicId(), currentSem.getPublicId(), null),
                ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS, MSG_NOT_APPLIED);
        verifyNoInteractions(semesterServiceProvider);
    }

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC042", method = "previewApply", type = Type.ABNORMAL,
            precondition = "Draft rubric total weight is 90% (\"Trình bày báo cáo\" = 20%)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "fromSemesterId = \"Học kỳ 2 2025-2026\"\n" +
                    "toSemesterId = null",
            exception = MSG_NOT_READY)
    void UTC042_previewApply_draftNot100_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        cB1.setWeight(new BigDecimal("20"));
        validTreeInDb();

        assertAppException(() -> service.previewApply(template.getPublicId(), currentSem.getPublicId(), null),
                ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY, MSG_NOT_READY);
        verifyNoInteractions(semesterServiceProvider);
    }

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC043", method = "previewApply", type = Type.ABNORMAL,
            precondition = "Draft rubric with a valid tree (100%)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "fromSemesterId = null\n" +
                    "toSemesterId = null",
            exception = MSG_FROM_NULL)
    void UTC043_previewApply_fromNull_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();

        assertAppException(() -> service.previewApply(template.getPublicId(), null, null),
                ErrorCode.EVALUATION_FROM_SEMESTER_NULL, MSG_FROM_NULL);
        verifyNoInteractions(semesterServiceProvider);
    }

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC044", method = "previewApply", type = Type.NORMAL,
            precondition = "Draft rubric with a valid tree; semesters \"Học kỳ 2 2025-2026\" (current), "
                    + "\"Học kỳ 1 2026-2027\", \"Học kỳ 2 2026-2027\"; no overlapping rubric",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "fromSemesterId = \"Học kỳ 2 2025-2026\"\n" +
                    "toSemesterId = null",
            returns = "fromSemester = \"Học kỳ 2 2025-2026\", toSemester = null, assignedSemesters = "
                    + "[\"Học kỳ 2 2025-2026\", \"Học kỳ 1 2026-2027\", \"Học kỳ 2 2026-2027\"] (sorted by start date), "
                    + "releasedSemesters = []")
    void UTC044_previewApply_draftFromCurrent_returnPreview() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        semesterServiceReady();
        semesterLookup(currentSem);
        given(templateRepository.findOverlapping(TYPE, TEMPLATE_ID, currentSem.getStartDate(), null))
                .willReturn(List.of());
        semestersFrom(currentSem, laterSem, currentSem, nextSem);
        mapSemesters();

        EvaluationTemplateApplyPreviewResponse result =
                service.previewApply(template.getPublicId(), currentSem.getPublicId(), null);

        assertThat(result.getFromSemester().getName()).isEqualTo("Học kỳ 2 2025-2026");
        assertThat(result.getToSemester()).isNull();
        assertThat(names(result.getAssignedSemesters()))
                .containsExactly("Học kỳ 2 2025-2026", "Học kỳ 1 2026-2027", "Học kỳ 2 2026-2027");
        assertThat(result.getReleasedSemesters()).isEmpty();
        verify(evaluationSheetService, never()).existsByTemplate(any());
        verify(templateRepository, never()).lockAllByType(any());
    }

    // previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId)
    @Test
    @UnitTestCase(id = "UTC045", method = "previewApply", type = Type.NORMAL,
            precondition = "Active rubric from \"Học kỳ 2 2025-2026\" with no end semester, no sheet",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "fromSemesterId = \"Học kỳ 2 2025-2026\" (unchanged)\n" +
                    "toSemesterId = \"Học kỳ 1 2026-2027\" (narrow the range)",
            returns = "assignedSemesters = [], releasedSemesters = [\"Học kỳ 2 2026-2027\"]")
    void UTC045_previewApply_activeNarrowTo_returnReleased() {
        EvaluationTemplate template = active();
        found(template);
        semesterServiceReady();
        semesterLookup(currentSem, nextSem);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(false);
        given(templateRepository.findOverlapping(TYPE, TEMPLATE_ID, currentSem.getStartDate(), nextSem.getStartDate()))
                .willReturn(List.of());
        semestersFrom(currentSem, currentSem, nextSem, laterSem);
        mapSemesters();

        EvaluationTemplateApplyPreviewResponse result =
                service.previewApply(template.getPublicId(), currentSem.getPublicId(), nextSem.getPublicId());

        assertThat(result.getToSemester().getName()).isEqualTo("Học kỳ 1 2026-2027");
        assertThat(result.getAssignedSemesters()).isEmpty();
        assertThat(names(result.getReleasedSemesters())).containsExactly("Học kỳ 2 2026-2027");
    }

    // ===== previewCancelApply =====

    // previewCancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC046", method = "previewCancelApply", type = Type.ABNORMAL,
            precondition = "Rubric is a draft (never applied)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            exception = MSG_NOT_APPLIED)
    void UTC046_previewCancelApply_draft_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);

        assertAppException(() -> service.previewCancelApply(template.getPublicId()),
                ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS, MSG_NOT_APPLIED);
    }

    // previewCancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC047", method = "previewCancelApply", type = Type.ABNORMAL,
            precondition = "Active rubric already has sheets",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            exception = MSG_HAS_SHEETS)
    void UTC047_previewCancelApply_hasSheets_throwAppException() {
        EvaluationTemplate template = active();
        found(template);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(true);

        assertAppException(() -> service.previewCancelApply(template.getPublicId()),
                ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS, MSG_HAS_SHEETS);
        verifyNoInteractions(semesterServiceProvider);
    }

    // previewCancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC048", method = "previewCancelApply", type = Type.NORMAL,
            precondition = "Active rubric from \"Học kỳ 2 2025-2026\" to \"Học kỳ 1 2026-2027\", no sheet",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "releasedSemesters = [\"Học kỳ 2 2025-2026\", \"Học kỳ 1 2026-2027\"]")
    void UTC048_previewCancelApply_activeNoSheet_returnReleased() {
        EvaluationTemplate template = template(currentSem, nextSem);
        found(template);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(false);
        semesterServiceReady();
        semestersFrom(currentSem, currentSem, nextSem, laterSem);
        mapSemesters();

        EvaluationTemplateApplyPreviewResponse result = service.previewCancelApply(template.getPublicId());

        assertThat(names(result.getReleasedSemesters())).containsExactly("Học kỳ 2 2025-2026", "Học kỳ 1 2026-2027");
    }

    // ===== apply =====

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC049", method = "apply", type = Type.ABNORMAL,
            precondition = "Rubric is active (from \"Học kỳ 2 2025-2026\")",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 1 2026-2027\", to null",
            exception = MSG_NOT_DRAFT)
    void UTC049_apply_notDraft_throwAppException() {
        EvaluationTemplate template = active();
        found(template);

        assertAppException(() -> service.apply(template.getPublicId(), rangeRequest(nextSem, null)),
                ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT, MSG_NOT_DRAFT);
        verify(templateRepository, never()).lockAllByType(any());
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC050", method = "apply", type = Type.ABNORMAL,
            precondition = "Draft rubric: group \"Hình thức\" has no criterion",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 2 2025-2026\", to null",
            exception = MSG_NOT_READY)
    void UTC050_apply_treeInvalid_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        treeInDb(List.of(gA, gB), List.of(cA1, cA2));

        assertAppException(() -> service.apply(template.getPublicId(), rangeRequest(currentSem, null)),
                ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY, MSG_NOT_READY);
        verifyNoInteractions(semesterServiceProvider);
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC051", method = "apply", type = Type.ABNORMAL,
            precondition = "Draft rubric with a valid tree; \"Học kỳ 1 2024-2025\" has already ended",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 1 2024-2025\", to null",
            exception = MSG_FROM_ENDED)
    void UTC051_apply_fromEnded_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        semesterServiceReady();
        semesterLookup(pastSem);

        assertAppException(() -> service.apply(template.getPublicId(), rangeRequest(pastSem, null)),
                ErrorCode.EVALUATION_TEMPLATE_FROM_SEMESTER_ENDED, MSG_FROM_ENDED);
        verify(templateRepository, never()).flush();
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC052", method = "apply", type = Type.ABNORMAL,
            precondition = "Draft rubric with a valid tree",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 1 2026-2027\", to \"Học kỳ 2 2025-2026\" (starts earlier)",
            exception = MSG_RANGE_INVALID)
    void UTC052_apply_toBeforeFrom_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        semesterServiceReady();
        semesterLookup(nextSem, currentSem);

        assertAppException(() -> service.apply(template.getPublicId(), rangeRequest(nextSem, currentSem)),
                ErrorCode.EVALUATION_TEMPLATE_SEMESTER_RANGE_INVALID, MSG_RANGE_INVALID);
        verify(templateRepository, never()).flush();
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC053", method = "apply", type = Type.ABNORMAL,
            precondition = "Draft rubric with a valid tree; rubric \"Rubric hướng dẫn 2027\" (ADVISOR) is applied "
                    + "from \"Học kỳ 1 2026-2027\" to \"Học kỳ 2 2026-2027\"",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 2 2025-2026\", to null",
            exception = MSG_OVERLAP)
    void UTC053_apply_overlap_throwAppExceptionWithMessage() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        semesterServiceReady();
        semesterLookup(currentSem);
        EvaluationTemplate other = EvaluationTemplate.builder().id(2L).name("Rubric hướng dẫn 2027").type(TYPE)
                .fromSemester(nextSem).toSemester(laterSem).build();
        given(templateRepository.findOverlapping(TYPE, TEMPLATE_ID, currentSem.getStartDate(), null))
                .willReturn(List.of(other));

        assertAppException(() -> service.apply(template.getPublicId(), rangeRequest(currentSem, null)),
                ErrorCode.EVALUATION_TEMPLATE_SEMESTER_OVERLAP, MSG_OVERLAP);
        verify(templateRepository, never()).flush();
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC054", method = "apply", type = Type.NORMAL,
            precondition = "Draft rubric with a valid tree; \"Lê Trung Đức\" is logged in; no overlapping rubric",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 2 2025-2026\", to \"Học kỳ 1 2026-2027\"",
            returns = "Rubrics of type ADVISOR are locked; from/to and updatedBy are set; flush is called; "
                    + "semesters [2, 3] are assigned to the rubric and none is cleared")
    void UTC054_apply_valid_assignSemesters() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        semesterServiceReady();
        semesterLookup(currentSem, nextSem);
        given(templateRepository.findOverlapping(TYPE, TEMPLATE_ID, currentSem.getStartDate(), nextSem.getStartDate()))
                .willReturn(List.of());
        semestersFrom(currentSem, currentSem, nextSem, laterSem);
        given(authenticationService.getAccountInfo()).willReturn(account);

        service.apply(template.getPublicId(), rangeRequest(currentSem, nextSem));

        InOrder order = inOrder(templateRepository, semesterService);
        order.verify(templateRepository).lockAllByType(TYPE);
        order.verify(templateRepository).findOverlapping(TYPE, TEMPLATE_ID, currentSem.getStartDate(), nextSem.getStartDate());
        order.verify(templateRepository).flush();
        order.verify(semesterService).syncEvaluationTemplate(eq(TYPE), same(template), eq(List.of(2L, 3L)), eq(List.of()));
        assertThat(template.getFromSemester()).isSameAs(currentSem);
        assertThat(template.getToSemester()).isSameAs(nextSem);
        assertThat(template.getUpdatedBy()).isSameAs(account);
    }

    // apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC055", method = "apply", type = Type.BOUNDARY,
            precondition = "Draft rubric with a valid tree; no overlapping rubric",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 1 2026-2027\", to \"Học kỳ 1 2026-2027\" (same semester)",
            returns = "The range is valid; only semester [3] is assigned to the rubric")
    void UTC055_apply_fromEqualsTo_assignOneSemester() {
        EvaluationTemplate template = draft();
        found(template);
        validTreeInDb();
        semesterServiceReady();
        given(semesterService.getSemesterEntity(nextSem.getPublicId())).willReturn(nextSem);
        given(templateRepository.findOverlapping(TYPE, TEMPLATE_ID, nextSem.getStartDate(), nextSem.getStartDate()))
                .willReturn(List.of());
        semestersFrom(nextSem, nextSem, laterSem);
        given(authenticationService.getAccountInfo()).willReturn(account);

        service.apply(template.getPublicId(), rangeRequest(nextSem, nextSem));

        verify(semesterService).syncEvaluationTemplate(eq(TYPE), same(template), eq(List.of(3L)), eq(List.of()));
        assertThat(template.getFromSemester()).isSameAs(nextSem);
        assertThat(template.getToSemester()).isSameAs(nextSem);
    }

    // ===== changeSemesterRange =====

    // changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC056", method = "changeSemesterRange", type = Type.ABNORMAL,
            precondition = "Rubric is a draft (never applied)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 2 2025-2026\", to null",
            exception = MSG_NOT_APPLIED)
    void UTC056_changeSemesterRange_draft_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);

        assertAppException(() -> service.changeSemesterRange(template.getPublicId(), rangeRequest(currentSem, null)),
                ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS, MSG_NOT_APPLIED);
        verifyNoInteractions(semesterServiceProvider);
    }

    // changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC057", method = "changeSemesterRange", type = Type.ABNORMAL,
            precondition = "Active rubric from \"Học kỳ 2 2025-2026\" already has sheets",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 1 2026-2027\" (changed), to null",
            exception = MSG_HAS_SHEETS)
    void UTC057_changeSemesterRange_changeFromWithSheets_throwAppException() {
        EvaluationTemplate template = active();
        found(template);
        semesterServiceReady();
        semesterLookup(nextSem);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(true);

        assertAppException(() -> service.changeSemesterRange(template.getPublicId(), rangeRequest(nextSem, null)),
                ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS, MSG_HAS_SHEETS);
        verify(templateRepository, never()).flush();
        assertThat(template.getFromSemester()).isSameAs(currentSem);
    }

    // changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC058", method = "changeSemesterRange", type = Type.ABNORMAL,
            precondition = "Active rubric from \"Học kỳ 2 2025-2026\" to \"Học kỳ 2 2026-2027\" has sheets; "
                    + "semesters \"Học kỳ 2 2025-2026\" and \"Học kỳ 1 2026-2027\" have ADVISOR sheets",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 2 2025-2026\" (unchanged), to \"Học kỳ 2 2025-2026\"",
            exception = MSG_SHEETS_EXCLUDED + ": Học kỳ 1 2026-2027")
    void UTC058_changeSemesterRange_excludeSemesterWithSheets_throwAppException() {
        EvaluationTemplate template = template(currentSem, laterSem);
        found(template);
        semesterServiceReady();
        given(semesterService.getSemesterEntity(currentSem.getPublicId())).willReturn(currentSem);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(true);
        given(templateRepository.findOverlapping(TYPE, TEMPLATE_ID, currentSem.getStartDate(), currentSem.getStartDate()))
                .willReturn(List.of());
        semestersFrom(currentSem, currentSem, nextSem, laterSem);
        given(evaluationSheetService.existsBySemesterAndType(2L, TYPE)).willReturn(true);
        given(evaluationSheetService.existsBySemesterAndType(3L, TYPE)).willReturn(true);
        given(evaluationSheetService.existsBySemesterAndType(4L, TYPE)).willReturn(false);

        assertAppException(() -> service.changeSemesterRange(template.getPublicId(),
                        rangeRequest(currentSem, currentSem)),
                ErrorCode.EVALUATION_TEMPLATE_SEMESTER_HAS_SHEETS_EXCLUDED,
                MSG_SHEETS_EXCLUDED + ": Học kỳ 1 2026-2027");
        verify(templateRepository, never()).flush();
    }

    // changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request)
    @Test
    @UnitTestCase(id = "UTC059", method = "changeSemesterRange", type = Type.NORMAL,
            precondition = "Active rubric from \"Học kỳ 2 2025-2026\" with no end semester, no sheet; "
                    + "\"Lê Trung Đức\" is logged in",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"\n" +
                    "request = from \"Học kỳ 2 2025-2026\", to \"Học kỳ 1 2026-2027\"",
            returns = "to = \"Học kỳ 1 2026-2027\", updatedBy is set, flush is called; semesters [2, 3] point to "
                    + "the rubric and semester [4] is cleared")
    void UTC059_changeSemesterRange_narrowTo_syncSemesters() {
        EvaluationTemplate template = active();
        found(template);
        semesterServiceReady();
        semesterLookup(currentSem, nextSem);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(false);
        given(templateRepository.findOverlapping(TYPE, TEMPLATE_ID, currentSem.getStartDate(), nextSem.getStartDate()))
                .willReturn(List.of());
        semestersFrom(currentSem, currentSem, nextSem, laterSem);
        given(authenticationService.getAccountInfo()).willReturn(account);

        service.changeSemesterRange(template.getPublicId(), rangeRequest(currentSem, nextSem));

        InOrder order = inOrder(templateRepository, semesterService);
        order.verify(templateRepository).lockAllByType(TYPE);
        order.verify(templateRepository).flush();
        order.verify(semesterService).syncEvaluationTemplate(eq(TYPE), same(template),
                eq(List.of(2L, 3L)), eq(List.of(4L)));
        assertThat(template.getToSemester()).isSameAs(nextSem);
        assertThat(template.getUpdatedBy()).isSameAs(account);
    }

    // ===== cancelApply =====

    // cancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC060", method = "cancelApply", type = Type.ABNORMAL,
            precondition = "Rubric is a draft (never applied)",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            exception = MSG_NOT_APPLIED)
    void UTC060_cancelApply_draft_throwAppException() {
        EvaluationTemplate template = draft();
        found(template);

        assertAppException(() -> service.cancelApply(template.getPublicId()),
                ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS, MSG_NOT_APPLIED);
        verify(templateRepository, never()).lockAllByType(any());
    }

    // cancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC061", method = "cancelApply", type = Type.ABNORMAL,
            precondition = "Active rubric already has sheets",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            exception = MSG_HAS_SHEETS)
    void UTC061_cancelApply_hasSheets_throwAppException() {
        EvaluationTemplate template = active();
        found(template);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(true);

        assertAppException(() -> service.cancelApply(template.getPublicId()),
                ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS, MSG_HAS_SHEETS);
        verify(templateRepository).lockAllByType(TYPE);
        verify(templateRepository, never()).flush();
        assertThat(template.getFromSemester()).isSameAs(currentSem);
    }

    // cancelApply(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC062", method = "cancelApply", type = Type.NORMAL,
            precondition = "Active rubric from \"Học kỳ 2 2025-2026\" to \"Học kỳ 1 2026-2027\", no sheet; "
                    + "\"Lê Trung Đức\" is logged in",
            input = "publicId = publicId of \"Rubric hướng dẫn 2026\"",
            returns = "from/to = null (back to draft), updatedBy is set, flush is called; "
                    + "no semester is assigned and semesters [2, 3] are cleared")
    void UTC062_cancelApply_valid_releaseSemesters() {
        EvaluationTemplate template = template(currentSem, nextSem);
        found(template);
        given(evaluationSheetService.existsByTemplate(TEMPLATE_ID)).willReturn(false);
        semesterServiceReady();
        semestersFrom(currentSem, currentSem, nextSem, laterSem);
        given(authenticationService.getAccountInfo()).willReturn(account);

        service.cancelApply(template.getPublicId());

        InOrder order = inOrder(templateRepository, semesterService);
        order.verify(templateRepository).lockAllByType(TYPE);
        order.verify(templateRepository).flush();
        order.verify(semesterService).syncEvaluationTemplate(eq(TYPE), same(template),
                eq(List.of()), eq(List.of(2L, 3L)));
        assertThat(template.getFromSemester()).isNull();
        assertThat(template.getToSemester()).isNull();
        assertThat(template.getUpdatedBy()).isSameAs(account);
    }

    // ===== findEffectiveTemplate =====

    // findEffectiveTemplate(EvaluationType type, Semester semester)
    @Test
    @UnitTestCase(id = "UTC063", method = "findEffectiveTemplate", type = Type.ABNORMAL,
            precondition = "N/A",
            input = "type = null\n" +
                    "semester = \"Học kỳ 2 2025-2026\"",
            returns = "Optional.empty(); the repository is not queried")
    void UTC063_findEffectiveTemplate_typeNull_returnEmpty() {
        assertThat(service.findEffectiveTemplate(null, currentSem)).isEmpty();
        verifyNoInteractions(templateRepository);
    }

    // findEffectiveTemplate(EvaluationType type, Semester semester)
    @Test
    @UnitTestCase(id = "UTC064", method = "findEffectiveTemplate", type = Type.BOUNDARY,
            precondition = "Semester \"Học kỳ 1 2027-2028\" has no start date yet",
            input = "type = ADVISOR\n" +
                    "semester = \"Học kỳ 1 2027-2028\" (startDate = null)",
            returns = "Optional.empty(); the repository is not queried")
    void UTC064_findEffectiveTemplate_startDateNull_returnEmpty() {
        Semester noStart = Semester.builder().id(9L).name("Học kỳ 1 2027-2028").build();

        assertThat(service.findEffectiveTemplate(TYPE, noStart)).isEmpty();
        verifyNoInteractions(templateRepository);
    }

    // findEffectiveTemplate(EvaluationType type, Semester semester)
    @Test
    @UnitTestCase(id = "UTC065", method = "findEffectiveTemplate", type = Type.NORMAL,
            precondition = "Active rubric \"Rubric hướng dẫn 2026\" covers \"Học kỳ 2 2025-2026\"",
            input = "type = ADVISOR\n" +
                    "semester = \"Học kỳ 2 2025-2026\"",
            returns = "Rubric \"Rubric hướng dẫn 2026\"")
    void UTC065_findEffectiveTemplate_covered_returnTemplate() {
        EvaluationTemplate template = active();
        given(templateRepository.findCoveringSemesterStart(TYPE, currentSem.getStartDate()))
                .willReturn(Optional.of(template));

        assertThat(service.findEffectiveTemplate(TYPE, currentSem)).containsSame(template);
    }

    // ===== hasSheets =====

    // hasSheets(Long semesterId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC066", method = "hasSheets", type = Type.ABNORMAL,
            precondition = "N/A",
            input = "semesterId = null\n" +
                    "type = ADVISOR",
            returns = "false; the sheet service is not called")
    void UTC066_hasSheets_semesterNull_returnFalse() {
        assertThat(service.hasSheets(null, TYPE)).isFalse();
        verifyNoInteractions(evaluationSheetService);
    }

    // hasSheets(Long semesterId, EvaluationType type)
    @Test
    @UnitTestCase(id = "UTC067", method = "hasSheets", type = Type.NORMAL,
            precondition = "Semester \"Học kỳ 2 2025-2026\" has ADVISOR sheets",
            input = "semesterId = 2 (\"Học kỳ 2 2025-2026\")\n" +
                    "type = ADVISOR",
            returns = "true")
    void UTC067_hasSheets_semesterHasSheets_returnTrue() {
        given(evaluationSheetService.existsBySemesterAndType(2L, TYPE)).willReturn(true);

        assertThat(service.hasSheets(2L, TYPE)).isTrue();
    }

    // ===== resolveDisplayStatus =====

    // resolveDisplayStatus(EvaluationTemplate template)
    @Test
    @UnitTestCase(id = "UTC068", method = "resolveDisplayStatus", type = Type.ABNORMAL,
            precondition = "N/A",
            input = "template = null",
            returns = "null")
    void UTC068_resolveDisplayStatus_null_returnNull() {
        assertThat(service.resolveDisplayStatus(null)).isNull();
    }

    // resolveDisplayStatus(EvaluationTemplate template)
    @Test
    @UnitTestCase(id = "UTC069", method = "resolveDisplayStatus", type = Type.NORMAL,
            precondition = "Rubric applied from \"Học kỳ 1 2026-2027\" which has not started yet",
            input = "template = \"Rubric hướng dẫn 2026\"",
            returns = "SCHEDULED")
    void UTC069_resolveDisplayStatus_futureFrom_returnScheduled() {
        assertThat(service.resolveDisplayStatus(scheduled())).isEqualTo(TemplateDisplayStatus.SCHEDULED);
    }

    // ===== getCriteriaOfTemplate =====

    // getCriteriaOfTemplate(Long templateId)
    @Test
    @UnitTestCase(id = "UTC070", method = "getCriteriaOfTemplate", type = Type.ABNORMAL,
            precondition = "N/A",
            input = "templateId = null",
            returns = "An empty list; the repository is not queried")
    void UTC070_getCriteriaOfTemplate_null_returnEmpty() {
        assertThat(service.getCriteriaOfTemplate(null)).isEmpty();
        verifyNoInteractions(criteriaRepository);
    }

    // getCriteriaOfTemplate(Long templateId)
    @Test
    @UnitTestCase(id = "UTC071", method = "getCriteriaOfTemplate", type = Type.NORMAL,
            precondition = "Rubric \"Rubric hướng dẫn 2026\" has 3 criteria",
            input = "templateId = 1",
            returns = "The 3 criteria \"Thực hiện đúng đề cương\", \"Kết quả đạt được\", \"Trình bày báo cáo\"")
    void UTC071_getCriteriaOfTemplate_valid_returnCriteria() {
        given(criteriaRepository.findByTemplateId(TEMPLATE_ID)).willReturn(List.of(cA1, cA2, cB1));

        assertThat(service.getCriteriaOfTemplate(TEMPLATE_ID)).containsExactly(cA1, cA2, cB1);
    }

    // ===== countCriteriaByTemplateIds =====

    // countCriteriaByTemplateIds(Collection<Long> templateIds)
    @Test
    @UnitTestCase(id = "UTC072", method = "countCriteriaByTemplateIds", type = Type.BOUNDARY,
            precondition = "N/A",
            input = "templateIds = []",
            returns = "An empty map; the repository is not queried")
    void UTC072_countCriteriaByTemplateIds_empty_returnEmptyMap() {
        assertThat(service.countCriteriaByTemplateIds(List.of())).isEmpty();
        verifyNoInteractions(criteriaRepository);
    }

    // countCriteriaByTemplateIds(Collection<Long> templateIds)
    @Test
    @UnitTestCase(id = "UTC073", method = "countCriteriaByTemplateIds", type = Type.NORMAL,
            precondition = "Rubric 1 has 3 criteria; rubric 2 has 1 criterion",
            input = "templateIds = [1, 2]",
            returns = "{1 = 3, 2 = 1}")
    void UTC073_countCriteriaByTemplateIds_twoTemplates_returnCounts() {
        EvaluationTemplate secondTemplate = EvaluationTemplate.builder().id(2L).build();
        EvaluationCriteriaGroup secondGroup = EvaluationCriteriaGroup.builder().id(40L).template(secondTemplate)
                .name("Nội dung").displayOrder(1).build();
        EvaluationCriteria secondCriteria = criteria(41L, secondGroup, 1, "Thực hiện đúng đề cương", "100");
        given(criteriaRepository.findByTemplateIds(List.of(1L, 2L))).willReturn(List.of(cA1, cA2, cB1, secondCriteria));

        Map<Long, Integer> result = service.countCriteriaByTemplateIds(List.of(1L, 2L));

        assertThat(result).containsExactlyInAnyOrderEntriesOf(Map.of(1L, 3, 2L, 1));
    }
}
