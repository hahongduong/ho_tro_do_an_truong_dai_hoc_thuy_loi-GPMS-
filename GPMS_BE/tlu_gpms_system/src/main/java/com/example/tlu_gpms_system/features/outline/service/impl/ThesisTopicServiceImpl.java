
package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ThesisTopicServiceImpl implements ThesisTopicService {

    private final ThesisTopicRepository thesisTopicRepository;
    private final ThesisOutlineRepository thesisOutlineRepository;

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<ThesisTopic>> getTopicsByStudentIds(Collection<Long> studentIds) {
        if (studentIds == null || studentIds.isEmpty()) {
            return Map.of();
        }

        return thesisTopicRepository.findAllByStudentIdIn(studentIds).stream()
                .collect(Collectors.groupingBy(topic -> topic.getStudent().getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAll(Collection<ThesisTopic> topics) {
        if (topics != null && !topics.isEmpty()) {
            thesisTopicRepository.saveAll(topics);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasAdvisorRegistration(Long studentId, Long semesterId) {
        return thesisTopicRepository.existsAdvisorRegistration(studentId, semesterId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(ThesisTopic topic) {
        thesisTopicRepository.delete(topic);
    }

    // Lấy danh sách đề tài trong học kỳ kèm thông tin chi tiết
    @Override
    @Transactional(readOnly = true)
    public List<ThesisTopic> getTopicsInSemesterWithDetails(Long semesterId) {
        return thesisTopicRepository.findAllWithDetailsBySemesterId(semesterId);
    }

    // Tìm đề tài theo học kỳ và sinh viên (phiên bản GitHub)
    @Override
    @Transactional(readOnly = true)
    public Optional<ThesisTopic> getTopicBySemesterAndStudent(Long semesterId, Long studentId) {
        return thesisTopicRepository.findBySemesterIdAndStudentId(semesterId, studentId);
    }

    // Lấy danh sách đề tài theo học kỳ và danh sách sinh viên
    @Override
    @Transactional(readOnly = true)
    public List<ThesisTopic> getTopicsBySemesterAndStudentIds(Long semesterId, Collection<Long> studentIds) {
        if (studentIds == null || studentIds.isEmpty()) {
            return List.of();
        }

        return thesisTopicRepository.findAllBySemesterIdAndStudentIdIn(semesterId, studentIds);
    }

    // Lưu một đề tài
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(ThesisTopic topic) {
        thesisTopicRepository.save(topic);
    }

    // Tìm đề tài theo sinh viên và học kỳ (phiên bản local)
    @Override
    @Transactional(readOnly = true)
    public Optional<ThesisTopic> getTopicByStudentIdAndSemesterId(Long studentId, Long semesterId) {
        return thesisTopicRepository.findByStudentIdAndSemesterId(studentId, semesterId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ThesisTopic> getTopicByPublicId(UUID publicId) {
        return thesisTopicRepository.findByPublicId(publicId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ThesisTopic> getTopicByStudentAccountIdAndSemesterId(Long accountId, Long semesterId) {
        return thesisTopicRepository.findByStudentAccountIdAndSemesterId(accountId, semesterId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ThesisTopic> getStage3TopicsForReportScan(Long semesterId) {
        return thesisTopicRepository.findStage3TopicsForReportScan(semesterId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ThesisTopic> getTopicsForSupervisorInSemester(Long teacherId, UUID semesterPublicId) {
        return thesisTopicRepository.findForSupervisorInSemester(teacherId, semesterPublicId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasTopicsWithTeacher(Long teacherId) {
        if (teacherId == null) return false;
        return thesisTopicRepository.existsByTeacherId(teacherId)
                || thesisOutlineRepository.existsByReviewerId(teacherId);
    }

    @Override
    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<ThesisTopic> getEligibleTopicsForDefense(
            Long semesterId, Long majorId, boolean assigned, org.springframework.data.domain.Pageable pageable) {
        return thesisTopicRepository.findEligibleTopicsForDefense(semesterId, majorId, assigned, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public long countWaitingTopicsForDefense(Long semesterId, Long majorId) {
        return thesisTopicRepository.countWaitingTopicsForDefense(semesterId, majorId);
    }
}
