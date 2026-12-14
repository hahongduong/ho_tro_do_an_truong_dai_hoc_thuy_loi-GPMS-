package com.example.tlu_gpms_system.features.semester.service.impl;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.enums.TemplateDisplayStatus;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationTemplateService;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterConfigRequest;
import com.example.tlu_gpms_system.features.semester.dto.request.SemesterRequest;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterConfigResponse;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterEvaluationTemplateResponse;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.entity.SemesterConfig;
import com.example.tlu_gpms_system.features.semester.mapper.SemesterMapping;
import com.example.tlu_gpms_system.features.semester.repository.SemesterConfigRepository;
import com.example.tlu_gpms_system.features.semester.repository.SemesterRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class SemesterServiceImplTest {

    private static final String SEMESTER_NAME = "Học kỳ 1 năm học 2025-2026";

    @Mock SemesterRepository semesterRepository;
    @Mock SemesterConfigRepository semesterConfigRepository;
    @Mock SemesterMapping semesterMapping;
    @Mock EvaluationTemplateService evaluationTemplateService;

    @InjectMocks SemesterServiceImpl semesterService;

    @Captor ArgumentCaptor<Semester> semesterCaptor;
    @Captor ArgumentCaptor<SemesterConfig> configCaptor;

    // ===================== Dữ liệu dùng chung =====================

    private static Semester semester(Long id, String name, LocalDate start, LocalDate end, SemesterStatus status) {
        return Semester.builder().id(id).name(name).startDate(start).endDate(end).status(status).build();
    }

    private static Semester semester10() {
        return semester(10L, SEMESTER_NAME, LocalDate.of(2025, 8, 1), LocalDate.of(2026, 1, 31),
                SemesterStatus.ONGOING);
    }

    private static EvaluationTemplate template(Long id, String name) {
        return EvaluationTemplate.builder().id(id).name(name).build();
    }

    // Cấu hình khung thời gian mặc định của hệ thống: Kỳ 1 từ 01/08 đến 31/01, Kỳ 2 từ 01/02 đến 31/07
    private static SemesterConfig defaultConfig() {
        return SemesterConfig.builder().term1StartMonth(8).term1StartDay(1).term1EndMonth(1).term1EndDay(31)
                .term2StartMonth(2).term2StartDay(1).term2EndMonth(7).term2EndDay(31).build();
    }

    // Cấu hình để autoSyncSemesters cho kết quả không phụ thuộc ngày chạy test:
    // Kỳ 1 từ 01/01 đến 31/12 (tháng hiện tại luôn thuộc Kỳ 1), Kỳ 2 từ 01/02 đến 31/07
    private static SemesterConfig alwaysTerm1Config() {
        return SemesterConfig.builder().term1StartMonth(1).term1StartDay(1).term1EndMonth(12).term1EndDay(31)
                .term2StartMonth(2).term2StartDay(1).term2EndMonth(7).term2EndDay(31).build();
    }

    private static String currentTermName() {
        int year = LocalDate.now().getYear();
        return String.format("Học kỳ 1 năm học %d-%d", year, year + 1);
    }

    private static String nextTermName() {
        int year = LocalDate.now().getYear();
        return String.format("Học kỳ 2 năm học %d-%d", year, year + 1);
    }

    private static void assertAppError(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .hasMessage(code.getMessage())
                .extracting("errorCode")
                .isEqualTo(code);
    }

    // ===== getAll =====

    // getAll(String keyword, String status, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC001", method = "getAll", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "keyword = \"học kỳ\"\n" +
                    "status = \"ALL\"\n" +
                    "pageable = page 0, size 10, sorted by id in descending order",
            returns = "The first page is returned with 10 records per page and contains 1 semester Học kỳ 1 năm học 2025-2026. Semesters of every status are searched")
    void UTC001_getAll_statusAll_noStatusFilter() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        Semester sem = semester10();
        SemesterResponse response = SemesterResponse.builder().name(SEMESTER_NAME).build();
        given(semesterRepository.findAllWithFilter("học kỳ", null, pageable))
                .willReturn(new PageImpl<>(List.of(sem), pageable, 1));
        given(semesterMapping.toResponse(sem)).willReturn(response);

        PageResponse<SemesterResponse> result = semesterService.getAll("học kỳ", "ALL", pageable);

        assertThat(result.getContent()).containsExactly(response);
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getPage()).isZero();
        assertThat(result.getSize()).isEqualTo(10);
        verify(semesterRepository).findAllWithFilter(eq("học kỳ"), isNull(), eq(pageable));
    }

    @Test
    @UnitTestCase(id = "UTC002", method = "getAll", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress",
            input = "keyword = null\n" +
                    "status = \" ongoing \"\n" +
                    "pageable = page 0, size 10, sorted by id in descending order",
            returns = "Only semesters in progress are searched (the status ignores letter case and surrounding spaces). The returned list contains 1 semester Học kỳ 1 năm học 2025-2026")
    void UTC002_getAll_statusOngoing_filterByOngoing() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        Semester sem = semester10();
        SemesterResponse response = SemesterResponse.builder().name(SEMESTER_NAME).build();
        given(semesterRepository.findAllWithFilter(null, SemesterStatus.ONGOING, pageable))
                .willReturn(new PageImpl<>(List.of(sem), pageable, 1));
        given(semesterMapping.toResponse(sem)).willReturn(response);

        PageResponse<SemesterResponse> result = semesterService.getAll(null, " ongoing ", pageable);

        assertThat(result.getContent()).containsExactly(response);
        verify(semesterRepository).findAllWithFilter(isNull(), eq(SemesterStatus.ONGOING), eq(pageable));
    }

    @Test
    @UnitTestCase(id = "UTC003", method = "getAll", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress",
            input = "keyword = null\n" +
                    "status = \"Đang diễn ra\"\n" +
                    "pageable = page 0, size 10, sorted by id in descending order",
            returns = "The status label shown on screen is understood as the in-progress status: only semesters in progress are searched")
    void UTC003_getAll_statusByDescription_filterByOngoing() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        given(semesterRepository.findAllWithFilter(null, SemesterStatus.ONGOING, pageable))
                .willReturn(new PageImpl<>(List.of(), pageable, 0));

        PageResponse<SemesterResponse> result = semesterService.getAll(null, "Đang diễn ra", pageable);

        assertThat(result.getContent()).isEmpty();
        verify(semesterRepository).findAllWithFilter(isNull(), eq(SemesterStatus.ONGOING), eq(pageable));
    }

    @Test
    @UnitTestCase(id = "UTC004", method = "getAll", type = Type.BOUNDARY,
            input = "keyword = null\n" +
                    "status = null\n" +
                    "pageable = page 0, size 10, sorted by id in descending order",
            returns = "Semesters of every status are searched and the returned list is empty when there is no semester")
    void UTC004_getAll_statusNull_noStatusFilter() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        given(semesterRepository.findAllWithFilter(null, null, pageable))
                .willReturn(new PageImpl<>(List.of(), pageable, 0));

        PageResponse<SemesterResponse> result = semesterService.getAll(null, null, pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        verify(semesterRepository).findAllWithFilter(isNull(), isNull(), eq(pageable));
    }

    @Test
    @UnitTestCase(id = "UTC005", method = "getAll", type = Type.BOUNDARY,
            input = "keyword = \"học kỳ\"\n" +
                    "status = \"   \" (blank)\n" +
                    "pageable = page 0, size 10, sorted by id in descending order",
            returns = "A blank status is treated as no status filter: semesters of every status are searched")
    void UTC005_getAll_statusBlank_noStatusFilter() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        given(semesterRepository.findAllWithFilter("học kỳ", null, pageable))
                .willReturn(new PageImpl<>(List.of(), pageable, 0));

        semesterService.getAll("học kỳ", "   ", pageable);

        verify(semesterRepository).findAllWithFilter(eq("học kỳ"), isNull(), eq(pageable));
    }

    // ===== getByPublicId =====

    // getByPublicId(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getByPublicId", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026",
            returns = "The information of semester Học kỳ 1 năm học 2025-2026 is returned")
    void UTC006_getByPublicId_found_returnResponse() {
        Semester sem = semester10();
        SemesterResponse response = SemesterResponse.builder().name(SEMESTER_NAME).build();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        given(semesterMapping.toResponse(sem)).willReturn(response);

        SemesterResponse result = semesterService.getByPublicId(sem.getPublicId());

        assertThat(result).isSameAs(response);
    }

    @Test
    @UnitTestCase(id = "UTC007", method = "getByPublicId", type = Type.ABNORMAL,
            input = "publicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC007_getByPublicId_notFound_throwAppException() {
        assertAppError(() -> semesterService.getByPublicId(UUID.randomUUID()), ErrorCode.SEMESTER_NOT_FOUND);
    }

    // ===== getSemesterEntity =====

    // getSemesterEntity(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getSemesterEntity", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026",
            returns = "Semester Học kỳ 1 năm học 2025-2026 is returned")
    void UTC008_getSemesterEntity_found_returnSemester() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));

        Semester result = semesterService.getSemesterEntity(sem.getPublicId());

        assertThat(result).isSameAs(sem);
    }

    @Test
    @UnitTestCase(id = "UTC009", method = "getSemesterEntity", type = Type.ABNORMAL,
            input = "publicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC009_getSemesterEntity_notFound_throwAppException() {
        assertAppError(() -> semesterService.getSemesterEntity(UUID.randomUUID()), ErrorCode.SEMESTER_NOT_FOUND);
    }

    // ===== findCurrentSemesterEntity =====

    // findCurrentSemesterEntity()
    @Test
    @UnitTestCase(id = "UTC010", method = "findCurrentSemesterEntity", type = Type.NORMAL,
            precondition = "Today falls within the dates of semester Học kỳ 1 năm học 2025-2026",
            input = "N/A",
            returns = "Semester Học kỳ 1 năm học 2025-2026 is returned")
    void UTC010_findCurrentSemesterEntity_todayInSemester_returnIt() {
        Semester sem = semester10();
        given(semesterRepository.findSemesterByDate(LocalDate.now())).willReturn(Optional.of(sem));

        Optional<Semester> result = semesterService.findCurrentSemesterEntity();

        assertThat(result).containsSame(sem);
    }

    @Test
    @UnitTestCase(id = "UTC011", method = "findCurrentSemesterEntity", type = Type.NORMAL,
            precondition = "Today does not fall within the dates of any semester, but semester Học kỳ 1 năm học 2025-2026 is marked as in progress",
            input = "N/A",
            returns = "The semester marked as in progress, Học kỳ 1 năm học 2025-2026, is returned")
    void UTC011_findCurrentSemesterEntity_noSemesterByDate_returnOngoingSemester() {
        Semester sem = semester10();
        given(semesterRepository.findFirstByStatus(SemesterStatus.ONGOING)).willReturn(Optional.of(sem));

        Optional<Semester> result = semesterService.findCurrentSemesterEntity();

        assertThat(result).containsSame(sem);
    }

    @Test
    @UnitTestCase(id = "UTC012", method = "findCurrentSemesterEntity", type = Type.BOUNDARY,
            precondition = "There is no semester containing today and no semester in progress",
            input = "N/A",
            returns = "No semester is returned (empty result)")
    void UTC012_findCurrentSemesterEntity_noSemester_returnEmpty() {
        Optional<Semester> result = semesterService.findCurrentSemesterEntity();

        assertThat(result).isEmpty();
    }

    // ===== resolveSemesterEntity =====

    // resolveSemesterEntity(String semesterIdStr)
    @Test
    @UnitTestCase(id = "UTC013", method = "resolveSemesterEntity", type = Type.NORMAL,
            precondition = "Today falls within the dates of semester Học kỳ 1 năm học 2025-2026",
            input = "semesterIdStr = null",
            returns = "The current semester Học kỳ 1 năm học 2025-2026 is returned")
    void UTC013_resolveSemesterEntity_null_returnCurrentSemester() {
        Semester sem = semester10();
        given(semesterRepository.findSemesterByDate(LocalDate.now())).willReturn(Optional.of(sem));

        Semester result = semesterService.resolveSemesterEntity(null);

        assertThat(result).isSameAs(sem);
    }

    @Test
    @UnitTestCase(id = "UTC014", method = "resolveSemesterEntity", type = Type.NORMAL,
            precondition = "Today falls within the dates of semester Học kỳ 1 năm học 2025-2026",
            input = "semesterIdStr = \"CURRENT\"",
            returns = "The current semester Học kỳ 1 năm học 2025-2026 is returned (the keyword ignores letter case)")
    void UTC014_resolveSemesterEntity_currentKeyword_returnCurrentSemester() {
        Semester sem = semester10();
        given(semesterRepository.findSemesterByDate(LocalDate.now())).willReturn(Optional.of(sem));

        Semester result = semesterService.resolveSemesterEntity("CURRENT");

        assertThat(result).isSameAs(sem);
    }

    @Test
    @UnitTestCase(id = "UTC015", method = "resolveSemesterEntity", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 is in progress but today is outside its dates",
            input = "semesterIdStr = \"   \" (blank)",
            returns = "The semester in progress, Học kỳ 1 năm học 2025-2026, is returned")
    void UTC015_resolveSemesterEntity_blank_returnOngoingSemester() {
        Semester sem = semester10();
        given(semesterRepository.findFirstByStatus(SemesterStatus.ONGOING)).willReturn(Optional.of(sem));

        Semester result = semesterService.resolveSemesterEntity("   ");

        assertThat(result).isSameAs(sem);
    }

    @Test
    @UnitTestCase(id = "UTC016", method = "resolveSemesterEntity", type = Type.ABNORMAL,
            precondition = "There is no semester containing today and no semester in progress",
            input = "semesterIdStr = \"current\"",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC016_resolveSemesterEntity_noCurrentSemester_throwAppException() {
        assertAppError(() -> semesterService.resolveSemesterEntity("current"), ErrorCode.CURRENT_SEMESTER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC017", method = "resolveSemesterEntity", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists with the numeric identifier 10",
            input = "semesterIdStr = \"10\"",
            returns = "Semester Học kỳ 1 năm học 2025-2026 is returned")
    void UTC017_resolveSemesterEntity_numericId_returnSemester() {
        Semester sem = semester10();
        given(semesterRepository.findById(10L)).willReturn(Optional.of(sem));

        Semester result = semesterService.resolveSemesterEntity("10");

        assertThat(result).isSameAs(sem);
    }

    @Test
    @UnitTestCase(id = "UTC018", method = "resolveSemesterEntity", type = Type.ABNORMAL,
            precondition = "No semester has the numeric identifier 99",
            input = "semesterIdStr = \"99\"",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC018_resolveSemesterEntity_numericIdNotFound_throwAppException() {
        assertAppError(() -> semesterService.resolveSemesterEntity("99"), ErrorCode.SEMESTER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC019", method = "resolveSemesterEntity", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "semesterIdStr = public identifier of semester Học kỳ 1 năm học 2025-2026",
            returns = "Semester Học kỳ 1 năm học 2025-2026 is returned")
    void UTC019_resolveSemesterEntity_publicId_returnSemester() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));

        Semester result = semesterService.resolveSemesterEntity(sem.getPublicId().toString());

        assertThat(result).isSameAs(sem);
    }

    @Test
    @UnitTestCase(id = "UTC020", method = "resolveSemesterEntity", type = Type.ABNORMAL,
            input = "semesterIdStr = public identifier of a non-existent semester",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC020_resolveSemesterEntity_publicIdNotFound_throwAppException() {
        String unknown = UUID.randomUUID().toString();

        assertAppError(() -> semesterService.resolveSemesterEntity(unknown), ErrorCode.SEMESTER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC021", method = "resolveSemesterEntity", type = Type.ABNORMAL,
            input = "semesterIdStr = \"abc\" (neither a number nor a valid identifier)",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC021_resolveSemesterEntity_invalidFormat_throwAppException() {
        assertAppError(() -> semesterService.resolveSemesterEntity("abc"), ErrorCode.SEMESTER_NOT_FOUND);
    }

    // ===== saveSemesterEntity =====

    // saveSemesterEntity(Semester semester)
    @Test
    @UnitTestCase(id = "UTC022", method = "saveSemesterEntity", type = Type.NORMAL,
            input = "semester = Học kỳ 1 năm học 2025-2026",
            returns = "Semester Học kỳ 1 năm học 2025-2026 is saved and returned")
    void UTC022_saveSemesterEntity_valid_savedAndReturned() {
        Semester sem = semester10();
        given(semesterRepository.save(sem)).willReturn(sem);

        Semester result = semesterService.saveSemesterEntity(sem);

        assertThat(result).isSameAs(sem);
        verify(semesterRepository).save(sem);
    }

    // ===== getCurrentSemester =====

    // getCurrentSemester()
    @Test
    @UnitTestCase(id = "UTC023", method = "getCurrentSemester", type = Type.NORMAL,
            precondition = "Today falls within the dates of semester Học kỳ 1 năm học 2025-2026",
            input = "N/A",
            returns = "The information of semester Học kỳ 1 năm học 2025-2026 is returned. No new semester is created")
    void UTC023_getCurrentSemester_todayInSemester_returnResponse() {
        Semester sem = semester10();
        SemesterResponse response = SemesterResponse.builder().name(SEMESTER_NAME).build();
        given(semesterRepository.findSemesterByDate(LocalDate.now())).willReturn(Optional.of(sem));
        given(semesterMapping.toResponse(sem)).willReturn(response);

        SemesterResponse result = semesterService.getCurrentSemester();

        assertThat(result).isSameAs(response);
        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC024", method = "getCurrentSemester", type = Type.NORMAL,
            precondition = "Today does not fall within the dates of any semester, but semester Học kỳ 1 năm học 2025-2026 is marked as in progress",
            input = "N/A",
            returns = "The information of the semester in progress, Học kỳ 1 năm học 2025-2026, is returned. No new semester is created")
    void UTC024_getCurrentSemester_noSemesterByDate_returnOngoingSemester() {
        Semester sem = semester10();
        SemesterResponse response = SemesterResponse.builder().name(SEMESTER_NAME).build();
        given(semesterRepository.findFirstByStatus(SemesterStatus.ONGOING)).willReturn(Optional.of(sem));
        given(semesterMapping.toResponse(sem)).willReturn(response);

        SemesterResponse result = semesterService.getCurrentSemester();

        assertThat(result).isSameAs(response);
        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC025", method = "getCurrentSemester", type = Type.NORMAL,
            precondition = "The system has no semester yet. The time frame of term 1 is configured from 01/01 to 31/12, so the current month always belongs to term 1. After the automatic creation of semesters the current semester Học kỳ 1 năm học 2025-2026 exists",
            input = "N/A",
            returns = "The semesters are created automatically (current term and next term) and the information of the current semester Học kỳ 1 năm học 2025-2026 is returned")
    void UTC025_getCurrentSemester_noSemester_autoCreateThenReturn() {
        Semester sem = semester10();
        SemesterResponse response = SemesterResponse.builder().name(SEMESTER_NAME).build();
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(alwaysTerm1Config()));
        // Lần 1: getCurrentSemester chưa thấy; lần 2: autoSyncSemesters kiểm tra kỳ hiện tại; lần 3: sau khi tạo mới
        given(semesterRepository.findSemesterByDate(LocalDate.now()))
                .willReturn(Optional.empty(), Optional.empty(), Optional.of(sem));
        given(semesterMapping.toResponse(sem)).willReturn(response);

        SemesterResponse result = semesterService.getCurrentSemester();

        assertThat(result).isSameAs(response);
        verify(semesterRepository, times(2)).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC026", method = "getCurrentSemester", type = Type.ABNORMAL,
            precondition = "The system has no semester and none can be found even after the automatic creation of semesters",
            input = "N/A",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC026_getCurrentSemester_stillNoSemesterAfterSync_throwAppException() {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(alwaysTerm1Config()));

        assertAppError(() -> semesterService.getCurrentSemester(), ErrorCode.SEMESTER_NOT_FOUND);
    }

    // ===== update =====

    // update(UUID publicId, SemesterRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "update", type = Type.ABNORMAL,
            input = "publicId = non-existent semester identifier\n" +
                    "request = {startDate: 2025-08-01, endDate: 2026-01-31, other fields unchanged}",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC027_update_semesterNotFound_throwAppException() {
        SemesterRequest request = SemesterRequest.builder()
                .startDate(LocalDate.of(2025, 8, 1)).endDate(LocalDate.of(2026, 1, 31)).build();

        assertAppError(() -> semesterService.update(UUID.randomUUID(), request), ErrorCode.SEMESTER_NOT_FOUND);

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC028", method = "update", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: null, endDate: 2026-01-31, other fields unchanged}",
            exception = "Ngày bắt đầu không được để trống")
    void UTC028_update_startDateNull_throwAppException() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder().endDate(LocalDate.of(2026, 1, 31)).build();

        assertAppError(() -> semesterService.update(sem.getPublicId(), request), ErrorCode.SEMESTER_START_DATE_NULL);

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC029", method = "update", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: 2025-08-01, endDate: null, other fields unchanged}",
            exception = "Ngày kết thúc không được để trống")
    void UTC029_update_endDateNull_throwAppException() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder().startDate(LocalDate.of(2025, 8, 1)).build();

        assertAppError(() -> semesterService.update(sem.getPublicId(), request), ErrorCode.SEMESTER_END_DATE_NULL);

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC030", method = "update", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: 2025-08-01, endDate: 2025-08-01 (same day as the start), other fields unchanged}",
            exception = "Ngày bắt đầu phải đứng trước ngày kết thúc")
    void UTC030_update_startEqualsEnd_throwAppException() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder()
                .startDate(LocalDate.of(2025, 8, 1)).endDate(LocalDate.of(2025, 8, 1)).build();

        assertAppError(() -> semesterService.update(sem.getPublicId(), request), ErrorCode.INVALID_SEMESTER_DATES);

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC031", method = "update", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: 2026-02-01, endDate: 2025-08-01 (before the start), other fields unchanged}",
            exception = "Ngày bắt đầu phải đứng trước ngày kết thúc")
    void UTC031_update_startAfterEnd_throwAppException() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder()
                .startDate(LocalDate.of(2026, 2, 1)).endDate(LocalDate.of(2025, 8, 1)).build();

        assertAppError(() -> semesterService.update(sem.getPublicId(), request), ErrorCode.INVALID_SEMESTER_DATES);

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC032", method = "update", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists. Another semester Học kỳ 2 năm học 2025-2026 already covers some days of the new period",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: 2025-08-01, endDate: 2026-03-31, other fields unchanged}",
            exception = "Khoảng thời gian học kỳ bị trùng lặp với học kỳ khác")
    void UTC032_update_dateOverlap_throwAppException() {
        Semester sem = semester10();
        LocalDate start = LocalDate.of(2025, 8, 1);
        LocalDate end = LocalDate.of(2026, 3, 31);
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        given(semesterRepository.findOverlappingSemesters(sem.getPublicId(), start, end))
                .willReturn(List.of(semester(11L, "Học kỳ 2 năm học 2025-2026", LocalDate.of(2026, 2, 1),
                        LocalDate.of(2026, 7, 31), SemesterStatus.UPCOMING)));
        SemesterRequest request = SemesterRequest.builder().startDate(start).endDate(end).build();

        assertAppError(() -> semesterService.update(sem.getPublicId(), request), ErrorCode.SEMESTER_DATE_OVERLAP);

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC033", method = "update", type = Type.ABNORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists. The name Học kỳ 2 năm học 2025-2026 already belongs to another semester",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {name: \"  Học kỳ 2 năm học 2025-2026 \", startDate: 2025-08-01, endDate: 2026-01-31, other fields unchanged}",
            exception = "Tên học kỳ đã tồn tại trong hệ thống")
    void UTC033_update_nameExists_throwAppException() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        given(semesterRepository.existsByNameAndPublicIdNot("Học kỳ 2 năm học 2025-2026", sem.getPublicId()))
                .willReturn(true);
        SemesterRequest request = SemesterRequest.builder().name("  Học kỳ 2 năm học 2025-2026 ")
                .startDate(LocalDate.of(2025, 8, 1)).endDate(LocalDate.of(2026, 1, 31)).build();

        assertAppError(() -> semesterService.update(sem.getPublicId(), request), ErrorCode.SEMESTER_NAME_EXIST);

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC034", method = "update", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists and no other semester overlaps the new period or uses the new name",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {name: \"  Học kỳ 1 năm học 2025-2026 (điều chỉnh) \", academicYear: \" 2025-2026 \", term: \" Học kỳ 1 \", startDate: 30 days before today (same as the current start date), endDate: 60 days after today, applyToFutureSemesters: null}",
            returns = "The semester is saved with the name \"Học kỳ 1 năm học 2025-2026 (điều chỉnh)\", academic year \"2025-2026\", term \"Học kỳ 1\" (surrounding spaces removed), the new end date and the status In progress. The time frame of future semesters is not changed and the rubrics are not reassigned")
    void UTC034_update_validRequest_savedWithTrimmedValues() {
        LocalDate today = LocalDate.now();
        Semester sem = semester(10L, SEMESTER_NAME, today.minusDays(30), today.plusDays(10), SemesterStatus.ONGOING);
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder().name("  Học kỳ 1 năm học 2025-2026 (điều chỉnh) ")
                .academicYear(" 2025-2026 ").term(" Học kỳ 1 ")
                .startDate(today.minusDays(30)).endDate(today.plusDays(60)).build();

        semesterService.update(sem.getPublicId(), request);

        verify(semesterRepository).existsByNameAndPublicIdNot("Học kỳ 1 năm học 2025-2026 (điều chỉnh)", sem.getPublicId());
        verify(semesterRepository).save(semesterCaptor.capture());
        Semester saved = semesterCaptor.getValue();
        assertThat(saved).isSameAs(sem);
        assertThat(saved.getName()).isEqualTo("Học kỳ 1 năm học 2025-2026 (điều chỉnh)");
        assertThat(saved.getAcademicYear()).isEqualTo("2025-2026");
        assertThat(saved.getTerm()).isEqualTo("Học kỳ 1");
        assertThat(saved.getStartDate()).isEqualTo(today.minusDays(30));
        assertThat(saved.getEndDate()).isEqualTo(today.plusDays(60));
        assertThat(saved.getStatus()).isEqualTo(SemesterStatus.ONGOING);
        verifyNoInteractions(semesterConfigRepository);
        verifyNoInteractions(evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC035", method = "update", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 uses 3 rubrics (advisor, examiner and council forms). Advisor evaluation sheets already exist for this semester, no examiner or council sheet exists. A different examiner rubric applies to the new start date, and no council rubric applies to it",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: 30 days before today (changed from 60 days before today), endDate: 60 days after today, other fields unchanged}",
            returns = "Because the start date changed: the advisor rubric is kept (sheets already exist), the examiner rubric is replaced by the rubric that applies to the new start date, and the council rubric is cleared")
    void UTC035_update_startDateChanged_reassignTemplatesWithoutSheets() {
        LocalDate today = LocalDate.now();
        Semester sem = semester(10L, SEMESTER_NAME, today.minusDays(60), today.plusDays(60), SemesterStatus.ONGOING);
        EvaluationTemplate advisorOld = template(1L, "Rubric hướng dẫn cũ");
        EvaluationTemplate examinerOld = template(2L, "Rubric phản biện cũ");
        EvaluationTemplate examinerNew = template(4L, "Rubric phản biện mới");
        sem.setAdvisorTemplate(advisorOld);
        sem.setExaminerTemplate(examinerOld);
        sem.setCouncilTemplate(template(3L, "Rubric hội đồng cũ"));
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        given(evaluationTemplateService.hasSheets(10L, EvaluationType.ADVISOR)).willReturn(true);
        given(evaluationTemplateService.hasSheets(10L, EvaluationType.EXAMINER)).willReturn(false);
        given(evaluationTemplateService.hasSheets(10L, EvaluationType.COUNCIL)).willReturn(false);
        given(evaluationTemplateService.findEffectiveTemplate(EvaluationType.EXAMINER, sem))
                .willReturn(Optional.of(examinerNew));
        given(evaluationTemplateService.findEffectiveTemplate(EvaluationType.COUNCIL, sem))
                .willReturn(Optional.empty());
        SemesterRequest request = SemesterRequest.builder()
                .startDate(today.minusDays(30)).endDate(today.plusDays(60)).build();

        semesterService.update(sem.getPublicId(), request);

        assertThat(sem.getAdvisorTemplate()).isSameAs(advisorOld);
        assertThat(sem.getExaminerTemplate()).isSameAs(examinerNew);
        assertThat(sem.getCouncilTemplate()).isNull();
        verify(evaluationTemplateService, never()).findEffectiveTemplate(EvaluationType.ADVISOR, sem);
        verify(semesterRepository).save(sem);
    }

    @Test
    @UnitTestCase(id = "UTC036", method = "update", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists in the system",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {name: \"   \" (blank), startDate: 30 days before today (unchanged), endDate: 60 days after today, other fields unchanged}",
            returns = "The semester keeps the name Học kỳ 1 năm học 2025-2026 (a blank name is ignored) and the name is not checked for duplicates")
    void UTC036_update_blankName_keepOldName() {
        LocalDate today = LocalDate.now();
        Semester sem = semester(10L, SEMESTER_NAME, today.minusDays(30), today.plusDays(10), SemesterStatus.ONGOING);
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder().name("   ")
                .startDate(today.minusDays(30)).endDate(today.plusDays(60)).build();

        semesterService.update(sem.getPublicId(), request);

        assertThat(sem.getName()).isEqualTo(SEMESTER_NAME);
        verify(semesterRepository, never()).existsByNameAndPublicIdNot(any(), any());
        verify(semesterRepository).save(sem);
    }

    @Test
    @UnitTestCase(id = "UTC037", method = "update", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists. The time frame of future semesters is configured as term 1 from 01/08 to 31/01 and term 2 from 01/02 to 31/07",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: 2030-08-15, endDate: 2031-01-20, applyToFutureSemesters: true, other fields unchanged}",
            returns = "The semester is updated and the time frame of term 1 for future years is saved as 15/08 to 20/01. The time frame of term 2 is not changed")
    void UTC037_update_applyToFutureTerm1_saveTerm1Config() {
        Semester sem = semester10();
        SemesterConfig config = defaultConfig();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(config));
        SemesterRequest request = SemesterRequest.builder().startDate(LocalDate.of(2030, 8, 15))
                .endDate(LocalDate.of(2031, 1, 20)).applyToFutureSemesters(true).build();

        semesterService.update(sem.getPublicId(), request);

        verify(semesterConfigRepository).save(configCaptor.capture());
        SemesterConfig saved = configCaptor.getValue();
        assertThat(saved.getTerm1StartMonth()).isEqualTo(8);
        assertThat(saved.getTerm1StartDay()).isEqualTo(15);
        assertThat(saved.getTerm1EndMonth()).isEqualTo(1);
        assertThat(saved.getTerm1EndDay()).isEqualTo(20);
        assertThat(saved.getTerm2StartMonth()).isEqualTo(2);
        assertThat(saved.getTerm2StartDay()).isEqualTo(1);
        assertThat(saved.getTerm2EndMonth()).isEqualTo(7);
        assertThat(saved.getTerm2EndDay()).isEqualTo(31);
    }

    @Test
    @UnitTestCase(id = "UTC038", method = "update", type = Type.NORMAL,
            precondition = "Semester Học kỳ 2 năm học 2029-2030 exists. The time frame of future semesters is configured as term 1 from 01/08 to 31/01 and term 2 from 01/02 to 31/07",
            input = "publicId = semester Học kỳ 2 năm học 2029-2030\n" +
                    "request = {startDate: 2030-02-10, endDate: 2030-07-20, applyToFutureSemesters: true, other fields unchanged}",
            returns = "The semester is updated and the time frame of term 2 for future years is saved as 10/02 to 20/07. The time frame of term 1 is not changed")
    void UTC038_update_applyToFutureTerm2_saveTerm2Config() {
        Semester sem = semester(12L, "Học kỳ 2 năm học 2029-2030", LocalDate.of(2030, 2, 1),
                LocalDate.of(2030, 7, 31), SemesterStatus.UPCOMING);
        SemesterConfig config = defaultConfig();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(config));
        SemesterRequest request = SemesterRequest.builder().startDate(LocalDate.of(2030, 2, 10))
                .endDate(LocalDate.of(2030, 7, 20)).applyToFutureSemesters(true).build();

        semesterService.update(sem.getPublicId(), request);

        verify(semesterConfigRepository).save(configCaptor.capture());
        SemesterConfig saved = configCaptor.getValue();
        assertThat(saved.getTerm2StartMonth()).isEqualTo(2);
        assertThat(saved.getTerm2StartDay()).isEqualTo(10);
        assertThat(saved.getTerm2EndMonth()).isEqualTo(7);
        assertThat(saved.getTerm2EndDay()).isEqualTo(20);
        assertThat(saved.getTerm1StartMonth()).isEqualTo(8);
        assertThat(saved.getTerm1StartDay()).isEqualTo(1);
        assertThat(saved.getTerm1EndMonth()).isEqualTo(1);
        assertThat(saved.getTerm1EndDay()).isEqualTo(31);
    }

    @Test
    @UnitTestCase(id = "UTC039", method = "update", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists and is currently in progress",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: 2030-08-01, endDate: 2031-01-31 (both in the future), other fields unchanged}",
            returns = "The semester is saved with the new dates and its status becomes Chưa bắt đầu")
    void UTC039_update_futureDates_statusUpcoming() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder()
                .startDate(LocalDate.of(2030, 8, 1)).endDate(LocalDate.of(2031, 1, 31)).build();

        semesterService.update(sem.getPublicId(), request);

        assertThat(sem.getStartDate()).isEqualTo(LocalDate.of(2030, 8, 1));
        assertThat(sem.getEndDate()).isEqualTo(LocalDate.of(2031, 1, 31));
        assertThat(sem.getStatus()).isEqualTo(SemesterStatus.UPCOMING);
        verify(semesterRepository).save(sem);
    }

    @Test
    @UnitTestCase(id = "UTC040", method = "update", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists and is currently in progress",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: 2020-08-01, endDate: 2021-01-31 (both in the past), other fields unchanged}",
            returns = "The semester is saved with the new dates and its status becomes Kết thúc")
    void UTC040_update_pastDates_statusCompleted() {
        Semester sem = semester10();
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder()
                .startDate(LocalDate.of(2020, 8, 1)).endDate(LocalDate.of(2021, 1, 31)).build();

        semesterService.update(sem.getPublicId(), request);

        assertThat(sem.getStatus()).isEqualTo(SemesterStatus.COMPLETED);
        verify(semesterRepository).save(sem);
    }

    @Test
    @UnitTestCase(id = "UTC041", method = "update", type = Type.BOUNDARY,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 exists and is currently finished",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026\n" +
                    "request = {startDate: today, endDate: 100 days after today, other fields unchanged}",
            returns = "The semester starts today, so its status becomes Đang diễn ra")
    void UTC041_update_startDateToday_statusOngoing() {
        LocalDate today = LocalDate.now();
        Semester sem = semester(10L, SEMESTER_NAME, LocalDate.of(2020, 8, 1), LocalDate.of(2021, 1, 31),
                SemesterStatus.COMPLETED);
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        SemesterRequest request = SemesterRequest.builder().startDate(today).endDate(today.plusDays(100)).build();

        semesterService.update(sem.getPublicId(), request);

        assertThat(sem.getStatus()).isEqualTo(SemesterStatus.ONGOING);
        verify(semesterRepository).save(sem);
    }

    // ===== getSemesterConfig =====

    // getSemesterConfig()
    @Test
    @UnitTestCase(id = "UTC042", method = "getSemesterConfig", type = Type.NORMAL,
            precondition = "The time frame of semesters is configured as term 1 from 01/08 to 31/01 and term 2 from 01/02 to 31/07",
            input = "N/A",
            returns = "The time frame configuration is returned with the descriptions \"Học kỳ 1: Ngày 01/08 đến 31/01 (năm sau)\" and \"Học kỳ 2: Ngày 01/02 đến 31/07\"")
    void UTC042_getSemesterConfig_existing_returnConfig() {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(defaultConfig()));

        SemesterConfigResponse result = semesterService.getSemesterConfig();

        assertThat(result.getTerm1StartMonth()).isEqualTo(8);
        assertThat(result.getTerm1StartDay()).isEqualTo(1);
        assertThat(result.getTerm1EndMonth()).isEqualTo(1);
        assertThat(result.getTerm1EndDay()).isEqualTo(31);
        assertThat(result.getTerm2StartMonth()).isEqualTo(2);
        assertThat(result.getTerm2StartDay()).isEqualTo(1);
        assertThat(result.getTerm2EndMonth()).isEqualTo(7);
        assertThat(result.getTerm2EndDay()).isEqualTo(31);
        assertThat(result.getTerm1Description()).isEqualTo("Học kỳ 1: Ngày 01/08 đến 31/01 (năm sau)");
        assertThat(result.getTerm2Description()).isEqualTo("Học kỳ 2: Ngày 01/02 đến 31/07");
        verify(semesterConfigRepository, never()).save(any(SemesterConfig.class));
    }

    @Test
    @UnitTestCase(id = "UTC043", method = "getSemesterConfig", type = Type.BOUNDARY,
            precondition = "The time frame of semesters has never been configured",
            input = "N/A",
            returns = "The default time frame is created and saved, then returned: term 1 from 01/08 to 31/01 and term 2 from 01/02 to 31/07")
    void UTC043_getSemesterConfig_notConfigured_createDefault() {
        given(semesterConfigRepository.save(any(SemesterConfig.class))).willAnswer(inv -> inv.getArgument(0));

        SemesterConfigResponse result = semesterService.getSemesterConfig();

        verify(semesterConfigRepository).save(configCaptor.capture());
        SemesterConfig saved = configCaptor.getValue();
        assertThat(saved.getTerm1StartMonth()).isEqualTo(8);
        assertThat(saved.getTerm1StartDay()).isEqualTo(1);
        assertThat(saved.getTerm1EndMonth()).isEqualTo(1);
        assertThat(saved.getTerm1EndDay()).isEqualTo(31);
        assertThat(saved.getTerm2StartMonth()).isEqualTo(2);
        assertThat(saved.getTerm2StartDay()).isEqualTo(1);
        assertThat(saved.getTerm2EndMonth()).isEqualTo(7);
        assertThat(saved.getTerm2EndDay()).isEqualTo(31);
        assertThat(result.getTerm1Description()).isEqualTo("Học kỳ 1: Ngày 01/08 đến 31/01 (năm sau)");
        assertThat(result.getTerm2Description()).isEqualTo("Học kỳ 2: Ngày 01/02 đến 31/07");
    }

    // ===== updateSemesterConfig =====

    // updateSemesterConfig(SemesterConfigRequest request)
    @Test
    @UnitTestCase(id = "UTC044", method = "updateSemesterConfig", type = Type.ABNORMAL,
            input = "request = {term1StartMonth: null, term1EndMonth: 1, term2StartMonth: 2, term2EndMonth: 7, other fields valid}",
            exception = "Cấu hình khung thời gian học kỳ không hợp lệ")
    void UTC044_updateSemesterConfig_term1StartMonthNull_throwAppException() {
        SemesterConfigRequest request = SemesterConfigRequest.builder()
                .term1EndMonth(1).term2StartMonth(2).term2EndMonth(7).build();

        assertAppError(() -> semesterService.updateSemesterConfig(request), ErrorCode.SEMESTER_CONFIG_INVALID);

        verify(semesterConfigRepository, never()).save(any(SemesterConfig.class));
    }

    @Test
    @UnitTestCase(id = "UTC045", method = "updateSemesterConfig", type = Type.ABNORMAL,
            input = "request = {term1StartMonth: 8, term1EndMonth: 1, term2StartMonth: 2, term2EndMonth: null, other fields valid}",
            exception = "Cấu hình khung thời gian học kỳ không hợp lệ")
    void UTC045_updateSemesterConfig_term2EndMonthNull_throwAppException() {
        SemesterConfigRequest request = SemesterConfigRequest.builder()
                .term1StartMonth(8).term1EndMonth(1).term2StartMonth(2).build();

        assertAppError(() -> semesterService.updateSemesterConfig(request), ErrorCode.SEMESTER_CONFIG_INVALID);

        verify(semesterConfigRepository, never()).save(any(SemesterConfig.class));
    }

    @Test
    @UnitTestCase(id = "UTC046", method = "updateSemesterConfig", type = Type.NORMAL,
            precondition = "The time frame of semesters is configured as term 1 from 01/08 to 31/01 and term 2 from 01/02 to 31/07. No semester exists in the system",
            input = "request = {term1StartMonth: 1, term1StartDay: 15, term1EndMonth: 12, term1EndDay: 28, term2StartMonth: 2, term2StartDay: 10, term2EndMonth: 7, term2EndDay: 20}",
            returns = "The new time frame is saved and returned with the descriptions \"Học kỳ 1: Ngày 15/01 đến 28/12 (năm sau)\" and \"Học kỳ 2: Ngày 10/02 đến 20/07\". The current term and the next term are created automatically")
    void UTC046_updateSemesterConfig_valid_savedAndSynced() {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(defaultConfig()));
        SemesterConfigRequest request = SemesterConfigRequest.builder()
                .term1StartMonth(1).term1StartDay(15).term1EndMonth(12).term1EndDay(28)
                .term2StartMonth(2).term2StartDay(10).term2EndMonth(7).term2EndDay(20).build();

        SemesterConfigResponse result = semesterService.updateSemesterConfig(request);

        verify(semesterConfigRepository).save(configCaptor.capture());
        SemesterConfig saved = configCaptor.getValue();
        assertThat(saved.getTerm1StartMonth()).isEqualTo(1);
        assertThat(saved.getTerm1StartDay()).isEqualTo(15);
        assertThat(saved.getTerm1EndMonth()).isEqualTo(12);
        assertThat(saved.getTerm1EndDay()).isEqualTo(28);
        assertThat(saved.getTerm2StartMonth()).isEqualTo(2);
        assertThat(saved.getTerm2StartDay()).isEqualTo(10);
        assertThat(saved.getTerm2EndMonth()).isEqualTo(7);
        assertThat(saved.getTerm2EndDay()).isEqualTo(20);
        assertThat(result.getTerm1Description()).isEqualTo("Học kỳ 1: Ngày 15/01 đến 28/12 (năm sau)");
        assertThat(result.getTerm2Description()).isEqualTo("Học kỳ 2: Ngày 10/02 đến 20/07");
        verify(semesterRepository, times(2)).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC047", method = "updateSemesterConfig", type = Type.BOUNDARY,
            precondition = "The time frame of semesters is configured as term 1 from 01/08 to 31/01 and term 2 from 01/02 to 31/07",
            input = "request = {term1StartMonth: 1, term1StartDay: null, term1EndMonth: 12, term1EndDay: null, term2StartMonth: 2, term2StartDay: null, term2EndMonth: 7, term2EndDay: null}",
            returns = "A missing start day is replaced by day 1 and a missing end day by day 31. The returned descriptions are \"Học kỳ 1: Ngày 01/01 đến 31/12 (năm sau)\" and \"Học kỳ 2: Ngày 01/02 đến 31/07\"")
    void UTC047_updateSemesterConfig_daysNull_useDefaultDays() {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(defaultConfig()));
        SemesterConfigRequest request = SemesterConfigRequest.builder()
                .term1StartMonth(1).term1EndMonth(12).term2StartMonth(2).term2EndMonth(7).build();

        SemesterConfigResponse result = semesterService.updateSemesterConfig(request);

        verify(semesterConfigRepository).save(configCaptor.capture());
        SemesterConfig saved = configCaptor.getValue();
        assertThat(saved.getTerm1StartDay()).isEqualTo(1);
        assertThat(saved.getTerm1EndDay()).isEqualTo(31);
        assertThat(saved.getTerm2StartDay()).isEqualTo(1);
        assertThat(saved.getTerm2EndDay()).isEqualTo(31);
        assertThat(result.getTerm1Description()).isEqualTo("Học kỳ 1: Ngày 01/01 đến 31/12 (năm sau)");
        assertThat(result.getTerm2Description()).isEqualTo("Học kỳ 2: Ngày 01/02 đến 31/07");
    }

    // ===== autoSyncSemesters =====

    // autoSyncSemesters()
    @Test
    @UnitTestCase(id = "UTC048", method = "autoSyncSemesters", type = Type.NORMAL,
            precondition = "The system has no semester. The time frame of term 1 is configured from 01/01 to 31/12 (so the current month always belongs to term 1) and term 2 from 01/02 to 31/07",
            input = "N/A",
            returns = "Two semesters are created: the current term 1 of the current academic year (from 01/01 of this year to 31/12 of next year, status Đang diễn ra) and the next term 2 (from 01/02 to 31/07 of next year, status Chưa bắt đầu)")
    void UTC048_autoSyncSemesters_noSemester_createCurrentAndNext() {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(alwaysTerm1Config()));
        int year = LocalDate.now().getYear();

        semesterService.autoSyncSemesters();

        verify(semesterRepository, times(2)).save(semesterCaptor.capture());
        Semester current = semesterCaptor.getAllValues().get(0);
        assertThat(current.getName()).isEqualTo(currentTermName());
        assertThat(current.getAcademicYear()).isEqualTo(year + "-" + (year + 1));
        assertThat(current.getTerm()).isEqualTo("Học kỳ 1");
        assertThat(current.getStartDate()).isEqualTo(LocalDate.of(year, 1, 1));
        assertThat(current.getEndDate()).isEqualTo(LocalDate.of(year + 1, 12, 31));
        assertThat(current.getStatus()).isEqualTo(SemesterStatus.ONGOING);
        Semester next = semesterCaptor.getAllValues().get(1);
        assertThat(next.getName()).isEqualTo(nextTermName());
        assertThat(next.getAcademicYear()).isEqualTo(year + "-" + (year + 1));
        assertThat(next.getTerm()).isEqualTo("Học kỳ 2");
        assertThat(next.getStartDate()).isEqualTo(LocalDate.of(year + 1, 2, 1));
        assertThat(next.getEndDate()).isEqualTo(LocalDate.of(year + 1, 7, 31));
        assertThat(next.getStatus()).isEqualTo(SemesterStatus.UPCOMING);
    }

    @Test
    @UnitTestCase(id = "UTC049", method = "autoSyncSemesters", type = Type.NORMAL,
            precondition = "The current term 1 semester and the next term 2 semester already exist. Their statuses are correct",
            input = "N/A",
            returns = "No new semester is created and no semester is changed")
    void UTC049_autoSyncSemesters_semestersExist_nothingCreated() {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(alwaysTerm1Config()));
        LocalDate today = LocalDate.now();
        Semester current = semester(1L, currentTermName(), today.minusDays(10), today.plusDays(10), SemesterStatus.ONGOING);
        Semester next = semester(2L, nextTermName(), today.plusDays(20), today.plusDays(90), SemesterStatus.UPCOMING);
        given(semesterRepository.findByName(currentTermName())).willReturn(Optional.of(current));
        given(semesterRepository.findByName(nextTermName())).willReturn(Optional.of(next));
        given(semesterRepository.findAll()).willReturn(List.of(current, next));

        semesterService.autoSyncSemesters();

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC050", method = "autoSyncSemesters", type = Type.ABNORMAL,
            precondition = "The current term 1 semester exists. The next term 2 semester does not exist, but another semester already covers its dates",
            input = "N/A",
            returns = "The next term 2 semester is not created")
    void UTC050_autoSyncSemesters_nextOverlaps_nextNotCreated() {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(alwaysTerm1Config()));
        int year = LocalDate.now().getYear();
        LocalDate today = LocalDate.now();
        Semester current = semester(1L, currentTermName(), today.minusDays(10), today.plusDays(10), SemesterStatus.ONGOING);
        given(semesterRepository.findByName(currentTermName())).willReturn(Optional.of(current));
        given(semesterRepository.findByName(nextTermName())).willReturn(Optional.empty());
        given(semesterRepository.findOverlappingSemesters(null, LocalDate.of(year + 1, 2, 1), LocalDate.of(year + 1, 7, 31)))
                .willReturn(List.of(current));

        semesterService.autoSyncSemesters();

        verify(semesterRepository, never()).save(any(Semester.class));
    }

    @Test
    @UnitTestCase(id = "UTC051", method = "autoSyncSemesters", type = Type.NORMAL,
            precondition = "The current term 1 and next term 2 semesters exist. Semester A is marked Chưa bắt đầu although today is within its dates. Semester B is marked Đang diễn ra although its dates ended in the past. Semester C is marked Đang diễn ra and today is within its dates",
            input = "N/A",
            returns = "Semester A becomes Đang diễn ra and semester B becomes Kết thúc, both are saved. Semester C is not changed")
    void UTC051_autoSyncSemesters_wrongStatus_statusSynchronized() {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(alwaysTerm1Config()));
        LocalDate today = LocalDate.now();
        Semester current = semester(1L, currentTermName(), today.minusDays(10), today.plusDays(10), SemesterStatus.ONGOING);
        Semester next = semester(2L, nextTermName(), today.plusDays(20), today.plusDays(90), SemesterStatus.UPCOMING);
        given(semesterRepository.findByName(currentTermName())).willReturn(Optional.of(current));
        given(semesterRepository.findByName(nextTermName())).willReturn(Optional.of(next));
        Semester a = semester(3L, "Học kỳ A", today.minusDays(5), today.plusDays(5), SemesterStatus.UPCOMING);
        Semester b = semester(4L, "Học kỳ B", LocalDate.of(2020, 8, 1), LocalDate.of(2021, 1, 31), SemesterStatus.ONGOING);
        Semester c = semester(5L, "Học kỳ C", today.minusDays(5), today.plusDays(5), SemesterStatus.ONGOING);
        given(semesterRepository.findAll()).willReturn(List.of(a, b, c));

        semesterService.autoSyncSemesters();

        assertThat(a.getStatus()).isEqualTo(SemesterStatus.ONGOING);
        assertThat(b.getStatus()).isEqualTo(SemesterStatus.COMPLETED);
        assertThat(c.getStatus()).isEqualTo(SemesterStatus.ONGOING);
        verify(semesterRepository).save(a);
        verify(semesterRepository).save(b);
        verify(semesterRepository, never()).save(c);
    }

    @Test
    @UnitTestCase(id = "UTC052", method = "autoSyncSemesters", type = Type.BOUNDARY,
            precondition = "The time frame of semesters has never been configured",
            input = "N/A",
            returns = "The default time frame is created and saved: term 1 from 01/08 to 31/01 and term 2 from 01/02 to 31/07")
    void UTC052_autoSyncSemesters_noConfig_createDefaultConfig() {
        given(semesterConfigRepository.save(any(SemesterConfig.class))).willAnswer(inv -> inv.getArgument(0));

        semesterService.autoSyncSemesters();

        verify(semesterConfigRepository).save(configCaptor.capture());
        SemesterConfig saved = configCaptor.getValue();
        assertThat(saved.getTerm1StartMonth()).isEqualTo(8);
        assertThat(saved.getTerm1StartDay()).isEqualTo(1);
        assertThat(saved.getTerm1EndMonth()).isEqualTo(1);
        assertThat(saved.getTerm1EndDay()).isEqualTo(31);
        assertThat(saved.getTerm2StartMonth()).isEqualTo(2);
        assertThat(saved.getTerm2StartDay()).isEqualTo(1);
        assertThat(saved.getTerm2EndMonth()).isEqualTo(7);
        assertThat(saved.getTerm2EndDay()).isEqualTo(31);
    }

    // ===== getEvaluationTemplates =====

    // getEvaluationTemplates(UUID publicId)
    @Test
    @UnitTestCase(id = "UTC053", method = "getEvaluationTemplates", type = Type.ABNORMAL,
            input = "publicId = non-existent semester identifier",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC053_getEvaluationTemplates_semesterNotFound_throwAppException() {
        assertAppError(() -> semesterService.getEvaluationTemplates(UUID.randomUUID()), ErrorCode.SEMESTER_NOT_FOUND);
    }

    @Test
    @UnitTestCase(id = "UTC054", method = "getEvaluationTemplates", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 uses the advisor rubric \"Rubric hướng dẫn 2025\" (from Học kỳ 1 năm học 2025-2026, no end semester, currently applied) and the council rubric \"Rubric hội đồng 2025\" (from Học kỳ 2 năm học 2025-2026 to Học kỳ 1 năm học 2026-2027, not yet applied). It has no examiner rubric",
            input = "publicId = semester Học kỳ 1 năm học 2025-2026",
            returns = "3 rows are returned: Phiếu hướng dẫn with its rubric, from-semester and status Đang áp dụng; Phiếu phản biện without any rubric information and status; Phiếu hội đồng with its rubric, from-semester, to-semester and status Sắp áp dụng")
    void UTC054_getEvaluationTemplates_validSemester_returnThreeRows() {
        Semester sem = semester10();
        Semester from2025 = semester(1L, "Học kỳ 1 năm học 2025-2026", null, null, null);
        Semester from2Term = semester(2L, "Học kỳ 2 năm học 2025-2026", null, null, null);
        Semester to2026 = semester(3L, "Học kỳ 1 năm học 2026-2027", null, null, null);
        EvaluationTemplate advisorTpl = EvaluationTemplate.builder().id(1L).name("Rubric hướng dẫn 2025")
                .fromSemester(from2025).build();
        EvaluationTemplate councilTpl = EvaluationTemplate.builder().id(2L).name("Rubric hội đồng 2025")
                .fromSemester(from2Term).toSemester(to2026).build();
        sem.setAdvisorTemplate(advisorTpl);
        sem.setCouncilTemplate(councilTpl);
        given(semesterRepository.findByPublicId(sem.getPublicId())).willReturn(Optional.of(sem));
        given(evaluationTemplateService.resolveDisplayStatus(any())).willAnswer(inv -> {
            EvaluationTemplate t = inv.getArgument(0);
            if (t == advisorTpl) {
                return TemplateDisplayStatus.ACTIVE;
            }
            return t == councilTpl ? TemplateDisplayStatus.SCHEDULED : null;
        });

        List<SemesterEvaluationTemplateResponse> result = semesterService.getEvaluationTemplates(sem.getPublicId());

        assertThat(result).hasSize(3);
        SemesterEvaluationTemplateResponse advisor = result.get(0);
        assertThat(advisor.getEvaluationType()).isEqualTo(EvaluationType.ADVISOR);
        assertThat(advisor.getEvaluationTypeName()).isEqualTo("Phiếu hướng dẫn");
        assertThat(advisor.getTemplatePublicId()).isEqualTo(advisorTpl.getPublicId());
        assertThat(advisor.getTemplateName()).isEqualTo("Rubric hướng dẫn 2025");
        assertThat(advisor.getFromSemester().getName()).isEqualTo("Học kỳ 1 năm học 2025-2026");
        assertThat(advisor.getToSemester()).isNull();
        assertThat(advisor.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.ACTIVE);
        assertThat(advisor.getDisplayStatusName()).isEqualTo("Đang áp dụng");
        SemesterEvaluationTemplateResponse examiner = result.get(1);
        assertThat(examiner.getEvaluationType()).isEqualTo(EvaluationType.EXAMINER);
        assertThat(examiner.getEvaluationTypeName()).isEqualTo("Phiếu phản biện");
        assertThat(examiner.getTemplatePublicId()).isNull();
        assertThat(examiner.getTemplateName()).isNull();
        assertThat(examiner.getFromSemester()).isNull();
        assertThat(examiner.getToSemester()).isNull();
        assertThat(examiner.getDisplayStatus()).isNull();
        assertThat(examiner.getDisplayStatusName()).isNull();
        SemesterEvaluationTemplateResponse council = result.get(2);
        assertThat(council.getEvaluationType()).isEqualTo(EvaluationType.COUNCIL);
        assertThat(council.getEvaluationTypeName()).isEqualTo("Phiếu hội đồng");
        assertThat(council.getTemplateName()).isEqualTo("Rubric hội đồng 2025");
        assertThat(council.getFromSemester().getName()).isEqualTo("Học kỳ 2 năm học 2025-2026");
        assertThat(council.getToSemester().getName()).isEqualTo("Học kỳ 1 năm học 2026-2027");
        assertThat(council.getDisplayStatus()).isEqualTo(TemplateDisplayStatus.SCHEDULED);
        assertThat(council.getDisplayStatusName()).isEqualTo("Sắp áp dụng");
    }

    // ===== syncEvaluationTemplate =====

    // syncEvaluationTemplate(EvaluationType type, EvaluationTemplate template, Collection<Long> assignSemesterIds, Collection<Long> clearSemesterIds)
    @Test
    @UnitTestCase(id = "UTC055", method = "syncEvaluationTemplate", type = Type.BOUNDARY,
            input = "type = null\n" +
                    "template = rubric \"Rubric hướng dẫn 2025\"\n" +
                    "assignSemesterIds = [semester 1]\n" +
                    "clearSemesterIds = [semester 2]",
            returns = "Nothing is changed: no semester is looked up or saved")
    void UTC055_syncEvaluationTemplate_typeNull_doNothing() {
        semesterService.syncEvaluationTemplate(null, template(1L, "Rubric hướng dẫn 2025"), List.of(1L), List.of(2L));

        verifyNoInteractions(semesterRepository);
        verifyNoInteractions(evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC056", method = "syncEvaluationTemplate", type = Type.BOUNDARY,
            input = "type = Phiếu hướng dẫn\n" +
                    "template = null\n" +
                    "assignSemesterIds = [semester 1]\n" +
                    "clearSemesterIds = [semester 2]",
            returns = "Nothing is changed: no semester is looked up or saved")
    void UTC056_syncEvaluationTemplate_templateNull_doNothing() {
        semesterService.syncEvaluationTemplate(EvaluationType.ADVISOR, null, List.of(1L), List.of(2L));

        verifyNoInteractions(semesterRepository);
        verifyNoInteractions(evaluationTemplateService);
    }

    @Test
    @UnitTestCase(id = "UTC057", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "Semester 1 has no advisor rubric. Semester 2 already uses the rubric \"Rubric hướng dẫn 2025\". Semester 3 has no advisor rubric but already has advisor evaluation sheets",
            input = "type = Phiếu hướng dẫn\n" +
                    "template = rubric \"Rubric hướng dẫn 2025\"\n" +
                    "assignSemesterIds = [semester 1, semester 2, semester 3]\n" +
                    "clearSemesterIds = null",
            returns = "Semester 1 now uses the rubric \"Rubric hướng dẫn 2025\" and is saved. Semester 2 is not changed (already uses it). Semester 3 is not changed (evaluation sheets already exist)")
    void UTC057_syncEvaluationTemplate_assign_onlyEligibleSemestersChanged() {
        EvaluationTemplate tpl = template(1L, "Rubric hướng dẫn 2025");
        Semester s1 = semester(1L, "Học kỳ 1", null, null, null);
        Semester s2 = semester(2L, "Học kỳ 2", null, null, null);
        s2.setAdvisorTemplate(template(1L, "Rubric hướng dẫn 2025"));
        Semester s3 = semester(3L, "Học kỳ 3", null, null, null);
        List<Long> ids = List.of(1L, 2L, 3L);
        given(semesterRepository.findAllById(ids)).willReturn(List.of(s1, s2, s3));
        given(evaluationTemplateService.hasSheets(1L, EvaluationType.ADVISOR)).willReturn(false);
        given(evaluationTemplateService.hasSheets(3L, EvaluationType.ADVISOR)).willReturn(true);

        semesterService.syncEvaluationTemplate(EvaluationType.ADVISOR, tpl, ids, null);

        assertThat(s1.getAdvisorTemplate()).isSameAs(tpl);
        assertThat(s3.getAdvisorTemplate()).isNull();
        verify(semesterRepository).save(s1);
        verify(semesterRepository, never()).save(s2);
        verify(semesterRepository, never()).save(s3);
    }

    @Test
    @UnitTestCase(id = "UTC058", method = "syncEvaluationTemplate", type = Type.NORMAL,
            precondition = "Semester 4 uses the council rubric \"Rubric hội đồng 2025\". Semester 5 uses another council rubric. Semester 6 uses \"Rubric hội đồng 2025\" but already has council evaluation sheets",
            input = "type = Phiếu hội đồng\n" +
                    "template = rubric \"Rubric hội đồng 2025\"\n" +
                    "assignSemesterIds = null\n" +
                    "clearSemesterIds = [semester 4, semester 5, semester 6]",
            returns = "Semester 4 no longer uses any council rubric and is saved. Semester 5 keeps its other rubric. Semester 6 keeps its rubric (evaluation sheets already exist)")
    void UTC058_syncEvaluationTemplate_clear_onlyEligibleSemestersChanged() {
        EvaluationTemplate tpl = template(1L, "Rubric hội đồng 2025");
        Semester s4 = semester(4L, "Học kỳ 4", null, null, null);
        s4.setCouncilTemplate(template(1L, "Rubric hội đồng 2025"));
        Semester s5 = semester(5L, "Học kỳ 5", null, null, null);
        EvaluationTemplate other = template(9L, "Rubric hội đồng khác");
        s5.setCouncilTemplate(other);
        Semester s6 = semester(6L, "Học kỳ 6", null, null, null);
        EvaluationTemplate s6Template = template(1L, "Rubric hội đồng 2025");
        s6.setCouncilTemplate(s6Template);
        List<Long> ids = List.of(4L, 5L, 6L);
        given(semesterRepository.findAllById(ids)).willReturn(List.of(s4, s5, s6));
        given(evaluationTemplateService.hasSheets(4L, EvaluationType.COUNCIL)).willReturn(false);
        given(evaluationTemplateService.hasSheets(6L, EvaluationType.COUNCIL)).willReturn(true);

        semesterService.syncEvaluationTemplate(EvaluationType.COUNCIL, tpl, null, ids);

        assertThat(s4.getCouncilTemplate()).isNull();
        assertThat(s5.getCouncilTemplate()).isSameAs(other);
        assertThat(s6.getCouncilTemplate()).isSameAs(s6Template);
        verify(semesterRepository).save(s4);
        verify(semesterRepository, never()).save(s5);
        verify(semesterRepository, never()).save(s6);
    }

    @Test
    @UnitTestCase(id = "UTC059", method = "syncEvaluationTemplate", type = Type.BOUNDARY,
            input = "type = Phiếu phản biện\n" +
                    "template = rubric \"Rubric phản biện 2025\"\n" +
                    "assignSemesterIds = null\n" +
                    "clearSemesterIds = [] (empty list)",
            returns = "Nothing is changed: no semester is looked up or saved")
    void UTC059_syncEvaluationTemplate_noSemesterIds_doNothing() {
        semesterService.syncEvaluationTemplate(EvaluationType.EXAMINER, template(1L, "Rubric phản biện 2025"),
                null, List.of());

        verifyNoInteractions(semesterRepository);
        verifyNoInteractions(evaluationTemplateService);
    }

    // ===== findSemesterEntitiesStartingFrom =====

    // findSemesterEntitiesStartingFrom(LocalDate fromDate)
    @Test
    @UnitTestCase(id = "UTC060", method = "findSemesterEntitiesStartingFrom", type = Type.BOUNDARY,
            input = "fromDate = null",
            returns = "The returned list is empty")
    void UTC060_findSemesterEntitiesStartingFrom_null_returnEmpty() {
        List<Semester> result = semesterService.findSemesterEntitiesStartingFrom(null);

        assertThat(result).isEmpty();
        verifyNoInteractions(semesterRepository);
    }

    @Test
    @UnitTestCase(id = "UTC061", method = "findSemesterEntitiesStartingFrom", type = Type.NORMAL,
            precondition = "Semester Học kỳ 1 năm học 2025-2026 starts on 2025-08-01",
            input = "fromDate = 2025-08-01",
            returns = "The returned list contains semester Học kỳ 1 năm học 2025-2026 (a semester starting exactly on the given date is included)")
    void UTC061_findSemesterEntitiesStartingFrom_date_returnSemesters() {
        Semester sem = semester10();
        given(semesterRepository.findByStartDateGreaterThanEqual(LocalDate.of(2025, 8, 1))).willReturn(List.of(sem));

        List<Semester> result = semesterService.findSemesterEntitiesStartingFrom(LocalDate.of(2025, 8, 1));

        assertThat(result).containsExactly(sem);
    }

    // ===== findOngoingSemesterEntities =====

    // findOngoingSemesterEntities()
    @Test
    @UnitTestCase(id = "UTC062", method = "findOngoingSemesterEntities", type = Type.NORMAL,
            precondition = "The system has 3 semesters: Học kỳ 1 năm học 2024-2025 (finished), Học kỳ 1 năm học 2025-2026 (in progress) and Học kỳ 2 năm học 2025-2026 (not started)",
            input = "N/A",
            returns = "The returned list contains only semester Học kỳ 1 năm học 2025-2026")
    void UTC062_findOngoingSemesterEntities_mixedStatuses_returnOngoingOnly() {
        Semester done = semester(1L, "Học kỳ 1 năm học 2024-2025", null, null, SemesterStatus.COMPLETED);
        Semester ongoing = semester10();
        Semester upcoming = semester(11L, "Học kỳ 2 năm học 2025-2026", null, null, SemesterStatus.UPCOMING);
        given(semesterRepository.findAll()).willReturn(List.of(done, ongoing, upcoming));

        List<Semester> result = semesterService.findOngoingSemesterEntities();

        assertThat(result).containsExactly(ongoing);
    }

    // ===== autoSyncSemesters: các khoảng thời gian trong năm (cố định ngày hôm nay) =====

    // Chạy autoSyncSemesters với "hôm nay" cố định rồi trả về 2 học kỳ được lưu (hiện tại, tiếp theo)
    private List<Semester> runAutoSyncOn(LocalDate fixedToday, SemesterConfig config) {
        given(semesterConfigRepository.findFirstByOrderByIdAsc()).willReturn(Optional.of(config));
        try (MockedStatic<LocalDate> mocked = mockStatic(LocalDate.class, CALLS_REAL_METHODS)) {
            mocked.when(LocalDate::now).thenReturn(fixedToday);
            semesterService.autoSyncSemesters();
        }
        verify(semesterRepository, times(2)).save(semesterCaptor.capture());
        return semesterCaptor.getAllValues();
    }

    // autoSyncSemesters()
    @Test
    @UnitTestCase(id = "UTC063", method = "autoSyncSemesters", type = Type.NORMAL,
            precondition = "Today is 15/01/2026. The system has no semester. Default time frame: term 1 from 01/08 to 31/01, term 2 from 01/02 to 31/07",
            input = "N/A",
            returns = "Two semesters are created: \"Học kỳ 1 năm học 2025-2026\" (01/08/2025 - 31/01/2026, status Đang diễn ra) because January still belongs to term 1 of the previous academic year, and \"Học kỳ 2 năm học 2025-2026\" (01/02/2026 - 31/07/2026, status Chưa bắt đầu)")
    void UTC063_autoSyncSemesters_januaryStillTerm1_createPreviousYearTerm1() {
        List<Semester> saved = runAutoSyncOn(LocalDate.of(2026, 1, 15), defaultConfig());

        Semester current = saved.get(0);
        assertThat(current.getName()).isEqualTo("Học kỳ 1 năm học 2025-2026");
        assertThat(current.getAcademicYear()).isEqualTo("2025-2026");
        assertThat(current.getStartDate()).isEqualTo(LocalDate.of(2025, 8, 1));
        assertThat(current.getEndDate()).isEqualTo(LocalDate.of(2026, 1, 31));
        assertThat(current.getStatus()).isEqualTo(SemesterStatus.ONGOING);
        Semester next = saved.get(1);
        assertThat(next.getName()).isEqualTo("Học kỳ 2 năm học 2025-2026");
        assertThat(next.getStartDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(next.getEndDate()).isEqualTo(LocalDate.of(2026, 7, 31));
        assertThat(next.getStatus()).isEqualTo(SemesterStatus.UPCOMING);
    }

    // autoSyncSemesters()
    @Test
    @UnitTestCase(id = "UTC064", method = "autoSyncSemesters", type = Type.NORMAL,
            precondition = "Today is 10/03/2026. The system has no semester. Default time frame: term 1 from 01/08 to 31/01, term 2 from 01/02 to 31/07",
            input = "N/A",
            returns = "Two semesters are created: \"Học kỳ 2 năm học 2025-2026\" (01/02/2026 - 31/07/2026, status Đang diễn ra) and the next \"Học kỳ 1 năm học 2026-2027\" (01/08/2026 - 31/01/2027, status Chưa bắt đầu)")
    void UTC064_autoSyncSemesters_marchInTerm2_createTerm2AndNextTerm1() {
        List<Semester> saved = runAutoSyncOn(LocalDate.of(2026, 3, 10), defaultConfig());

        Semester current = saved.get(0);
        assertThat(current.getName()).isEqualTo("Học kỳ 2 năm học 2025-2026");
        assertThat(current.getTerm()).isEqualTo("Học kỳ 2");
        assertThat(current.getStartDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(current.getEndDate()).isEqualTo(LocalDate.of(2026, 7, 31));
        assertThat(current.getStatus()).isEqualTo(SemesterStatus.ONGOING);
        Semester next = saved.get(1);
        assertThat(next.getName()).isEqualTo("Học kỳ 1 năm học 2026-2027");
        assertThat(next.getAcademicYear()).isEqualTo("2026-2027");
        assertThat(next.getStartDate()).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(next.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertThat(next.getStatus()).isEqualTo(SemesterStatus.UPCOMING);
    }

    // autoSyncSemesters()
    @Test
    @UnitTestCase(id = "UTC065", method = "autoSyncSemesters", type = Type.BOUNDARY,
            precondition = "Today is 15/08/2026. The system has no semester. Time frame: term 1 from 01/09 to 31/01, term 2 from 01/02 to 31/07 (August is a break between the two academic years)",
            input = "N/A",
            returns = "The upcoming term 1 is prepared: \"Học kỳ 1 năm học 2026-2027\" (01/09/2026 - 31/01/2027, status Chưa bắt đầu) and \"Học kỳ 2 năm học 2026-2027\" (01/02/2027 - 31/07/2027, status Chưa bắt đầu)")
    void UTC065_autoSyncSemesters_breakBeforeTerm1_prepareUpcomingTerm1() {
        SemesterConfig config = SemesterConfig.builder().term1StartMonth(9).term1StartDay(1).term1EndMonth(1).term1EndDay(31)
                .term2StartMonth(2).term2StartDay(1).term2EndMonth(7).term2EndDay(31).build();

        List<Semester> saved = runAutoSyncOn(LocalDate.of(2026, 8, 15), config);

        Semester current = saved.get(0);
        assertThat(current.getName()).isEqualTo("Học kỳ 1 năm học 2026-2027");
        assertThat(current.getStartDate()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(current.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertThat(current.getStatus()).isEqualTo(SemesterStatus.UPCOMING);
        Semester next = saved.get(1);
        assertThat(next.getName()).isEqualTo("Học kỳ 2 năm học 2026-2027");
        assertThat(next.getStartDate()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(next.getEndDate()).isEqualTo(LocalDate.of(2027, 7, 31));
    }
}
