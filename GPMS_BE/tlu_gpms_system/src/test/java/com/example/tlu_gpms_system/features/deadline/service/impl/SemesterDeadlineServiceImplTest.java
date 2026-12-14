package com.example.tlu_gpms_system.features.deadline.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineBatchUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineItemUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.InitSemesterDeadlinesRequest;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineResponse;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.mapper.DeadlineMapping;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class SemesterDeadlineServiceImplTest {

    @Mock SemesterDeadlineRepository semesterDeadlineRepository;
    @Mock DeadlineTemplateRepository deadlineTemplateRepository;
    @Mock SemesterService semesterService;
    @Mock DeadlineMapping deadlineMapping;
    @InjectMocks SemesterDeadlineServiceImpl service;

    private final UUID semesterPublicId = UUID.randomUUID();

    // ===== Dữ liệu dùng chung =====

    /** Học kỳ kéo dài từ 60 ngày trước đến 60 ngày sau hôm nay (để các mốc tương đối so với "bây giờ" luôn hợp lệ). */
    private Semester semester(long id) {
        return Semester.builder()
                .id(id)
                .name("Học kỳ 1 năm học 2026-2027")
                .startDate(LocalDate.now().minusDays(60))
                .endDate(LocalDate.now().plusDays(60))
                .build();
    }

    private DeadlineTemplate template(long id, String name, DeadlineStage stage, int order) {
        return DeadlineTemplate.builder().id(id).name(name).code("CODE_" + id).stage(stage).orderIndex(order).build();
    }

    private DeadlineItemUpdateRequest item(UUID deadlineId, UUID templateId, LocalDateTime start, LocalDateTime end,
                                           DeadlineStatus status) {
        return DeadlineItemUpdateRequest.builder()
                .deadlineId(deadlineId).templateId(templateId).startDate(start).endDate(end).status(status).build();
    }

    private DeadlineBatchUpdateRequest batch(DeadlineItemUpdateRequest... items) {
        return DeadlineBatchUpdateRequest.builder().semesterId(semesterPublicId).deadlines(List.of(items)).build();
    }

    @SuppressWarnings("unchecked")
    private List<SemesterDeadline> captureSaved() {
        ArgumentCaptor<List<SemesterDeadline>> captor = ArgumentCaptor.forClass(List.class);
        verify(semesterDeadlineRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<DeadlineTemplate> captureSavedTemplates() {
        ArgumentCaptor<List<DeadlineTemplate>> captor = ArgumentCaptor.forClass(List.class);
        verify(deadlineTemplateRepository).saveAll(captor.capture());
        return captor.getValue();
    }

    // ===== getDeadlines =====

    // getDeadlines(String semesterIdStr)
    @Test
    @UnitTestCase(id = "UTC001", method = "getDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. Two standard milestones exist: \"Đăng kí giáo viên hướng dẫn\" (already has dates set in this semester) and \"Thành lập hội đồng\" (no dates set yet)",
            input = "semesterIdStr = Học kỳ 1 năm học 2026-2027",
            returns = "The milestones are grouped into the 3 stages. \"Đăng kí giáo viên hướng dẫn\" is shown with the dates saved for the semester, \"Thành lập hội đồng\" is shown without dates")
    void UTC001_getDeadlines_someSaved_returnGroupedMilestones() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Đăng kí giáo viên hướng dẫn", DeadlineStage.GIAO_NHAN, 1);
        DeadlineTemplate t2 = template(11L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1);
        SemesterDeadline saved = SemesterDeadline.builder().semester(semester).template(t1).build();
        DeadlineResponse r1 = DeadlineResponse.builder().name(t1.getName()).stage(t1.getStage()).build();
        DeadlineResponse r2 = DeadlineResponse.builder().name(t2.getName()).stage(t2.getStage()).build();
        DeadlineGroupedResponse grouped = DeadlineGroupedResponse.builder().build();

        given(semesterService.resolveSemesterEntity("sem-1")).willReturn(semester);
        given(deadlineTemplateRepository.count()).willReturn(11L);
        given(deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc()).willReturn(List.of(t1, t2));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(saved));
        given(deadlineMapping.toResponse(t1, saved)).willReturn(r1);
        given(deadlineMapping.toResponse(t2, null)).willReturn(r2);
        given(deadlineMapping.toGroupedResponse(anyList())).willReturn(grouped);

        DeadlineGroupedResponse result = service.getDeadlines("sem-1");

        assertThat(result).isSameAs(grouped);
        verify(semesterService).resolveSemesterEntity(eq("sem-1"));
        verify(deadlineMapping).toResponse(t1, saved);
        verify(deadlineMapping).toResponse(t2, null);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DeadlineResponse>> captor = ArgumentCaptor.forClass(List.class);
        verify(deadlineMapping).toGroupedResponse(captor.capture());
        assertThat(captor.getValue()).containsExactly(r1, r2);
        verify(deadlineTemplateRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. The standard milestone catalogue is empty in the system",
            input = "semesterIdStr = Học kỳ 1 năm học 2026-2027",
            returns = "The 9 standard milestones are created automatically (3 in stage Giao nhận, 1 in stage Thực hiện, 5 in stage Đánh giá) and the grouped list is returned")
    void UTC002_getDeadlines_catalogueEmpty_createDefaultTemplates() {
        Semester semester = semester(1L);
        DeadlineGroupedResponse grouped = DeadlineGroupedResponse.builder().build();

        given(semesterService.resolveSemesterEntity("sem-1")).willReturn(semester);
        given(deadlineTemplateRepository.count()).willReturn(0L);
        given(deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc()).willReturn(List.of());
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of());
        given(deadlineMapping.toGroupedResponse(anyList())).willReturn(grouped);

        DeadlineGroupedResponse result = service.getDeadlines("sem-1");

        assertThat(result).isSameAs(grouped);
        verify(semesterService).resolveSemesterEntity(eq("sem-1"));
        List<DeadlineTemplate> created = captureSavedTemplates();
        assertThat(created).hasSize(9);
        assertThat(created).extracting(DeadlineTemplate::getStage)
                .containsOnly(DeadlineStage.GIAO_NHAN, DeadlineStage.THUC_HIEN, DeadlineStage.DANH_GIA);
        assertThat(created.stream().filter(t -> t.getStage() == DeadlineStage.GIAO_NHAN)).hasSize(3);
        assertThat(created.stream().filter(t -> t.getStage() == DeadlineStage.THUC_HIEN)).hasSize(1);
        assertThat(created.stream().filter(t -> t.getStage() == DeadlineStage.DANH_GIA)).hasSize(5);
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getDeadlines", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. Standard milestone \"Phân công gvpb\" exists but no dates have been saved for this semester",
            input = "semesterIdStr = Học kỳ 1 năm học 2026-2027",
            returns = "Milestone \"Phân công gvpb\" is still listed, without dates")
    void UTC003_getDeadlines_noSavedDeadline_showTemplateWithoutDates() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Phân công gvpb", DeadlineStage.DANH_GIA, 2);
        DeadlineResponse r1 = DeadlineResponse.builder().name(t1.getName()).build();
        DeadlineGroupedResponse grouped = DeadlineGroupedResponse.builder().build();

        given(semesterService.resolveSemesterEntity("sem-1")).willReturn(semester);
        given(deadlineTemplateRepository.count()).willReturn(9L);
        given(deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc()).willReturn(List.of(t1));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of());
        given(deadlineMapping.toResponse(t1, null)).willReturn(r1);
        given(deadlineMapping.toGroupedResponse(anyList())).willReturn(grouped);

        service.getDeadlines("sem-1");

        verify(semesterService).resolveSemesterEntity(eq("sem-1"));
        verify(deadlineMapping).toResponse(t1, null);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DeadlineResponse>> captor = ArgumentCaptor.forClass(List.class);
        verify(deadlineMapping).toGroupedResponse(captor.capture());
        assertThat(captor.getValue()).containsExactly(r1);
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getDeadlines", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. Milestone \"Hạn nộp phiếu chấm phản biện\" has 2 duplicated saved records in this semester (old data)",
            input = "semesterIdStr = Học kỳ 1 năm học 2026-2027",
            returns = "Milestone \"Hạn nộp phiếu chấm phản biện\" is shown only once, using the first saved record")
    void UTC004_getDeadlines_duplicatedSavedRecords_useFirstRecord() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Hạn nộp phiếu chấm phản biện", DeadlineStage.DANH_GIA, 3);
        SemesterDeadline first = SemesterDeadline.builder().semester(semester).template(t1).build();
        SemesterDeadline second = SemesterDeadline.builder().semester(semester).template(t1).build();
        DeadlineResponse r1 = DeadlineResponse.builder().name(t1.getName()).build();
        DeadlineGroupedResponse grouped = DeadlineGroupedResponse.builder().build();

        given(semesterService.resolveSemesterEntity("sem-1")).willReturn(semester);
        given(deadlineTemplateRepository.count()).willReturn(9L);
        given(deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc()).willReturn(List.of(t1));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, second));
        given(deadlineMapping.toResponse(t1, first)).willReturn(r1);
        given(deadlineMapping.toGroupedResponse(anyList())).willReturn(grouped);

        service.getDeadlines("sem-1");

        verify(semesterService).resolveSemesterEntity(eq("sem-1"));
        verify(deadlineMapping).toResponse(t1, first);
        verify(deadlineMapping, never()).toResponse(t1, second);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DeadlineResponse>> captor = ArgumentCaptor.forClass(List.class);
        verify(deadlineMapping).toGroupedResponse(captor.capture());
        assertThat(captor.getValue()).containsExactly(r1);
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getDeadlines", type = Type.ABNORMAL,
            precondition = "No semester matches the given identifier",
            input = "semesterIdStr = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC005_getDeadlines_semesterNotFound_throwAppException() {
        given(semesterService.resolveSemesterEntity("sem-x")).willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        assertThatThrownBy(() -> service.getDeadlines("sem-x"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verify(semesterService).resolveSemesterEntity(eq("sem-x"));
        verifyNoInteractions(semesterDeadlineRepository, deadlineTemplateRepository, deadlineMapping);
    }

    // ===== batchUpdateDeadlines =====

    // batchUpdateDeadlines(DeadlineBatchUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC006", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestone \"Đăng kí giáo viên hướng dẫn\" is already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = saved milestone \"Đăng kí giáo viên hướng dẫn\", startDate = 1 day ago, endDate = 1 day ahead, status = null}]}",
            returns = "The saved milestone gets the new start and end dates and its status becomes IN_PROGRESS (the current time is between the two dates)")
    void UTC006_batchUpdateDeadlines_existingDeadlineCurrentlyOpen_statusInProgress() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Đăng kí giáo viên hướng dẫn", DeadlineStage.GIAO_NHAN, 1);
        SemesterDeadline existing = SemesterDeadline.builder().semester(semester).template(t1).build();
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now().plusDays(1);

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(existing.getPublicId())).willReturn(Optional.of(existing));

        service.batchUpdateDeadlines(batch(item(existing.getPublicId(), null, start, end, null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        List<SemesterDeadline> saved = captureSaved();
        assertThat(saved).containsExactly(existing);
        assertThat(existing.getStartDate()).isEqualTo(start);
        assertThat(existing.getEndDate()).isEqualTo(end);
        assertThat(existing.getStatus()).isEqualTo(DeadlineStatus.IN_PROGRESS);
        verify(deadlineTemplateRepository, never()).findByPublicId(any());
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Standard milestone \"Thành lập hội đồng\" exists but has never been saved for this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = null, templateId = standard milestone \"Thành lập hội đồng\", startDate = 10 days ahead, endDate = 20 days ahead, status = null}]}",
            returns = "A new milestone \"Thành lập hội đồng\" is saved for the semester with the given dates and status NOT_STARTED (the start date has not come yet)")
    void UTC007_batchUpdateDeadlines_newDeadlineFromTemplate_createWithNotStarted() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1);
        LocalDateTime start = LocalDateTime.now().plusDays(10);
        LocalDateTime end = LocalDateTime.now().plusDays(20);

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(deadlineTemplateRepository.findByPublicId(t1.getPublicId())).willReturn(Optional.of(t1));
        given(semesterDeadlineRepository.findFirstBySemesterIdAndTemplateIdOrderByIdAsc(1L, 10L))
                .willReturn(Optional.empty());

        service.batchUpdateDeadlines(batch(item(null, t1.getPublicId(), start, end, null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        List<SemesterDeadline> saved = captureSaved();
        assertThat(saved).hasSize(1);
        SemesterDeadline created = saved.get(0);
        assertThat(created.getSemester()).isSameAs(semester);
        assertThat(created.getTemplate()).isSameAs(t1);
        assertThat(created.getStartDate()).isEqualTo(start);
        assertThat(created.getEndDate()).isEqualTo(end);
        assertThat(created.getStatus()).isEqualTo(DeadlineStatus.NOT_STARTED);
    }

    @Test
    @UnitTestCase(id = "UTC008", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestone \"Hạn nộp báo cáo ĐATN & Phiếu theo dõi\" is already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = saved milestone \"Hạn nộp báo cáo ĐATN & Phiếu theo dõi\", startDate = 10 days ago, endDate = 5 days ago, status = EXTENDED}]}",
            returns = "The milestone keeps the status EXTENDED chosen by the user instead of being marked as completed automatically")
    void UTC008_batchUpdateDeadlines_statusProvided_keepGivenStatus() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Hạn nộp báo cáo ĐATN & Phiếu theo dõi", DeadlineStage.THUC_HIEN, 1);
        SemesterDeadline existing = SemesterDeadline.builder().semester(semester).template(t1).build();
        LocalDateTime start = LocalDateTime.now().minusDays(10);
        LocalDateTime end = LocalDateTime.now().minusDays(5);

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(existing.getPublicId())).willReturn(Optional.of(existing));

        service.batchUpdateDeadlines(batch(item(existing.getPublicId(), null, start, end, DeadlineStatus.EXTENDED)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        captureSaved();
        assertThat(existing.getStartDate()).isEqualTo(start);
        assertThat(existing.getEndDate()).isEqualTo(end);
        assertThat(existing.getStatus()).isEqualTo(DeadlineStatus.EXTENDED);
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestone \"Đăng kí giáo viên hướng dẫn\" is already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = saved milestone \"Đăng kí giáo viên hướng dẫn\", startDate = 10 days ago, endDate = 5 days ago, status = null}]}",
            returns = "The milestone status becomes COMPLETED (the end date has already passed)")
    void UTC009_batchUpdateDeadlines_endDatePassed_statusCompleted() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Đăng kí giáo viên hướng dẫn", DeadlineStage.GIAO_NHAN, 1);
        SemesterDeadline existing = SemesterDeadline.builder().semester(semester).template(t1).build();
        LocalDateTime start = LocalDateTime.now().minusDays(10);
        LocalDateTime end = LocalDateTime.now().minusDays(5);

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(existing.getPublicId())).willReturn(Optional.of(existing));

        service.batchUpdateDeadlines(batch(item(existing.getPublicId(), null, start, end, null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        captureSaved();
        assertThat(existing.getStatus()).isEqualTo(DeadlineStatus.COMPLETED);
    }

    @Test
    @UnitTestCase(id = "UTC010", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Standard milestone \"Phân công gvpb\" is already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = null, templateId = standard milestone \"Phân công gvpb\", startDate = 5 days ahead, endDate = 15 days ahead, status = null}]}",
            returns = "The already saved milestone \"Phân công gvpb\" is updated with the new dates, no duplicate milestone is created")
    void UTC010_batchUpdateDeadlines_savedForTemplate_reuseExistingRecord() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Phân công gvpb", DeadlineStage.DANH_GIA, 2);
        SemesterDeadline existing = SemesterDeadline.builder().semester(semester).template(t1).build();
        LocalDateTime start = LocalDateTime.now().plusDays(5);
        LocalDateTime end = LocalDateTime.now().plusDays(15);

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(deadlineTemplateRepository.findByPublicId(t1.getPublicId())).willReturn(Optional.of(t1));
        given(semesterDeadlineRepository.findFirstBySemesterIdAndTemplateIdOrderByIdAsc(1L, 10L))
                .willReturn(Optional.of(existing));

        service.batchUpdateDeadlines(batch(item(null, t1.getPublicId(), start, end, null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        List<SemesterDeadline> saved = captureSaved();
        assertThat(saved).containsExactly(existing);
        assertThat(existing.getStartDate()).isEqualTo(start);
        assertThat(existing.getEndDate()).isEqualTo(end);
        assertThat(existing.getStatus()).isEqualTo(DeadlineStatus.NOT_STARTED);
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Standard milestone \"Thành lập hội đồng\" has never been saved for this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = standard milestone \"Thành lập hội đồng\" (not yet saved), templateId = null, startDate = 1 day ago, endDate = 1 day ahead, status = null}]}",
            returns = "The identifier is recognised as the standard milestone, a new milestone \"Thành lập hội đồng\" is saved for the semester with status IN_PROGRESS")
    void UTC011_batchUpdateDeadlines_onlyDeadlineIdIsTemplateId_createFromTemplate() {
        Semester semester = semester(1L);
        DeadlineTemplate t1 = template(10L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1);
        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now().plusDays(1);

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(t1.getPublicId())).willReturn(Optional.empty());
        given(deadlineTemplateRepository.findByPublicId(t1.getPublicId())).willReturn(Optional.of(t1));
        given(semesterDeadlineRepository.findFirstBySemesterIdAndTemplateIdOrderByIdAsc(1L, 10L))
                .willReturn(Optional.empty());

        service.batchUpdateDeadlines(batch(item(t1.getPublicId(), null, start, end, null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        List<SemesterDeadline> saved = captureSaved();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getTemplate()).isSameAs(t1);
        assertThat(saved.get(0).getSemester()).isSameAs(semester);
        assertThat(saved.get(0).getStartDate()).isEqualTo(start);
        assertThat(saved.get(0).getEndDate()).isEqualTo(end);
        assertThat(saved.get(0).getStatus()).isEqualTo(DeadlineStatus.IN_PROGRESS);
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestones \"Đăng kí giáo viên hướng dẫn\" and \"Phân công gvpb\" are already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = saved milestone \"Đăng kí giáo viên hướng dẫn\", startDate = 1 day ago, endDate = 1 day ahead, status = null}, {deadlineId = saved milestone \"Phân công gvpb\", startDate = 5 days ahead, endDate = 10 days ahead, status = null}]}",
            returns = "Both milestones are updated in one go: \"Đăng kí giáo viên hướng dẫn\" becomes IN_PROGRESS and \"Phân công gvpb\" becomes NOT_STARTED")
    void UTC012_batchUpdateDeadlines_multipleItems_saveAllTogether() {
        Semester semester = semester(1L);
        SemesterDeadline d1 = SemesterDeadline.builder().semester(semester)
                .template(template(10L, "Đăng kí giáo viên hướng dẫn", DeadlineStage.GIAO_NHAN, 1)).build();
        SemesterDeadline d2 = SemesterDeadline.builder().semester(semester)
                .template(template(11L, "Phân công gvpb", DeadlineStage.DANH_GIA, 2)).build();

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(d1.getPublicId())).willReturn(Optional.of(d1));
        given(semesterDeadlineRepository.findByPublicId(d2.getPublicId())).willReturn(Optional.of(d2));

        service.batchUpdateDeadlines(batch(
                item(d1.getPublicId(), null, LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), null),
                item(d2.getPublicId(), null, LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(10), null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        List<SemesterDeadline> saved = captureSaved();
        assertThat(saved).containsExactly(d1, d2);
        assertThat(d1.getStatus()).isEqualTo(DeadlineStatus.IN_PROGRESS);
        assertThat(d2.getStatus()).isEqualTo(DeadlineStatus.NOT_STARTED);
    }

    @Test
    @UnitTestCase(id = "UTC013", method = "batchUpdateDeadlines", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestone \"Thành lập hội đồng\" is already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = saved milestone \"Thành lập hội đồng\", startDate = first day of the semester at 00:00, endDate = last day of the semester at 23:59, status = null}]}",
            returns = "The dates are accepted (the first and last day of the semester are inside the allowed range) and the milestone is saved")
    void UTC013_batchUpdateDeadlines_datesAtSemesterBounds_accepted() {
        Semester semester = semester(1L);
        SemesterDeadline existing = SemesterDeadline.builder().semester(semester)
                .template(template(10L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1)).build();
        LocalDateTime start = semester.getStartDate().atStartOfDay();
        LocalDateTime end = semester.getEndDate().atTime(LocalTime.of(23, 59));

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(existing.getPublicId())).willReturn(Optional.of(existing));

        service.batchUpdateDeadlines(batch(item(existing.getPublicId(), null, start, end, null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        assertThat(captureSaved()).containsExactly(existing);
        assertThat(existing.getStartDate()).isEqualTo(start);
        assertThat(existing.getEndDate()).isEqualTo(end);
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "batchUpdateDeadlines", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestone \"Thành lập hội đồng\" is already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = saved milestone \"Thành lập hội đồng\", startDate = 5 days ahead at 08:00, endDate = 5 days ahead at 08:00 (same moment), status = null}]}",
            returns = "The dates are accepted (start equal to end is allowed) and the milestone is saved with status NOT_STARTED")
    void UTC014_batchUpdateDeadlines_startEqualsEnd_accepted() {
        Semester semester = semester(1L);
        SemesterDeadline existing = SemesterDeadline.builder().semester(semester)
                .template(template(10L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1)).build();
        LocalDateTime moment = LocalDate.now().plusDays(5).atTime(8, 0);

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(existing.getPublicId())).willReturn(Optional.of(existing));

        service.batchUpdateDeadlines(batch(item(existing.getPublicId(), null, moment, moment, null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        assertThat(captureSaved()).containsExactly(existing);
        assertThat(existing.getStartDate()).isEqualTo(moment);
        assertThat(existing.getEndDate()).isEqualTo(moment);
        assertThat(existing.getStatus()).isEqualTo(DeadlineStatus.NOT_STARTED);
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "batchUpdateDeadlines", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestone \"Thành lập hội đồng\" is already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = saved milestone \"Thành lập hội đồng\", startDate = null, endDate = 10 days ahead, status = null}]}",
            returns = "The milestone is saved without a start date and its status is NOT_STARTED (dates are incomplete)")
    void UTC015_batchUpdateDeadlines_startDateNull_statusNotStarted() {
        Semester semester = semester(1L);
        SemesterDeadline existing = SemesterDeadline.builder().semester(semester)
                .template(template(10L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1)).build();
        LocalDateTime end = LocalDateTime.now().plusDays(10);

        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(existing.getPublicId())).willReturn(Optional.of(existing));

        service.batchUpdateDeadlines(batch(item(existing.getPublicId(), null, null, end, null)));

        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        assertThat(captureSaved()).containsExactly(existing);
        assertThat(existing.getStartDate()).isNull();
        assertThat(existing.getEndDate()).isEqualTo(end);
        assertThat(existing.getStatus()).isEqualTo(DeadlineStatus.NOT_STARTED);
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = null, templateId = standard milestone \"Thành lập hội đồng\", startDate = 10 days ahead, endDate = 5 days ahead, status = null}]}",
            exception = "Thời gian bắt đầu phải trước hoặc bằng thời gian kết thúc")
    void UTC016_batchUpdateDeadlines_startAfterEnd_throwAppException() {
        Semester semester = semester(1L);
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);

        DeadlineBatchUpdateRequest request = batch(item(null, UUID.randomUUID(),
                LocalDateTime.now().plusDays(10), LocalDateTime.now().plusDays(5), null));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEADLINE_INVALID_DATE_RANGE);
        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = null, templateId = standard milestone \"Thành lập hội đồng\", startDate = 61 days ago, endDate = 5 days ahead, status = null}]}",
            exception = "Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ")
    void UTC017_batchUpdateDeadlines_startBeforeSemester_throwAppException() {
        Semester semester = semester(1L);
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);

        DeadlineBatchUpdateRequest request = batch(item(null, UUID.randomUUID(),
                LocalDateTime.now().minusDays(61), LocalDateTime.now().plusDays(5), null));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEADLINE_OUT_OF_SEMESTER_RANGE);
        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = null, templateId = standard milestone \"Thành lập hội đồng\", startDate = 5 days ahead, endDate = 61 days ahead, status = null}]}",
            exception = "Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ")
    void UTC018_batchUpdateDeadlines_endAfterSemester_throwAppException() {
        Semester semester = semester(1L);
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);

        DeadlineBatchUpdateRequest request = batch(item(null, UUID.randomUUID(),
                LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(61), null));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEADLINE_OUT_OF_SEMESTER_RANGE);
        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestone \"Đăng kí giáo viên hướng dẫn\" is already saved in this semester",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = saved milestone \"Đăng kí giáo viên hướng dẫn\", startDate = 1 day ago, endDate = 1 day ahead, status = null}, {deadlineId = null, templateId = standard milestone \"Thành lập hội đồng\", startDate = 61 days ahead, endDate = 62 days ahead, status = null}]}",
            exception = "Thời gian của mốc phải nằm trong khoảng thời gian của học kỳ")
    void UTC019_batchUpdateDeadlines_secondItemOutOfSemester_nothingSaved() {
        Semester semester = semester(1L);
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);

        DeadlineBatchUpdateRequest request = batch(
                item(UUID.randomUUID(), null, LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), null),
                item(null, UUID.randomUUID(), LocalDateTime.now().plusDays(61), LocalDateTime.now().plusDays(62), null));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEADLINE_OUT_OF_SEMESTER_RANGE);
        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        // Lỗi ở mốc thứ 2 → không mốc nào (kể cả mốc 1 hợp lệ) được lưu
        verify(semesterDeadlineRepository, never()).saveAll(any());
        verifyNoInteractions(deadlineTemplateRepository);
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = null, templateId = null, startDate = 1 day ahead, endDate = 2 days ahead, status = null}]}",
            exception = "Không tìm thấy mốc thời hạn (deadline)")
    void UTC020_batchUpdateDeadlines_noDeadlineIdAndNoTemplateId_throwAppException() {
        Semester semester = semester(1L);
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);

        DeadlineBatchUpdateRequest request = batch(item(null, null,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2), null));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEADLINE_NOT_FOUND);
        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. The standard milestone with the given identifier does not exist",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = null, templateId = non-existent standard milestone, startDate = 1 day ahead, endDate = 2 days ahead, status = null}]}",
            exception = "Không tìm thấy mốc thời hạn mẫu")
    void UTC021_batchUpdateDeadlines_templateNotFound_throwAppException() {
        Semester semester = semester(1L);
        UUID missingTemplateId = UUID.randomUUID();
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(deadlineTemplateRepository.findByPublicId(missingTemplateId)).willReturn(Optional.empty());

        DeadlineBatchUpdateRequest request = batch(item(null, missingTemplateId,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2), null));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEADLINE_TEMPLATE_NOT_FOUND);
        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC022", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 runs from 60 days ago to 60 days ahead. Milestone \"Đăng kí giáo viên hướng dẫn\" belongs to another semester, Học kỳ 2 năm học 2025-2026",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, deadlines = [{deadlineId = milestone \"Đăng kí giáo viên hướng dẫn\" of Học kỳ 2 năm học 2025-2026, startDate = 1 day ahead, endDate = 2 days ahead, status = null}]}",
            exception = "Mốc thời hạn không thuộc học kỳ được chỉ định")
    void UTC022_batchUpdateDeadlines_deadlineOfOtherSemester_throwAppException() {
        Semester semester = semester(1L);
        Semester otherSemester = semester(2L);
        SemesterDeadline other = SemesterDeadline.builder().semester(otherSemester)
                .template(template(10L, "Đăng kí giáo viên hướng dẫn", DeadlineStage.GIAO_NHAN, 1)).build();
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        given(semesterDeadlineRepository.findByPublicId(other.getPublicId())).willReturn(Optional.of(other));

        DeadlineBatchUpdateRequest request = batch(item(other.getPublicId(), null,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2), null));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.DEADLINE_SEMESTER_MISMATCH);
        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        verify(semesterDeadlineRepository, never()).saveAll(any());
        assertThat(other.getStartDate()).isNull();
    }

    @Test
    @UnitTestCase(id = "UTC023", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "No semester matches the given identifier",
            input = "request = {semesterId = non-existent semester, deadlines = [{deadlineId = null, templateId = standard milestone \"Thành lập hội đồng\", startDate = 1 day ahead, endDate = 2 days ahead, status = null}]}",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC023_batchUpdateDeadlines_semesterNotFound_throwAppException() {
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString()))
                .willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND));

        DeadlineBatchUpdateRequest request = batch(item(null, UUID.randomUUID(),
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2), null));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SEMESTER_NOT_FOUND);
        verify(semesterService).resolveSemesterEntity(eq(semesterPublicId.toString()));
        verifyNoInteractions(semesterDeadlineRepository, deadlineTemplateRepository);
    }

    // ===== initSemesterDeadlines =====

    // initSemesterDeadlines(InitSemesterDeadlinesRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "initSemesterDeadlines", type = Type.NORMAL,
            precondition = "The standard milestone catalogue is empty in the system",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, copyFromSemesterId = null}",
            returns = "The 9 standard milestones are created (3 in stage Giao nhận, 1 in stage Thực hiện, 5 in stage Đánh giá), including \"Đăng kí giáo viên hướng dẫn\" and \"Thành lập hội đồng\"")
    void UTC024_initSemesterDeadlines_catalogueEmpty_createDefaultTemplates() {
        given(deadlineTemplateRepository.count()).willReturn(0L);

        service.initSemesterDeadlines(InitSemesterDeadlinesRequest.builder().semesterId(semesterPublicId).build());

        List<DeadlineTemplate> created = captureSavedTemplates();
        assertThat(created).hasSize(9);
        assertThat(created).extracting(DeadlineTemplate::getName)
                .contains("Đăng kí giáo viên hướng dẫn", "Thành lập hội đồng");
        assertThat(created.stream().filter(t -> t.getStage() == DeadlineStage.GIAO_NHAN)).hasSize(3);
        assertThat(created.stream().filter(t -> t.getStage() == DeadlineStage.THUC_HIEN)).hasSize(1);
        assertThat(created.stream().filter(t -> t.getStage() == DeadlineStage.DANH_GIA)).hasSize(5);
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "initSemesterDeadlines", type = Type.BOUNDARY,
            precondition = "The standard milestone catalogue already has 1 milestone in the system",
            input = "request = {semesterId = Học kỳ 1 năm học 2026-2027, copyFromSemesterId = null}",
            returns = "Nothing is created, the existing catalogue is kept unchanged")
    void UTC025_initSemesterDeadlines_catalogueExists_createNothing() {
        given(deadlineTemplateRepository.count()).willReturn(1L);

        service.initSemesterDeadlines(InitSemesterDeadlinesRequest.builder().semesterId(semesterPublicId).build());

        verify(deadlineTemplateRepository, never()).saveAll(any());
        verifyNoInteractions(semesterDeadlineRepository);
    }

    // ===== Chuỗi mốc liên tục =====

    // Chuỗi 2 mốc; repository cố ý trả sai thứ tự giai đoạn (giống sắp theo tên trong DB: DANH_GIA trước GIAO_NHAN)
    private DeadlineTemplate[] stubChain() {
        DeadlineTemplate first = template(10L, "Đăng kí giáo viên hướng dẫn", DeadlineStage.GIAO_NHAN, 3);
        DeadlineTemplate second = template(11L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1);
        given(deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc()).willReturn(List.of(second, first));
        return new DeadlineTemplate[]{first, second};
    }

    private SemesterDeadline savedDeadline(Semester semester, DeadlineTemplate template, LocalDateTime start,
                                           LocalDateTime end) {
        return SemesterDeadline.builder().semester(semester).template(template).startDate(start).endDate(end).build();
    }

    private Semester stubSemesterForChain() {
        Semester semester = semester(1L);
        given(semesterService.resolveSemesterEntity(semesterPublicId.toString())).willReturn(semester);
        return semester;
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. The chain has \"Đăng kí giáo viên hướng dẫn\" (Giao nhận) followed by \"Thành lập hội đồng\" (Đánh giá). The first milestone ends in 5 days",
            input = "update the second milestone to start 1 minute before that",
            exception = "Thời gian bắt đầu của mốc \"Thành lập hội đồng\" is earlier than the end of the previous milestone")
    void UTC026_batchUpdateDeadlines_startBeforePreviousEnd_throwAppException() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubChain();
        LocalDateTime previousEnd = LocalDateTime.now().plusDays(5);
        SemesterDeadline first = savedDeadline(semester, chain[0], previousEnd.minusDays(1), previousEnd);
        SemesterDeadline second = savedDeadline(semester, chain[1], previousEnd.plusDays(1), previousEnd.plusDays(2));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, second));
        given(semesterDeadlineRepository.findByPublicId(second.getPublicId())).willReturn(Optional.of(second));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(batch(
                item(second.getPublicId(), null, previousEnd.minusMinutes(1), previousEnd.plusDays(2), null))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Thành lập hội đồng")
                .extracting("errorCode").isEqualTo(ErrorCode.DEADLINE_SEQUENCE_INVALID);

        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC027", method = "batchUpdateDeadlines", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. The chain has \"Đăng kí giáo viên hướng dẫn\" (Giao nhận) followed by \"Thành lập hội đồng\" (Đánh giá). The first milestone ends in 5 days",
            input = "update the second milestone to start exactly at that time",
            returns = "Starting exactly when the previous milestone ends is accepted")
    void UTC027_batchUpdateDeadlines_startEqualsPreviousEnd_saved() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubChain();
        LocalDateTime previousEnd = LocalDateTime.now().plusDays(5);
        SemesterDeadline first = savedDeadline(semester, chain[0], previousEnd.minusDays(1), previousEnd);
        SemesterDeadline second = savedDeadline(semester, chain[1], previousEnd.plusDays(1), previousEnd.plusDays(2));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, second));
        given(semesterDeadlineRepository.findByPublicId(second.getPublicId())).willReturn(Optional.of(second));

        service.batchUpdateDeadlines(batch(item(second.getPublicId(), null, previousEnd, previousEnd.plusDays(2), null)));

        assertThat(captureSaved()).containsExactly(second);
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. The chain has \"Đăng kí giáo viên hướng dẫn\" (Giao nhận) followed by \"Thành lập hội đồng\" (Đánh giá). The second milestone currently starts when the first one ends",
            input = "one batch: move the first end 3 days later, move the second start with it and give it a new end",
            returns = "Both milestones are saved together; the second one has the new start and end and is \"Chưa bắt đầu\"")
    void UTC028_batchUpdateDeadlines_cascadeWithNewEnd_saved() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubChain();
        LocalDateTime oldEnd = LocalDateTime.now().plusDays(5);
        LocalDateTime newEnd = oldEnd.plusDays(3);
        SemesterDeadline first = savedDeadline(semester, chain[0], oldEnd.minusDays(1), oldEnd);
        SemesterDeadline second = savedDeadline(semester, chain[1], oldEnd, oldEnd.plusDays(1));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, second));
        given(semesterDeadlineRepository.findByPublicId(first.getPublicId())).willReturn(Optional.of(first));
        given(semesterDeadlineRepository.findByPublicId(second.getPublicId())).willReturn(Optional.of(second));

        service.batchUpdateDeadlines(batch(
                item(first.getPublicId(), null, oldEnd.minusDays(1), newEnd, null),
                item(second.getPublicId(), null, newEnd, newEnd.plusDays(2), null)));

        assertThat(captureSaved()).containsExactly(first, second);
        assertThat(second.getStartDate()).isEqualTo(newEnd);
        assertThat(second.getEndDate()).isEqualTo(newEnd.plusDays(2));
        assertThat(second.getStatus()).isEqualTo(DeadlineStatus.NOT_STARTED);
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "batchUpdateDeadlines", type = Type.BOUNDARY,
            precondition = "Old data: the second milestone already starts before the first one ends",
            input = "extend only the end of the second milestone",
            returns = "Saved: the old conflict is not touched by this change, so it does not block saving")
    void UTC030_batchUpdateDeadlines_oldConflictUntouched_saved() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubChain();
        LocalDateTime firstEnd = LocalDateTime.now().plusDays(5);
        LocalDateTime oldStart = firstEnd.minusDays(2);
        SemesterDeadline first = savedDeadline(semester, chain[0], firstEnd.minusDays(4), firstEnd);
        SemesterDeadline second = savedDeadline(semester, chain[1], oldStart, firstEnd.plusDays(2));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, second));
        given(semesterDeadlineRepository.findByPublicId(second.getPublicId())).willReturn(Optional.of(second));

        service.batchUpdateDeadlines(batch(item(second.getPublicId(), null, oldStart, firstEnd.plusDays(9), null)));

        assertThat(captureSaved()).containsExactly(second);
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. The chain has \"Đăng kí giáo viên hướng dẫn\" (Giao nhận) followed by \"Thành lập hội đồng\" (Đánh giá). The second milestone starts when the first one ends",
            input = "move only the first end 3 days later without updating the second milestone",
            exception = "The second milestone would start before the previous one ends")
    void UTC029_batchUpdateDeadlines_endMovedPastNextStart_throwAppException() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubChain();
        LocalDateTime oldEnd = LocalDateTime.now().plusDays(5);
        SemesterDeadline first = savedDeadline(semester, chain[0], oldEnd.minusDays(1), oldEnd);
        SemesterDeadline second = savedDeadline(semester, chain[1], oldEnd, oldEnd.plusDays(10));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, second));
        given(semesterDeadlineRepository.findByPublicId(first.getPublicId())).willReturn(Optional.of(first));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(batch(
                item(first.getPublicId(), null, oldEnd.minusDays(1), oldEnd.plusDays(3), null))))
                .extracting("errorCode").isEqualTo(ErrorCode.DEADLINE_SEQUENCE_INVALID);

        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC031", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Request validation of one milestone item",
            input = "startDate given, endDate = null",
            returns = "The item passes request validation; the service decides whether the end may be blank")
    void UTC031_batchUpdateDeadlines_endDateNull_passesValidation() {
        try (var factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator()
                    .validate(item(UUID.randomUUID(), null, LocalDateTime.now(), null, null));

            assertThat(violations).isEmpty();
        }
    }

    // Lưu 1 mốc đã có bản ghi (chưa chắc đã có giờ); trả về mốc đã được chỉnh theo request
    private SemesterDeadline saveBlankEnd(DeadlineTemplate template, SemesterDeadline existing, LocalDateTime start) {
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(existing));
        given(semesterDeadlineRepository.findByPublicId(existing.getPublicId())).willReturn(Optional.of(existing));
        service.batchUpdateDeadlines(batch(item(existing.getPublicId(), null, start, null, null)));
        return existing;
    }

    @Test
    @UnitTestCase(id = "UTC036", method = "batchUpdateDeadlines", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. Milestone \"Thành lập hội đồng\" (Đánh giá, the only milestone in the chain) has a record but no start or end time has ever been set",
            input = "request = {semesterId: Học kỳ 1 năm học 2026-2027, deadlines: [{deadlineId: milestone \"Thành lập hội đồng\", startDate: 1 hour ago, endDate: null}]}",
            returns = "The milestone is saved without an end time, with status Đang diễn ra; it is open now and is not considered ended even 5 years later")
    void UTC036_batchUpdateDeadlines_endNeverSet_savedOpenWithoutEnd() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate template = template(20L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1);
        given(deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc()).willReturn(List.of(template));
        SemesterDeadline existing = savedDeadline(semester, template, null, null);

        saveBlankEnd(template, existing, LocalDateTime.now().minusHours(1));

        assertThat(captureSaved()).containsExactly(existing);
        assertThat(existing.getEndDate()).isNull();
        assertThat(existing.getStatus()).isEqualTo(DeadlineStatus.IN_PROGRESS);
        assertThat(existing.isOpenAt(LocalDateTime.now())).isTrue();
        assertThat(existing.isEndedAt(LocalDateTime.now().plusYears(5))).isFalse();
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. Milestone \"Thành lập hội đồng\" already has a saved start time (2 days ago) and end time (1 day ago)",
            input = "request = {semesterId: Học kỳ 1 năm học 2026-2027, deadlines: [{deadlineId: milestone \"Thành lập hội đồng\", startDate: unchanged, endDate: null}]}",
            exception = "Thời gian kết thúc không được để trống")
    void UTC037_batchUpdateDeadlines_clearSavedEnd_throwAppException() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate template = template(20L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1);
        SemesterDeadline existing = savedDeadline(semester, template,
                LocalDateTime.now().minusDays(2), LocalDateTime.now().minusDays(1));

        assertThatThrownBy(() -> saveBlankEnd(template, existing, existing.getStartDate()))
                .extracting("errorCode").isEqualTo(ErrorCode.END_DATE_REQUIRED);

        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. Milestone \"Đăng kí giáo viên hướng dẫn\" (Giao nhận) has a record but no time has been set",
            input = "request = {semesterId: Học kỳ 1 năm học 2026-2027, deadlines: [{deadlineId: milestone \"Đăng kí giáo viên hướng dẫn\", startDate: now, endDate: null}]}",
            exception = "Thời gian kết thúc không được để trống")
    void UTC038_batchUpdateDeadlines_firstMilestoneWithoutEnd_throwAppException() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate template = template(10L, "Đăng kí giáo viên hướng dẫn", DeadlineStage.GIAO_NHAN, 1);
        SemesterDeadline existing = savedDeadline(semester, template, null, null);

        assertThatThrownBy(() -> saveBlankEnd(template, existing, LocalDateTime.now()))
                .extracting("errorCode").isEqualTo(ErrorCode.END_DATE_REQUIRED);

        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    // ===== Mốc ở giữa chưa đặt giờ =====

    private DeadlineTemplate[] stubThreeChain() {
        DeadlineTemplate first = template(10L, "Đăng kí giáo viên hướng dẫn", DeadlineStage.GIAO_NHAN, 3);
        DeadlineTemplate middle = template(12L, "Hạn nộp báo cáo", DeadlineStage.THUC_HIEN, 1);
        DeadlineTemplate last = template(11L, "Thành lập hội đồng", DeadlineStage.DANH_GIA, 1);
        given(deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc())
                .willReturn(List.of(last, first, middle));
        return new DeadlineTemplate[]{first, middle, last};
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "The chain has 3 milestones. The first one ends in 5 days; the middle one has never been set",
            input = "set the third milestone to start 1 day before the first one ends",
            exception = "The third milestone may not start before the nearest earlier end time")
    void UTC032_batchUpdateDeadlines_gapInChain_checkNearestEarlierEnd() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubThreeChain();
        LocalDateTime firstEnd = LocalDateTime.now().plusDays(5);
        SemesterDeadline first = savedDeadline(semester, chain[0], firstEnd.minusDays(2), firstEnd);
        SemesterDeadline last = savedDeadline(semester, chain[2], firstEnd.plusDays(1), firstEnd.plusDays(2));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, last));
        given(semesterDeadlineRepository.findByPublicId(last.getPublicId())).willReturn(Optional.of(last));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(batch(
                item(last.getPublicId(), null, firstEnd.minusDays(1), firstEnd.plusDays(2), null))))
                .hasMessageContaining("Đăng kí giáo viên hướng dẫn")
                .extracting("errorCode").isEqualTo(ErrorCode.DEADLINE_SEQUENCE_INVALID);

        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "batchUpdateDeadlines", type = Type.ABNORMAL,
            precondition = "The chain has 3 milestones. The first one ends in 5 days; the middle one has never been set",
            input = "extend only the first end past the start of the third milestone",
            exception = "The third milestone would start before the first one ends, even across the empty milestone")
    void UTC033_batchUpdateDeadlines_endMovedPastLaterStartAcrossGap_throwAppException() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubThreeChain();
        LocalDateTime firstEnd = LocalDateTime.now().plusDays(5);
        SemesterDeadline first = savedDeadline(semester, chain[0], firstEnd.minusDays(2), firstEnd);
        SemesterDeadline last = savedDeadline(semester, chain[2], firstEnd.plusDays(1), firstEnd.plusDays(9));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, last));
        given(semesterDeadlineRepository.findByPublicId(first.getPublicId())).willReturn(Optional.of(first));

        assertThatThrownBy(() -> service.batchUpdateDeadlines(batch(
                item(first.getPublicId(), null, firstEnd.minusDays(2), firstEnd.plusDays(3), null))))
                .extracting("errorCode").isEqualTo(ErrorCode.DEADLINE_SEQUENCE_INVALID);

        verify(semesterDeadlineRepository, never()).saveAll(any());
    }

    @Test
    @UnitTestCase(id = "UTC034", method = "batchUpdateDeadlines", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. The chain has \"Đăng kí giáo viên hướng dẫn\" (Giao nhận) followed by \"Thành lập hội đồng\" (Đánh giá). The saved end of the first milestone has 59 seconds",
            input = "update the second milestone to start in the same minute, without seconds",
            returns = "Milestones are compared by minute, so the update is accepted")
    void UTC034_batchUpdateDeadlines_sameMinuteDifferentSeconds_saved() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubChain();
        LocalDateTime previousEnd = LocalDateTime.now().plusDays(5).withSecond(59).withNano(0);
        LocalDateTime sameMinute = previousEnd.withSecond(0);
        SemesterDeadline first = savedDeadline(semester, chain[0], previousEnd.minusDays(1), previousEnd);
        SemesterDeadline second = savedDeadline(semester, chain[1], previousEnd.plusDays(1), previousEnd.plusDays(2));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, second));
        given(semesterDeadlineRepository.findByPublicId(second.getPublicId())).willReturn(Optional.of(second));

        service.batchUpdateDeadlines(batch(
                item(second.getPublicId(), null, sameMinute, previousEnd.plusDays(2), null)));

        verify(semesterDeadlineRepository).saveAll(any());
        assertThat(second.getStartDate()).isEqualTo(sameMinute);
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "batchUpdateDeadlines", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2026-2027 exists. The chain has 3 milestones in order: \"Đăng kí giáo viên hướng dẫn\" ends in 5 days, \"Hạn nộp báo cáo\" only has an end time (day 7, no start time), \"Thành lập hội đồng\" runs from day 8 to day 9",
            input = "extend only the end of \"Thành lập hội đồng\" to day 12",
            returns = "The milestone without a start time and the pair whose times are not changed are skipped by the sequence check; the update is saved")
    void UTC035_batchUpdateDeadlines_middleWithoutStartAndUnchangedPair_skipSequenceCheck() {
        Semester semester = stubSemesterForChain();
        DeadlineTemplate[] chain = stubThreeChain();
        LocalDateTime base = LocalDateTime.now().plusDays(5).withSecond(0).withNano(0);
        SemesterDeadline first = savedDeadline(semester, chain[0], base.minusDays(2), base);
        SemesterDeadline middle = savedDeadline(semester, chain[1], null, base.plusDays(2));
        SemesterDeadline last = savedDeadline(semester, chain[2], base.plusDays(3), base.plusDays(4));
        given(semesterDeadlineRepository.findAllBySemesterId(1L)).willReturn(List.of(first, middle, last));
        given(semesterDeadlineRepository.findByPublicId(last.getPublicId())).willReturn(Optional.of(last));

        service.batchUpdateDeadlines(batch(
                item(last.getPublicId(), null, base.plusDays(3), base.plusDays(7), null)));

        verify(semesterDeadlineRepository).saveAll(any());
        assertThat(last.getEndDate()).isEqualTo(base.plusDays(7));
    }
}
