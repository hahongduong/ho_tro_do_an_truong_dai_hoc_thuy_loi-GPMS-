package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.repository.ThesisOutlineRepository;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class ThesisTopicServiceImplTest {

    @Mock
    ThesisTopicRepository thesisTopicRepository;

    @Mock
    ThesisOutlineRepository thesisOutlineRepository;

    @InjectMocks
    ThesisTopicServiceImpl thesisTopicService;

    // Hàm tạo nhanh đối tượng sinh viên mẫu
    private Student buildStudent(Long id, String studentCode) {
        return Student.builder()
                .id(id)
                .studentCode(studentCode)
                .batch("K64")
                .className("64KTPM1")
                .build();
    }

    // Hàm tạo nhanh đối tượng đề tài mẫu
    private ThesisTopic buildTopic(Long id, UUID publicId, String name, Student student, ThesisStage stage, TopicStatus status) {
        return ThesisTopic.builder()
                .id(id)
                .publicId(publicId)
                .name(name)
                .student(student)
                .currentStage(stage)
                .status(status)
                .build();
    }

    // ===== getTopicsByStudentIds =====

    // getTopicsByStudentIds(Collection<Long> studentIds)
    @Test
    @UnitTestCase(id = "UTC001", method = "getTopicsByStudentIds", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has 2 thesis topics across 2 semesters, student Nguyễn Thị Mai has 1 thesis topic, and student Trần Văn Nam has no thesis topic",
            input = "studentIds = [student Lê Trung Đức, student Nguyễn Thị Mai, student Trần Văn Nam]",
            returns = "The grouped result contains 2 students: Lê Trung Đức with 2 thesis topics and Nguyễn Thị Mai with 1 thesis topic; Trần Văn Nam is not included")
    void UTC001_getTopicsByStudentIds_multipleStudentsWithAndWithoutTopics_returnGroupedTopics() {
        Student duc = buildStudent(1L, "2251172001");
        Student mai = buildStudent(2L, "2251172002");
        ThesisTopic ducTopic1 = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", duc, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic ducTopic2 = buildTopic(11L, UUID.randomUUID(), "Ứng dụng hỗ trợ học tập", duc, ThesisStage.STAGE_1_REGISTERING_ADVISOR, TopicStatus.CANCELLED);
        ThesisTopic maiTopic = buildTopic(12L, UUID.randomUUID(), "Hệ thống quản lý thư viện", mai, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        List<Long> studentIds = List.of(1L, 2L, 3L);

        given(thesisTopicRepository.findAllByStudentIdIn(eq(studentIds)))
                .willReturn(List.of(ducTopic1, ducTopic2, maiTopic));

        Map<Long, List<ThesisTopic>> result = thesisTopicService.getTopicsByStudentIds(studentIds);

        assertThat(result).containsOnlyKeys(1L, 2L);
        assertThat(result.get(1L)).containsExactly(ducTopic1, ducTopic2);
        assertThat(result.get(2L)).containsExactly(maiTopic);
        assertThat(result).doesNotContainKey(3L);
        verify(thesisTopicRepository).findAllByStudentIdIn(eq(studentIds));
    }

    // getTopicsByStudentIds(Collection<Long> studentIds)
    @Test
    @UnitTestCase(id = "UTC002", method = "getTopicsByStudentIds", type = Type.BOUNDARY,
            precondition = "Student Trần Văn Nam has no thesis topic in any semester",
            input = "studentIds = [student Trần Văn Nam]",
            returns = "The grouped result is empty")
    void UTC002_getTopicsByStudentIds_noMatchingTopics_returnEmptyMap() {
        List<Long> studentIds = List.of(3L);
        given(thesisTopicRepository.findAllByStudentIdIn(eq(studentIds))).willReturn(List.of());

        Map<Long, List<ThesisTopic>> result = thesisTopicService.getTopicsByStudentIds(studentIds);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findAllByStudentIdIn(eq(studentIds));
    }

    // getTopicsByStudentIds(Collection<Long> studentIds)
    @Test
    @UnitTestCase(id = "UTC003", method = "getTopicsByStudentIds", type = Type.BOUNDARY,
            input = "studentIds = []",
            returns = "The grouped result is empty without querying thesis topics")
    void UTC003_getTopicsByStudentIds_emptyStudentIds_returnEmptyMapWithoutQuery() {
        Map<Long, List<ThesisTopic>> result = thesisTopicService.getTopicsByStudentIds(List.of());

        assertThat(result).isEmpty();
        verifyNoInteractions(thesisTopicRepository);
    }

    // getTopicsByStudentIds(Collection<Long> studentIds)
    @Test
    @UnitTestCase(id = "UTC004", method = "getTopicsByStudentIds", type = Type.ABNORMAL,
            input = "studentIds = null",
            returns = "The grouped result is empty without querying thesis topics")
    void UTC004_getTopicsByStudentIds_nullStudentIds_returnEmptyMapWithoutQuery() {
        Map<Long, List<ThesisTopic>> result = thesisTopicService.getTopicsByStudentIds(null);

        assertThat(result).isEmpty();
        verifyNoInteractions(thesisTopicRepository);
    }

    // ===== saveAll =====

    // saveAll(Collection<ThesisTopic> topics)
    @Test
    @UnitTestCase(id = "UTC005", method = "saveAll", type = Type.NORMAL,
            precondition = "Two valid thesis topics of students Lê Trung Đức and Nguyễn Thị Mai are ready to be saved",
            input = "topics = [topic of student Lê Trung Đức, topic of student Nguyễn Thị Mai]",
            returns = "Both thesis topics are saved")
    void UTC005_saveAll_nonEmptyTopics_saveAllTopics() {
        ThesisTopic topic1 = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_1_REGISTERING_ADVISOR, TopicStatus.IN_PROGRESS);
        ThesisTopic topic2 = buildTopic(11L, UUID.randomUUID(), "Hệ thống quản lý thư viện", buildStudent(2L, "2251172002"), ThesisStage.STAGE_1_REGISTERING_ADVISOR, TopicStatus.IN_PROGRESS);
        List<ThesisTopic> topics = List.of(topic1, topic2);

        thesisTopicService.saveAll(topics);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<ThesisTopic>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(thesisTopicRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).containsExactly(topic1, topic2);
    }

    // saveAll(Collection<ThesisTopic> topics)
    @Test
    @UnitTestCase(id = "UTC006", method = "saveAll", type = Type.BOUNDARY,
            input = "topics = []",
            returns = "No thesis topic is saved")
    void UTC006_saveAll_emptyTopics_doNotSave() {
        thesisTopicService.saveAll(List.of());

        verifyNoInteractions(thesisTopicRepository);
    }

    // saveAll(Collection<ThesisTopic> topics)
    @Test
    @UnitTestCase(id = "UTC007", method = "saveAll", type = Type.ABNORMAL,
            input = "topics = null",
            returns = "No thesis topic is saved")
    void UTC007_saveAll_nullTopics_doNotSave() {
        thesisTopicService.saveAll(null);

        verifyNoInteractions(thesisTopicRepository);
    }

    // ===== hasAdvisorRegistration =====

    // hasAdvisorRegistration(Long studentId, Long semesterId)
    @Test
    @UnitTestCase(id = "UTC008", method = "hasAdvisorRegistration", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has already submitted an advisor registration in Học kỳ 1 năm học 2025-2026",
            input = "studentId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "true")
    void UTC008_hasAdvisorRegistration_registrationExists_returnTrue() {
        Long studentId = 1L;
        Long semesterId = 100L;
        given(thesisTopicRepository.existsAdvisorRegistration(eq(studentId), eq(semesterId))).willReturn(true);

        boolean result = thesisTopicService.hasAdvisorRegistration(studentId, semesterId);

        assertThat(result).isTrue();
        verify(thesisTopicRepository).existsAdvisorRegistration(eq(studentId), eq(semesterId));
    }

    // hasAdvisorRegistration(Long studentId, Long semesterId)
    @Test
    @UnitTestCase(id = "UTC009", method = "hasAdvisorRegistration", type = Type.NORMAL,
            precondition = "Student Nguyễn Thị Mai has not submitted any advisor registration in Học kỳ 1 năm học 2025-2026",
            input = "studentId = student Nguyễn Thị Mai\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "false")
    void UTC009_hasAdvisorRegistration_registrationNotExists_returnFalse() {
        Long studentId = 2L;
        Long semesterId = 100L;
        given(thesisTopicRepository.existsAdvisorRegistration(eq(studentId), eq(semesterId))).willReturn(false);

        boolean result = thesisTopicService.hasAdvisorRegistration(studentId, semesterId);

        assertThat(result).isFalse();
        verify(thesisTopicRepository).existsAdvisorRegistration(eq(studentId), eq(semesterId));
    }

    // ===== delete =====

    // delete(ThesisTopic topic)
    @Test
    @UnitTestCase(id = "UTC010", method = "delete", type = Type.NORMAL,
            precondition = "Thesis topic of student Lê Trung Đức exists in Học kỳ 1 năm học 2025-2026",
            input = "topic = thesis topic of student Lê Trung Đức",
            returns = "The thesis topic of student Lê Trung Đức is deleted")
    void UTC010_delete_validTopic_deleteTopic() {
        ThesisTopic topic = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_1_REGISTERING_ADVISOR, TopicStatus.IN_PROGRESS);

        thesisTopicService.delete(topic);

        verify(thesisTopicRepository).delete(eq(topic));
    }

    // ===== getTopicsInSemesterWithDetails =====

    // getTopicsInSemesterWithDetails(Long semesterId)
    @Test
    @UnitTestCase(id = "UTC011", method = "getTopicsInSemesterWithDetails", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has 2 thesis topics of students Lê Trung Đức and Nguyễn Thị Mai",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned list contains 2 thesis topics with details for Học kỳ 1 năm học 2025-2026")
    void UTC011_getTopicsInSemesterWithDetails_topicsExist_returnTopicList() {
        Long semesterId = 100L;
        ThesisTopic topic1 = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic topic2 = buildTopic(11L, UUID.randomUUID(), "Hệ thống quản lý thư viện", buildStudent(2L, "2251172002"), ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        given(thesisTopicRepository.findAllWithDetailsBySemesterId(eq(semesterId))).willReturn(List.of(topic1, topic2));

        List<ThesisTopic> result = thesisTopicService.getTopicsInSemesterWithDetails(semesterId);

        assertThat(result).containsExactly(topic1, topic2);
        verify(thesisTopicRepository).findAllWithDetailsBySemesterId(eq(semesterId));
    }

    // getTopicsInSemesterWithDetails(Long semesterId)
    @Test
    @UnitTestCase(id = "UTC012", method = "getTopicsInSemesterWithDetails", type = Type.BOUNDARY,
            precondition = "Học kỳ 2 năm học 2025-2026 has no thesis topics",
            input = "semesterId = Học kỳ 2 năm học 2025-2026",
            returns = "The returned list is empty")
    void UTC012_getTopicsInSemesterWithDetails_noTopicsInSemester_returnEmptyList() {
        Long semesterId = 101L;
        given(thesisTopicRepository.findAllWithDetailsBySemesterId(eq(semesterId))).willReturn(List.of());

        List<ThesisTopic> result = thesisTopicService.getTopicsInSemesterWithDetails(semesterId);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findAllWithDetailsBySemesterId(eq(semesterId));
    }

    // ===== getTopicBySemesterAndStudent =====

    // getTopicBySemesterAndStudent(Long semesterId, Long studentId)
    @Test
    @UnitTestCase(id = "UTC013", method = "getTopicBySemesterAndStudent", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has thesis topic \"Hệ thống quản lý đồ án tốt nghiệp\" in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "studentId = student Lê Trung Đức",
            returns = "The thesis topic \"Hệ thống quản lý đồ án tốt nghiệp\" of student Lê Trung Đức is returned")
    void UTC013_getTopicBySemesterAndStudent_topicExists_returnTopic() {
        Long semesterId = 100L;
        Long studentId = 1L;
        ThesisTopic topic = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(studentId, "2251172001"), ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        given(thesisTopicRepository.findBySemesterIdAndStudentId(eq(semesterId), eq(studentId))).willReturn(Optional.of(topic));

        Optional<ThesisTopic> result = thesisTopicService.getTopicBySemesterAndStudent(semesterId, studentId);

        assertThat(result).contains(topic);
        verify(thesisTopicRepository).findBySemesterIdAndStudentId(eq(semesterId), eq(studentId));
    }

    // getTopicBySemesterAndStudent(Long semesterId, Long studentId)
    @Test
    @UnitTestCase(id = "UTC014", method = "getTopicBySemesterAndStudent", type = Type.BOUNDARY,
            precondition = "Student Trần Văn Nam has no thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "studentId = student Trần Văn Nam",
            returns = "No thesis topic is found")
    void UTC014_getTopicBySemesterAndStudent_topicNotFound_returnEmpty() {
        Long semesterId = 100L;
        Long studentId = 3L;
        given(thesisTopicRepository.findBySemesterIdAndStudentId(eq(semesterId), eq(studentId))).willReturn(Optional.empty());

        Optional<ThesisTopic> result = thesisTopicService.getTopicBySemesterAndStudent(semesterId, studentId);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findBySemesterIdAndStudentId(eq(semesterId), eq(studentId));
    }

    // ===== getTopicsBySemesterAndStudentIds =====

    // getTopicsBySemesterAndStudentIds(Long semesterId, Collection<Long> studentIds)
    @Test
    @UnitTestCase(id = "UTC015", method = "getTopicsBySemesterAndStudentIds", type = Type.NORMAL,
            precondition = "Students Lê Trung Đức and Nguyễn Thị Mai each have a thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "studentIds = [student Lê Trung Đức, student Nguyễn Thị Mai]",
            returns = "The returned list contains 2 thesis topics in Học kỳ 1 năm học 2025-2026")
    void UTC015_getTopicsBySemesterAndStudentIds_topicsExist_returnTopicList() {
        Long semesterId = 100L;
        List<Long> studentIds = List.of(1L, 2L);
        ThesisTopic topic1 = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic topic2 = buildTopic(11L, UUID.randomUUID(), "Hệ thống quản lý thư viện", buildStudent(2L, "2251172002"), ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        given(thesisTopicRepository.findAllBySemesterIdAndStudentIdIn(eq(semesterId), eq(studentIds))).willReturn(List.of(topic1, topic2));

        List<ThesisTopic> result = thesisTopicService.getTopicsBySemesterAndStudentIds(semesterId, studentIds);

        assertThat(result).containsExactly(topic1, topic2);
        verify(thesisTopicRepository).findAllBySemesterIdAndStudentIdIn(eq(semesterId), eq(studentIds));
    }

    // getTopicsBySemesterAndStudentIds(Long semesterId, Collection<Long> studentIds)
    @Test
    @UnitTestCase(id = "UTC016", method = "getTopicsBySemesterAndStudentIds", type = Type.BOUNDARY,
            precondition = "Student Trần Văn Nam has no thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "studentIds = [student Trần Văn Nam]",
            returns = "The returned list is empty")
    void UTC016_getTopicsBySemesterAndStudentIds_noMatchingTopics_returnEmptyList() {
        Long semesterId = 100L;
        List<Long> studentIds = List.of(3L);
        given(thesisTopicRepository.findAllBySemesterIdAndStudentIdIn(eq(semesterId), eq(studentIds))).willReturn(List.of());

        List<ThesisTopic> result = thesisTopicService.getTopicsBySemesterAndStudentIds(semesterId, studentIds);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findAllBySemesterIdAndStudentIdIn(eq(semesterId), eq(studentIds));
    }

    // getTopicsBySemesterAndStudentIds(Long semesterId, Collection<Long> studentIds)
    @Test
    @UnitTestCase(id = "UTC017", method = "getTopicsBySemesterAndStudentIds", type = Type.BOUNDARY,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "studentIds = []",
            returns = "The returned list is empty without querying thesis topics")
    void UTC017_getTopicsBySemesterAndStudentIds_emptyStudentIds_returnEmptyListWithoutQuery() {
        List<ThesisTopic> result = thesisTopicService.getTopicsBySemesterAndStudentIds(100L, List.of());

        assertThat(result).isEmpty();
        verifyNoInteractions(thesisTopicRepository);
    }

    // getTopicsBySemesterAndStudentIds(Long semesterId, Collection<Long> studentIds)
    @Test
    @UnitTestCase(id = "UTC018", method = "getTopicsBySemesterAndStudentIds", type = Type.ABNORMAL,
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "studentIds = null",
            returns = "The returned list is empty without querying thesis topics")
    void UTC018_getTopicsBySemesterAndStudentIds_nullStudentIds_returnEmptyListWithoutQuery() {
        List<ThesisTopic> result = thesisTopicService.getTopicsBySemesterAndStudentIds(100L, null);

        assertThat(result).isEmpty();
        verifyNoInteractions(thesisTopicRepository);
    }

    // ===== save =====

    // save(ThesisTopic topic)
    @Test
    @UnitTestCase(id = "UTC019", method = "save", type = Type.NORMAL,
            precondition = "A valid thesis topic of student Lê Trung Đức is ready to be saved",
            input = "topic = thesis topic of student Lê Trung Đức",
            returns = "The thesis topic of student Lê Trung Đức is saved")
    void UTC019_save_validTopic_saveTopic() {
        ThesisTopic topic = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS);

        thesisTopicService.save(topic);

        verify(thesisTopicRepository).save(eq(topic));
    }

    // ===== getTopicByStudentIdAndSemesterId =====

    // getTopicByStudentIdAndSemesterId(Long studentId, Long semesterId)
    @Test
    @UnitTestCase(id = "UTC020", method = "getTopicByStudentIdAndSemesterId", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has thesis topic \"Hệ thống quản lý đồ án tốt nghiệp\" in Học kỳ 1 năm học 2025-2026",
            input = "studentId = student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The thesis topic \"Hệ thống quản lý đồ án tốt nghiệp\" of student Lê Trung Đức is returned")
    void UTC020_getTopicByStudentIdAndSemesterId_topicExists_returnTopic() {
        Long studentId = 1L;
        Long semesterId = 100L;
        ThesisTopic topic = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(studentId, "2251172001"), ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        given(thesisTopicRepository.findByStudentIdAndSemesterId(eq(studentId), eq(semesterId))).willReturn(Optional.of(topic));

        Optional<ThesisTopic> result = thesisTopicService.getTopicByStudentIdAndSemesterId(studentId, semesterId);

        assertThat(result).contains(topic);
        verify(thesisTopicRepository).findByStudentIdAndSemesterId(eq(studentId), eq(semesterId));
    }

    // getTopicByStudentIdAndSemesterId(Long studentId, Long semesterId)
    @Test
    @UnitTestCase(id = "UTC021", method = "getTopicByStudentIdAndSemesterId", type = Type.BOUNDARY,
            precondition = "Student Trần Văn Nam has no thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "studentId = student Trần Văn Nam\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "No thesis topic is found")
    void UTC021_getTopicByStudentIdAndSemesterId_topicNotFound_returnEmpty() {
        Long studentId = 3L;
        Long semesterId = 100L;
        given(thesisTopicRepository.findByStudentIdAndSemesterId(eq(studentId), eq(semesterId))).willReturn(Optional.empty());

        Optional<ThesisTopic> result = thesisTopicService.getTopicByStudentIdAndSemesterId(studentId, semesterId);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findByStudentIdAndSemesterId(eq(studentId), eq(semesterId));
    }

    // ===== getTopicByPublicId =====

    // getTopicByPublicId(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC022", method = "getTopicByPublicId", type = Type.NORMAL,
            precondition = "Thesis topic \"Hệ thống quản lý đồ án tốt nghiệp\" exists in the system",
            input = "publicId = topic \"Hệ thống quản lý đồ án tốt nghiệp\"",
            returns = "The thesis topic \"Hệ thống quản lý đồ án tốt nghiệp\" is returned")
    void UTC022_getTopicByPublicId_topicExists_returnTopic() {
        UUID publicId = UUID.randomUUID();
        ThesisTopic topic = buildTopic(10L, publicId, "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        given(thesisTopicRepository.findByPublicId(eq(publicId))).willReturn(Optional.of(topic));

        Optional<ThesisTopic> result = thesisTopicService.getTopicByPublicId(publicId);

        assertThat(result).contains(topic);
        verify(thesisTopicRepository).findByPublicId(eq(publicId));
    }

    // getTopicByPublicId(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC023", method = "getTopicByPublicId", type = Type.BOUNDARY,
            precondition = "No thesis topic matches the requested public identifier",
            input = "publicId = non-existent topic identifier",
            returns = "No thesis topic is found")
    void UTC023_getTopicByPublicId_topicNotFound_returnEmpty() {
        UUID publicId = UUID.randomUUID();
        given(thesisTopicRepository.findByPublicId(eq(publicId))).willReturn(Optional.empty());

        Optional<ThesisTopic> result = thesisTopicService.getTopicByPublicId(publicId);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findByPublicId(eq(publicId));
    }

    // ===== getTopicByStudentAccountIdAndSemesterId =====

    // getTopicByStudentAccountIdAndSemesterId(Long accountId, Long semesterId)
    @Test
    @UnitTestCase(id = "UTC024", method = "getTopicByStudentAccountIdAndSemesterId", type = Type.NORMAL,
            precondition = "Student account of Lê Trung Đức has thesis topic \"Hệ thống quản lý đồ án tốt nghiệp\" in Học kỳ 1 năm học 2025-2026",
            input = "accountId = account of student Lê Trung Đức\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The thesis topic \"Hệ thống quản lý đồ án tốt nghiệp\" of student Lê Trung Đức is returned")
    void UTC024_getTopicByStudentAccountIdAndSemesterId_topicExists_returnTopic() {
        Long accountId = 50L;
        Long semesterId = 100L;
        ThesisTopic topic = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(eq(accountId), eq(semesterId))).willReturn(Optional.of(topic));

        Optional<ThesisTopic> result = thesisTopicService.getTopicByStudentAccountIdAndSemesterId(accountId, semesterId);

        assertThat(result).contains(topic);
        verify(thesisTopicRepository).findByStudentAccountIdAndSemesterId(eq(accountId), eq(semesterId));
    }

    // getTopicByStudentAccountIdAndSemesterId(Long accountId, Long semesterId)
    @Test
    @UnitTestCase(id = "UTC025", method = "getTopicByStudentAccountIdAndSemesterId", type = Type.BOUNDARY,
            precondition = "Student account of Trần Văn Nam has no thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "accountId = account of student Trần Văn Nam\n" +
                    "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "No thesis topic is found")
    void UTC025_getTopicByStudentAccountIdAndSemesterId_topicNotFound_returnEmpty() {
        Long accountId = 51L;
        Long semesterId = 100L;
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(eq(accountId), eq(semesterId))).willReturn(Optional.empty());

        Optional<ThesisTopic> result = thesisTopicService.getTopicByStudentAccountIdAndSemesterId(accountId, semesterId);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findByStudentAccountIdAndSemesterId(eq(accountId), eq(semesterId));
    }

    // ===== getStage3TopicsForReportScan =====

    // getStage3TopicsForReportScan(Long semesterId)
    @Test
    @UnitTestCase(id = "UTC026", method = "getStage3TopicsForReportScan", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 has 2 in-progress thesis topics whose outlines are approved and awaiting final report submission",
            input = "semesterId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned list contains 2 thesis topics eligible for final report deadline scanning")
    void UTC026_getStage3TopicsForReportScan_topicsExist_returnTopicList() {
        Long semesterId = 100L;
        ThesisTopic topic1 = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic topic2 = buildTopic(11L, UUID.randomUUID(), "Hệ thống quản lý thư viện", buildStudent(2L, "2251172002"), ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        given(thesisTopicRepository.findStage3TopicsForReportScan(eq(semesterId))).willReturn(List.of(topic1, topic2));

        List<ThesisTopic> result = thesisTopicService.getStage3TopicsForReportScan(semesterId);

        assertThat(result).containsExactly(topic1, topic2);
        verify(thesisTopicRepository).findStage3TopicsForReportScan(eq(semesterId));
    }

    // getStage3TopicsForReportScan(Long semesterId)
    @Test
    @UnitTestCase(id = "UTC027", method = "getStage3TopicsForReportScan", type = Type.BOUNDARY,
            precondition = "Học kỳ 2 năm học 2025-2026 has no in-progress thesis topic at the outline-approved stage",
            input = "semesterId = Học kỳ 2 năm học 2025-2026",
            returns = "The returned list is empty")
    void UTC027_getStage3TopicsForReportScan_noTopicsFound_returnEmptyList() {
        Long semesterId = 101L;
        given(thesisTopicRepository.findStage3TopicsForReportScan(eq(semesterId))).willReturn(List.of());

        List<ThesisTopic> result = thesisTopicService.getStage3TopicsForReportScan(semesterId);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findStage3TopicsForReportScan(eq(semesterId));
    }

    // ===== getTopicsForSupervisorInSemester =====

    // getTopicsForSupervisorInSemester(Long teacherId, UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC028", method = "getTopicsForSupervisorInSemester", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is assigned as main supervisor or co-supervisor of 2 thesis topics in Học kỳ 1 năm học 2025-2026",
            input = "teacherId = lecturer Nguyễn Văn An\n" +
                    "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned list contains 2 thesis topics supervised by lecturer Nguyễn Văn An")
    void UTC028_getTopicsForSupervisorInSemester_supervisedTopicsExist_returnTopicList() {
        Long teacherId = 20L;
        UUID semesterPublicId = UUID.randomUUID();
        ThesisTopic topic1 = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS);
        ThesisTopic topic2 = buildTopic(11L, UUID.randomUUID(), "Hệ thống quản lý thư viện", buildStudent(2L, "2251172002"), ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS);
        given(thesisTopicRepository.findForSupervisorInSemester(eq(teacherId), eq(semesterPublicId))).willReturn(List.of(topic1, topic2));

        List<ThesisTopic> result = thesisTopicService.getTopicsForSupervisorInSemester(teacherId, semesterPublicId);

        assertThat(result).containsExactly(topic1, topic2);
        verify(thesisTopicRepository).findForSupervisorInSemester(eq(teacherId), eq(semesterPublicId));
    }

    // getTopicsForSupervisorInSemester(Long teacherId, UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC029", method = "getTopicsForSupervisorInSemester", type = Type.BOUNDARY,
            precondition = "Lecturer Phạm Minh Tuấn does not supervise any thesis topic in Học kỳ 1 năm học 2025-2026",
            input = "teacherId = lecturer Phạm Minh Tuấn\n" +
                    "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "The returned list is empty")
    void UTC029_getTopicsForSupervisorInSemester_noSupervisedTopics_returnEmptyList() {
        Long teacherId = 21L;
        UUID semesterPublicId = UUID.randomUUID();
        given(thesisTopicRepository.findForSupervisorInSemester(eq(teacherId), eq(semesterPublicId))).willReturn(List.of());

        List<ThesisTopic> result = thesisTopicService.getTopicsForSupervisorInSemester(teacherId, semesterPublicId);

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findForSupervisorInSemester(eq(teacherId), eq(semesterPublicId));
    }

    // ===== hasTopicsWithTeacher =====

    // hasTopicsWithTeacher(Long teacherId)
    @Test
    @UnitTestCase(id = "UTC030", method = "hasTopicsWithTeacher", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn An is assigned as main supervisor or co-supervisor of at least one thesis topic",
            input = "teacherId = lecturer Nguyễn Văn An",
            returns = "true (no need to check outline reviewer assignments)")
    void UTC030_hasTopicsWithTeacher_isSupervisorOrCoSupervisor_returnTrueWithoutCheckingReviewer() {
        Long teacherId = 20L;
        given(thesisTopicRepository.existsByTeacherId(eq(teacherId))).willReturn(true);

        boolean result = thesisTopicService.hasTopicsWithTeacher(teacherId);

        assertThat(result).isTrue();
        verify(thesisTopicRepository).existsByTeacherId(eq(teacherId));
        verifyNoInteractions(thesisOutlineRepository);
    }

    // hasTopicsWithTeacher(Long teacherId)
    @Test
    @UnitTestCase(id = "UTC031", method = "hasTopicsWithTeacher", type = Type.NORMAL,
            precondition = "Lecturer Trần Thị Bình is not a supervisor or co-supervisor, but is assigned as an outline reviewer",
            input = "teacherId = lecturer Trần Thị Bình",
            returns = "true")
    void UTC031_hasTopicsWithTeacher_isOutlineReviewerOnly_returnTrue() {
        Long teacherId = 22L;
        given(thesisTopicRepository.existsByTeacherId(eq(teacherId))).willReturn(false);
        given(thesisOutlineRepository.existsByReviewerId(eq(teacherId))).willReturn(true);

        boolean result = thesisTopicService.hasTopicsWithTeacher(teacherId);

        assertThat(result).isTrue();
        verify(thesisTopicRepository).existsByTeacherId(eq(teacherId));
        verify(thesisOutlineRepository).existsByReviewerId(eq(teacherId));
    }

    // hasTopicsWithTeacher(Long teacherId)
    @Test
    @UnitTestCase(id = "UTC032", method = "hasTopicsWithTeacher", type = Type.NORMAL,
            precondition = "Lecturer Phạm Minh Tuấn is neither a supervisor/co-supervisor nor an outline reviewer",
            input = "teacherId = lecturer Phạm Minh Tuấn",
            returns = "false")
    void UTC032_hasTopicsWithTeacher_noRelatedTopicsOrOutlines_returnFalse() {
        Long teacherId = 21L;
        given(thesisTopicRepository.existsByTeacherId(eq(teacherId))).willReturn(false);
        given(thesisOutlineRepository.existsByReviewerId(eq(teacherId))).willReturn(false);

        boolean result = thesisTopicService.hasTopicsWithTeacher(teacherId);

        assertThat(result).isFalse();
        verify(thesisTopicRepository).existsByTeacherId(eq(teacherId));
        verify(thesisOutlineRepository).existsByReviewerId(eq(teacherId));
    }

    // hasTopicsWithTeacher(Long teacherId)
    @Test
    @UnitTestCase(id = "UTC033", method = "hasTopicsWithTeacher", type = Type.ABNORMAL,
            input = "teacherId = null",
            returns = "false without querying thesis topics or outlines")
    void UTC033_hasTopicsWithTeacher_nullTeacherId_returnFalseWithoutQuery() {
        boolean result = thesisTopicService.hasTopicsWithTeacher(null);

        assertThat(result).isFalse();
        verifyNoInteractions(thesisTopicRepository, thesisOutlineRepository);
    }

    // ===== getEligibleTopicsForDefense =====

    // getEligibleTopicsForDefense(Long semesterId, Long majorId, boolean assigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC034", method = "getEligibleTopicsForDefense", type = Type.NORMAL,
            precondition = "In Học kỳ 1 năm học 2025-2026, major Kỹ thuật phần mềm has 1 defense-eligible thesis topic already assigned to a council",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "assigned = true\n" +
                    "pageable = page 0, size 10, sort = unsorted",
            returns = "The first page contains 1 defense-eligible thesis topic already assigned to a council, with 10 records per page")
    void UTC034_getEligibleTopicsForDefense_assignedTrue_returnAssignedTopicsPage() {
        Long semesterId = 100L;
        Long majorId = 5L;
        Pageable pageable = PageRequest.of(0, 10);
        ThesisTopic topic = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        Page<ThesisTopic> expectedPage = new PageImpl<>(List.of(topic), pageable, 1);

        given(thesisTopicRepository.findEligibleTopicsForDefense(eq(semesterId), eq(majorId), eq(true), eq(pageable)))
                .willReturn(expectedPage);

        Page<ThesisTopic> result = thesisTopicService.getEligibleTopicsForDefense(semesterId, majorId, true, pageable);

        assertThat(result.getContent()).containsExactly(topic);
        assertThat(result.getTotalElements()).isEqualTo(1);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(thesisTopicRepository).findEligibleTopicsForDefense(eq(semesterId), eq(majorId), eq(true), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();
    }

    // getEligibleTopicsForDefense(Long semesterId, Long majorId, boolean assigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC035", method = "getEligibleTopicsForDefense", type = Type.NORMAL,
            precondition = "In Học kỳ 1 năm học 2025-2026, major Kỹ thuật phần mềm has 2 defense-eligible thesis topics not yet assigned to a council",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm\n" +
                    "assigned = false\n" +
                    "pageable = page 0, size 10, sort = unsorted",
            returns = "The first page contains 2 defense-eligible thesis topics not yet assigned to a council, with 10 records per page")
    void UTC035_getEligibleTopicsForDefense_assignedFalse_returnUnassignedTopicsPage() {
        Long semesterId = 100L;
        Long majorId = 5L;
        Pageable pageable = PageRequest.of(0, 10);
        ThesisTopic topic1 = buildTopic(10L, UUID.randomUUID(), "Hệ thống quản lý đồ án tốt nghiệp", buildStudent(1L, "2251172001"), ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        ThesisTopic topic2 = buildTopic(11L, UUID.randomUUID(), "Hệ thống quản lý thư viện", buildStudent(2L, "2251172002"), ThesisStage.STAGE_4_REPORT_APPROVED, TopicStatus.IN_PROGRESS);
        Page<ThesisTopic> expectedPage = new PageImpl<>(List.of(topic1, topic2), pageable, 2);

        given(thesisTopicRepository.findEligibleTopicsForDefense(eq(semesterId), eq(majorId), eq(false), eq(pageable)))
                .willReturn(expectedPage);

        Page<ThesisTopic> result = thesisTopicService.getEligibleTopicsForDefense(semesterId, majorId, false, pageable);

        assertThat(result.getContent()).containsExactly(topic1, topic2);
        assertThat(result.getTotalElements()).isEqualTo(2);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(thesisTopicRepository).findEligibleTopicsForDefense(eq(semesterId), eq(majorId), eq(false), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();
    }

    // getEligibleTopicsForDefense(Long semesterId, Long majorId, boolean assigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC036", method = "getEligibleTopicsForDefense", type = Type.BOUNDARY,
            precondition = "In Học kỳ 1 năm học 2025-2026, major Hệ thống thông tin has no defense-eligible thesis topic waiting for council assignment",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Hệ thống thông tin\n" +
                    "assigned = false\n" +
                    "pageable = page 0, size 10, sort = unsorted",
            returns = "The first page is empty, with 10 records per page")
    void UTC036_getEligibleTopicsForDefense_noEligibleTopics_returnEmptyPage() {
        Long semesterId = 100L;
        Long majorId = 6L;
        Pageable pageable = PageRequest.of(0, 10);
        Page<ThesisTopic> emptyPage = new PageImpl<>(List.of(), pageable, 0);

        given(thesisTopicRepository.findEligibleTopicsForDefense(eq(semesterId), eq(majorId), eq(false), eq(pageable)))
                .willReturn(emptyPage);

        Page<ThesisTopic> result = thesisTopicService.getEligibleTopicsForDefense(semesterId, majorId, false, pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(thesisTopicRepository).findEligibleTopicsForDefense(eq(semesterId), eq(majorId), eq(false), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();
    }

    // ===== countWaitingTopicsForDefense =====

    // countWaitingTopicsForDefense(Long semesterId, Long majorId)
    @Test
    @UnitTestCase(id = "UTC037", method = "countWaitingTopicsForDefense", type = Type.NORMAL,
            precondition = "In Học kỳ 1 năm học 2025-2026, major Kỹ thuật phần mềm has 3 defense-eligible thesis topics waiting to be assigned to a council",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Kỹ thuật phần mềm",
            returns = "3")
    void UTC037_countWaitingTopicsForDefense_waitingTopicsExist_returnCount() {
        Long semesterId = 100L;
        Long majorId = 5L;
        given(thesisTopicRepository.countWaitingTopicsForDefense(eq(semesterId), eq(majorId))).willReturn(3L);

        long result = thesisTopicService.countWaitingTopicsForDefense(semesterId, majorId);

        assertThat(result).isEqualTo(3L);
        verify(thesisTopicRepository).countWaitingTopicsForDefense(eq(semesterId), eq(majorId));
    }

    // countWaitingTopicsForDefense(Long semesterId, Long majorId)
    @Test
    @UnitTestCase(id = "UTC038", method = "countWaitingTopicsForDefense", type = Type.BOUNDARY,
            precondition = "In Học kỳ 1 năm học 2025-2026, major Hệ thống thông tin has no defense-eligible thesis topic waiting to be assigned to a council",
            input = "semesterId = Học kỳ 1 năm học 2025-2026\n" +
                    "majorId = Hệ thống thông tin",
            returns = "0")
    void UTC038_countWaitingTopicsForDefense_noWaitingTopics_returnZero() {
        Long semesterId = 100L;
        Long majorId = 6L;
        given(thesisTopicRepository.countWaitingTopicsForDefense(eq(semesterId), eq(majorId))).willReturn(0L);

        long result = thesisTopicService.countWaitingTopicsForDefense(semesterId, majorId);

        assertThat(result).isZero();
        verify(thesisTopicRepository).countWaitingTopicsForDefense(eq(semesterId), eq(majorId));
    }
}
