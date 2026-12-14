package com.example.tlu_gpms_system.features.score_config.service.impl;

import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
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
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateApplyPreviewResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationCriteriaGroupResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationTemplateSummaryResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteria;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationCriteriaGroup;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.score_config.mapper.EvaluationTemplateMapping;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaGroupRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationCriteriaRepository;
import com.example.tlu_gpms_system.features.score_config.repository.EvaluationTemplateRepository;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import com.example.tlu_gpms_system.features.score_config.service.helper.SemesterRangeRules;
import com.example.tlu_gpms_system.features.score_config.service.helper.TemplateStatusRules;
import com.example.tlu_gpms_system.features.score_config.service.helper.TemplateTreeValidator;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class EvaluationTemplateServiceImpl implements EvaluationTemplateService {

    private final EvaluationTemplateRepository evaluationTemplateRepository;
    private final EvaluationCriteriaGroupRepository evaluationCriteriaGroupRepository;
    private final EvaluationCriteriaRepository evaluationCriteriaRepository;
    private final EvaluationTemplateMapping evaluationTemplateMapping;
    // Phiếu chấm thuộc feature grade_capstone: chỉ gọi qua service, không inject repository
    private final EvaluationSheetService evaluationSheetService;
    private final AuthenticationService authenticationService;
    // SemesterServiceImpl đã phụ thuộc EvaluationTemplateService -> lấy SemesterService lúc dùng để tránh vòng lặp bean
    private final ObjectProvider<SemesterService> semesterServiceProvider;

    private static final int TEMPLATE_NAME_MAX_LENGTH = 255;
    private static final String CLONE_NAME_SUFFIX = " (bản sao)";

    // ===================== API cấu hình rubric =====================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public List<EvaluationTemplateSummaryResponse> getAll(EvaluationType type) {
        if (type == null) {
            throw new AppException(ErrorCode.EVALUATION_TYPE_NULL);
        }
        List<EvaluationTemplate> templates = evaluationTemplateRepository.findAllByTypeForList(type);
        if (templates.isEmpty()) {
            return List.of();
        }

        // Lấy toàn bộ nhóm / tiêu chí / số đếm của các rubric bằng vài câu truy vấn gộp, tránh N+1
        List<Long> templateIds = templates.stream().map(EvaluationTemplate::getId).toList();
        Map<Long, List<EvaluationCriteriaGroup>> groupsByTemplateId = evaluationCriteriaGroupRepository
                .findByTemplateIdInOrderByDisplayOrderAsc(templateIds).stream()
                .collect(Collectors.groupingBy(g -> g.getTemplate().getId(), LinkedHashMap::new, Collectors.toList()));
        Map<Long, List<EvaluationCriteria>> criteriaByGroupId = groupCriteria(
                evaluationCriteriaRepository.findByTemplateIds(templateIds));
        Map<Long, Long> semesterCounts = countSemesters(templateIds);
        Map<Long, Long> sheetCounts = evaluationSheetService.countByTemplateIds(templateIds);

        LocalDate today = LocalDate.now();
        List<EvaluationTemplateSummaryResponse> result = new ArrayList<>();
        for (EvaluationTemplate template : templates) {
            List<EvaluationCriteriaGroup> groups = groupsByTemplateId.getOrDefault(template.getId(), List.of());
            List<EvaluationCriteria> criteria = criteriaOfGroups(groups, criteriaByGroupId);
            TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                    template.getFromSemester(), template.getToSemester(), today);

            EvaluationTemplateSummaryResponse response = evaluationTemplateMapping.toSummaryResponse(template);
            response.setDisplayStatus(status);
            response.setDisplayStatusName(status.getDescription());
            response.setTotalWeight(TemplateTreeValidator.sumCriteriaWeights(criteria));
            response.setCriteriaCount(criteria.size());
            response.setIsValid(TemplateTreeValidator.applyBlockedReason(groups, criteriaByGroupId).isEmpty());
            response.setSemesterCount(semesterCounts.getOrDefault(template.getId(), 0L));
            response.setSheetCount(sheetCounts.getOrDefault(template.getId(), 0L));
            response.setCanDelete(TemplateStatusRules.canDelete(status));
            response.setUpdatedByName(fullName(template.getUpdatedBy()));
            result.add(response);
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public EvaluationTemplateResponse getDetail(UUID publicId) {
        EvaluationTemplate template = evaluationTemplateRepository.findDetailByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND));
        Long templateId = template.getId();

        List<EvaluationCriteriaGroup> groups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(templateId);
        Map<Long, List<EvaluationCriteria>> criteriaByGroupId = groupCriteria(
                evaluationCriteriaRepository.findByTemplateId(templateId));
        List<EvaluationCriteria> criteria = criteriaOfGroups(groups, criteriaByGroupId);

        long semesterCount = countSemesters(List.of(templateId)).getOrDefault(templateId, 0L);
        long sheetCount = evaluationSheetService.countByTemplateIds(List.of(templateId)).getOrDefault(templateId, 0L);
        boolean hasSheets = sheetCount > 0;

        TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                template.getFromSemester(), template.getToSemester(), LocalDate.now());
        // Lý do chưa áp dụng được chỉ có nghĩa với rubric Nháp
        Optional<String> blockedReason = status == TemplateDisplayStatus.DRAFT
                ? TemplateTreeValidator.applyBlockedReason(groups, criteriaByGroupId)
                : Optional.empty();

        EvaluationTemplateResponse response = evaluationTemplateMapping.toResponse(template);
        response.setDisplayStatus(status);
        response.setDisplayStatusName(status.getDescription());
        response.setTotalWeight(TemplateTreeValidator.sumCriteriaWeights(criteria));
        response.setCriteriaCount(criteria.size());
        response.setSemesterCount(semesterCount);
        response.setSheetCount(sheetCount);
        response.setCanEdit(TemplateStatusRules.canEdit(status, hasSheets));
        response.setCanApply(TemplateStatusRules.canApply(status, blockedReason.isEmpty()));
        response.setApplyBlockedReason(blockedReason.orElse(null));
        response.setCanChangeFromSemester(TemplateStatusRules.canChangeFromSemester(status, hasSheets));
        response.setCanChangeToSemester(TemplateStatusRules.canChangeToSemester(status));
        response.setCanCancelApply(TemplateStatusRules.canCancelApply(status, hasSheets));
        response.setCanDelete(TemplateStatusRules.canDelete(status));
        response.setCreatedByName(fullName(template.getCreatedBy()));
        response.setUpdatedByName(fullName(template.getUpdatedBy()));
        response.setGroups(toGroupResponses(groups, criteriaByGroupId));
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public UUID create(EvaluationTemplateCreationRequest request) {
        Account currentAccount = authenticationService.getAccountInfo();

        // Rubric mới luôn là Nháp (from_semester = null), version do JPA tự đặt
        EvaluationTemplate template = evaluationTemplateMapping.toEntity(request);
        template.setName(requireText(request.getName(), ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY));
        template.setCreatedBy(currentAccount);
        template.setUpdatedBy(currentAccount);
        return evaluationTemplateRepository.save(template).getPublicId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public UUID clone(UUID publicId) {
        EvaluationTemplate source = findTemplate(publicId);
        Account currentAccount = authenticationService.getAccountInfo();

        // Bản sao luôn là Nháp cùng loại phiếu, không chép khoảng kỳ áp dụng
        EvaluationTemplate copy = evaluationTemplateRepository.save(EvaluationTemplate.builder()
                .name(cloneName(source.getName()))
                .type(source.getType())
                .createdBy(currentAccount)
                .updatedBy(currentAccount)
                .build());

        List<EvaluationCriteriaGroup> sourceGroups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(source.getId());
        Map<Long, List<EvaluationCriteria>> sourceCriteria = groupCriteria(
                evaluationCriteriaRepository.findByTemplateId(source.getId()));

        List<EvaluationCriteria> copiedCriteria = new ArrayList<>();
        for (EvaluationCriteriaGroup sourceGroup : sourceGroups) {
            EvaluationCriteriaGroup copiedGroup = evaluationCriteriaGroupRepository.save(EvaluationCriteriaGroup.builder()
                    .template(copy)
                    .displayOrder(sourceGroup.getDisplayOrder())
                    .name(sourceGroup.getName())
                    .build());
            for (EvaluationCriteria sourceItem : sourceCriteria.getOrDefault(sourceGroup.getId(), List.of())) {
                copiedCriteria.add(EvaluationCriteria.builder()
                        .criteriaGroup(copiedGroup)
                        .displayOrder(sourceItem.getDisplayOrder())
                        .name(sourceItem.getName())
                        .weight(sourceItem.getWeight())
                        .build());
            }
        }
        evaluationCriteriaRepository.saveAll(copiedCriteria);
        return copy.getPublicId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void update(UUID publicId, EvaluationTemplateUpdateRequest request) {
        List<EvaluationCriteriaGroupRequest> groupRequests =
                request.getGroups() == null ? List.of() : request.getGroups();
        TemplateTreeValidator.validateTreeRequest(groupRequests);
        String name = requireText(request.getName(), ErrorCode.EVALUATION_TEMPLATE_NAME_EMPTY);

        EvaluationTemplate template = findTemplate(publicId);
        Long templateId = template.getId();
        TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                template.getFromSemester(), template.getToSemester(), LocalDate.now());
        if (!TemplateStatusRules.canEdit(status, evaluationSheetService.existsByTemplate(templateId))) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_EDITABLE);
        }
        // FE đang giữ bản cũ (người khác đã lưu sau khi FE tải trang) -> không ghi đè
        if (!Objects.equals(request.getVersion(), template.getVersion())) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT);
        }
        // Rubric đã áp dụng (Sắp áp dụng / Đang áp dụng) -> sau khi sửa vẫn phải đủ điều kiện áp dụng như lúc Áp dụng (A8).
        // Rubric Nháp được lưu dở dang, chỉ kiểm tra khi bấm Áp dụng.
        if (TemplateStatusRules.isApplied(status)
                && TemplateTreeValidator.requestBlockedReason(groupRequests).isPresent()) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY);
        }

        Map<UUID, EvaluationCriteriaGroup> existingGroups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(templateId).stream()
                .collect(Collectors.toMap(EvaluationCriteriaGroup::getPublicId, Function.identity(),
                        (first, second) -> first, LinkedHashMap::new));
        Map<UUID, EvaluationCriteria> existingCriteria = evaluationCriteriaRepository
                .findByTemplateId(templateId).stream()
                .collect(Collectors.toMap(EvaluationCriteria::getPublicId, Function.identity(),
                        (first, second) -> first, LinkedHashMap::new));

        // publicId gửi lên phải là nhóm / tiêu chí của chính rubric này
        Set<UUID> keptCriteriaIds = new HashSet<>();
        for (EvaluationCriteriaGroupRequest groupRequest : groupRequests) {
            if (groupRequest.getPublicId() != null && !existingGroups.containsKey(groupRequest.getPublicId())) {
                throw new AppException(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
            }
            for (EvaluationCriteriaRequest criteriaRequest : criteriaOf(groupRequest)) {
                if (criteriaRequest.getPublicId() == null) {
                    continue;
                }
                if (!existingCriteria.containsKey(criteriaRequest.getPublicId())) {
                    throw new AppException(ErrorCode.EVALUATION_TREE_ITEM_INVALID);
                }
                keptCriteriaIds.add(criteriaRequest.getPublicId());
            }
        }
        Set<UUID> keptGroupIds = groupRequests.stream()
                .map(EvaluationCriteriaGroupRequest::getPublicId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // B1: xóa tiêu chí không còn trong request (rubric sửa được thì chưa có phiếu chấm nào trỏ tới)
        List<EvaluationCriteria> removedCriteria = existingCriteria.values().stream()
                .filter(criteria -> !keptCriteriaIds.contains(criteria.getPublicId()))
                .toList();
        if (!removedCriteria.isEmpty()) {
            evaluationCriteriaRepository.deleteAllInBatch(removedCriteria);
        }

        // B2: đổi display_order của mọi bản ghi còn lại sang số âm tạm thời rồi flush,
        // để khi đánh lại 1, 2, 3... không vướng unique (template_id, display_order) / (criteria_group_id, display_order)
        int tempOrder = 0;
        for (EvaluationCriteriaGroup group : existingGroups.values()) {
            group.setDisplayOrder(--tempOrder);
        }
        tempOrder = 0;
        for (EvaluationCriteria criteria : existingCriteria.values()) {
            if (keptCriteriaIds.contains(criteria.getPublicId())) {
                criteria.setDisplayOrder(--tempOrder);
            }
        }
        flushOrConflict();

        // B3: dựng lại cây theo đúng thứ tự trong request
        List<EvaluationCriteria> criteriaToSave = new ArrayList<>();
        for (int i = 0; i < groupRequests.size(); i++) {
            EvaluationCriteriaGroupRequest groupRequest = groupRequests.get(i);
            EvaluationCriteriaGroup group = groupRequest.getPublicId() == null
                    ? EvaluationCriteriaGroup.builder().template(template).build()
                    : existingGroups.get(groupRequest.getPublicId());
            group.setDisplayOrder(i + 1);
            group.setName(requireText(groupRequest.getName(), ErrorCode.EVALUATION_GROUP_NAME_EMPTY));
            group = evaluationCriteriaGroupRepository.save(group);

            List<EvaluationCriteriaRequest> criteriaRequests = criteriaOf(groupRequest);
            for (int j = 0; j < criteriaRequests.size(); j++) {
                EvaluationCriteriaRequest criteriaRequest = criteriaRequests.get(j);
                EvaluationCriteria criteria = criteriaRequest.getPublicId() == null
                        ? EvaluationCriteria.builder().build()
                        : existingCriteria.get(criteriaRequest.getPublicId());
                // Tiêu chí được phép chuyển sang nhóm khác trong cùng rubric
                criteria.setCriteriaGroup(group);
                criteria.setDisplayOrder(j + 1);
                criteria.setName(requireText(criteriaRequest.getName(), ErrorCode.EVALUATION_CRITERIA_NAME_EMPTY));
                criteria.setWeight(criteriaRequest.getWeight());
                criteriaToSave.add(criteria);
            }
        }
        evaluationCriteriaRepository.saveAll(criteriaToSave);

        // Cập nhật rubric: gán updatedAt để bản ghi chắc chắn thay đổi -> version tăng kể cả khi chỉ sửa cây
        template.setName(name);
        template.setUpdatedBy(authenticationService.getAccountInfo());
        template.setUpdatedAt(LocalDateTime.now());
        flushOrConflict();

        // B4: xóa nhóm không còn trong request (sau khi tiêu chí giữ lại đã chuyển sang nhóm khác)
        List<EvaluationCriteriaGroup> removedGroups = existingGroups.values().stream()
                .filter(group -> !keptGroupIds.contains(group.getPublicId()))
                .toList();
        if (!removedGroups.isEmpty()) {
            evaluationCriteriaGroupRepository.deleteAllInBatch(removedGroups);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void delete(UUID publicId) {
        EvaluationTemplate template = findTemplate(publicId);
        Long templateId = template.getId();
        TemplateDisplayStatus status = TemplateStatusRules.resolveStatus(
                template.getFromSemester(), template.getToSemester(), LocalDate.now());
        if (!TemplateStatusRules.canDelete(status)) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT);
        }
        // Nháp bình thường không có học kỳ / phiếu trỏ tới, vẫn kiểm tra lại cho chắc
        boolean usedBySemester = countSemesters(List.of(templateId)).getOrDefault(templateId, 0L) > 0;
        if (usedBySemester || evaluationSheetService.existsByTemplate(templateId)) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_IN_USE);
        }

        // Xóa theo thứ tự con -> cha: tiêu chí, nhóm, rubric
        evaluationCriteriaRepository.deleteByTemplateId(templateId);
        evaluationCriteriaGroupRepository.deleteByTemplateId(templateId);
        evaluationTemplateRepository.delete(template);
    }

    // ===================== Vòng đời rubric (A7 - A10) =====================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public EvaluationTemplateApplyPreviewResponse previewApply(UUID publicId, UUID fromSemesterId, UUID toSemesterId) {
        EvaluationTemplate template = findTemplate(publicId);
        // Nháp -> xem trước Áp dụng; Sắp áp dụng / Đang áp dụng -> xem trước Sửa kỳ áp dụng
        TemplateDisplayStatus status = statusOf(template);
        if (status != TemplateDisplayStatus.DRAFT && !TemplateStatusRules.isApplied(status)) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS);
        }
        if (status == TemplateDisplayStatus.DRAFT) {
            requireReadyToApply(template);
        }
        Semester fromSemester = requireFromSemester(fromSemesterId);
        Semester toSemester = findSemester(toSemesterId);

        // Không khóa: chỉ để hiển thị, khi lưu sẽ kiểm tra lại trong transaction có khóa
        RangeChange change = planRangeChange(template, fromSemester, toSemester);
        return EvaluationTemplateApplyPreviewResponse.builder()
                .fromSemester(evaluationTemplateMapping.toSemesterResponse(fromSemester))
                .toSemester(evaluationTemplateMapping.toSemesterResponse(toSemester))
                .assignedSemesters(evaluationTemplateMapping.toListSemesterResponse(change.assigned()))
                .releasedSemesters(evaluationTemplateMapping.toListSemesterResponse(change.released()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public EvaluationTemplateApplyPreviewResponse previewCancelApply(UUID publicId) {
        EvaluationTemplate template = findTemplate(publicId);
        validateCancelApply(template);
        return EvaluationTemplateApplyPreviewResponse.builder()
                .releasedSemesters(evaluationTemplateMapping.toListSemesterResponse(
                        semestersInRange(template.getFromSemester(), template.getToSemester())))
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void apply(UUID publicId, EvaluationTemplateSemesterRangeRequest request) {
        EvaluationTemplate template = findTemplate(publicId);
        if (statusOf(template) != TemplateDisplayStatus.DRAFT) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_DRAFT);
        }
        requireReadyToApply(template);
        Semester fromSemester = requireFromSemester(request.getFromSemesterId());
        Semester toSemester = findSemester(request.getToSemesterId());

        // Khóa mọi rubric cùng loại (kể cả Nháp, nên tập khóa không rỗng) rồi mới kiểm tra trùng kỳ (R3),
        // để 2 thao tác đồng thời không cùng lọt qua. Cùng rubric bị áp dụng 2 lần thì @Version chặn ở flushOrConflict.
        evaluationTemplateRepository.lockAllByType(template.getType());
        RangeChange change = planRangeChange(template, fromSemester, toSemester);

        template.setFromSemester(fromSemester);
        template.setToSemester(toSemester);
        template.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        // Các kỳ thuộc khoảng đang null (không trùng kỳ với rubric khác) -> gán rubric này
        semesterServiceProvider.getObject().syncEvaluationTemplate(
                template.getType(), template, idsOf(change.inRange()), List.of());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void changeSemesterRange(UUID publicId, EvaluationTemplateSemesterRangeRequest request) {
        EvaluationTemplate template = findTemplate(publicId);
        if (!TemplateStatusRules.isApplied(statusOf(template))) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS);
        }
        Semester fromSemester = requireFromSemester(request.getFromSemesterId());
        Semester toSemester = findSemester(request.getToSemesterId());

        evaluationTemplateRepository.lockAllByType(template.getType());
        RangeChange change = planRangeChange(template, fromSemester, toSemester);

        template.setFromSemester(fromSemester);
        template.setToSemester(toSemester);
        template.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        // Kỳ mới vào khoảng -> rubric này; kỳ rời khỏi khoảng -> null
        semesterServiceProvider.getObject().syncEvaluationTemplate(
                template.getType(), template, idsOf(change.inRange()), idsOf(change.released()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void cancelApply(UUID publicId) {
        EvaluationTemplate template = findTemplate(publicId);
        if (!TemplateStatusRules.isApplied(statusOf(template))) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS);
        }
        evaluationTemplateRepository.lockAllByType(template.getType());
        validateCancelApply(template);
        List<Semester> released = semestersInRange(template.getFromSemester(), template.getToSemester());

        template.setFromSemester(null);
        template.setToSemester(null);
        template.setUpdatedBy(authenticationService.getAccountInfo());
        flushOrConflict();

        // Các kỳ đang trỏ tới rubric này về null, không tự gán rubric khác
        semesterServiceProvider.getObject().syncEvaluationTemplate(
                template.getType(), template, List.of(), idsOf(released));
    }

    // ===================== Dùng nội bộ cho feature khác =====================

    @Override
    @Transactional(readOnly = true)
    public Optional<EvaluationTemplate> findEffectiveTemplate(EvaluationType type, Semester semester) {
        if (type == null || semester == null || semester.getStartDate() == null) {
            return Optional.empty();
        }
        return evaluationTemplateRepository.findCoveringSemesterStart(type, semester.getStartDate());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasSheets(Long semesterId, EvaluationType type) {
        if (semesterId == null || type == null) {
            return false;
        }
        return evaluationSheetService.existsBySemesterAndType(semesterId, type);
    }

    @Override
    public TemplateDisplayStatus resolveDisplayStatus(EvaluationTemplate template) {
        return template == null ? null : statusOf(template);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvaluationCriteria> getCriteriaOfTemplate(Long templateId) {
        if (templateId == null) {
            return List.of();
        }
        return evaluationCriteriaRepository.findByTemplateId(templateId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Integer> countCriteriaByTemplateIds(Collection<Long> templateIds) {
        if (templateIds == null || templateIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Integer> result = new HashMap<>();
        for (EvaluationCriteria criteria : evaluationCriteriaRepository.findByTemplateIds(templateIds)) {
            result.merge(criteria.getCriteriaGroup().getTemplate().getId(), 1, Integer::sum);
        }
        return result;
    }

    // ===================== Hàm phụ =====================

    private TemplateDisplayStatus statusOf(EvaluationTemplate template) {
        return TemplateStatusRules.resolveStatus(template.getFromSemester(), template.getToSemester(), LocalDate.now());
    }

    /**
     * Kết quả kiểm tra một khoảng kỳ mới [from, to] của rubric:
     * - inRange : mọi học kỳ thuộc khoảng mới (sẽ trỏ tới rubric này)
     * - assigned: học kỳ mới vào khoảng (trước đó không thuộc khoảng cũ)
     * - released: học kỳ thuộc khoảng cũ nhưng rời khỏi khoảng mới (sẽ không còn rubric)
     * Mỗi danh sách sắp theo start_date tăng dần.
     */
    private record RangeChange(List<Semester> inRange, List<Semester> assigned, List<Semester> released) {
    }

    /**
     * Kiểm tra khoảng kỳ mới [fromSemester, toSemester] của rubric (Áp dụng hoặc Sửa kỳ áp dụng) theo R1–R3, R5
     * và tính các học kỳ bị ảnh hưởng. Khi lưu phải gọi sau lockAllByType trong cùng transaction.
     */
    private RangeChange planRangeChange(EvaluationTemplate template, Semester fromSemester, Semester toSemester) {
        EvaluationType type = template.getType();
        Semester oldFrom = template.getFromSemester();
        Semester oldTo = template.getToSemester();
        boolean fromChanged = oldFrom == null || !oldFrom.getId().equals(fromSemester.getId());
        // Nháp chưa thể có phiếu chấm
        boolean hasSheets = oldFrom != null && evaluationSheetService.existsByTemplate(template.getId());

        // "Từ kỳ" chỉ đổi được khi rubric chưa có phiếu chấm
        if (fromChanged && hasSheets) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS);
        }
        // R1 chỉ xét khi chọn "Từ kỳ" mới: rubric Đang áp dụng giữ nguyên "Từ kỳ" đã kết thúc vẫn được sửa "Đến kỳ"
        if (fromChanged && !SemesterRangeRules.isValidFromSemester(fromSemester, LocalDate.now())) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_FROM_SEMESTER_ENDED);
        }
        // R2
        if (!SemesterRangeRules.isValidOrder(fromSemester, toSemester)) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_SEMESTER_RANGE_INVALID);
        }
        // R3: không giao nhau với rubric khác cùng loại đã áp dụng (kể cả Hết áp dụng); không tự cắt rubric kia
        List<EvaluationTemplate> overlapping = evaluationTemplateRepository.findOverlapping(type, template.getId(),
                fromSemester.getStartDate(), toSemester == null ? null : toSemester.getStartDate());
        if (!overlapping.isEmpty()) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_SEMESTER_OVERLAP, overlapMessage(overlapping.get(0)));
        }

        // Lấy học kỳ một lần từ start_date sớm hơn giữa "Từ kỳ" cũ và mới, rồi chia theo khoảng cũ / mới
        LocalDate loadFrom = oldFrom == null || fromSemester.getStartDate().isBefore(oldFrom.getStartDate())
                ? fromSemester.getStartDate()
                : oldFrom.getStartDate();
        List<Semester> candidates = semestersStartingFrom(loadFrom);
        List<Semester> oldRange = oldFrom == null
                ? List.of()
                : candidates.stream().filter(s -> SemesterRangeRules.contains(oldFrom, oldTo, s)).toList();
        List<Semester> newRange = candidates.stream()
                .filter(s -> SemesterRangeRules.contains(fromSemester, toSemester, s))
                .toList();

        // R5: kỳ đã có phiếu dùng rubric này (thuộc khoảng cũ) không được rời khoảng
        if (hasSheets) {
            List<Semester> withSheets = oldRange.stream()
                    .filter(s -> evaluationSheetService.existsBySemesterAndType(s.getId(), type))
                    .toList();
            List<Semester> excluded = SemesterRangeRules.findExcludedSemesters(withSheets, fromSemester, toSemester);
            if (!excluded.isEmpty()) {
                throw new AppException(ErrorCode.EVALUATION_TEMPLATE_SEMESTER_HAS_SHEETS_EXCLUDED,
                        ErrorCode.EVALUATION_TEMPLATE_SEMESTER_HAS_SHEETS_EXCLUDED.getMessage() + ": "
                                + semesterNames(excluded));
            }
        }

        Set<Long> oldIds = new HashSet<>(idsOf(oldRange));
        Set<Long> newIds = new HashSet<>(idsOf(newRange));
        List<Semester> assigned = newRange.stream().filter(s -> !oldIds.contains(s.getId())).toList();
        List<Semester> released = oldRange.stream().filter(s -> !newIds.contains(s.getId())).toList();
        return new RangeChange(newRange, assigned, released);
    }

    // Rubric Nháp chỉ áp dụng được khi đủ 100% và nhóm nào cũng có tiêu chí
    private void requireReadyToApply(EvaluationTemplate template) {
        Map<Long, List<EvaluationCriteria>> criteriaByGroupId = groupCriteria(
                evaluationCriteriaRepository.findByTemplateId(template.getId()));
        List<EvaluationCriteriaGroup> groups = evaluationCriteriaGroupRepository
                .findByTemplateIdOrderByDisplayOrderAsc(template.getId());
        if (TemplateTreeValidator.applyBlockedReason(groups, criteriaByGroupId).isPresent()) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_READY_TO_APPLY);
        }
    }

    // Hủy áp dụng: chỉ rubric chưa có phiếu chấm
    private void validateCancelApply(EvaluationTemplate template) {
        if (!TemplateStatusRules.isApplied(statusOf(template))) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_APPLIED_STATUS);
        }
        if (evaluationSheetService.existsByTemplate(template.getId())) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_HAS_SHEETS);
        }
    }

    // Học kỳ thuộc khoảng [fromSemester, toSemester], sắp theo start_date tăng dần
    private List<Semester> semestersInRange(Semester fromSemester, Semester toSemester) {
        if (fromSemester == null) {
            return List.of();
        }
        return semestersStartingFrom(fromSemester.getStartDate()).stream()
                .filter(s -> SemesterRangeRules.contains(fromSemester, toSemester, s))
                .toList();
    }

    private List<Semester> semestersStartingFrom(LocalDate fromDate) {
        return semesterServiceProvider.getObject().findSemesterEntitiesStartingFrom(fromDate).stream()
                .sorted(Comparator.comparing(Semester::getStartDate).thenComparing(Semester::getId))
                .toList();
    }

    private Semester requireFromSemester(UUID fromSemesterId) {
        if (fromSemesterId == null) {
            throw new AppException(ErrorCode.EVALUATION_FROM_SEMESTER_NULL);
        }
        return semesterServiceProvider.getObject().getSemesterEntity(fromSemesterId);
    }

    // "Đến kỳ" không bắt buộc: null = chưa xác định kỳ kết thúc
    private Semester findSemester(UUID semesterId) {
        return semesterId == null ? null : semesterServiceProvider.getObject().getSemesterEntity(semesterId);
    }

    private List<Long> idsOf(List<Semester> semesters) {
        return semesters.stream().map(Semester::getId).toList();
    }

    private String semesterNames(List<Semester> semesters) {
        return semesters.stream().map(Semester::getName).collect(Collectors.joining(", "));
    }

    // Lỗi trùng kỳ nêu tên rubric bị trùng và khoảng kỳ của nó
    private String overlapMessage(EvaluationTemplate other) {
        String toName = other.getToSemester() == null ? "chưa xác định" : other.getToSemester().getName();
        return "Khoảng học kỳ bị trùng với rubric \"" + other.getName() + "\" (" + other.getFromSemester().getName()
                + " → " + toName + "). Hãy sửa \"Đến kỳ\" của rubric đó trước";
    }


    private EvaluationTemplate findTemplate(UUID publicId) {
        return evaluationTemplateRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.EVALUATION_TEMPLATE_NOT_FOUND));
    }

    // Chuẩn hóa chuỗi (xóa ký tự ẩn, gộp khoảng trắng); rỗng sau chuẩn hóa thì ném lỗi tương ứng
    private String requireText(String value, ErrorCode emptyError) {
        String normalized = TextNormalizer.normalize(value);
        if (normalized.isEmpty()) {
            throw new AppException(emptyError);
        }
        return normalized;
    }

    private List<EvaluationCriteriaRequest> criteriaOf(EvaluationCriteriaGroupRequest groupRequest) {
        return groupRequest.getCriteria() == null ? List.of() : groupRequest.getCriteria();
    }

    // Tên bản sao "<tên gốc> (bản sao)", cắt bớt tên gốc để không vượt 255 ký tự của cột name
    private String cloneName(String sourceName) {
        String base = sourceName == null ? "" : sourceName;
        int maxBaseLength = TEMPLATE_NAME_MAX_LENGTH - CLONE_NAME_SUFFIX.length();
        if (base.length() > maxBaseLength) {
            base = base.substring(0, maxBaseLength).trim();
        }
        return base + CLONE_NAME_SUFFIX;
    }

    // Flush ngay để lỗi optimistic lock (người khác lưu cùng lúc) trả 409 thay vì 500 lúc commit
    private void flushOrConflict() {
        try {
            evaluationTemplateRepository.flush();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new AppException(ErrorCode.EVALUATION_TEMPLATE_VERSION_CONFLICT);
        }
    }

    // Gom tiêu chí theo id nhóm, giữ thứ tự truy vấn (nhóm rồi tiêu chí)
    private Map<Long, List<EvaluationCriteria>> groupCriteria(List<EvaluationCriteria> criteria) {
        return criteria.stream().collect(Collectors.groupingBy(
                c -> c.getCriteriaGroup().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    private List<EvaluationCriteria> criteriaOfGroups(List<EvaluationCriteriaGroup> groups,
                                                      Map<Long, List<EvaluationCriteria>> criteriaByGroupId) {
        List<EvaluationCriteria> result = new ArrayList<>();
        for (EvaluationCriteriaGroup group : groups) {
            result.addAll(criteriaByGroupId.getOrDefault(group.getId(), List.of()));
        }
        return result;
    }

    private Map<Long, Long> countSemesters(Collection<Long> templateIds) {
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : evaluationTemplateRepository.countSemestersByTemplateIds(templateIds)) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }

    private List<EvaluationCriteriaGroupResponse> toGroupResponses(List<EvaluationCriteriaGroup> groups,
                                                                   Map<Long, List<EvaluationCriteria>> criteriaByGroupId) {
        List<EvaluationCriteriaGroupResponse> result = new ArrayList<>();
        for (EvaluationCriteriaGroup group : groups) {
            List<EvaluationCriteria> criteria = criteriaByGroupId.getOrDefault(group.getId(), List.of());
            BigDecimal totalWeight = TemplateTreeValidator.sumCriteriaWeights(criteria);

            EvaluationCriteriaGroupResponse response = evaluationTemplateMapping.toGroupResponse(group);
            response.setTotalWeight(totalWeight);
            response.setMaxScore(TemplateTreeValidator.maxScore(totalWeight));
            response.setCriteria(evaluationTemplateMapping.toListCriteriaResponse(criteria));
            result.add(response);
        }
        return result;
    }

    // Họ tên đầy đủ "Họ Tên"; null khi chưa có người tạo / sửa
    private String fullName(Account account) {
        if (account == null) {
            return null;
        }
        String name = Stream.of(account.getFirstName(), account.getLastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(" "));
        return name.isEmpty() ? null : name;
    }
}
