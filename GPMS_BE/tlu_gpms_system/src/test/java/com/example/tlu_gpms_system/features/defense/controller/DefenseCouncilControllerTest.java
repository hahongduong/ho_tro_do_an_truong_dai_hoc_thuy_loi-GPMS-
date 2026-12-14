package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignStudentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchCreateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.TransferAssignmentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateDefenseDateRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import com.example.tlu_gpms_system.features.defense.enums.CouncilMemberRole;
import com.example.tlu_gpms_system.features.defense.enums.CouncilStatus;
import com.example.tlu_gpms_system.features.defense.service.DefenseCouncilService;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseCouncilControllerTest {

    private static final String SEMESTER_ID = "12";
    private static final String MAJOR_ID = "5";
    private static final String BASE = "/defense-council";

    // Hội đồng HD01 ngành Kỹ thuật phần mềm và các đối tượng liên quan
    private static final UUID COUNCIL_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-444444444401");
    private static final UUID TARGET_COUNCIL_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-444444444402");
    private static final UUID TOPIC_1 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-555555555501");
    private static final UUID TOPIC_2 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-555555555502");
    private static final UUID ASSIGNMENT_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-666666666601");

    private static final String COUNCIL_CODE = "HD01";
    private static final String COUNCIL_NAME = "Hội đồng 1 - Kỹ thuật phần mềm";
    private static final String MAJOR_NAME = "Kỹ thuật phần mềm";
    private static final String LOCATION = "P.301 nhà A2";
    private static final String LECTURER_NAME = "Trần Quốc Bảo";
    private static final String STUDENT_NAME = "Nguyễn Văn An";

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 20, 7, 30);
    private static final LocalDateTime END = LocalDateTime.of(2026, 12, 20, 17, 0);

    private static final String MSG_OVERVIEW = "Lấy tổng quan hội đồng bảo vệ thành công";
    private static final String MSG_BATCH = "Tạo danh sách hội đồng bảo vệ thành công";
    private static final String MSG_UPDATE = "Cập nhật hội đồng bảo vệ thành công";
    private static final String MSG_TEACHERS = "Lấy danh sách giảng viên thành công";
    private static final String MSG_MEMBERS = "Phân công thành viên hội đồng thành công";
    private static final String MSG_STUDENTS = "Lấy danh sách sinh viên đủ điều kiện thành công";
    private static final String MSG_ASSIGN = "Gán đề tài sinh viên vào hội đồng thành công";
    private static final String MSG_TRANSFER = "Chuyển sinh viên sang hội đồng khác thành công";
    private static final String MSG_REMOVE = "Gỡ sinh viên khỏi hội đồng thành công";
    private static final String MSG_DEFENSE_DATE = "Cập nhật ngày bảo vệ chung của các hội đồng thành công";
    private static final String MSG_DELETE = "Xóa hội đồng bảo vệ thành công";

    private static final String BATCH_BODY = "{\"semesterId\": \"12\", \"majorId\": \"5\", \"quantity\": 3, "
            + "\"defenseStartTime\": \"2026-12-20T07:30:00\", \"defenseEndTime\": \"2026-12-20T17:00:00\"}";
    private static final String UPDATE_BODY = "{\"location\": \"P.301 nhà A2\", "
            + "\"defenseStartTime\": \"2026-12-20T07:30:00\", \"defenseEndTime\": \"2026-12-20T17:00:00\"}";
    private static final String MEMBERS_BODY = "{\"members\": [{\"teacherId\": 15, \"role\": \"CHAIRPERSON\"}, "
            + "{\"teacherId\": 16, \"role\": \"SECRETARY\"}, {\"teacherId\": 17, \"role\": \"COUNCIL_MEMBER\"}]}";
    private static final String ASSIGN_BODY = "{\"thesisTopicPublicIds\": [\"" + TOPIC_1 + "\", \"" + TOPIC_2 + "\"]}";
    private static final String TRANSFER_BODY = "{\"assignmentPublicIds\": [\"" + ASSIGNMENT_ID + "\"]}";
    private static final String DEFENSE_DATE_BODY = "{\"semesterId\": \"12\", \"majorId\": \"5\", "
            + "\"defenseStartTime\": \"2026-12-20T07:30:00\", \"defenseEndTime\": \"2026-12-20T17:00:00\"}";

    @Mock
    DefenseCouncilService councilService;

    @InjectMocks
    DefenseCouncilController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalException())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    // ===== Helper =====

    private DefenseCouncilResponse council(String code, int memberCount) {
        return new DefenseCouncilResponse(COUNCIL_ID, code, COUNCIL_NAME, "KTPM", MAJOR_NAME, LOCATION,
                START, END, CouncilStatus.DRAFT, 0, memberCount, List.of());
    }

    private EligibleStudentTopicResponse student() {
        return new EligibleStudentTopicResponse(null, TOPIC_1, "2151060001", STUDENT_NAME, "63KTPM1",
                "Hệ thống quản lý đồ án tốt nghiệp", LECTURER_NAME, "GV015", false, null, null);
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder,
                               String body) throws Exception {
        return mockMvc.perform(builder.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String member(long teacherId, String role) {
        return "{\"teacherId\": " + teacherId + ", \"role\": \"" + role + "\"}";
    }

    private BatchCreateCouncilRequest capturedBatch() {
        ArgumentCaptor<BatchCreateCouncilRequest> captor = ArgumentCaptor.forClass(BatchCreateCouncilRequest.class);
        verify(councilService).batchCreateCouncils(captor.capture());
        return captor.getValue();
    }

    private UpdateCouncilRequest capturedUpdate() {
        ArgumentCaptor<UpdateCouncilRequest> captor = ArgumentCaptor.forClass(UpdateCouncilRequest.class);
        verify(councilService).updateCouncil(eq(COUNCIL_ID), captor.capture());
        return captor.getValue();
    }

    private AssignCouncilMembersRequest capturedMembers() {
        ArgumentCaptor<AssignCouncilMembersRequest> captor = ArgumentCaptor.forClass(AssignCouncilMembersRequest.class);
        verify(councilService).assignCouncilMembers(eq(COUNCIL_ID), captor.capture());
        return captor.getValue();
    }

    private AssignStudentsRequest capturedAssign() {
        ArgumentCaptor<AssignStudentsRequest> captor = ArgumentCaptor.forClass(AssignStudentsRequest.class);
        verify(councilService).assignStudentsToCouncil(eq(COUNCIL_ID), captor.capture());
        return captor.getValue();
    }

    private TransferAssignmentsRequest capturedTransfer() {
        ArgumentCaptor<TransferAssignmentsRequest> captor = ArgumentCaptor.forClass(TransferAssignmentsRequest.class);
        verify(councilService).transferAssignments(eq(TARGET_COUNCIL_ID), captor.capture());
        return captor.getValue();
    }

    private UpdateDefenseDateRequest capturedDefenseDate() {
        ArgumentCaptor<UpdateDefenseDateRequest> captor = ArgumentCaptor.forClass(UpdateDefenseDateRequest.class);
        verify(councilService).updateCommonDefenseDate(captor.capture());
        return captor.getValue();
    }

    // ===== getOverview =====

    // getOverview(String semesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getOverview", type = Type.NORMAL,
            precondition = "Kỹ thuật phần mềm in semester 12 has 2 councils, 1 of them missing members, and 4 students waiting",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"",
            returns = "HTTP 200, code 1000, message \"Lấy tổng quan hội đồng bảo vệ thành công\", returns 2 councils, 1 incomplete council and 4 waiting students")
    void UTC001_getOverview_hasCouncils_returnOverview() throws Exception {
        given(councilService.getCouncilOverview(SEMESTER_ID, MAJOR_ID)).willReturn(
                new CouncilOverviewResponse(List.of(council("HD01", 5), council("HD02", 2)), 1, 4));

        mockMvc.perform(get(BASE).param("semesterId", SEMESTER_ID).param("majorId", MAJOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_OVERVIEW))
                .andExpect(jsonPath("$.data.councils.length()").value(2))
                .andExpect(jsonPath("$.data.incompleteCouncilCount").value(1))
                .andExpect(jsonPath("$.data.waitingStudentCount").value(4));

        verify(councilService).getCouncilOverview(eq(SEMESTER_ID), eq(MAJOR_ID));
    }

    // getOverview(String semesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getOverview", type = Type.BOUNDARY,
            precondition = "Kỹ thuật phần mềm in semester 12 has no council and no waiting student",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"",
            returns = "HTTP 200, code 1000, returns an empty council list with both counts equal to 0")
    void UTC002_getOverview_noCouncil_returnEmpty() throws Exception {
        given(councilService.getCouncilOverview(SEMESTER_ID, MAJOR_ID))
                .willReturn(new CouncilOverviewResponse(List.of(), 0, 0));

        mockMvc.perform(get(BASE).param("semesterId", SEMESTER_ID).param("majorId", MAJOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.councils.length()").value(0))
                .andExpect(jsonPath("$.data.incompleteCouncilCount").value(0))
                .andExpect(jsonPath("$.data.waitingStudentCount").value(0));

        verify(councilService).getCouncilOverview(eq(SEMESTER_ID), eq(MAJOR_ID));
    }

    // getOverview(String semesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getOverview", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "majorId = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC003_getOverview_majorMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(BASE).param("semesterId", SEMESTER_ID)), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(councilService);
    }

    // getOverview(String semesterId, String majorId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getOverview", type = Type.ABNORMAL,
            precondition = "No semester in the system has number 999",
            input = "semesterId = \"999\"\n" +
                    "majorId = \"5\"",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC004_getOverview_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND)).given(councilService).getCouncilOverview("999", MAJOR_ID);

        expectError(mockMvc.perform(get(BASE).param("semesterId", "999").param("majorId", MAJOR_ID)),
                ErrorCode.SEMESTER_NOT_FOUND);

        verify(councilService).getCouncilOverview(eq("999"), eq(MAJOR_ID));
    }

    // ===== batchCreate =====

    // batchCreate(BatchCreateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC005", method = "batchCreate", type = Type.NORMAL,
            precondition = "Kỹ thuật phần mềm in semester 12 has no council yet",
            input = "request = {semesterId: \"12\", majorId: \"5\", quantity: 3, defenseStartTime: 2026-12-20 07:30, defenseEndTime: 2026-12-20 17:00}",
            returns = "HTTP 200, code 1000, message \"Tạo danh sách hội đồng bảo vệ thành công\", returns 3 councils")
    void UTC005_batchCreate_threeCouncils_returnList() throws Exception {
        given(councilService.batchCreateCouncils(any(BatchCreateCouncilRequest.class)))
                .willReturn(List.of(council("HD01", 0), council("HD02", 0), council("HD03", 0)));

        send(post(BASE + "/batch"), BATCH_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_BATCH))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[2].code").value("HD03"));

        BatchCreateCouncilRequest request = capturedBatch();
        assertThat(request.getSemesterIdStr()).isEqualTo(SEMESTER_ID);
        assertThat(request.getMajorIdStr()).isEqualTo(MAJOR_ID);
        assertThat(request.quantity()).isEqualTo(3);
        assertThat(request.defenseStartTime()).isEqualTo(START);
        assertThat(request.defenseEndTime()).isEqualTo(END);
    }

    // batchCreate(BatchCreateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC006", method = "batchCreate", type = Type.BOUNDARY,
            precondition = "Kỹ thuật phần mềm in semester 12 has no council yet",
            input = "request = {semesterId: 12 (number), majorId: 5 (number), quantity: 1, defenseStartTime: 2026-12-20 07:30, defenseEndTime: 2026-12-20 17:00}",
            returns = "HTTP 200, code 1000, message \"Tạo danh sách hội đồng bảo vệ thành công\"; the semester and major sent as numbers are read as \"12\" and \"5\"")
    void UTC006_batchCreate_oneCouncilNumericIds_returnList() throws Exception {
        given(councilService.batchCreateCouncils(any(BatchCreateCouncilRequest.class)))
                .willReturn(List.of(council("HD01", 0)));

        send(post(BASE + "/batch"), "{\"semesterId\": 12, \"majorId\": 5, \"quantity\": 1, "
                + "\"defenseStartTime\": \"2026-12-20T07:30:00\", \"defenseEndTime\": \"2026-12-20T17:00:00\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_BATCH))
                .andExpect(jsonPath("$.data.length()").value(1));

        BatchCreateCouncilRequest request = capturedBatch();
        assertThat(request.getSemesterIdStr()).isEqualTo(SEMESTER_ID);
        assertThat(request.getMajorIdStr()).isEqualTo(MAJOR_ID);
        assertThat(request.quantity()).isEqualTo(1);
        assertThat(request.defenseStartTime()).isEqualTo(START);
        assertThat(request.defenseEndTime()).isEqualTo(END);
    }

    // batchCreate(BatchCreateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC007", method = "batchCreate", type = Type.ABNORMAL,
            input = "request = {quantity: 0, other fields valid}",
            exception = "Số lượng hội đồng tối thiểu là 1")
    void UTC007_batchCreate_quantityZero_returnValidationError() throws Exception {
        expectError(send(post(BASE + "/batch"), BATCH_BODY.replace("\"quantity\": 3", "\"quantity\": 0")),
                ErrorCode.COUNCIL_QUANTITY_MIN);

        verifyNoInteractions(councilService);
    }

    // batchCreate(BatchCreateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "batchCreate", type = Type.ABNORMAL,
            input = "request = {semesterId: null, other fields valid}",
            exception = "Vui lòng chọn học kỳ")
    void UTC008_batchCreate_semesterMissing_returnValidationError() throws Exception {
        expectError(send(post(BASE + "/batch"), BATCH_BODY.replace("\"semesterId\": \"12\", ", "")),
                ErrorCode.SEMESTER_REQUIRED);

        verifyNoInteractions(councilService);
    }

    // batchCreate(BatchCreateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "batchCreate", type = Type.ABNORMAL,
            input = "request = {defenseEndTime: null, other fields valid}",
            exception = "Thời gian kết thúc bảo vệ không được để trống")
    void UTC009_batchCreate_endTimeMissing_returnValidationError() throws Exception {
        expectError(send(post(BASE + "/batch"), BATCH_BODY.replace(", \"defenseEndTime\": \"2026-12-20T17:00:00\"", "")),
                ErrorCode.COUNCIL_DEFENSE_END_NULL);

        verifyNoInteractions(councilService);
    }

    // batchCreate(BatchCreateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "batchCreate", type = Type.ABNORMAL,
            precondition = "Kỹ thuật phần mềm in semester 12 already has 3 councils",
            input = "request = {quantity: 3, other fields valid}",
            exception = "Số lượng hội đồng phải lớn hơn số hội đồng hiện có của ngành trong học kỳ")
    void UTC010_batchCreate_quantityNotGreater_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING))
                .given(councilService).batchCreateCouncils(any(BatchCreateCouncilRequest.class));

        expectError(send(post(BASE + "/batch"), BATCH_BODY), ErrorCode.COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING);

        assertThat(capturedBatch().quantity()).isEqualTo(3);
    }

    // batchCreate(BatchCreateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "batchCreate", type = Type.ABNORMAL,
            input = "request = {defenseStartTime: 2026-12-20 17:00, defenseEndTime: 2026-12-20 07:30, other fields valid}",
            exception = "Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ")
    void UTC011_batchCreate_endBeforeStart_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_DATES_INVALID))
                .given(councilService).batchCreateCouncils(any(BatchCreateCouncilRequest.class));

        expectError(send(post(BASE + "/batch"), "{\"semesterId\": \"12\", \"majorId\": \"5\", \"quantity\": 3, "
                        + "\"defenseStartTime\": \"2026-12-20T17:00:00\", \"defenseEndTime\": \"2026-12-20T07:30:00\"}"),
                ErrorCode.COUNCIL_DATES_INVALID);

        BatchCreateCouncilRequest request = capturedBatch();
        assertThat(request.defenseStartTime()).isEqualTo(END);
        assertThat(request.defenseEndTime()).isEqualTo(START);
    }

    // batchCreate(BatchCreateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "batchCreate", type = Type.ABNORMAL,
            input = "request = {defenseStartTime: \"20/12/2026 07:30\", other fields valid}",
            exception = "Yêu cầu không hợp lệ")
    void UTC012_batchCreate_wrongTimeFormat_returnInvalidRequest() throws Exception {
        expectError(send(post(BASE + "/batch"), BATCH_BODY.replace("2026-12-20T07:30:00", "20/12/2026 07:30")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(councilService);
    }

    // ===== updateCouncil =====

    // updateCouncil(UUID councilPublicId, UpdateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "updateCouncil", type = Type.NORMAL,
            precondition = "Council HD01 exists",
            input = "councilPublicId = council HD01\n" +
                    "request = {location: \"P.301 nhà A2\", defenseStartTime: 2026-12-20 07:30, defenseEndTime: 2026-12-20 17:00}",
            returns = "HTTP 200, code 1000, message \"Cập nhật hội đồng bảo vệ thành công\", returns council HD01 in room \"P.301 nhà A2\"")
    void UTC013_updateCouncil_validRequest_returnCouncil() throws Exception {
        given(councilService.updateCouncil(eq(COUNCIL_ID), any(UpdateCouncilRequest.class))).willReturn(council(COUNCIL_CODE, 5));

        send(patch(BASE + "/" + COUNCIL_ID), UPDATE_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE))
                .andExpect(jsonPath("$.data.code").value(COUNCIL_CODE))
                .andExpect(jsonPath("$.data.location").value(LOCATION));

        UpdateCouncilRequest request = capturedUpdate();
        assertThat(request.location()).isEqualTo(LOCATION);
        assertThat(request.defenseStartTime()).isEqualTo(START);
        assertThat(request.defenseEndTime()).isEqualTo(END);
    }

    // updateCouncil(UUID councilPublicId, UpdateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "updateCouncil", type = Type.BOUNDARY,
            precondition = "Council HD01 exists",
            input = "councilPublicId = council HD01\n" +
                    "request = {location: 255 characters, defenseStartTime: null, defenseEndTime: null}",
            returns = "HTTP 200, code 1000, message \"Cập nhật hội đồng bảo vệ thành công\"")
    void UTC014_updateCouncil_location255_returnCouncil() throws Exception {
        String location = "A".repeat(255);
        given(councilService.updateCouncil(eq(COUNCIL_ID), any(UpdateCouncilRequest.class))).willReturn(council(COUNCIL_CODE, 5));

        send(patch(BASE + "/" + COUNCIL_ID), "{\"location\": \"" + location + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE));

        UpdateCouncilRequest request = capturedUpdate();
        assertThat(request.location()).hasSize(255);
        assertThat(request.defenseStartTime()).isNull();
        assertThat(request.defenseEndTime()).isNull();
    }

    // updateCouncil(UUID councilPublicId, UpdateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "updateCouncil", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {location: 256 characters}",
            exception = "Địa điểm Hội đồng tối đa 255 ký tự")
    void UTC015_updateCouncil_location256_returnValidationError() throws Exception {
        expectError(send(patch(BASE + "/" + COUNCIL_ID), "{\"location\": \"" + "A".repeat(256) + "\"}"),
                ErrorCode.COUNCIL_LOCATION_TOO_LONG);

        verifyNoInteractions(councilService);
    }

    // updateCouncil(UUID councilPublicId, UpdateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "updateCouncil", type = Type.BOUNDARY,
            precondition = "Council HD01 exists",
            input = "councilPublicId = council HD01\n" +
                    "request = {location: null, defenseStartTime: null, defenseEndTime: null}",
            returns = "HTTP 200, code 1000, message \"Cập nhật hội đồng bảo vệ thành công\" with no field sent")
    void UTC016_updateCouncil_emptyBody_returnCouncil() throws Exception {
        given(councilService.updateCouncil(eq(COUNCIL_ID), any(UpdateCouncilRequest.class))).willReturn(council(COUNCIL_CODE, 5));

        send(patch(BASE + "/" + COUNCIL_ID), "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UPDATE));

        UpdateCouncilRequest request = capturedUpdate();
        assertThat(request.location()).isNull();
        assertThat(request.defenseStartTime()).isNull();
        assertThat(request.defenseEndTime()).isNull();
    }

    // updateCouncil(UUID councilPublicId, UpdateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "updateCouncil", type = Type.ABNORMAL,
            precondition = "No council in the system has the requested identifier",
            input = "councilPublicId = non-existent council identifier\n" +
                    "request = {location: \"P.301 nhà A2\", defenseStartTime: 2026-12-20 07:30, defenseEndTime: 2026-12-20 17:00}",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC017_updateCouncil_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_FOUND))
                .given(councilService).updateCouncil(eq(COUNCIL_ID), any(UpdateCouncilRequest.class));

        expectError(send(patch(BASE + "/" + COUNCIL_ID), UPDATE_BODY), ErrorCode.COUNCIL_NOT_FOUND);

        assertThat(capturedUpdate().location()).isEqualTo(LOCATION);
    }

    // updateCouncil(UUID councilPublicId, UpdateCouncilRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "updateCouncil", type = Type.ABNORMAL,
            input = "councilPublicId = \"abc\"\n" +
                    "request = {location: \"P.301 nhà A2\", other fields valid}",
            exception = "Yêu cầu không hợp lệ")
    void UTC018_updateCouncil_idNotUuid_returnInvalidRequest() throws Exception {
        expectError(send(patch(BASE + "/abc"), UPDATE_BODY), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(councilService);
    }

    // ===== getCandidateTeachers =====

    // getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword)
    @Test
    @UnitTestCase(id = "UTC019", method = "getCandidateTeachers", type = Type.NORMAL,
            precondition = "Lecturer Trần Quốc Bảo of Kỹ thuật phần mềm is already a member of council HD01",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"\n" +
                    "scope = \"INTERNAL\"\n" +
                    "assignedOnly = true\n" +
                    "keyword = \"Bảo\"",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách giảng viên thành công\", returns 1 lecturer \"Trần Quốc Bảo\"")
    void UTC019_getCandidateTeachers_allFilters_returnList() throws Exception {
        given(councilService.getCandidateTeachers(SEMESTER_ID, MAJOR_ID, "INTERNAL", true, "Bảo")).willReturn(List.of(
                new TeacherCandidateResponse(15L, UUID.randomUUID(), "GV015", LECTURER_NAME, null, null, "TS.",
                        "Trường Đại học Thủy Lợi", MAJOR_NAME, "INTERNAL", true, true, List.of(COUNCIL_CODE))));

        mockMvc.perform(get(BASE + "/teacher")
                        .param("semesterId", SEMESTER_ID)
                        .param("majorId", MAJOR_ID)
                        .param("scope", "INTERNAL")
                        .param("assignedOnly", "true")
                        .param("keyword", "Bảo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_TEACHERS))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].fullName").value(LECTURER_NAME));

        verify(councilService).getCandidateTeachers(eq(SEMESTER_ID), eq(MAJOR_ID), eq("INTERNAL"), eq(true), eq("Bảo"));
    }

    // getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword)
    @Test
    @UnitTestCase(id = "UTC020", method = "getCandidateTeachers", type = Type.BOUNDARY,
            precondition = "Semester 12 has no lecturer matching the filters",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"\n" +
                    "scope = not sent\n" +
                    "assignedOnly = not sent\n" +
                    "keyword = null",
            returns = "HTTP 200, code 1000, every lecturer group is searched (scope ALL, not only assigned) and an empty list is returned")
    void UTC020_getCandidateTeachers_defaults_returnEmptyList() throws Exception {
        given(councilService.getCandidateTeachers(eq(SEMESTER_ID), eq(MAJOR_ID), eq("ALL"), eq(false), isNull()))
                .willReturn(List.of());

        mockMvc.perform(get(BASE + "/teacher").param("semesterId", SEMESTER_ID).param("majorId", MAJOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(councilService).getCandidateTeachers(eq(SEMESTER_ID), eq(MAJOR_ID), eq("ALL"), eq(false), isNull());
    }

    // getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword)
    @Test
    @UnitTestCase(id = "UTC021", method = "getCandidateTeachers", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"\n" +
                    "scope = not sent\n" +
                    "assignedOnly = \"abc\"\n" +
                    "keyword = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC021_getCandidateTeachers_assignedOnlyNotBoolean_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(BASE + "/teacher")
                        .param("semesterId", SEMESTER_ID)
                        .param("majorId", MAJOR_ID)
                        .param("assignedOnly", "abc")),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(councilService);
    }

    // getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword)
    @Test
    @UnitTestCase(id = "UTC022", method = "getCandidateTeachers", type = Type.ABNORMAL,
            input = "semesterId = not sent\n" +
                    "majorId = \"5\"\n" +
                    "scope = not sent\n" +
                    "assignedOnly = not sent\n" +
                    "keyword = null",
            exception = "Yêu cầu không hợp lệ")
    void UTC022_getCandidateTeachers_semesterMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(BASE + "/teacher").param("majorId", MAJOR_ID)), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(councilService);
    }

    // ===== assignMembers =====

    // assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "assignMembers", type = Type.NORMAL,
            precondition = "Council HD01 is a draft; lecturers 15, 16 and 17 are different people",
            input = "councilPublicId = council HD01\n" +
                    "request = {members: [{teacherId: 15, role: CHAIRPERSON}, {teacherId: 16, role: SECRETARY}, {teacherId: 17, role: COUNCIL_MEMBER}]}",
            returns = "HTTP 200, code 1000, message \"Phân công thành viên hội đồng thành công\", returns council HD01 with 3 members")
    void UTC023_assignMembers_threeMembers_returnCouncil() throws Exception {
        given(councilService.assignCouncilMembers(eq(COUNCIL_ID), any(AssignCouncilMembersRequest.class)))
                .willReturn(council(COUNCIL_CODE, 3));

        send(put(BASE + "/" + COUNCIL_ID + "/member"), MEMBERS_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_MEMBERS))
                .andExpect(jsonPath("$.data.memberCount").value(3));

        List<AssignCouncilMembersRequest.MemberSlotDto> members = capturedMembers().members();
        assertThat(members).extracting(AssignCouncilMembersRequest.MemberSlotDto::teacherId).containsExactly(15L, 16L, 17L);
        assertThat(members).extracting(AssignCouncilMembersRequest.MemberSlotDto::role).containsExactly(
                CouncilMemberRole.CHAIRPERSON, CouncilMemberRole.SECRETARY, CouncilMemberRole.COUNCIL_MEMBER);
    }

    // assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "assignMembers", type = Type.BOUNDARY,
            precondition = "Council HD01 is a draft; lecturers 15 to 19 are different people",
            input = "councilPublicId = council HD01\n" +
                    "request = {members: 5 members (1 CHAIRPERSON, 1 SECRETARY, 3 COUNCIL_MEMBER)}",
            returns = "HTTP 200, code 1000, message \"Phân công thành viên hội đồng thành công\" with the maximum of 5 members")
    void UTC024_assignMembers_fiveMembers_returnCouncil() throws Exception {
        given(councilService.assignCouncilMembers(eq(COUNCIL_ID), any(AssignCouncilMembersRequest.class)))
                .willReturn(council(COUNCIL_CODE, 5));

        send(put(BASE + "/" + COUNCIL_ID + "/member"), "{\"members\": [" + member(15, "CHAIRPERSON") + ", "
                + member(16, "SECRETARY") + ", " + member(17, "COUNCIL_MEMBER") + ", "
                + member(18, "COUNCIL_MEMBER") + ", " + member(19, "COUNCIL_MEMBER") + "]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_MEMBERS))
                .andExpect(jsonPath("$.data.memberCount").value(5));

        assertThat(capturedMembers().members()).extracting(AssignCouncilMembersRequest.MemberSlotDto::teacherId)
                .containsExactly(15L, 16L, 17L, 18L, 19L);
    }

    // assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "assignMembers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {members: 6 members}",
            exception = "Hội đồng tối đa 5 thành viên")
    void UTC025_assignMembers_sixMembers_returnValidationError() throws Exception {
        expectError(send(put(BASE + "/" + COUNCIL_ID + "/member"), "{\"members\": [" + member(15, "CHAIRPERSON") + ", "
                        + member(16, "SECRETARY") + ", " + member(17, "COUNCIL_MEMBER") + ", "
                        + member(18, "COUNCIL_MEMBER") + ", " + member(19, "COUNCIL_MEMBER") + ", "
                        + member(20, "COUNCIL_MEMBER") + "]}"),
                ErrorCode.COUNCIL_MEMBERS_SIZE_EXCEEDED);

        verifyNoInteractions(councilService);
    }

    // assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "assignMembers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {members: []}",
            exception = "Danh sách thành viên hội đồng không được để trống")
    void UTC026_assignMembers_emptyList_returnValidationError() throws Exception {
        expectError(send(put(BASE + "/" + COUNCIL_ID + "/member"), "{\"members\": []}"), ErrorCode.COUNCIL_MEMBERS_EMPTY);

        verifyNoInteractions(councilService);
    }

    // assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "assignMembers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {members: [{teacherId: null, role: CHAIRPERSON}]}",
            exception = "ID giảng viên không được để trống")
    void UTC027_assignMembers_teacherMissing_returnValidationError() throws Exception {
        expectError(send(put(BASE + "/" + COUNCIL_ID + "/member"), "{\"members\": [{\"role\": \"CHAIRPERSON\"}]}"),
                ErrorCode.COUNCIL_MEMBER_TEACHER_NULL);

        verifyNoInteractions(councilService);
    }

    // assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "assignMembers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {members: [{teacherId: 15, role: \"PRESIDENT\"}]}",
            exception = "Yêu cầu không hợp lệ")
    void UTC028_assignMembers_unknownRole_returnInvalidRequest() throws Exception {
        expectError(send(put(BASE + "/" + COUNCIL_ID + "/member"), "{\"members\": [" + member(15, "PRESIDENT") + "]}"),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(councilService);
    }

    // assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "assignMembers", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {members: [{teacherId: 15, role: CHAIRPERSON}, {teacherId: 15, role: SECRETARY}]}",
            exception = "Một giảng viên không thể giữ nhiều vai trò trong cùng một Hội đồng")
    void UTC029_assignMembers_duplicateTeacher_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_DUPLICATE_TEACHER))
                .given(councilService).assignCouncilMembers(eq(COUNCIL_ID), any(AssignCouncilMembersRequest.class));

        expectError(send(put(BASE + "/" + COUNCIL_ID + "/member"),
                        "{\"members\": [" + member(15, "CHAIRPERSON") + ", " + member(15, "SECRETARY") + "]}"),
                ErrorCode.COUNCIL_DUPLICATE_TEACHER);

        assertThat(capturedMembers().members()).extracting(AssignCouncilMembersRequest.MemberSlotDto::teacherId)
                .containsExactly(15L, 15L);
    }

    // assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "assignMembers", type = Type.ABNORMAL,
            precondition = "Council HD01 has already finished",
            input = "councilPublicId = council HD01\n" +
                    "request = {members: [{teacherId: 15, role: CHAIRPERSON}, {teacherId: 16, role: SECRETARY}, {teacherId: 17, role: COUNCIL_MEMBER}]}",
            exception = "Không thể thay đổi thành viên của Hội đồng đã kết thúc hoặc đã hủy")
    void UTC030_assignMembers_councilFinished_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_CANNOT_BE_MODIFIED))
                .given(councilService).assignCouncilMembers(eq(COUNCIL_ID), any(AssignCouncilMembersRequest.class));

        expectError(send(put(BASE + "/" + COUNCIL_ID + "/member"), MEMBERS_BODY), ErrorCode.COUNCIL_CANNOT_BE_MODIFIED);

        assertThat(capturedMembers().members()).hasSize(3);
    }

    // ===== getEligibleStudents =====

    // getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC031", method = "getEligibleStudents", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An of Kỹ thuật phần mềm has been assigned to a council",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"\n" +
                    "assigned = true\n" +
                    "pageable = page 1, 5 records per page",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách sinh viên đủ điều kiện thành công\", returns student \"Nguyễn Văn An\" on page 1 with 5 records per page")
    void UTC031_getEligibleStudents_assignedPaged_returnPage() throws Exception {
        given(councilService.getEligibleStudents(eq(SEMESTER_ID), eq(MAJOR_ID), eq(true), any(Pageable.class)))
                .willAnswer(inv -> new PageImpl<>(List.of(student()), inv.getArgument(3), 6));

        mockMvc.perform(get(BASE + "/student")
                        .param("semesterId", SEMESTER_ID)
                        .param("majorId", MAJOR_ID)
                        .param("assigned", "true")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_STUDENTS))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].studentName").value(STUDENT_NAME));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(councilService).getEligibleStudents(eq(SEMESTER_ID), eq(MAJOR_ID), eq(true), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
    }

    // getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC032", method = "getEligibleStudents", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An of Kỹ thuật phần mềm is waiting to be assigned",
            input = "semesterId = \"12\"\n" +
                    "majorId = \"5\"\n" +
                    "assigned = not sent\n" +
                    "pageable = not sent",
            returns = "HTTP 200, code 1000, unassigned students are listed on page 0 with 10 records per page")
    void UTC032_getEligibleStudents_defaults_returnFirstPageOfTen() throws Exception {
        given(councilService.getEligibleStudents(eq(SEMESTER_ID), eq(MAJOR_ID), eq(false), any(Pageable.class)))
                .willAnswer(inv -> new PageImpl<>(List.of(student()), inv.getArgument(3), 1));

        mockMvc.perform(get(BASE + "/student").param("semesterId", SEMESTER_ID).param("majorId", MAJOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.content.length()").value(1));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(councilService).getEligibleStudents(eq(SEMESTER_ID), eq(MAJOR_ID), eq(false), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
    }

    // getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable)
    @Test
    @UnitTestCase(id = "UTC033", method = "getEligibleStudents", type = Type.ABNORMAL,
            input = "semesterId = \"12\"\n" +
                    "majorId = not sent\n" +
                    "assigned = not sent\n" +
                    "pageable = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC033_getEligibleStudents_majorMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(BASE + "/student").param("semesterId", SEMESTER_ID)), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(councilService);
    }

    // ===== assignStudents =====

    // assignStudents(UUID councilPublicId, AssignStudentsRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "assignStudents", type = Type.NORMAL,
            precondition = "Council HD01 is a draft; both topics have an approved report and belong to no council",
            input = "councilPublicId = council HD01\n" +
                    "request = {thesisTopicPublicIds: [topic 1, topic 2]}",
            returns = "HTTP 200, code 1000, message \"Gán đề tài sinh viên vào hội đồng thành công\", returns council HD01")
    void UTC034_assignStudents_twoTopics_returnCouncil() throws Exception {
        given(councilService.assignStudentsToCouncil(eq(COUNCIL_ID), any(AssignStudentsRequest.class)))
                .willReturn(council(COUNCIL_CODE, 5));

        send(post(BASE + "/" + COUNCIL_ID + "/assignment"), ASSIGN_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_ASSIGN))
                .andExpect(jsonPath("$.data.code").value(COUNCIL_CODE));

        assertThat(capturedAssign().thesisTopicPublicIds()).containsExactly(TOPIC_1, TOPIC_2);
    }

    // assignStudents(UUID councilPublicId, AssignStudentsRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "assignStudents", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {thesisTopicPublicIds: []}",
            exception = "Danh sách đề tài sinh viên không được để trống")
    void UTC035_assignStudents_emptyList_returnValidationError() throws Exception {
        expectError(send(post(BASE + "/" + COUNCIL_ID + "/assignment"), "{\"thesisTopicPublicIds\": []}"),
                ErrorCode.COUNCIL_TOPIC_LIST_EMPTY);

        verifyNoInteractions(councilService);
    }

    // assignStudents(UUID councilPublicId, AssignStudentsRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "assignStudents", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {thesisTopicPublicIds: [null]}",
            exception = "Danh sách đề tài không được chứa phần tử rỗng")
    void UTC036_assignStudents_nullItem_returnValidationError() throws Exception {
        expectError(send(post(BASE + "/" + COUNCIL_ID + "/assignment"), "{\"thesisTopicPublicIds\": [null]}"),
                ErrorCode.COUNCIL_TOPIC_NULL);

        verifyNoInteractions(councilService);
    }

    // assignStudents(UUID councilPublicId, AssignStudentsRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "assignStudents", type = Type.ABNORMAL,
            precondition = "Topic 1 has already been assigned to another council",
            input = "councilPublicId = council HD01\n" +
                    "request = {thesisTopicPublicIds: [topic 1, topic 2]}",
            exception = "Đề tài đã được gán vào một Hội đồng khác")
    void UTC037_assignStudents_topicInOtherCouncil_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.TOPIC_ALREADY_ASSIGNED_TO_COUNCIL))
                .given(councilService).assignStudentsToCouncil(eq(COUNCIL_ID), any(AssignStudentsRequest.class));

        expectError(send(post(BASE + "/" + COUNCIL_ID + "/assignment"), ASSIGN_BODY),
                ErrorCode.TOPIC_ALREADY_ASSIGNED_TO_COUNCIL);

        assertThat(capturedAssign().thesisTopicPublicIds()).containsExactly(TOPIC_1, TOPIC_2);
    }

    // assignStudents(UUID councilPublicId, AssignStudentsRequest request)
    @Test
    @UnitTestCase(id = "UTC038", method = "assignStudents", type = Type.ABNORMAL,
            precondition = "The report of topic 1 has not been approved yet",
            input = "councilPublicId = council HD01\n" +
                    "request = {thesisTopicPublicIds: [topic 1, topic 2]}",
            exception = "Đề tài sinh viên chưa đạt điều kiện báo cáo để ra bảo vệ")
    void UTC038_assignStudents_topicNotEligible_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE))
                .given(councilService).assignStudentsToCouncil(eq(COUNCIL_ID), any(AssignStudentsRequest.class));

        expectError(send(post(BASE + "/" + COUNCIL_ID + "/assignment"), ASSIGN_BODY),
                ErrorCode.TOPIC_NOT_ELIGIBLE_FOR_DEFENSE);

        assertThat(capturedAssign().thesisTopicPublicIds()).containsExactly(TOPIC_1, TOPIC_2);
    }

    // ===== transferAssignments =====

    // transferAssignments(UUID councilPublicId, TransferAssignmentsRequest request)
    @Test
    @UnitTestCase(id = "UTC039", method = "transferAssignments", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An is in council HD01 with no review or defense slot yet; target council HD02 accepts students",
            input = "councilPublicId = council HD02 (target)\n" +
                    "request = {assignmentPublicIds: [assignment of Nguyễn Văn An]}",
            returns = "HTTP 200, code 1000, message \"Chuyển sinh viên sang hội đồng khác thành công\", returns council HD02")
    void UTC039_transfer_oneStudent_returnCouncil() throws Exception {
        given(councilService.transferAssignments(eq(TARGET_COUNCIL_ID), any(TransferAssignmentsRequest.class)))
                .willReturn(council("HD02", 5));

        send(put(BASE + "/" + TARGET_COUNCIL_ID + "/assignment/transfer"), TRANSFER_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_TRANSFER))
                .andExpect(jsonPath("$.data.code").value("HD02"));

        assertThat(capturedTransfer().assignmentPublicIds()).containsExactly(ASSIGNMENT_ID);
    }

    // transferAssignments(UUID councilPublicId, TransferAssignmentsRequest request)
    @Test
    @UnitTestCase(id = "UTC040", method = "transferAssignments", type = Type.ABNORMAL,
            input = "councilPublicId = council HD02 (target)\n" +
                    "request = {assignmentPublicIds: []}",
            exception = "Danh sách sinh viên cần chuyển không được để trống")
    void UTC040_transfer_emptyList_returnValidationError() throws Exception {
        expectError(send(put(BASE + "/" + TARGET_COUNCIL_ID + "/assignment/transfer"), "{\"assignmentPublicIds\": []}"),
                ErrorCode.COUNCIL_ASSIGNMENT_LIST_EMPTY);

        verifyNoInteractions(councilService);
    }

    // transferAssignments(UUID councilPublicId, TransferAssignmentsRequest request)
    @Test
    @UnitTestCase(id = "UTC041", method = "transferAssignments", type = Type.ABNORMAL,
            precondition = "Target council HD02 has already finished",
            input = "councilPublicId = council HD02 (target)\n" +
                    "request = {assignmentPublicIds: [assignment of Nguyễn Văn An]}",
            exception = "Không thể chuyển sinh viên sang Hội đồng đã chọn")
    void UTC041_transfer_invalidTarget_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ASSIGNMENT_TRANSFER_INVALID))
                .given(councilService).transferAssignments(eq(TARGET_COUNCIL_ID), any(TransferAssignmentsRequest.class));

        expectError(send(put(BASE + "/" + TARGET_COUNCIL_ID + "/assignment/transfer"), TRANSFER_BODY),
                ErrorCode.DEFENSE_ASSIGNMENT_TRANSFER_INVALID);

        assertThat(capturedTransfer().assignmentPublicIds()).containsExactly(ASSIGNMENT_ID);
    }

    // ===== removeStudentAssignment =====

    // removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC042", method = "removeStudentAssignment", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An is in council HD01 with no review score or defense slot",
            input = "councilPublicId = council HD01\n" +
                    "assignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, message \"Gỡ sinh viên khỏi hội đồng thành công\"")
    void UTC042_removeStudent_valid_returnSuccess() throws Exception {
        mockMvc.perform(delete(BASE + "/" + COUNCIL_ID + "/assignment/" + ASSIGNMENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_REMOVE));

        verify(councilService).removeStudentAssignment(eq(COUNCIL_ID), eq(ASSIGNMENT_ID));
    }

    // removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC043", method = "removeStudentAssignment", type = Type.ABNORMAL,
            precondition = "Student Nguyễn Văn An already has a defense slot in council HD01",
            input = "councilPublicId = council HD01\n" +
                    "assignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Chỉ có thể gỡ sinh viên khi chưa phát sinh chấm điểm phản biện hoặc xếp ca bảo vệ")
    void UTC043_removeStudent_hasDefenseSlot_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE))
                .given(councilService).removeStudentAssignment(COUNCIL_ID, ASSIGNMENT_ID);

        expectError(mockMvc.perform(delete(BASE + "/" + COUNCIL_ID + "/assignment/" + ASSIGNMENT_ID)),
                ErrorCode.DEFENSE_ASSIGNMENT_CANNOT_REMOVE);

        verify(councilService).removeStudentAssignment(eq(COUNCIL_ID), eq(ASSIGNMENT_ID));
    }

    // removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC044", method = "removeStudentAssignment", type = Type.ABNORMAL,
            precondition = "Council HD01 has no assignment with the requested identifier",
            input = "councilPublicId = council HD01\n" +
                    "assignmentPublicId = non-existent assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC044_removeStudent_assignmentNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND))
                .given(councilService).removeStudentAssignment(COUNCIL_ID, ASSIGNMENT_ID);

        expectError(mockMvc.perform(delete(BASE + "/" + COUNCIL_ID + "/assignment/" + ASSIGNMENT_ID)),
                ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);

        verify(councilService).removeStudentAssignment(eq(COUNCIL_ID), eq(ASSIGNMENT_ID));
    }

    // ===== updateCommonDefenseDate =====

    // updateCommonDefenseDate(UpdateDefenseDateRequest request)
    @Test
    @UnitTestCase(id = "UTC045", method = "updateCommonDefenseDate", type = Type.NORMAL,
            precondition = "Kỹ thuật phần mềm in semester 12 has councils HD01 and HD02",
            input = "request = {semesterId: \"12\", majorId: \"5\", defenseStartTime: 2026-12-20 07:30, defenseEndTime: 2026-12-20 17:00}",
            returns = "HTTP 200, code 1000, message \"Cập nhật ngày bảo vệ chung của các hội đồng thành công\", returns 2 councils")
    void UTC045_updateDefenseDate_valid_returnCouncils() throws Exception {
        given(councilService.updateCommonDefenseDate(any(UpdateDefenseDateRequest.class)))
                .willReturn(List.of(council("HD01", 5), council("HD02", 5)));

        send(patch(BASE + "/defense-date"), DEFENSE_DATE_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DEFENSE_DATE))
                .andExpect(jsonPath("$.data.length()").value(2));

        UpdateDefenseDateRequest request = capturedDefenseDate();
        assertThat(request.getSemesterIdStr()).isEqualTo(SEMESTER_ID);
        assertThat(request.getMajorIdStr()).isEqualTo(MAJOR_ID);
        assertThat(request.defenseStartTime()).isEqualTo(START);
        assertThat(request.defenseEndTime()).isEqualTo(END);
    }

    // updateCommonDefenseDate(UpdateDefenseDateRequest request)
    @Test
    @UnitTestCase(id = "UTC046", method = "updateCommonDefenseDate", type = Type.ABNORMAL,
            input = "request = {majorId: null, other fields valid}",
            exception = "Ngành học không được để trống")
    void UTC046_updateDefenseDate_majorMissing_returnValidationError() throws Exception {
        expectError(send(patch(BASE + "/defense-date"), DEFENSE_DATE_BODY.replace("\"majorId\": \"5\", ", "")),
                ErrorCode.MAJOR_ID_NULL);

        verifyNoInteractions(councilService);
    }

    // updateCommonDefenseDate(UpdateDefenseDateRequest request)
    @Test
    @UnitTestCase(id = "UTC047", method = "updateCommonDefenseDate", type = Type.ABNORMAL,
            input = "request = {defenseStartTime: 2026-12-20 17:00, defenseEndTime: 2026-12-20 07:30, other fields valid}",
            exception = "Ngày kết thúc bảo vệ phải sau ngày bắt đầu bảo vệ")
    void UTC047_updateDefenseDate_endBeforeStart_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_DATES_INVALID))
                .given(councilService).updateCommonDefenseDate(any(UpdateDefenseDateRequest.class));

        expectError(send(patch(BASE + "/defense-date"), "{\"semesterId\": \"12\", \"majorId\": \"5\", "
                        + "\"defenseStartTime\": \"2026-12-20T17:00:00\", \"defenseEndTime\": \"2026-12-20T07:30:00\"}"),
                ErrorCode.COUNCIL_DATES_INVALID);

        UpdateDefenseDateRequest request = capturedDefenseDate();
        assertThat(request.defenseStartTime()).isEqualTo(END);
        assertThat(request.defenseEndTime()).isEqualTo(START);
    }

    // ===== deleteCouncil =====

    // deleteCouncil(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC048", method = "deleteCouncil", type = Type.NORMAL,
            precondition = "Council HD01 has no student, review assignment or score sheet",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, message \"Xóa hội đồng bảo vệ thành công\"")
    void UTC048_deleteCouncil_empty_returnSuccess() throws Exception {
        mockMvc.perform(delete(BASE + "/" + COUNCIL_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DELETE));

        verify(councilService).deleteCouncil(eq(COUNCIL_ID));
    }

    // deleteCouncil(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC049", method = "deleteCouncil", type = Type.ABNORMAL,
            precondition = "Council HD01 already has students",
            input = "councilPublicId = council HD01",
            exception = "Không thể xóa Hội đồng đã kết thúc, đã có sinh viên, phân công phản biện hoặc phiếu chấm")
    void UTC049_deleteCouncil_hasStudents_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_CANNOT_BE_DELETED)).given(councilService).deleteCouncil(COUNCIL_ID);

        expectError(mockMvc.perform(delete(BASE + "/" + COUNCIL_ID)), ErrorCode.COUNCIL_CANNOT_BE_DELETED);

        verify(councilService).deleteCouncil(eq(COUNCIL_ID));
    }

    // deleteCouncil(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC050", method = "deleteCouncil", type = Type.ABNORMAL,
            precondition = "No council in the system has the requested identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC050_deleteCouncil_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_FOUND)).given(councilService).deleteCouncil(COUNCIL_ID);

        expectError(mockMvc.perform(delete(BASE + "/" + COUNCIL_ID)), ErrorCode.COUNCIL_NOT_FOUND);

        verify(councilService).deleteCouncil(eq(COUNCIL_ID));
    }
}
