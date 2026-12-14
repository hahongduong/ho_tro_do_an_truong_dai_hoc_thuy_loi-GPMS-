package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.defense.entity.DefenseAssignment;
import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;
import com.example.tlu_gpms_system.features.defense.entity.DefenseRevision;
import com.example.tlu_gpms_system.features.defense.enums.RevisionStatus;
import com.example.tlu_gpms_system.features.defense.event.DefenseRevisionEvent;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseRevisionReviewRequest;
import com.example.tlu_gpms_system.features.defense.repository.DefenseRevisionRepository;
import com.example.tlu_gpms_system.features.defense.service.CouncilPermissionService;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.outline.service.ThesisTopicService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Job quét hạn nộp lại báo cáo sau bảo vệ (processRevisionDeadlines):
 * hết mốc mà bản sửa chưa được duyệt thì đề tài phải chuyển DISQUALIFIED (không đạt).
 */
@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseRevisionServiceImplTest {

    private static final Long SEMESTER_ID = 11L;
    private static final Long REVISION_ID = 501L;

    @Mock
    private DefenseRevisionRepository revisionRepository;
    @Mock
    private DeadlineCheckService deadlineCheckService;
    @Mock
    private ThesisTopicService thesisTopicService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private PlatformTransactionManager transactionManager;
    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private AccountQueryService accountQueryService;
    @Mock
    private CouncilPermissionService councilPermissionService;

    @InjectMocks
    private DefenseRevisionServiceImpl defenseRevisionService;

    private ThesisTopic topic;
    private DefenseRevision revision;

    @BeforeEach
    void setUp() {
        Semester semester = Semester.builder().id(SEMESTER_ID).build();
        DefenseCouncil council = DefenseCouncil.builder().semester(semester).build();
        topic = ThesisTopic.builder().id(301L).status(TopicStatus.IN_PROGRESS).build();
        DefenseAssignment assignment = DefenseAssignment.builder().council(council).thesisTopic(topic).build();
        revision = DefenseRevision.builder()
                .id(REVISION_ID)
                .defenseAssignment(assignment)
                .deadlineNotified(true)
                .build();

        // TransactionTemplate chạy callback thật trên transaction giả
        // lenient: các case reviewRevision không dùng job quét hạn
        lenient().when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        lenient().when(revisionRepository.findIdsByStatusIn(any())).thenReturn(List.of(REVISION_ID));
        lenient().when(revisionRepository.findByIdForUpdate(REVISION_ID)).thenReturn(Optional.of(revision));
    }

    private void givenDeadlineEnded(int hoursAgo) {
        LocalDateTime now = LocalDateTime.now();
        given(deadlineCheckService.getHoanThienHoSoSauBaoVeDeadline(SEMESTER_ID)).willReturn(Optional.of(
                SemesterDeadline.builder().startDate(now.minusDays(10)).endDate(now.minusHours(hoursAgo)).build()));
    }

    private void givenDeadlineExtended(int daysLeft) {
        LocalDateTime now = LocalDateTime.now();
        given(deadlineCheckService.getHoanThienHoSoSauBaoVeDeadline(SEMESTER_ID)).willReturn(Optional.of(
                SemesterDeadline.builder().startDate(now.minusDays(10)).endDate(now.plusDays(daysLeft)).build()));
    }

    // processRevisionDeadlines()
    @Test
    @UnitTestCase(id = "UTC001", method = "processRevisionDeadlines", type = Type.NORMAL,
            precondition = "Student Lê Quốc Bảo was required to revise the report after defense but never submitted; the post-defense revision deadline ended 1 hour ago",
            input = "N/A (scheduled job)",
            returns = "The revision becomes OVERDUE and the thesis topic becomes DISQUALIFIED with reason \"Không hoàn thành nộp lại báo cáo sau bảo vệ đúng hạn\"",
            log = "OVERDUE notification event is published")
    void UTC001_processRevisionDeadlines_neverSubmittedAfterDeadline_disqualifyTopic() {
        revision.setStatus(RevisionStatus.REQUIRED);
        givenDeadlineEnded(1);

        defenseRevisionService.processRevisionDeadlines();

        assertThat(revision.getStatus()).isEqualTo(RevisionStatus.OVERDUE);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        assertThat(topic.getDisqualificationReason()).isEqualTo(DefenseRevisionServiceImpl.DISQUALIFY_REASON_REVISION);
        verify(thesisTopicService).save(topic);
        ArgumentCaptor<DefenseRevisionEvent> event = ArgumentCaptor.forClass(DefenseRevisionEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue().type()).isEqualTo(DefenseRevisionEvent.Type.OVERDUE);
    }

    // processRevisionDeadlines()
    @Test
    @UnitTestCase(id = "UTC002", method = "processRevisionDeadlines", type = Type.NORMAL,
            precondition = "Student Lê Quốc Bảo submitted the revised report but the secretary has not reviewed it; the post-defense revision deadline ended 1 hour ago",
            input = "N/A (scheduled job)",
            returns = "The revision becomes OVERDUE and the thesis topic becomes DISQUALIFIED")
    void UTC002_processRevisionDeadlines_submittedNotReviewedAfterDeadline_disqualifyTopic() {
        revision.setStatus(RevisionStatus.SUBMITTED);
        revision.setSubmittedAt(LocalDateTime.now().minusDays(1));
        givenDeadlineEnded(1);

        defenseRevisionService.processRevisionDeadlines();

        assertThat(revision.getStatus()).isEqualTo(RevisionStatus.OVERDUE);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
        verify(thesisTopicService).save(topic);
    }

    // processRevisionDeadlines()
    @Test
    @UnitTestCase(id = "UTC003", method = "processRevisionDeadlines", type = Type.NORMAL,
            precondition = "The secretary returned Lê Quốc Bảo's revised report and the student did not resubmit; the post-defense revision deadline ended 1 hour ago",
            input = "N/A (scheduled job)",
            returns = "The revision becomes OVERDUE and the thesis topic becomes DISQUALIFIED")
    void UTC003_processRevisionDeadlines_returnedNotResubmittedAfterDeadline_disqualifyTopic() {
        revision.setStatus(RevisionStatus.RETURNED);
        revision.setSubmittedAt(LocalDateTime.now().minusDays(2));
        revision.setReviewedAt(LocalDateTime.now().minusDays(1));
        givenDeadlineEnded(1);

        defenseRevisionService.processRevisionDeadlines();

        assertThat(revision.getStatus()).isEqualTo(RevisionStatus.OVERDUE);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DISQUALIFIED);
    }

    // processRevisionDeadlines()
    @Test
    @UnitTestCase(id = "UTC004", method = "processRevisionDeadlines", type = Type.NORMAL,
            precondition = "Lê Quốc Bảo's submitted revision was marked OVERDUE (topic DISQUALIFIED) and the Head of Major then extended the deadline by 2 days",
            input = "N/A (scheduled job)",
            returns = "The revision is reopened as SUBMITTED (waiting for review), the topic returns to IN_PROGRESS and its disqualification reason is cleared")
    void UTC004_processRevisionDeadlines_submittedOverdueDeadlineExtended_reopenForReview() {
        revision.setStatus(RevisionStatus.OVERDUE);
        revision.setSubmittedAt(LocalDateTime.now().minusDays(1));
        topic.setStatus(TopicStatus.DISQUALIFIED);
        topic.setDisqualificationReason(DefenseRevisionServiceImpl.DISQUALIFY_REASON_REVISION);
        givenDeadlineExtended(2);

        defenseRevisionService.processRevisionDeadlines();

        assertThat(revision.getStatus()).isEqualTo(RevisionStatus.SUBMITTED);
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.IN_PROGRESS);
        assertThat(topic.getDisqualificationReason()).isNull();
        verify(eventPublisher, never()).publishEvent(any());
    }

    // reviewRevision()
    @Test
    @UnitTestCase(id = "UTC005", method = "reviewRevision", type = Type.ABNORMAL,
            precondition = "Student Lê Quốc Bảo submitted the revised report after defense; the viewer is signed in as Admin (not a lecturer, not a council member)",
            input = "revisionPublicId = revision of student Lê Quốc Bảo\n" +
                    "req = {decision: APPROVED, reviewNote: null}",
            exception = "Bạn không phải là thành viên của Hội đồng này")
    void UTC005_reviewRevision_adminNotCouncilMember_throwNotCouncilMember() {
        revision.setStatus(RevisionStatus.SUBMITTED);
        UUID revisionPublicId = UUID.randomUUID();
        given(revisionRepository.findIdByPublicId(revisionPublicId)).willReturn(Optional.empty());
        given(revisionRepository.findByPublicIdWithDetails(revisionPublicId)).willReturn(Optional.of(revision));
        given(authenticationService.getAccountInfo()).willReturn(Account.builder().id(1L).build());
        given(accountQueryService.findTeacherByAccountId(1L)).willReturn(Optional.empty());
        DefenseRevisionReviewRequest req = new DefenseRevisionReviewRequest();
        req.setDecision(RevisionStatus.APPROVED);

        AppException ex = catchThrowableOfType(() -> defenseRevisionService.reviewRevision(revisionPublicId, req), AppException.class);

        assertThat(ex).isNotNull();
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_COUNCIL_MEMBER);
        assertThat(revision.getStatus()).isEqualTo(RevisionStatus.SUBMITTED);
        verify(revisionRepository, never()).save(any());
        verify(thesisTopicService, never()).save(any());
    }
}
