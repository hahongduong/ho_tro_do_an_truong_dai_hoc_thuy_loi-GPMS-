package com.example.tlu_gpms_system.features.outline.service.impl;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.notification.service.NotificationService;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleSubmitRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentTopicOverviewResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.TopicTitleHistoryResponse;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.entity.TopicTitleHistory;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import com.example.tlu_gpms_system.features.outline.mapper.TopicTitleMapping;
import com.example.tlu_gpms_system.features.outline.repository.ThesisTopicRepository;
import com.example.tlu_gpms_system.features.outline.repository.TopicTitleHistoryRepository;
import com.example.tlu_gpms_system.features.outline.service.helper.OutlineDeadlineHelper;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class TopicTitleServiceImplTest {

    @Mock
    private TopicTitleHistoryRepository topicTitleHistoryRepository;
    @Mock
    private ThesisTopicRepository thesisTopicRepository;
    @Mock
    private TopicTitleMapping topicTitleMapping;
    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private TeacherService teacherService;
    @Mock
    private SemesterService semesterService;
    @Mock
    private DeadlineCheckService deadlineCheckService;
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private TopicTitleServiceImpl topicTitleService;

    private Account studentAccount;
    private Student student;
    private Account mainLecturerAccount;
    private Teacher mainLecturer;
    private Account coLecturerAccount;
    private Teacher coLecturer;
    private Account otherLecturerAccount;
    private Teacher otherLecturer;
    private Semester ongoingSemester;
    private Semester completedSemester;
    private DeadlineTemplate outlineTemplate;

    @BeforeEach
    void setUp() {
        studentAccount = Account.builder()
                .id(101L)
                .email("duc.lt@gmail.com")
                .firstName("Lê Trung")
                .lastName("Đức")
                .status(true)
                .build();

        student = Student.builder()
                .id(201L)
                .publicId(UUID.fromString("00000000-0000-0000-0000-000000000201"))
                .studentCode("2251172345")
                .batch("K64")
                .className("64KTPM1")
                .account(studentAccount)
                .build();

        mainLecturerAccount = Account.builder()
                .id(102L)
                .email("minh.nv@tlu.edu.vn")
                .firstName("Nguyễn Văn")
                .lastName("Minh")
                .status(true)
                .build();

        mainLecturer = Teacher.builder()
                .id(301L)
                .publicId(UUID.fromString("00000000-0000-0000-0000-000000000301"))
                .teacherCode("GV001")
                .organization("Trường Đại học Thủy lợi")
                .account(mainLecturerAccount)
                .build();

        coLecturerAccount = Account.builder()
                .id(103L)
                .email("lan.tt@tlu.edu.vn")
                .firstName("Trần Thị")
                .lastName("Lan")
                .status(true)
                .build();

        coLecturer = Teacher.builder()
                .id(302L)
                .publicId(UUID.fromString("00000000-0000-0000-0000-000000000302"))
                .teacherCode("GV002")
                .organization("Trường Đại học Thủy lợi")
                .account(coLecturerAccount)
                .build();

        otherLecturerAccount = Account.builder()
                .id(104L)
                .email("hung.pq@tlu.edu.vn")
                .firstName("Phạm Quốc")
                .lastName("Hùng")
                .status(true)
                .build();

        otherLecturer = Teacher.builder()
                .id(303L)
                .publicId(UUID.fromString("00000000-0000-0000-0000-000000000303"))
                .teacherCode("GV003")
                .organization("Trường Đại học Thủy lợi")
                .account(otherLecturerAccount)
                .build();

        ongoingSemester = Semester.builder()
                .id(1L)
                .publicId(UUID.fromString("00000000-0000-0000-0000-000000000001"))
                .name("Học kỳ 1 năm học 2025-2026")
                .status(SemesterStatus.ONGOING)
                .build();

        completedSemester = Semester.builder()
                .id(2L)
                .publicId(UUID.fromString("00000000-0000-0000-0000-000000000002"))
                .name("Học kỳ 2 năm học 2024-2025")
                .status(SemesterStatus.COMPLETED)
                .build();

        outlineTemplate = DeadlineTemplate.builder()
                .id(10L)
                .code("SV_CHINH_SUA_NOP_LAI_DE_CUONG")
                .name("Nộp đề cương và cập nhật tên đề tài")
                .build();
    }

    // Dựng đề tài mẫu theo trạng thái, giai đoạn và tên chính thức
    private ThesisTopic buildTopic(Long id, ThesisStage stage, TopicStatus status, String officialName) {
        return ThesisTopic.builder()
                .id(id)
                .publicId(UUID.fromString(String.format("00000000-0000-0000-0000-%012d", id)))
                .name(officialName)
                .student(student)
                .lecturer(mainLecturer)
                .coLecturer(coLecturer)
                .semester(ongoingSemester)
                .currentStage(stage)
                .status(status)
                .build();
    }

    // Dựng mốc thời hạn theo khoảng thời gian và trạng thái
    private SemesterDeadline buildDeadline(LocalDateTime startDate, LocalDateTime endDate, DeadlineStatus status) {
        return SemesterDeadline.builder()
                .id(50L)
                .semester(ongoingSemester)
                .template(outlineTemplate)
                .startDate(startDate)
                .endDate(endDate)
                .status(status)
                .build();
    }

    // Dựng mốc thời hạn đang mở (IN_PROGRESS, trong khoảng [now-2d, now+5d])
    private SemesterDeadline openDeadline() {
        LocalDateTime now = LocalDateTime.now();
        return buildDeadline(now.minusDays(2), now.plusDays(5), DeadlineStatus.IN_PROGRESS);
    }

    // Dựng bản ghi lịch sử yêu cầu chốt/đổi tên đề tài
    private TopicTitleHistory buildHistory(Long id, ThesisTopic topic, String oldName, String newName, TopicTitleChangeStatus status) {
        return TopicTitleHistory.builder()
                .id(id)
                .publicId(UUID.fromString(String.format("10000000-0000-0000-0000-%012d", id)))
                .thesisTopic(topic)
                .oldName(oldName)
                .newName(newName)
                .status(status)
                .requestedAt(LocalDateTime.now().minusHours(2))
                .build();
    }

    // =========================================================
    // 1. confirmInitialTitle
    // =========================================================

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC001", method = "confirmInitialTitle", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has an in-progress thesis topic at the advisor-assigned stage without an official title in Học kỳ 1 năm học 2025-2026; main supervisor is Nguyễn Văn Minh; the title confirmation deadline is open and no pending request exists",
            input = "request = {newName: \"  Hệ thống quản lý đồ án tốt nghiệp  \"}",
            returns = "A pending initial title request is created with empty old title and trimmed new title \"Hệ thống quản lý đồ án tốt nghiệp\"",
            log = "Sinh viên Lê Trung Đức đã gửi tên đề tài chính thức chờ bạn xác nhận.")
    void UTC001_confirmInitialTitle_validRequest_saveHistoryAndNotifySupervisor() {
        ThesisTopic topic = buildTopic(501L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("  Hệ thống quản lý đồ án tốt nghiệp  ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);
        given(topicTitleMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        topicTitleService.confirmInitialTitle(request);

        ArgumentCaptor<TopicTitleHistory> historyCaptor = ArgumentCaptor.forClass(TopicTitleHistory.class);
        verify(topicTitleHistoryRepository).save(historyCaptor.capture());
        TopicTitleHistory saved = historyCaptor.getValue();
        assertThat(saved.getThesisTopic()).isEqualTo(topic);
        assertThat(saved.getOldName()).isNull();
        assertThat(saved.getNewName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
        assertThat(saved.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(saved.getRequestedAt()).isNotNull();

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã gửi tên đề tài chính thức chờ bạn xác nhận."),
                eq(mainLecturerAccount)
        );
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC002", method = "confirmInitialTitle", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has an in-progress thesis topic at the topic-confirmed stage without an official title in Học kỳ 1 năm học 2025-2026; main supervisor is Nguyễn Văn Minh; the title confirmation deadline is open and no pending request exists",
            input = "request = {newName: string of exactly 500 characters}",
            returns = "A pending initial title request is created with the 500-character title and empty old title",
            log = "Sinh viên Lê Trung Đức đã gửi tên đề tài chính thức chờ bạn xác nhận.")
    void UTC002_confirmInitialTitle_stage2NullNameAndExact500Chars_saveHistoryAndNotify() {
        ThesisTopic topic = buildTopic(502L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, null);
        String exact500 = "A".repeat(500);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder().newName(exact500).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);
        given(topicTitleMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        topicTitleService.confirmInitialTitle(request);

        ArgumentCaptor<TopicTitleHistory> historyCaptor = ArgumentCaptor.forClass(TopicTitleHistory.class);
        verify(topicTitleHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getOldName()).isNull();
        assertThat(historyCaptor.getValue().getNewName()).isEqualTo(exact500);
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã gửi tên đề tài chính thức chờ bạn xác nhận."),
                eq(mainLecturerAccount)
        );
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC003", method = "confirmInitialTitle", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has an in-progress thesis topic at the advisor-assigned stage without an official title and without an assigned main supervisor in Học kỳ 1 năm học 2025-2026; the title confirmation deadline is open and no pending request exists",
            input = "request = {newName: \"Ứng dụng trí tuệ nhân tạo hỗ trợ học tập\"}",
            returns = "A pending initial title request is created with title \"Ứng dụng trí tuệ nhân tạo hỗ trợ học tập\" and no notification is sent")
    void UTC003_confirmInitialTitle_noMainSupervisor_saveHistoryWithoutNotification() {
        ThesisTopic topic = buildTopic(503L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        topic.setLecturer(null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Ứng dụng trí tuệ nhân tạo hỗ trợ học tập")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId()))
                .willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);

        topicTitleService.confirmInitialTitle(request);

        ArgumentCaptor<TopicTitleHistory> historyCaptor = ArgumentCaptor.forClass(TopicTitleHistory.class);
        verify(topicTitleHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getNewName()).isEqualTo("Ứng dụng trí tuệ nhân tạo hỗ trợ học tập");
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        verifyNoInteractions(notificationService);
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC004", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "No authenticated user account is found in the current session",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Không xác định được tài khoản đăng nhập")
    void UTC004_confirmInitialTitle_unauthenticatedAccount_throwUnauthorized() {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(null);

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Không xác định được tài khoản đăng nhập")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC005", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's account is locked or inactive",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Tài khoản của bạn đang bị khóa hoặc ngưng hoạt động")
    void UTC005_confirmInitialTitle_lockedAccount_throwForbidden() {
        studentAccount.setStatus(false);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản của bạn đang bị khóa hoặc ngưng hoạt động")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC006", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is logged in, and no semester is currently ongoing",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC006_confirmInitialTitle_noOngoingSemester_throwCurrentSemesterNotFound() {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of());

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC007", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is logged in, and 2 semesters are marked as ongoing at the same time",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Có nhiều hơn một học kỳ đang diễn ra")
    void UTC007_confirmInitialTitle_multipleOngoingSemesters_throwSemesterConfigInvalid() {
        Semester anotherOngoing = Semester.builder().id(99L).name("Học kỳ phụ 2025-2026").status(SemesterStatus.ONGOING).build();
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester, anotherOngoing));

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Có nhiều hơn một học kỳ đang diễn ra")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_CONFIG_INVALID);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is not in the thesis student list of Học kỳ 1 năm học 2025-2026",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
    void UTC008_confirmInitialTitle_studentNotInSemester_throwForbidden() {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic in Học kỳ 1 năm học 2025-2026 has been disqualified",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Đề tài không ở trạng thái đang thực hiện")
    void UTC009_confirmInitialTitle_topicDisqualified_throwTopicNotInProgress() {
        ThesisTopic topic = buildTopic(504L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.DISQUALIFIED, null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài không ở trạng thái đang thực hiện")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is still at the advisor registration stage and has not been assigned a supervisor",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Đề tài không ở giai đoạn xác nhận tên đề tài lần đầu")
    void UTC010_confirmInitialTitle_stageRegisteringAdvisor_throwTopicStageInvalid() {
        ThesisTopic topic = buildTopic(505L, ThesisStage.STAGE_1_REGISTERING_ADVISOR, TopicStatus.IN_PROGRESS, null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài không ở giai đoạn xác nhận tên đề tài lần đầu")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic already has an official title \"Hệ thống quản lý thư viện\"",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Đề tài không ở giai đoạn xác nhận tên đề tài lần đầu")
    void UTC011_confirmInitialTitle_alreadyHasOfficialTitle_throwTopicStageInvalid() {
        ThesisTopic topic = buildTopic(506L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài không ở giai đoạn xác nhận tên đề tài lần đầu")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible for initial title confirmation, but the outline and title confirmation deadline has not been configured for Học kỳ 1 năm học 2025-2026",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Chưa cấu hình thời hạn nộp đề cương và cập nhật tên đề tài cho học kỳ này")
    void UTC012_confirmInitialTitle_deadlineNotConfigured_throwDeadlineNotFound() {
        ThesisTopic topic = buildTopic(507L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.empty());

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Chưa cấu hình thời hạn nộp đề cương và cập nhật tên đề tài cho học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible, and the title confirmation deadline has not started yet",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
    void UTC013_confirmInitialTitle_deadlineNotStarted_throwDeadlineClosed() {
        ThesisTopic topic = buildTopic(508L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        SemesterDeadline futureDeadline = buildDeadline(
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(10), DeadlineStatus.NOT_STARTED);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(futureDeadline));

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible, and the title confirmation deadline has already expired",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
    void UTC014_confirmInitialTitle_deadlineExpired_throwDeadlineClosed() {
        ThesisTopic topic = buildTopic(509L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        SemesterDeadline expiredDeadline = buildDeadline(
                LocalDateTime.now().minusDays(10), LocalDateTime.now().minusHours(1), DeadlineStatus.IN_PROGRESS);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(expiredDeadline));

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible, and the title confirmation deadline is in extended grading status (student submission closed)",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
    void UTC015_confirmInitialTitle_deadlineExtended_throwDeadlineClosed() {
        ThesisTopic topic = buildTopic(510L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        SemesterDeadline extendedDeadline = buildDeadline(
                LocalDateTime.now().minusDays(5), LocalDateTime.now().plusDays(2), DeadlineStatus.EXTENDED);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(extendedDeadline));

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible and the deadline is open, but a pending title confirmation request already exists",
            input = "request = {newName: \"Hệ thống quản lý đồ án tốt nghiệp\"}",
            exception = "Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận")
    void UTC016_confirmInitialTitle_pendingRequestExists_throwPendingExists() {
        ThesisTopic topic = buildTopic(511L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý đồ án tốt nghiệp")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(true);

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_TITLE_PENDING_EXISTS);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible, the deadline is open, and no pending request exists",
            input = "request = {newName: \"   \"}",
            exception = "Tên đề tài không được để trống")
    void UTC017_confirmInitialTitle_blankName_throwTopicNameEmpty() {
        ThesisTopic topic = buildTopic(512L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder().newName("   ").build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên đề tài không được để trống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NAME_EMPTY);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // confirmInitialTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "confirmInitialTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible, the deadline is open, and no pending request exists",
            input = "request = {newName: string of 501 characters}",
            exception = "Tên đề tài không được vượt quá 500 ký tự")
    void UTC018_confirmInitialTitle_nameExceeds500Chars_throwNameTooLong() {
        ThesisTopic topic = buildTopic(513L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder().newName("A".repeat(501)).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);

        assertThatThrownBy(() -> topicTitleService.confirmInitialTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên đề tài không được vượt quá 500 ký tự")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // =========================================================
    // 2. requestChangeTitle
    // =========================================================

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "requestChangeTitle", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is in progress at the topic-confirmed stage with official title \"Hệ thống quản lý thư viện\" in Học kỳ 1 năm học 2025-2026; main supervisor is Nguyễn Văn Minh; the deadline is open and no pending request exists",
            input = "request = {newName: \"  Hệ thống quản lý thư viện thông minh  \"}",
            returns = "A pending title change request is created with old title \"Hệ thống quản lý thư viện\" and trimmed new title \"Hệ thống quản lý thư viện thông minh\"",
            log = "Sinh viên Lê Trung Đức đã gửi yêu cầu xin đổi tên đề tài.")
    void UTC019_requestChangeTitle_validRequest_saveHistoryAndNotifySupervisor() {
        ThesisTopic topic = buildTopic(514L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("  Hệ thống quản lý thư viện thông minh  ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);
        given(topicTitleMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        topicTitleService.requestChangeTitle(request);

        ArgumentCaptor<TopicTitleHistory> historyCaptor = ArgumentCaptor.forClass(TopicTitleHistory.class);
        verify(topicTitleHistoryRepository).save(historyCaptor.capture());
        TopicTitleHistory saved = historyCaptor.getValue();
        assertThat(saved.getThesisTopic()).isEqualTo(topic);
        assertThat(saved.getOldName()).isEqualTo("Hệ thống quản lý thư viện");
        assertThat(saved.getNewName()).isEqualTo("Hệ thống quản lý thư viện thông minh");
        assertThat(saved.getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);
        assertThat(saved.getRequestedAt()).isNotNull();

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã gửi yêu cầu xin đổi tên đề tài."),
                eq(mainLecturerAccount)
        );
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "requestChangeTitle", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức's thesis topic is in progress at the topic-confirmed stage with official title \"Hệ thống quản lý thư viện\"; the deadline is open and no pending request exists",
            input = "request = {newName: string of exactly 500 characters}",
            returns = "A pending title change request is created with old title \"Hệ thống quản lý thư viện\" and the 500-character new title",
            log = "Sinh viên Lê Trung Đức đã gửi yêu cầu xin đổi tên đề tài.")
    void UTC020_requestChangeTitle_exact500Chars_saveHistoryAndNotify() {
        ThesisTopic topic = buildTopic(515L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        String exact500 = "B".repeat(500);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder().newName(exact500).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);
        given(topicTitleMapping.formatFullName(studentAccount)).willReturn("Lê Trung Đức");

        topicTitleService.requestChangeTitle(request);

        ArgumentCaptor<TopicTitleHistory> historyCaptor = ArgumentCaptor.forClass(TopicTitleHistory.class);
        verify(topicTitleHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getOldName()).isEqualTo("Hệ thống quản lý thư viện");
        assertThat(historyCaptor.getValue().getNewName()).isEqualTo(exact500);
        assertThat(historyCaptor.getValue().getStatus()).isEqualTo(TopicTitleChangeStatus.PENDING);

        verify(notificationService).pushNotification(
                eq("Sinh viên Lê Trung Đức đã gửi yêu cầu xin đổi tên đề tài."),
                eq(mainLecturerAccount)
        );
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is not in the thesis student list of Học kỳ 1 năm học 2025-2026",
            input = "request = {newName: \"Hệ thống quản lý thư viện thông minh\"}",
            exception = "Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
    void UTC021_requestChangeTitle_studentNotInSemester_throwForbidden() {
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý thư viện thông minh")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có tên trong danh sách sinh viên làm đồ án của học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic has been disqualified",
            input = "request = {newName: \"Hệ thống quản lý thư viện thông minh\"}",
            exception = "Đề tài không ở trạng thái đang thực hiện")
    void UTC022_requestChangeTitle_topicDisqualified_throwTopicNotInProgress() {
        ThesisTopic topic = buildTopic(516L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.DISQUALIFIED, "Hệ thống quản lý thư viện");
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý thư viện thông minh")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài không ở trạng thái đang thực hiện")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is at the advisor-assigned stage and has no confirmed official title yet",
            input = "request = {newName: \"Hệ thống quản lý thư viện thông minh\"}",
            exception = "Chỉ được xin đổi tên khi đề tài đã được chốt tên chính thức và đề cương chưa được duyệt đạt")
    void UTC023_requestChangeTitle_noOfficialTitleYet_throwTopicStageInvalid() {
        ThesisTopic topic = buildTopic(517L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý thư viện thông minh")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Chỉ được xin đổi tên khi đề tài đã được chốt tên chính thức và đề cương chưa được duyệt đạt")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic already has its outline approved",
            input = "request = {newName: \"Hệ thống quản lý thư viện thông minh\"}",
            exception = "Chỉ được xin đổi tên khi đề tài đã được chốt tên chính thức và đề cương chưa được duyệt đạt")
    void UTC024_requestChangeTitle_outlineAlreadyApproved_throwTopicStageInvalid() {
        ThesisTopic topic = buildTopic(518L, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý thư viện thông minh")
                .build();
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Chỉ được xin đổi tên khi đề tài đã được chốt tên chính thức và đề cương chưa được duyệt đạt")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic has a confirmed official title, and the outline and title confirmation deadline is marked as completed",
            input = "request = {newName: \"Hệ thống quản lý thư viện thông minh\"}",
            exception = "Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
    void UTC025_requestChangeTitle_deadlineCompleted_throwDeadlineClosed() {
        ThesisTopic topic = buildTopic(519L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        SemesterDeadline completedDeadline = buildDeadline(
                LocalDateTime.now().minusDays(5), LocalDateTime.now().plusDays(2), DeadlineStatus.COMPLETED);
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý thư viện thông minh")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(completedDeadline));

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic has a confirmed official title and the deadline is open, but a pending title change request already exists",
            input = "request = {newName: \"Hệ thống quản lý thư viện thông minh\"}",
            exception = "Đề tài đang có yêu cầu đổi tên chờ giảng viên hướng dẫn xác nhận")
    void UTC026_requestChangeTitle_pendingRequestExists_throwPendingExists() {
        ThesisTopic topic = buildTopic(520L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("Hệ thống quản lý thư viện thông minh")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(true);

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài đang có yêu cầu đổi tên chờ giảng viên hướng dẫn xác nhận")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_TITLE_PENDING_EXISTS);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible for title change, the deadline is open, and no pending request exists",
            input = "request = {newName: null}",
            exception = "Tên đề tài không được để trống")
    void UTC027_requestChangeTitle_nullName_throwTopicNameEmpty() {
        ThesisTopic topic = buildTopic(521L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder().newName(null).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên đề tài không được để trống")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NAME_EMPTY);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic is eligible for title change, the deadline is open, and no pending request exists",
            input = "request = {newName: string of 501 characters}",
            exception = "Tên đề tài không được vượt quá 500 ký tự")
    void UTC028_requestChangeTitle_nameExceeds500Chars_throwNameTooLong() {
        ThesisTopic topic = buildTopic(522L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder().newName("B".repeat(501)).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên đề tài không được vượt quá 500 ký tự")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ADVISOR_TOPIC_NAME_TOO_LONG);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // requestChangeTitle(TopicTitleSubmitRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "requestChangeTitle", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức's thesis topic already has the official title \"Hệ thống quản lý thư viện\"; the deadline is open and no pending request exists",
            input = "request = {newName: \"  hệ thống quản lý thư viện  \"}",
            exception = "Tên đề tài mới trùng với tên đề tài hiện tại")
    void UTC029_requestChangeTitle_sameNameIgnoreCase_throwNewNameUnchanged() {
        ThesisTopic topic = buildTopic(523L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleSubmitRequest request = TopicTitleSubmitRequest.builder()
                .newName("  hệ thống quản lý thư viện  ")
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.existsByThesisTopicIdAndStatus(topic.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(false);

        assertThatThrownBy(() -> topicTitleService.requestChangeTitle(request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên đề tài mới trùng với tên đề tài hiện tại")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NEW_NAME_UNCHANGED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // =========================================================
    // 3. reviewTopicTitle
    // =========================================================

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "reviewTopicTitle", type = Type.NORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending initial title request for \"Hệ thống quản lý đồ án tốt nghiệp\" exists for student Lê Trung Đức in Học kỳ 1 năm học 2025-2026; the deadline is open",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            returns = "The request is approved by Nguyễn Văn Minh with a review timestamp, the topic's official title is set to \"Hệ thống quản lý đồ án tốt nghiệp\", and the topic moves to the topic-confirmed stage",
            log = "Yêu cầu tên đề tài \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn đã được phê duyệt.")
    void UTC030_reviewTopicTitle_approveInitialTitle_updateTopicHistoryAndNotify() {
        ThesisTopic topic = buildTopic(530L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleHistory history = buildHistory(601L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));

        topicTitleService.reviewTopicTitle(history.getPublicId(), request);

        assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
        assertThat(history.getReviewer()).isEqualTo(mainLecturer);
        assertThat(history.getReviewedAt()).isNotNull();
        assertThat(topic.getName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        verify(thesisTopicRepository).save(eq(topic));
        verify(topicTitleHistoryRepository).save(eq(history));
        verify(notificationService).pushNotification(
                eq("Yêu cầu tên đề tài \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn đã được phê duyệt."),
                eq(studentAccount)
        );
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "reviewTopicTitle", type = Type.NORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending title change request from \"Hệ thống quản lý thư viện\" to \"Hệ thống quản lý thư viện thông minh\" exists at the topic-confirmed stage in Học kỳ 1 năm học 2025-2026; the deadline is open",
            input = "historyPublicId = pending title change request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            returns = "The change request is approved by Nguyễn Văn Minh, and the topic's official title is updated to \"Hệ thống quản lý thư viện thông minh\" while remaining at the topic-confirmed stage",
            log = "Yêu cầu tên đề tài \"Hệ thống quản lý thư viện thông minh\" của bạn đã được phê duyệt.")
    void UTC031_reviewTopicTitle_approveTitleChange_updateTopicNameAndNotify() {
        ThesisTopic topic = buildTopic(531L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleHistory history = buildHistory(602L, topic, "Hệ thống quản lý thư viện", "Hệ thống quản lý thư viện thông minh", TopicTitleChangeStatus.PENDING);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));

        topicTitleService.reviewTopicTitle(history.getPublicId(), request);

        assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
        assertThat(history.getReviewer()).isEqualTo(mainLecturer);
        assertThat(history.getReviewedAt()).isNotNull();
        assertThat(topic.getName()).isEqualTo("Hệ thống quản lý thư viện thông minh");
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        verify(thesisTopicRepository).save(eq(topic));
        verify(topicTitleHistoryRepository).save(eq(history));
        verify(notificationService).pushNotification(
                eq("Yêu cầu tên đề tài \"Hệ thống quản lý thư viện thông minh\" của bạn đã được phê duyệt."),
                eq(studentAccount)
        );
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "reviewTopicTitle", type = Type.NORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending initial title request for \"Hệ thống quản lý đồ án tốt nghiệp\" exists for student Lê Trung Đức; the deadline is open",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: REJECTED}",
            returns = "The request is rejected by Nguyễn Văn Minh with a review timestamp; the thesis topic's title and stage remain unchanged",
            log = "Yêu cầu tên đề tài \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn đã bị từ chối.")
    void UTC032_reviewTopicTitle_rejectRequest_updateHistoryOnlyAndNotify() {
        ThesisTopic topic = buildTopic(532L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleHistory history = buildHistory(603L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.REJECTED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));

        topicTitleService.reviewTopicTitle(history.getPublicId(), request);

        assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.REJECTED);
        assertThat(history.getReviewer()).isEqualTo(mainLecturer);
        assertThat(history.getReviewedAt()).isNotNull();
        assertThat(topic.getName()).isNull();
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
        verify(thesisTopicRepository, never()).save(any());
        verify(topicTitleHistoryRepository).save(eq(history));
        verify(notificationService).pushNotification(
                eq("Yêu cầu tên đề tài \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn đã bị từ chối."),
                eq(studentAccount)
        );
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "reviewTopicTitle", type = Type.BOUNDARY,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending initial title request exists for student Lê Trung Đức; the deadline is in extended grading status within the allowed date range",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            returns = "The request is approved during the extended grading period, updating the topic title to \"Hệ thống quản lý đồ án tốt nghiệp\" and moving to the topic-confirmed stage",
            log = "Yêu cầu tên đề tài \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn đã được phê duyệt.")
    void UTC033_reviewTopicTitle_deadlineExtendedWithinRange_approveSuccess() {
        ThesisTopic topic = buildTopic(533L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleHistory history = buildHistory(604L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        SemesterDeadline extendedDeadline = buildDeadline(
                LocalDateTime.now().minusDays(3), LocalDateTime.now().plusDays(2), DeadlineStatus.EXTENDED);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(extendedDeadline));

        topicTitleService.reviewTopicTitle(history.getPublicId(), request);

        assertThat(history.getStatus()).isEqualTo(TopicTitleChangeStatus.APPROVED);
        assertThat(topic.getName()).isEqualTo("Hệ thống quản lý đồ án tốt nghiệp");
        assertThat(topic.getCurrentStage()).isEqualTo(ThesisStage.STAGE_2_TOPIC_CONFIRMED);
        verify(thesisTopicRepository).save(eq(topic));
        verify(topicTitleHistoryRepository).save(eq(history));
        verify(notificationService).pushNotification(
                eq("Yêu cầu tên đề tài \"Hệ thống quản lý đồ án tốt nghiệp\" của bạn đã được phê duyệt."),
                eq(studentAccount)
        );
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "A pending title request exists for student Lê Trung Đức",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: null}",
            exception = "Vui lòng chọn quyết định phê duyệt hoặc từ chối")
    void UTC034_reviewTopicTitle_nullDecision_throwDecisionNull() {
        UUID historyId = UUID.fromString("10000000-0000-0000-0000-000000000605");
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(null).build();

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(historyId, request))
                .isInstanceOf(AppException.class)
                .hasMessage("Vui lòng chọn quyết định phê duyệt hoặc từ chối")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_TITLE_DECISION_NULL);
        verifyNoInteractions(topicTitleHistoryRepository, thesisTopicRepository);
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "A pending title request exists for student Lê Trung Đức",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: PENDING}",
            exception = "Quyết định chỉ được nhận giá trị APPROVED hoặc REJECTED")
    void UTC035_reviewTopicTitle_pendingDecision_throwDecisionInvalid() {
        UUID historyId = UUID.fromString("10000000-0000-0000-0000-000000000606");
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.PENDING).build();

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(historyId, request))
                .isInstanceOf(AppException.class)
                .hasMessage("Quyết định chỉ được nhận giá trị APPROVED hoặc REJECTED")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_TITLE_DECISION_INVALID);
        verifyNoInteractions(topicTitleHistoryRepository, thesisTopicRepository);
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "The currently logged-in account (Lê Trung Đức) does not belong to a lecturer",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            exception = "Tài khoản hiện tại không phải là giảng viên")
    void UTC036_reviewTopicTitle_accountNotTeacher_throwForbidden() {
        UUID historyId = UUID.fromString("10000000-0000-0000-0000-000000000607");
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(teacherService.findTeacherByEmail(studentAccount.getEmail())).willReturn(Optional.empty());

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(historyId, request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không phải là giảng viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in, and no title request matches the given identifier",
            input = "historyPublicId = non-existent title request identifier\n" +
                    "request = {decision: APPROVED}",
            exception = "Không tìm thấy yêu cầu chốt/đổi tên đề tài")
    void UTC037_reviewTopicTitle_historyNotFound_throwHistoryNotFound() {
        UUID unknownId = UUID.fromString("10000000-0000-0000-0000-000000009999");
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(unknownId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(unknownId, request))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy yêu cầu chốt/đổi tên đề tài")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_TITLE_HISTORY_NOT_FOUND);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Lan is logged in and is the co-supervisor (not the main supervisor) of student Lê Trung Đức's thesis topic",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            exception = "Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền duyệt tên đề tài")
    void UTC038_reviewTopicTitle_coSupervisorAttempt_throwForbidden() {
        ThesisTopic topic = buildTopic(534L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleHistory history = buildHistory(608L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(coLecturerAccount);
        given(teacherService.findTeacherByEmail(coLecturerAccount.getEmail())).willReturn(Optional.of(coLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Giảng viên đồng hướng dẫn chỉ có quyền xem, không có quyền duyệt tên đề tài")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC039", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Lecturer Phạm Quốc Hùng is logged in and is neither the main supervisor nor co-supervisor of student Lê Trung Đức's thesis topic",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            exception = "Bạn không có quyền xử lý yêu cầu của đề tài này")
    void UTC039_reviewTopicTitle_unrelatedSupervisor_throwForbidden() {
        ThesisTopic topic = buildTopic(535L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleHistory history = buildHistory(609L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(otherLecturerAccount);
        given(teacherService.findTeacherByEmail(otherLecturerAccount.getEmail())).willReturn(Optional.of(otherLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền xử lý yêu cầu của đề tài này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC040", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in, and the title request has already been approved previously",
            input = "historyPublicId = already approved title request of student Lê Trung Đức\n" +
                    "request = {decision: REJECTED}",
            exception = "Yêu cầu này đã được xử lý trước đó")
    void UTC040_reviewTopicTitle_alreadyProcessed_throwNotPending() {
        ThesisTopic topic = buildTopic(536L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý đồ án tốt nghiệp");
        TopicTitleHistory history = buildHistory(610L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.APPROVED);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.REJECTED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Yêu cầu này đã được xử lý trước đó")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_TITLE_NOT_PENDING);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC041", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; the pending request belongs to a thesis topic that has been disqualified",
            input = "historyPublicId = pending initial title request of disqualified topic\n" +
                    "request = {decision: APPROVED}",
            exception = "Đề tài không ở trạng thái đang thực hiện")
    void UTC041_reviewTopicTitle_topicNotInProgress_throwTopicNotInProgress() {
        ThesisTopic topic = buildTopic(537L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.DISQUALIFIED, null);
        TopicTitleHistory history = buildHistory(611L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài không ở trạng thái đang thực hiện")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_NOT_IN_PROGRESS);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC042", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; the thesis topic belongs to Học kỳ 2 năm học 2024-2025 which has already ended",
            input = "historyPublicId = pending initial title request in completed semester\n" +
                    "request = {decision: APPROVED}",
            exception = "Học kỳ không còn trong thời gian xử lý tên đề tài")
    void UTC042_reviewTopicTitle_semesterCompleted_throwForbidden() {
        ThesisTopic topic = buildTopic(538L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        topic.setSemester(completedSemester);
        TopicTitleHistory history = buildHistory(612L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Học kỳ không còn trong thời gian xử lý tên đề tài")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC043", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending title change request belongs to a thesis topic whose outline has already been approved",
            input = "historyPublicId = pending title change request at outline-approved stage\n" +
                    "request = {decision: APPROVED}",
            exception = "Đề tài không ở giai đoạn hợp lệ để thực hiện thao tác này")
    void UTC043_reviewTopicTitle_titleChangeAtStage3_throwStageInvalid() {
        ThesisTopic topic = buildTopic(539L, ThesisStage.STAGE_3_OUTLINE_APPROVED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleHistory history = buildHistory(613L, topic, "Hệ thống quản lý thư viện", "Tên đề tài mới", TopicTitleChangeStatus.PENDING);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đề tài không ở giai đoạn hợp lệ để thực hiện thao tác này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_STAGE_INVALID_FOR_TITLE);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC044", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending initial title request exists, but the deadline has no start date configured",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            exception = "Chưa cấu hình thời hạn nộp đề cương và cập nhật tên đề tài cho học kỳ này")
    void UTC044_reviewTopicTitle_deadlineMissingStartDate_throwDeadlineNotFound() {
        ThesisTopic topic = buildTopic(540L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleHistory history = buildHistory(614L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        SemesterDeadline incompleteDeadline = buildDeadline(null, LocalDateTime.now().plusDays(1), DeadlineStatus.IN_PROGRESS);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(incompleteDeadline));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Chưa cấu hình thời hạn nộp đề cương và cập nhật tên đề tài cho học kỳ này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC045", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending initial title request exists, and the confirmation deadline has not started yet",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            exception = "Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
    void UTC045_reviewTopicTitle_deadlineNotStarted_throwDeadlineClosed() {
        ThesisTopic topic = buildTopic(541L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleHistory history = buildHistory(615L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        SemesterDeadline futureDeadline = buildDeadline(
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(7), DeadlineStatus.NOT_STARTED);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(futureDeadline));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Thời hạn nộp đề cương và cập nhật tên đề tài chưa mở hoặc đã kết thúc")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_DEADLINE_CLOSED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC046", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending initial title request exists, and the confirmation deadline has already expired",
            input = "historyPublicId = pending initial title request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            exception = "Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm")
    void UTC046_reviewTopicTitle_gradingExpiredForInitialConfirmation_throwGradingClosed() {
        ThesisTopic topic = buildTopic(542L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        TopicTitleHistory history = buildHistory(616L, topic, null, "Hệ thống quản lý đồ án tốt nghiệp", TopicTitleChangeStatus.PENDING);
        SemesterDeadline expiredDeadline = buildDeadline(
                LocalDateTime.now().minusDays(10), LocalDateTime.now().minusMinutes(5), DeadlineStatus.IN_PROGRESS);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(expiredDeadline));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_GRADING_CLOSED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)
    @Test
    @UnitTestCase(id = "UTC047", method = "reviewTopicTitle", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; a pending title change request exists, and the confirmation deadline is marked as completed",
            input = "historyPublicId = pending title change request of student Lê Trung Đức\n" +
                    "request = {decision: APPROVED}",
            exception = "Đã quá thời hạn giảng viên xác nhận yêu cầu đổi tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm")
    void UTC047_reviewTopicTitle_deadlineCompletedForTitleChange_throwGradingClosed() {
        ThesisTopic topic = buildTopic(543L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleHistory history = buildHistory(617L, topic, "Hệ thống quản lý thư viện", "Hệ thống quản lý thư viện thông minh", TopicTitleChangeStatus.PENDING);
        SemesterDeadline completedDeadline = buildDeadline(
                LocalDateTime.now().minusDays(5), LocalDateTime.now().plusDays(1), DeadlineStatus.COMPLETED);
        TopicTitleReviewRequest request = TopicTitleReviewRequest.builder().decision(TopicTitleChangeStatus.APPROVED).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(topicTitleHistoryRepository.findByPublicId(history.getPublicId())).willReturn(Optional.of(history));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(completedDeadline));

        assertThatThrownBy(() -> topicTitleService.reviewTopicTitle(history.getPublicId(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Đã quá thời hạn giảng viên xác nhận yêu cầu đổi tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TOPIC_CONFIRMATION_GRADING_CLOSED);
        verify(topicTitleHistoryRepository, never()).save(any());
    }

    // =========================================================
    // 4. getMyTopicAndHistory
    // =========================================================

    // getMyTopicAndHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC048", method = "getMyTopicAndHistory", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a thesis topic with 1 title history record in ongoing Học kỳ 1 năm học 2025-2026; the outline and title confirmation deadline is open",
            input = "semesterPublicId = null",
            returns = "The student's topic overview for Học kỳ 1 năm học 2025-2026 is returned with 1 history entry marked as non-reviewable and deadline status \"OPEN\" (active)")
    void UTC048_getMyTopicAndHistory_defaultOngoingSemesterOpenDeadline_returnOverview() {
        ThesisTopic topic = buildTopic(548L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleHistory history = buildHistory(620L, topic, null, "Hệ thống quản lý thư viện", TopicTitleChangeStatus.APPROVED);
        TopicTitleHistoryResponse historyResp = TopicTitleHistoryResponse.builder()
                .publicId(history.getPublicId())
                .newName("Hệ thống quản lý thư viện")
                .canReview(false)
                .build();
        StudentTopicOverviewResponse expectedOverview = StudentTopicOverviewResponse.builder()
                .topicPublicId(topic.getPublicId())
                .officialName("Hệ thống quản lý thư viện")
                .deadlineStatus("OPEN")
                .deadlineActive(true)
                .histories(List.of(historyResp))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));
        given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId()))
                .willReturn(List.of(history));
        given(topicTitleMapping.toResponse(eq(history), eq(false))).willReturn(historyResp);
        given(topicTitleMapping.toOverviewResponse(eq(topic), eq(List.of(historyResp)), any())).willReturn(expectedOverview);

        StudentTopicOverviewResponse result = topicTitleService.getMyTopicAndHistory(null);

        assertThat(result).isSameAs(expectedOverview);
        verify(topicTitleMapping).toResponse(eq(history), eq(false));
        ArgumentCaptor<OutlineDeadlineHelper.DeadlineSnapshot> deadlineCaptor =
                ArgumentCaptor.forClass(OutlineDeadlineHelper.DeadlineSnapshot.class);
        verify(topicTitleMapping).toOverviewResponse(eq(topic), eq(List.of(historyResp)), deadlineCaptor.capture());
        assertThat(deadlineCaptor.getValue().deadlineStatus()).isEqualTo("OPEN");
        assertThat(deadlineCaptor.getValue().deadlineActive()).isTrue();
        assertThat(deadlineCaptor.getValue().deadlineName()).isEqualTo("Nộp đề cương và cập nhật tên đề tài");
    }

    // getMyTopicAndHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC049", method = "getMyTopicAndHistory", type = Type.NORMAL,
            precondition = "Student Lê Trung Đức has a thesis topic with 1 title history record in Học kỳ 2 năm học 2024-2025; the deadline is in extended grading status within the date range",
            input = "semesterPublicId = Học kỳ 2 năm học 2024-2025",
            returns = "The student's topic overview for Học kỳ 2 năm học 2024-2025 is returned with 1 history entry marked as non-reviewable and deadline status \"EXTENDED\" (active)")
    void UTC049_getMyTopicAndHistory_specificSemesterExtendedDeadline_returnOverview() {
        ThesisTopic topic = buildTopic(549L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        topic.setSemester(completedSemester);
        TopicTitleHistory history = buildHistory(621L, topic, null, "Hệ thống quản lý thư viện", TopicTitleChangeStatus.APPROVED);
        TopicTitleHistoryResponse historyResp = TopicTitleHistoryResponse.builder().publicId(history.getPublicId()).canReview(false).build();
        SemesterDeadline extendedDeadline = buildDeadline(
                LocalDateTime.now().minusDays(2), LocalDateTime.now().plusDays(3), DeadlineStatus.EXTENDED);
        StudentTopicOverviewResponse expectedOverview = StudentTopicOverviewResponse.builder()
                .topicPublicId(topic.getPublicId())
                .deadlineStatus("EXTENDED")
                .deadlineActive(true)
                .histories(List.of(historyResp))
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(completedSemester.getPublicId())).willReturn(completedSemester);
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), completedSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(completedSemester.getId())).willReturn(Optional.of(extendedDeadline));
        given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId()))
                .willReturn(List.of(history));
        given(topicTitleMapping.toResponse(eq(history), eq(false))).willReturn(historyResp);
        given(topicTitleMapping.toOverviewResponse(eq(topic), eq(List.of(historyResp)), any())).willReturn(expectedOverview);

        StudentTopicOverviewResponse result = topicTitleService.getMyTopicAndHistory(completedSemester.getPublicId());

        assertThat(result).isSameAs(expectedOverview);
        verify(semesterService).getSemesterEntity(eq(completedSemester.getPublicId()));
        verify(topicTitleMapping).toResponse(eq(history), eq(false));
        ArgumentCaptor<OutlineDeadlineHelper.DeadlineSnapshot> deadlineCaptor =
                ArgumentCaptor.forClass(OutlineDeadlineHelper.DeadlineSnapshot.class);
        verify(topicTitleMapping).toOverviewResponse(eq(topic), eq(List.of(historyResp)), deadlineCaptor.capture());
        assertThat(deadlineCaptor.getValue().deadlineStatus()).isEqualTo("EXTENDED");
        assertThat(deadlineCaptor.getValue().deadlineActive()).isTrue();
    }

    // getMyTopicAndHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC050", method = "getMyTopicAndHistory", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has no thesis topic in ongoing Học kỳ 1 năm học 2025-2026, and the outline and title confirmation deadline is not configured",
            input = "semesterPublicId = null",
            returns = "An overview with no thesis topic, an empty history list, and deadline status \"NOT_CONFIGURED\" is returned")
    void UTC050_getMyTopicAndHistory_noTopicAndNoDeadline_returnEmptyOverviewNotConfigured() {
        StudentTopicOverviewResponse expectedOverview = StudentTopicOverviewResponse.builder()
                .deadlineStatus("NOT_CONFIGURED")
                .histories(List.of())
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.empty());
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.empty());
        given(topicTitleMapping.toOverviewResponse(isNull(), eq(List.of()), any())).willReturn(expectedOverview);

        StudentTopicOverviewResponse result = topicTitleService.getMyTopicAndHistory(null);

        assertThat(result).isSameAs(expectedOverview);
        verifyNoInteractions(topicTitleHistoryRepository);
        ArgumentCaptor<OutlineDeadlineHelper.DeadlineSnapshot> deadlineCaptor =
                ArgumentCaptor.forClass(OutlineDeadlineHelper.DeadlineSnapshot.class);
        verify(topicTitleMapping).toOverviewResponse(isNull(), eq(List.of()), deadlineCaptor.capture());
        assertThat(deadlineCaptor.getValue().deadlineStatus()).isEqualTo("NOT_CONFIGURED");
        assertThat(deadlineCaptor.getValue().deadlineActive()).isNull();
    }

    // getMyTopicAndHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC051", method = "getMyTopicAndHistory", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has a thesis topic with no title history in Học kỳ 1 năm học 2025-2026, and the confirmation deadline has not started yet",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "The student's topic overview is returned with an empty history list and deadline status \"NOT_STARTED\" (active)")
    void UTC051_getMyTopicAndHistory_emptyHistoryAndNotStartedDeadline_returnNotStarted() {
        ThesisTopic topic = buildTopic(551L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        SemesterDeadline futureDeadline = buildDeadline(
                LocalDateTime.now().plusDays(2), LocalDateTime.now().plusDays(10), DeadlineStatus.NOT_STARTED);
        StudentTopicOverviewResponse expectedOverview = StudentTopicOverviewResponse.builder()
                .topicPublicId(topic.getPublicId())
                .deadlineStatus("NOT_STARTED")
                .deadlineActive(true)
                .histories(List.of())
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(futureDeadline));
        given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId()))
                .willReturn(List.of());
        given(topicTitleMapping.toOverviewResponse(eq(topic), eq(List.of()), any())).willReturn(expectedOverview);

        StudentTopicOverviewResponse result = topicTitleService.getMyTopicAndHistory(ongoingSemester.getPublicId());

        assertThat(result).isSameAs(expectedOverview);
        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        ArgumentCaptor<OutlineDeadlineHelper.DeadlineSnapshot> deadlineCaptor =
                ArgumentCaptor.forClass(OutlineDeadlineHelper.DeadlineSnapshot.class);
        verify(topicTitleMapping).toOverviewResponse(eq(topic), eq(List.of()), deadlineCaptor.capture());
        assertThat(deadlineCaptor.getValue().deadlineStatus()).isEqualTo("NOT_STARTED");
        assertThat(deadlineCaptor.getValue().deadlineActive()).isTrue();
    }

    // getMyTopicAndHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC052", method = "getMyTopicAndHistory", type = Type.BOUNDARY,
            precondition = "Student Lê Trung Đức has a thesis topic in Học kỳ 1 năm học 2025-2026, and the confirmation deadline is marked as completed",
            input = "semesterPublicId = Học kỳ 1 năm học 2025-2026",
            returns = "The student's topic overview is returned with deadline status \"CLOSED\" (active)")
    void UTC052_getMyTopicAndHistory_completedDeadline_returnClosed() {
        ThesisTopic topic = buildTopic(552L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        SemesterDeadline completedDeadline = buildDeadline(
                LocalDateTime.now().minusDays(5), LocalDateTime.now().plusDays(1), DeadlineStatus.COMPLETED);
        StudentTopicOverviewResponse expectedOverview = StudentTopicOverviewResponse.builder()
                .topicPublicId(topic.getPublicId())
                .deadlineStatus("CLOSED")
                .deadlineActive(true)
                .histories(List.of())
                .build();

        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.getSemesterEntity(ongoingSemester.getPublicId())).willReturn(ongoingSemester);
        given(thesisTopicRepository.findByStudentAccountIdAndSemesterId(studentAccount.getId(), ongoingSemester.getId()))
                .willReturn(Optional.of(topic));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(completedDeadline));
        given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId()))
                .willReturn(List.of());
        given(topicTitleMapping.toOverviewResponse(eq(topic), eq(List.of()), any())).willReturn(expectedOverview);

        StudentTopicOverviewResponse result = topicTitleService.getMyTopicAndHistory(ongoingSemester.getPublicId());

        assertThat(result).isSameAs(expectedOverview);
        verify(semesterService).getSemesterEntity(eq(ongoingSemester.getPublicId()));
        ArgumentCaptor<OutlineDeadlineHelper.DeadlineSnapshot> deadlineCaptor =
                ArgumentCaptor.forClass(OutlineDeadlineHelper.DeadlineSnapshot.class);
        verify(topicTitleMapping).toOverviewResponse(eq(topic), eq(List.of()), deadlineCaptor.capture());
        assertThat(deadlineCaptor.getValue().deadlineStatus()).isEqualTo("CLOSED");
        assertThat(deadlineCaptor.getValue().deadlineActive()).isTrue();
    }

    // getMyTopicAndHistory(UUID semesterPublicId)
    @Test
    @UnitTestCase(id = "UTC053", method = "getMyTopicAndHistory", type = Type.ABNORMAL,
            precondition = "Student Lê Trung Đức is logged in, and no semester is currently ongoing",
            input = "semesterPublicId = null",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC053_getMyTopicAndHistory_noOngoingSemester_throwCurrentSemesterNotFound() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of());

        assertThatThrownBy(() -> topicTitleService.getMyTopicAndHistory(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
        verifyNoInteractions(thesisTopicRepository, topicTitleHistoryRepository);
    }

    // =========================================================
    // 5. getRequestsForSupervisor
    // =========================================================

    // getRequestsForSupervisor(UUID semesterPublicId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC054", method = "getRequestsForSupervisor", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn Minh is logged in; in ongoing Học kỳ 1 năm học 2025-2026 there are 2 pending requests: 1 for a topic where Nguyễn Văn Minh is the main supervisor and 1 where Nguyễn Văn Minh is the co-supervisor",
            input = "semesterPublicId = null\n" +
                    "status = PENDING",
            returns = "The returned list contains 2 pending requests: the main-supervised topic request is marked as reviewable and the co-supervised topic request is marked as non-reviewable")
    void UTC054_getRequestsForSupervisor_defaultSemesterAndPending_setCanReviewByRole() {
        ThesisTopic mainTopic = buildTopic(554L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        ThesisTopic coTopic = ThesisTopic.builder()
                .id(555L)
                .publicId(UUID.fromString("00000000-0000-0000-0000-000000000555"))
                .student(student)
                .lecturer(otherLecturer)
                .coLecturer(mainLecturer)
                .semester(ongoingSemester)
                .currentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED)
                .status(TopicStatus.IN_PROGRESS)
                .build();
        TopicTitleHistory hMain = buildHistory(630L, mainTopic, null, "Đề tài 1", TopicTitleChangeStatus.PENDING);
        TopicTitleHistory hCo = buildHistory(631L, coTopic, null, "Đề tài 2", TopicTitleChangeStatus.PENDING);
        TopicTitleHistoryResponse respMain = TopicTitleHistoryResponse.builder().publicId(hMain.getPublicId()).canReview(true).build();
        TopicTitleHistoryResponse respCo = TopicTitleHistoryResponse.builder().publicId(hCo.getPublicId()).canReview(false).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(topicTitleHistoryRepository.findForAdvisorView(mainLecturer.getId(), ongoingSemester.getPublicId(), TopicTitleChangeStatus.PENDING))
                .willReturn(List.of(hMain, hCo));
        given(topicTitleMapping.toResponse(eq(hMain), eq(true))).willReturn(respMain);
        given(topicTitleMapping.toResponse(eq(hCo), eq(false))).willReturn(respCo);

        List<TopicTitleHistoryResponse> result = topicTitleService.getRequestsForSupervisor(null, TopicTitleChangeStatus.PENDING);

        assertThat(result).containsExactly(respMain, respCo);
        verify(topicTitleHistoryRepository).findForAdvisorView(
                eq(mainLecturer.getId()), eq(ongoingSemester.getPublicId()), eq(TopicTitleChangeStatus.PENDING));
        verify(topicTitleMapping).toResponse(eq(hMain), eq(true));
        verify(topicTitleMapping).toResponse(eq(hCo), eq(false));
    }

    // getRequestsForSupervisor(UUID semesterPublicId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC055", method = "getRequestsForSupervisor", type = Type.NORMAL,
            precondition = "Lecturer Nguyễn Văn Minh is logged in; in Học kỳ 2 năm học 2024-2025 there is 1 title request under main supervision",
            input = "semesterPublicId = Học kỳ 2 năm học 2024-2025\n" +
                    "status = null",
            returns = "All title requests across all statuses for Học kỳ 2 năm học 2024-2025 are returned (1 reviewable request)")
    void UTC055_getRequestsForSupervisor_specificSemesterAndNullStatus_returnAllRequests() {
        ThesisTopic topic = buildTopic(556L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Đề tài cũ");
        topic.setSemester(completedSemester);
        TopicTitleHistory history = buildHistory(632L, topic, null, "Đề tài cũ", TopicTitleChangeStatus.APPROVED);
        TopicTitleHistoryResponse resp = TopicTitleHistoryResponse.builder().publicId(history.getPublicId()).canReview(true).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(semesterService.getSemesterEntity(completedSemester.getPublicId())).willReturn(completedSemester);
        given(topicTitleHistoryRepository.findForAdvisorView(mainLecturer.getId(), completedSemester.getPublicId(), null))
                .willReturn(List.of(history));
        given(topicTitleMapping.toResponse(eq(history), eq(true))).willReturn(resp);

        List<TopicTitleHistoryResponse> result = topicTitleService.getRequestsForSupervisor(completedSemester.getPublicId(), null);

        assertThat(result).containsExactly(resp);
        verify(semesterService).getSemesterEntity(eq(completedSemester.getPublicId()));
        verify(topicTitleHistoryRepository).findForAdvisorView(
                eq(mainLecturer.getId()), eq(completedSemester.getPublicId()), isNull());
    }

    // getRequestsForSupervisor(UUID semesterPublicId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC056", method = "getRequestsForSupervisor", type = Type.BOUNDARY,
            precondition = "Lecturer Nguyễn Văn Minh is logged in; no approved title requests exist in Học kỳ 1 năm học 2025-2026",
            input = "semesterPublicId = null\n" +
                    "status = APPROVED",
            returns = "An empty list is returned")
    void UTC056_getRequestsForSupervisor_noMatchingRequests_returnEmptyList() {
        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(topicTitleHistoryRepository.findForAdvisorView(mainLecturer.getId(), ongoingSemester.getPublicId(), TopicTitleChangeStatus.APPROVED))
                .willReturn(List.of());

        List<TopicTitleHistoryResponse> result = topicTitleService.getRequestsForSupervisor(null, TopicTitleChangeStatus.APPROVED);

        assertThat(result).isEmpty();
        verify(topicTitleHistoryRepository).findForAdvisorView(
                eq(mainLecturer.getId()), eq(ongoingSemester.getPublicId()), eq(TopicTitleChangeStatus.APPROVED));
        verifyNoInteractions(topicTitleMapping);
    }

    // getRequestsForSupervisor(UUID semesterPublicId, TopicTitleChangeStatus status)
    @Test
    @UnitTestCase(id = "UTC057", method = "getRequestsForSupervisor", type = Type.ABNORMAL,
            precondition = "The currently logged-in account (Lê Trung Đức) does not belong to a lecturer",
            input = "semesterPublicId = null\n" +
                    "status = PENDING",
            exception = "Tài khoản hiện tại không phải là giảng viên")
    void UTC057_getRequestsForSupervisor_notTeacher_throwForbidden() {
        given(authenticationService.getAccountInfo()).willReturn(studentAccount);
        given(teacherService.findTeacherByEmail(studentAccount.getEmail())).willReturn(Optional.empty());

        assertThatThrownBy(() -> topicTitleService.getRequestsForSupervisor(null, TopicTitleChangeStatus.PENDING))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản hiện tại không phải là giảng viên")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoInteractions(topicTitleHistoryRepository);
    }

    // =========================================================
    // 6. getTopicHistoryForSupervisor
    // =========================================================

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC058", method = "getTopicHistoryForSupervisor", type = Type.NORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; student Lê Trung Đức's thesis topic has 2 title history records",
            input = "topicPublicId = thesis topic of student Lê Trung Đức",
            returns = "The returned list contains 2 title history records, both marked as reviewable")
    void UTC058_getTopicHistoryForSupervisor_mainSupervisor_returnHistoryWithCanReviewTrue() {
        ThesisTopic topic = buildTopic(558L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Tên mới");
        TopicTitleHistory h1 = buildHistory(640L, topic, "Tên cũ", "Tên mới", TopicTitleChangeStatus.APPROVED);
        TopicTitleHistory h2 = buildHistory(641L, topic, null, "Tên cũ", TopicTitleChangeStatus.APPROVED);
        TopicTitleHistoryResponse r1 = TopicTitleHistoryResponse.builder().publicId(h1.getPublicId()).canReview(true).build();
        TopicTitleHistoryResponse r2 = TopicTitleHistoryResponse.builder().publicId(h2.getPublicId()).canReview(true).build();

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(thesisTopicRepository.findByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId()))
                .willReturn(List.of(h1, h2));
        given(topicTitleMapping.toResponse(eq(h1), eq(true))).willReturn(r1);
        given(topicTitleMapping.toResponse(eq(h2), eq(true))).willReturn(r2);

        List<TopicTitleHistoryResponse> result = topicTitleService.getTopicHistoryForSupervisor(topic.getPublicId());

        assertThat(result).containsExactly(r1, r2);
        verify(thesisTopicRepository).findByPublicId(eq(topic.getPublicId()));
        verify(topicTitleMapping).toResponse(eq(h1), eq(true));
        verify(topicTitleMapping).toResponse(eq(h2), eq(true));
    }

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC059", method = "getTopicHistoryForSupervisor", type = Type.NORMAL,
            precondition = "Co-supervisor Trần Thị Lan is logged in; student Lê Trung Đức's thesis topic has 1 title history record",
            input = "topicPublicId = thesis topic of student Lê Trung Đức",
            returns = "The returned list contains 1 title history record marked as non-reviewable")
    void UTC059_getTopicHistoryForSupervisor_coSupervisor_returnHistoryWithCanReviewFalse() {
        ThesisTopic topic = buildTopic(559L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");
        TopicTitleHistory h1 = buildHistory(642L, topic, null, "Hệ thống quản lý thư viện", TopicTitleChangeStatus.APPROVED);
        TopicTitleHistoryResponse r1 = TopicTitleHistoryResponse.builder().publicId(h1.getPublicId()).canReview(false).build();

        given(authenticationService.getAccountInfo()).willReturn(coLecturerAccount);
        given(teacherService.findTeacherByEmail(coLecturerAccount.getEmail())).willReturn(Optional.of(coLecturer));
        given(thesisTopicRepository.findByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId()))
                .willReturn(List.of(h1));
        given(topicTitleMapping.toResponse(eq(h1), eq(false))).willReturn(r1);

        List<TopicTitleHistoryResponse> result = topicTitleService.getTopicHistoryForSupervisor(topic.getPublicId());

        assertThat(result).containsExactly(r1);
        verify(thesisTopicRepository).findByPublicId(eq(topic.getPublicId()));
        verify(topicTitleMapping).toResponse(eq(h1), eq(false));
    }

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC060", method = "getTopicHistoryForSupervisor", type = Type.BOUNDARY,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in; student Lê Trung Đức's thesis topic has no title history records yet",
            input = "topicPublicId = thesis topic of student Lê Trung Đức",
            returns = "An empty list is returned")
    void UTC060_getTopicHistoryForSupervisor_emptyHistory_returnEmptyList() {
        ThesisTopic topic = buildTopic(560L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(thesisTopicRepository.findByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));
        given(topicTitleHistoryRepository.findAllByThesisTopicIdOrderByRequestedAtDesc(topic.getId()))
                .willReturn(List.of());

        List<TopicTitleHistoryResponse> result = topicTitleService.getTopicHistoryForSupervisor(topic.getPublicId());

        assertThat(result).isEmpty();
        verify(thesisTopicRepository).findByPublicId(eq(topic.getPublicId()));
        verifyNoInteractions(topicTitleMapping);
    }

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC061", method = "getTopicHistoryForSupervisor", type = Type.ABNORMAL,
            precondition = "Main supervisor Nguyễn Văn Minh is logged in, and no thesis topic matches the given identifier",
            input = "topicPublicId = non-existent thesis topic identifier",
            exception = "Không tìm thấy đề tài đồ án")
    void UTC061_getTopicHistoryForSupervisor_topicNotFound_throwThesisTopicNotFound() {
        UUID unknownTopicId = UUID.fromString("00000000-0000-0000-0000-000000009999");

        given(authenticationService.getAccountInfo()).willReturn(mainLecturerAccount);
        given(teacherService.findTeacherByEmail(mainLecturerAccount.getEmail())).willReturn(Optional.of(mainLecturer));
        given(thesisTopicRepository.findByPublicId(unknownTopicId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> topicTitleService.getTopicHistoryForSupervisor(unknownTopicId))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy đề tài đồ án")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.THESIS_TOPIC_NOT_FOUND);
        verifyNoInteractions(topicTitleHistoryRepository);
    }

    // getTopicHistoryForSupervisor(UUID topicPublicId)
    @Test
    @UnitTestCase(id = "UTC062", method = "getTopicHistoryForSupervisor", type = Type.ABNORMAL,
            precondition = "Lecturer Phạm Quốc Hùng is logged in and is neither the main supervisor nor co-supervisor of student Lê Trung Đức's thesis topic",
            input = "topicPublicId = thesis topic of student Lê Trung Đức",
            exception = "Bạn không có quyền truy cập thông tin đề tài này")
    void UTC062_getTopicHistoryForSupervisor_unrelatedSupervisor_throwForbidden() {
        ThesisTopic topic = buildTopic(562L, ThesisStage.STAGE_2_TOPIC_CONFIRMED, TopicStatus.IN_PROGRESS, "Hệ thống quản lý thư viện");

        given(authenticationService.getAccountInfo()).willReturn(otherLecturerAccount);
        given(teacherService.findTeacherByEmail(otherLecturerAccount.getEmail())).willReturn(Optional.of(otherLecturer));
        given(thesisTopicRepository.findByPublicId(topic.getPublicId())).willReturn(Optional.of(topic));

        assertThatThrownBy(() -> topicTitleService.getTopicHistoryForSupervisor(topic.getPublicId()))
                .isInstanceOf(AppException.class)
                .hasMessage("Bạn không có quyền truy cập thông tin đề tài này")
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORBIDDEN);
        verifyNoInteractions(topicTitleHistoryRepository);
    }

    // =========================================================
    // 7. processExpiredTopicConfirmationDeadlines
    // =========================================================

    // processExpiredTopicConfirmationDeadlines()
    @Test
    @UnitTestCase(id = "UTC063", method = "processExpiredTopicConfirmationDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and its title confirmation deadline has expired; 2 unconfirmed topics exist: student Lê Trung Đức's topic has no pending request, while the second topic has a pending request",
            input = "N/A",
            returns = "Student Lê Trung Đức's topic is disqualified with reason \"Không chốt tên đề tài đúng hạn\" and saved; the topic with a pending request is skipped and remains in progress",
            log = "Đã hết hạn chốt tên đề tài. Đồ án của bạn đã bị đình chỉ do không chốt tên đề tài đúng hạn.")
    void UTC063_processExpiredTopicConfirmationDeadlines_expiredWithPendingAndNonPending_disqualifyNonPendingOnly() {
        SemesterDeadline expiredDeadline = buildDeadline(
                LocalDateTime.now().minusDays(10), LocalDateTime.now().minusHours(1), DeadlineStatus.IN_PROGRESS);
        ThesisTopic topicNoPending = buildTopic(563L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        ThesisTopic topicWithPending = buildTopic(564L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(expiredDeadline));
        given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(Set.of(topicWithPending.getId()));
        given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                .willReturn(List.of(topicNoPending, topicWithPending));

        topicTitleService.processExpiredTopicConfirmationDeadlines();

        assertThat(topicNoPending.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topicNoPending.getDisqualificationReason()).isEqualTo("Không chốt tên đề tài đúng hạn");
        assertThat(topicWithPending.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        assertThat(topicWithPending.getDisqualificationReason()).isNull();

        verify(thesisTopicRepository).save(eq(topicNoPending));
        verify(thesisTopicRepository, never()).save(eq(topicWithPending));
        verify(notificationService).pushNotification(
                eq("Đã hết hạn chốt tên đề tài. Đồ án của bạn đã bị đình chỉ do không chốt tên đề tài đúng hạn."),
                eq(studentAccount)
        );
    }

    // processExpiredTopicConfirmationDeadlines()
    @Test
    @UnitTestCase(id = "UTC064", method = "processExpiredTopicConfirmationDeadlines", type = Type.NORMAL,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and its deadline has switched to extended grading status (student submission closed); student Lê Trung Đức's topic has no confirmed title and no pending request",
            input = "N/A",
            returns = "Student Lê Trung Đức's topic is disqualified with reason \"Không chốt tên đề tài đúng hạn\" and saved",
            log = "Đã hết hạn chốt tên đề tài. Đồ án của bạn đã bị đình chỉ do không chốt tên đề tài đúng hạn.")
    void UTC064_processExpiredTopicConfirmationDeadlines_extendedDeadline_disqualifyTopicAndNotify() {
        SemesterDeadline extendedDeadline = buildDeadline(
                LocalDateTime.now().minusDays(5), LocalDateTime.now().plusDays(2), DeadlineStatus.EXTENDED);
        ThesisTopic topic = buildTopic(565L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(extendedDeadline));
        given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(Set.of());
        given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                .willReturn(List.of(topic));

        topicTitleService.processExpiredTopicConfirmationDeadlines();

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topic.getDisqualificationReason()).isEqualTo("Không chốt tên đề tài đúng hạn");
        verify(thesisTopicRepository).save(eq(topic));
        verify(notificationService).pushNotification(
                eq("Đã hết hạn chốt tên đề tài. Đồ án của bạn đã bị đình chỉ do không chốt tên đề tài đúng hạn."),
                eq(studentAccount)
        );
    }

    // processExpiredTopicConfirmationDeadlines()
    @Test
    @UnitTestCase(id = "UTC065", method = "processExpiredTopicConfirmationDeadlines", type = Type.BOUNDARY,
            precondition = "No semester is currently ongoing",
            input = "N/A",
            returns = "Processing stops immediately without checking any deadlines or disqualifying any topics")
    void UTC065_processExpiredTopicConfirmationDeadlines_noOngoingSemesters_doNothing() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of());

        topicTitleService.processExpiredTopicConfirmationDeadlines();

        verifyNoInteractions(deadlineCheckService, topicTitleHistoryRepository, thesisTopicRepository, notificationService);
    }

    // processExpiredTopicConfirmationDeadlines()
    @Test
    @UnitTestCase(id = "UTC066", method = "processExpiredTopicConfirmationDeadlines", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and its title confirmation deadline is still open for student submission",
            input = "N/A",
            returns = "The semester is skipped without scanning or disqualifying any topics")
    void UTC066_processExpiredTopicConfirmationDeadlines_deadlineStillOpen_skipSemester() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(openDeadline()));

        topicTitleService.processExpiredTopicConfirmationDeadlines();

        verifyNoInteractions(topicTitleHistoryRepository, thesisTopicRepository, notificationService);
    }

    // processExpiredTopicConfirmationDeadlines()
    @Test
    @UnitTestCase(id = "UTC067", method = "processExpiredTopicConfirmationDeadlines", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing, but the title confirmation deadline has not been configured",
            input = "N/A",
            returns = "The semester is skipped without scanning or disqualifying any topics")
    void UTC067_processExpiredTopicConfirmationDeadlines_deadlineNotConfigured_skipSemester() {
        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.empty());

        topicTitleService.processExpiredTopicConfirmationDeadlines();

        verifyNoInteractions(topicTitleHistoryRepository, thesisTopicRepository, notificationService);
    }

    // processExpiredTopicConfirmationDeadlines()
    @Test
    @UnitTestCase(id = "UTC068", method = "processExpiredTopicConfirmationDeadlines", type = Type.BOUNDARY,
            precondition = "Học kỳ 1 năm học 2025-2026 is ongoing and its title confirmation deadline has expired; an unconfirmed topic without a pending request has no linked student record",
            input = "N/A",
            returns = "The topic is disqualified with reason \"Không chốt tên đề tài đúng hạn\" and saved without sending a notification")
    void UTC068_processExpiredTopicConfirmationDeadlines_topicWithoutStudent_disqualifyWithoutNotification() {
        SemesterDeadline expiredDeadline = buildDeadline(
                LocalDateTime.now().minusDays(10), LocalDateTime.now().minusHours(1), DeadlineStatus.IN_PROGRESS);
        ThesisTopic topic = buildTopic(568L, ThesisStage.STAGE_1_ADVISOR_ASSIGNED, TopicStatus.IN_PROGRESS, null);
        topic.setStudent(null);

        given(semesterService.findOngoingSemesterEntities()).willReturn(List.of(ongoingSemester));
        given(deadlineCheckService.getSvNopDeCuongDeadline(ongoingSemester.getId())).willReturn(Optional.of(expiredDeadline));
        given(topicTitleHistoryRepository.findTopicIdsWithStatusInSemester(ongoingSemester.getId(), TopicTitleChangeStatus.PENDING))
                .willReturn(Set.of());
        given(thesisTopicRepository.findStage1TopicsForConfirmationScan(ongoingSemester.getId()))
                .willReturn(List.of(topic));

        topicTitleService.processExpiredTopicConfirmationDeadlines();

        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topic.getDisqualificationReason()).isEqualTo("Không chốt tên đề tài đúng hạn");
        verify(thesisTopicRepository).save(eq(topic));
        verifyNoInteractions(notificationService);
    }
}
