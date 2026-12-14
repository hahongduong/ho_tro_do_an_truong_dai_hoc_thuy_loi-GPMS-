package com.example.tlu_gpms_system.features.defense.service.impl;

import java.util.stream.Stream;
import java.util.TreeSet;
import java.util.SortedSet;
import java.util.Set;
import java.util.Collection;
import com.example.tlu_gpms_system.features.defense.repository.DefenseAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseCouncilRepository;
import com.example.tlu_gpms_system.features.defense.repository.DefenseSessionRepository;
import com.example.tlu_gpms_system.features.defense.repository.ExaminerAssignmentRepository;
import com.example.tlu_gpms_system.features.defense.service.DefenseLockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Mọi method dùng propagation = MANDATORY: khóa chỉ có tác dụng khi giữ tới hết transaction của nơi gọi.
 * Các truy vấn tra id chỉ SELECT cột id để không nạp entity vào persistence context trước khi khóa.
 */
@Service
@RequiredArgsConstructor
public class DefenseLockServiceImpl implements DefenseLockService {

    private final DefenseCouncilRepository councilRepository;
    private final DefenseAssignmentRepository assignmentRepository;
    private final DefenseSessionRepository sessionRepository;
    private final ExaminerAssignmentRepository examinerAssignmentRepository;

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockCouncil(UUID councilPublicId) {
        councilRepository.findIdByPublicId(councilPublicId).ifPresent(this::lockCouncilById);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockCouncilWithAssignments(UUID councilPublicId) {
        councilRepository.findIdByPublicId(councilPublicId).ifPresent(this::lockCouncilAndAllAssignments);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockCouncilWithAssignmentsBySession(UUID sessionPublicId) {
        sessionRepository.findCouncilIdByPublicId(sessionPublicId).ifPresent(this::lockCouncilAndAllAssignments);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockSemesterForMajorReschedule(Long semesterId, Long majorId) {
        lockCouncilsOfSemester(semesterId);
        lockAssignments(councilRepository.findIdsBySemesterIdAndMajorId(semesterId, majorId).stream()
                .flatMap(councilId -> assignmentRepository.findIdsByCouncilId(councilId).stream()));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockSemesterForCouncilUpdate(UUID councilPublicId) {
        councilRepository.findSemesterIdByPublicId(councilPublicId).ifPresent(semesterId -> {
            lockCouncilsOfSemester(semesterId);
            councilRepository.findIdByPublicId(councilPublicId)
                    .ifPresent(councilId -> lockAssignments(assignmentRepository.findIdsByCouncilId(councilId).stream()));
        });
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockSemesterForSlot(UUID defenseAssignmentPublicId) {
        assignmentRepository.findSemesterIdByPublicId(defenseAssignmentPublicId).ifPresent(semesterId -> {
            lockCouncilsOfSemester(semesterId);
            lockAssignmentById(assignmentRepository.findIdByPublicId(defenseAssignmentPublicId));
        });
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Set<Long> lockForTransfer(UUID targetCouncilPublicId, Collection<UUID> defenseAssignmentPublicIds) {
        SortedSet<Long> councilIds = new TreeSet<>();
        councilRepository.findIdByPublicId(targetCouncilPublicId).ifPresent(councilIds::add);
        defenseAssignmentPublicIds.forEach(publicId ->
                assignmentRepository.findCouncilIdByPublicId(publicId).ifPresent(councilIds::add));
        councilIds.forEach(this::lockCouncilById);
        lockAssignments(defenseAssignmentPublicIds.stream()
                .flatMap(publicId -> assignmentRepository.findIdByPublicId(publicId).stream()));
        return councilIds;
    }

    private void lockCouncilsOfSemester(Long semesterId) {
        councilRepository.findIdsBySemesterId(semesterId).forEach(this::lockCouncilById);
    }

    // Luôn khóa theo id tăng dần để 2 thao tác khóa nhiều sinh viên không chờ vòng nhau
    private void lockAssignments(Stream<Long> ids) {
        ids.sorted().distinct().forEach(assignmentRepository::findByIdForUpdate);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockCouncilAndAssignment(UUID defenseAssignmentPublicId) {
        assignmentRepository.findCouncilIdByPublicId(defenseAssignmentPublicId).ifPresent(councilId -> {
            lockCouncilById(councilId);
            lockAssignmentById(assignmentRepository.findIdByPublicId(defenseAssignmentPublicId));
        });
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockAssignment(UUID defenseAssignmentPublicId) {
        lockAssignmentById(assignmentRepository.findIdByPublicId(defenseAssignmentPublicId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockAssignmentByExaminerAssignment(UUID examinerAssignmentPublicId) {
        lockAssignmentById(examinerAssignmentRepository.findDefenseAssignmentIdByPublicId(examinerAssignmentPublicId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockAssignmentByTopic(UUID thesisTopicPublicId) {
        lockAssignmentById(assignmentRepository.findIdByThesisTopicPublicId(thesisTopicPublicId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockAssignmentByEvaluationSheet(UUID evaluationSheetPublicId) {
        lockAssignmentById(assignmentRepository.findIdByEvaluationSheetPublicId(evaluationSheetPublicId));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void lockExaminerSchedule(UUID examinerAssignmentPublicId) {
        lockAssignments(examinerAssignmentRepository.findAssignmentIdsOfSameExaminer(examinerAssignmentPublicId).stream());
    }

    private void lockCouncilById(Long councilId) {
        councilRepository.findByIdForUpdate(councilId);
    }

    // Hội đồng trước, rồi từng sinh viên theo id tăng dần
    private void lockCouncilAndAllAssignments(Long councilId) {
        lockCouncilById(councilId);
        assignmentRepository.findIdsByCouncilId(councilId)
                .forEach(assignmentRepository::findByIdForUpdate);
    }

    private void lockAssignmentById(Optional<Long> assignmentId) {
        assignmentId.ifPresent(assignmentRepository::findByIdForUpdate);
    }
}
