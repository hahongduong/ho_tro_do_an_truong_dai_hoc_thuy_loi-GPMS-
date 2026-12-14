package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionAutoRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.DefenseSessionUpdateRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.ScheduleDefenseSlotRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilDefenseScheduleResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseSlotResponse;
import com.example.tlu_gpms_system.features.defense.service.DefenseScheduleService;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class DefenseScheduleControllerTest {

    // Hội đồng HD01, sinh viên Nguyễn Văn An, ca "Ca sáng 1"
    private static final UUID COUNCIL_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-aaaaaaaaaa01");
    private static final UUID ASSIGNMENT_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-aaaaaaaaaa02");
    private static final UUID SESSION_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-aaaaaaaaaa03");
    private static final UUID ASSIGNMENT_ID_2 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-aaaaaaaaaa04");
    private static final UUID ASSIGNMENT_ID_3 = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-aaaaaaaaaa05");

    private static final String SCHEDULE_URL = "/defense-council/" + COUNCIL_ID + "/defense-schedule";
    private static final String SLOT_URL = "/defense-assignment/" + ASSIGNMENT_ID + "/defense-slot";
    private static final String SESSION_URL = "/defense-council/" + COUNCIL_ID + "/defense-session";
    private static final String AUTO_URL = SESSION_URL + "/auto";
    private static final String UPDATE_URL = SESSION_URL + "/" + SESSION_ID;
    private static final String DELETE_URL = "/defense-session/" + SESSION_ID;

    private static final String SESSION_NAME = "Ca sáng 1";
    private static final String ROOM = "P.301";
    private static final LocalDate SESSION_DATE = LocalDate.of(2026, 12, 20);
    private static final LocalTime START = LocalTime.of(7, 30);
    private static final LocalTime END = LocalTime.of(11, 30);

    private static final String MSG_SCHEDULE = "Xếp ca bảo vệ thành công";
    private static final String MSG_UNSCHEDULE = "Gỡ ca bảo vệ thành công";
    private static final String MSG_CREATE = "Tạo ca bảo vệ thành công";
    private static final String MSG_UPDATE = "Cập nhật ca bảo vệ thành công";
    private static final String MSG_DELETE = "Xóa ca bảo vệ thành công";

    // Ca bảo vệ hợp lệ dạng JSON
    private static final String SESSION_JSON =
            "{\"name\": \"Ca sáng 1\", \"sessionDate\": \"2026-12-20\", \"startTime\": \"07:30\", \"endTime\": \"11:30\"}";
    private static final String ORIGINAL_JSON =
            "{\"name\": \"Ca sáng 1\", \"sessionDate\": \"2026-12-19\", \"startTime\": \"07:30\", \"endTime\": \"11:30\"}";

    @Mock
    DefenseScheduleService defenseScheduleService;

    @InjectMocks
    DefenseScheduleController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private ResultActions send(MockHttpServletRequestBuilder builder, String body) throws Exception {
        return mockMvc.perform(builder.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions expectSuccess(ResultActions actions, String message) throws Exception {
        return actions.andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(message));
    }

    private String sessionJson(String name) {
        return "{\"name\": \"" + name + "\", \"sessionDate\": \"2026-12-20\", \"startTime\": \"07:30\", \"endTime\": \"11:30\"}";
    }

    private ScheduleDefenseSlotRequest capturedSlot() {
        ArgumentCaptor<ScheduleDefenseSlotRequest> captor = ArgumentCaptor.forClass(ScheduleDefenseSlotRequest.class);
        verify(defenseScheduleService).scheduleDefenseSlot(eq(ASSIGNMENT_ID), captor.capture());
        return captor.getValue();
    }

    private DefenseSessionRequest capturedSession() {
        ArgumentCaptor<DefenseSessionRequest> captor = ArgumentCaptor.forClass(DefenseSessionRequest.class);
        verify(defenseScheduleService).createDefenseSession(eq(COUNCIL_ID), captor.capture());
        return captor.getValue();
    }

    private DefenseSessionAutoRequest capturedAuto() {
        ArgumentCaptor<DefenseSessionAutoRequest> captor = ArgumentCaptor.forClass(DefenseSessionAutoRequest.class);
        verify(defenseScheduleService).createDefenseSessionsWithStudents(eq(COUNCIL_ID), captor.capture());
        return captor.getValue();
    }

    private DefenseSessionUpdateRequest capturedUpdate() {
        ArgumentCaptor<DefenseSessionUpdateRequest> captor = ArgumentCaptor.forClass(DefenseSessionUpdateRequest.class);
        verify(defenseScheduleService).updateDefenseSession(eq(COUNCIL_ID), eq(SESSION_ID), captor.capture());
        return captor.getValue();
    }

    private void assertValidSession(DefenseSessionRequest session) {
        assertThat(session.getName()).isEqualTo(SESSION_NAME);
        assertThat(session.getSessionDate()).isEqualTo(SESSION_DATE);
        assertThat(session.getStartTime()).isEqualTo(START);
        assertThat(session.getEndTime()).isEqualTo(END);
    }

    // ===== getCouncilDefenseSchedule =====

    // getCouncilDefenseSchedule(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getCouncilDefenseSchedule", type = Type.NORMAL,
            precondition = "Council HD01 is published and has 2 students; the current user is its chairperson",
            input = "councilPublicId = council HD01",
            returns = "HTTP 200, code 1000, returns the schedule of council \"HD01\" with 2 students and scheduling allowed")
    void UTC001_getSchedule_councilHasStudents_returnSchedule() throws Exception {
        given(defenseScheduleService.getCouncilDefenseSchedule(COUNCIL_ID)).willReturn(CouncilDefenseScheduleResponse.builder()
                .councilPublicId(COUNCIL_ID).code("HD01").canSchedule(true)
                .students(List.of(
                        DefenseSlotResponse.builder().studentName("Nguyễn Văn An").slotOrder(1).build(),
                        DefenseSlotResponse.builder().studentName("Lê Thị Bình").build()))
                .build());

        mockMvc.perform(get(SCHEDULE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.code").value("HD01"))
                .andExpect(jsonPath("$.data.canSchedule").value(true))
                .andExpect(jsonPath("$.data.students.length()").value(2))
                .andExpect(jsonPath("$.data.students[0].studentName").value("Nguyễn Văn An"));

        verify(defenseScheduleService).getCouncilDefenseSchedule(eq(COUNCIL_ID));
    }

    // getCouncilDefenseSchedule(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getCouncilDefenseSchedule", type = Type.ABNORMAL,
            precondition = "No council in the system has the requested identifier",
            input = "councilPublicId = non-existent council identifier",
            exception = "Không tìm thấy Hội đồng bảo vệ")
    void UTC002_getSchedule_councilNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_FOUND)).given(defenseScheduleService).getCouncilDefenseSchedule(COUNCIL_ID);

        expectError(mockMvc.perform(get(SCHEDULE_URL)), ErrorCode.COUNCIL_NOT_FOUND);

        verify(defenseScheduleService).getCouncilDefenseSchedule(eq(COUNCIL_ID));
    }

    // getCouncilDefenseSchedule(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getCouncilDefenseSchedule", type = Type.ABNORMAL,
            precondition = "The current user is not a member of council HD01",
            input = "councilPublicId = council HD01",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC003_getSchedule_notMember_returnForbidden() throws Exception {
        willThrow(new AppException(ErrorCode.FORBIDDEN)).given(defenseScheduleService).getCouncilDefenseSchedule(COUNCIL_ID);

        expectError(mockMvc.perform(get(SCHEDULE_URL)), ErrorCode.FORBIDDEN);

        verify(defenseScheduleService).getCouncilDefenseSchedule(eq(COUNCIL_ID));
    }

    // getCouncilDefenseSchedule(UUID councilPublicId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getCouncilDefenseSchedule", type = Type.ABNORMAL,
            input = "councilPublicId = \"abc\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC004_getSchedule_idNotUuid_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get("/defense-council/abc/defense-schedule")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseScheduleService);
    }

    // ===== scheduleDefenseSlot =====

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC005", method = "scheduleDefenseSlot", type = Type.NORMAL,
            precondition = "Nguyễn Văn An is eligible for defense in published council HD01 which has session \"Ca sáng 1\"",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: 2, room: \"P.301\", sessionPublicId: session \"Ca sáng 1\"}",
            returns = "HTTP 200, code 1000, message \"Xếp ca bảo vệ thành công\"")
    void UTC005_scheduleSlot_validRequest_returnSuccess() throws Exception {
        expectSuccess(send(put(SLOT_URL),
                "{\"slotOrder\": 2, \"room\": \"P.301\", \"sessionPublicId\": \"" + SESSION_ID + "\"}"), MSG_SCHEDULE);

        ScheduleDefenseSlotRequest request = capturedSlot();
        assertThat(request.getSlotOrder()).isEqualTo(2);
        assertThat(request.getRoom()).isEqualTo(ROOM);
        assertThat(request.getSessionPublicId()).isEqualTo(SESSION_ID);
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC006", method = "scheduleDefenseSlot", type = Type.BOUNDARY,
            precondition = "Nguyễn Văn An is already in a session of published council HD01 which has a default location",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: 1, room: null, sessionPublicId: null}",
            returns = "HTTP 200, code 1000, message \"Xếp ca bảo vệ thành công\"")
    void UTC006_scheduleSlot_minOrderNoRoomNoSession_returnSuccess() throws Exception {
        expectSuccess(send(put(SLOT_URL), "{\"slotOrder\": 1}"), MSG_SCHEDULE);

        ScheduleDefenseSlotRequest request = capturedSlot();
        assertThat(request.getSlotOrder()).isEqualTo(1);
        assertThat(request.getRoom()).isNull();
        assertThat(request.getSessionPublicId()).isNull();
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC007", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: null, room: \"P.301\", sessionPublicId: null}",
            exception = "Số thứ tự ca bảo vệ không được để trống")
    void UTC007_scheduleSlot_orderNull_returnValidationError() throws Exception {
        expectError(send(put(SLOT_URL), "{\"room\": \"P.301\"}"), ErrorCode.DEFENSE_SLOT_ORDER_NULL);

        verifyNoInteractions(defenseScheduleService);
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC008", method = "scheduleDefenseSlot", type = Type.BOUNDARY,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: 0, room: \"P.301\", sessionPublicId: null}",
            exception = "Số thứ tự ca bảo vệ phải lớn hơn hoặc bằng 1")
    void UTC008_scheduleSlot_orderZero_returnValidationError() throws Exception {
        expectError(send(put(SLOT_URL), "{\"slotOrder\": 0, \"room\": \"P.301\"}"), ErrorCode.DEFENSE_SLOT_ORDER_MIN);

        verifyNoInteractions(defenseScheduleService);
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC009", method = "scheduleDefenseSlot", type = Type.BOUNDARY,
            precondition = "Nguyễn Văn An is already in a session of published council HD01",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: 1, room: 255 characters, sessionPublicId: null}",
            returns = "HTTP 200, code 1000, message \"Xếp ca bảo vệ thành công\"")
    void UTC009_scheduleSlot_room255_returnSuccess() throws Exception {
        expectSuccess(send(put(SLOT_URL), "{\"slotOrder\": 1, \"room\": \"" + "P".repeat(255) + "\"}"), MSG_SCHEDULE);

        ScheduleDefenseSlotRequest request = capturedSlot();
        assertThat(request.getSlotOrder()).isEqualTo(1);
        assertThat(request.getRoom()).hasSize(255);
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC010", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: 1, room: 256 characters, sessionPublicId: null}",
            exception = "Phòng bảo vệ tối đa 255 ký tự")
    void UTC010_scheduleSlot_room256_returnValidationError() throws Exception {
        expectError(send(put(SLOT_URL), "{\"slotOrder\": 1, \"room\": \"" + "P".repeat(256) + "\"}"),
                ErrorCode.DEFENSE_ROOM_TOO_LONG);

        verifyNoInteractions(defenseScheduleService);
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC011", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Nguyễn Văn An has not passed the examiner review",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: 2, room: \"P.301\", sessionPublicId: session \"Ca sáng 1\"}",
            exception = "Chỉ được xếp ca bảo vệ cho sinh viên đã đạt phản biện (Đủ điều kiện bảo vệ hoặc Đã xếp ca)")
    void UTC011_scheduleSlot_notEligible_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE))
                .given(defenseScheduleService).scheduleDefenseSlot(eq(ASSIGNMENT_ID), any(ScheduleDefenseSlotRequest.class));

        expectError(send(put(SLOT_URL),
                        "{\"slotOrder\": 2, \"room\": \"P.301\", \"sessionPublicId\": \"" + SESSION_ID + "\"}"),
                ErrorCode.DEFENSE_SLOT_NOT_ELIGIBLE);

        ScheduleDefenseSlotRequest request = capturedSlot();
        assertThat(request.getSlotOrder()).isEqualTo(2);
        assertThat(request.getRoom()).isEqualTo(ROOM);
        assertThat(request.getSessionPublicId()).isEqualTo(SESSION_ID);
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Session \"Ca sáng 1\" belongs to another council, not council HD01 of Nguyễn Văn An",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: 2, room: \"P.301\", sessionPublicId: session \"Ca sáng 1\"}",
            exception = "Ca bảo vệ không thuộc Hội đồng của sinh viên")
    void UTC012_scheduleSlot_sessionOfOtherCouncil_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SESSION_NOT_IN_COUNCIL))
                .given(defenseScheduleService).scheduleDefenseSlot(eq(ASSIGNMENT_ID), any(ScheduleDefenseSlotRequest.class));

        expectError(send(put(SLOT_URL),
                        "{\"slotOrder\": 2, \"room\": \"P.301\", \"sessionPublicId\": \"" + SESSION_ID + "\"}"),
                ErrorCode.DEFENSE_SESSION_NOT_IN_COUNCIL);

        ScheduleDefenseSlotRequest request = capturedSlot();
        assertThat(request.getSlotOrder()).isEqualTo(2);
        assertThat(request.getRoom()).isEqualTo(ROOM);
        assertThat(request.getSessionPublicId()).isEqualTo(SESSION_ID);
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Council HD01 of Nguyễn Văn An has not been published",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = {slotOrder: 2, room: \"P.301\", sessionPublicId: session \"Ca sáng 1\"}",
            exception = "Hội đồng chưa được công bố")
    void UTC013_scheduleSlot_councilNotPublished_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED))
                .given(defenseScheduleService).scheduleDefenseSlot(eq(ASSIGNMENT_ID), any(ScheduleDefenseSlotRequest.class));

        expectError(send(put(SLOT_URL),
                        "{\"slotOrder\": 2, \"room\": \"P.301\", \"sessionPublicId\": \"" + SESSION_ID + "\"}"),
                ErrorCode.COUNCIL_NOT_PUBLISHED);

        ScheduleDefenseSlotRequest request = capturedSlot();
        assertThat(request.getSlotOrder()).isEqualTo(2);
        assertThat(request.getRoom()).isEqualTo(ROOM);
        assertThat(request.getSessionPublicId()).isEqualTo(SESSION_ID);
    }

    // scheduleDefenseSlot(UUID defenseAssignmentPublicId, ScheduleDefenseSlotRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "scheduleDefenseSlot", type = Type.ABNORMAL,
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An\n" +
                    "request = no body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC014_scheduleSlot_noBody_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(put(SLOT_URL).contentType(MediaType.APPLICATION_JSON)), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseScheduleService);
    }

    // ===== unscheduleDefenseSlot =====

    // unscheduleDefenseSlot(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC015", method = "unscheduleDefenseSlot", type = Type.NORMAL,
            precondition = "Nguyễn Văn An has been scheduled into session \"Ca sáng 1\" and has no council score yet",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            returns = "HTTP 200, code 1000, message \"Gỡ ca bảo vệ thành công\"")
    void UTC015_unscheduleSlot_scheduled_returnSuccess() throws Exception {
        expectSuccess(mockMvc.perform(delete(SLOT_URL)), MSG_UNSCHEDULE);

        verify(defenseScheduleService).unscheduleDefenseSlot(eq(ASSIGNMENT_ID));
    }

    // unscheduleDefenseSlot(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC016", method = "unscheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "Nguyễn Văn An has not been scheduled into any session",
            input = "defenseAssignmentPublicId = assignment of Nguyễn Văn An",
            exception = "Sinh viên chưa được xếp ca bảo vệ")
    void UTC016_unscheduleSlot_notScheduled_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SLOT_NOT_SCHEDULED)).given(defenseScheduleService).unscheduleDefenseSlot(ASSIGNMENT_ID);

        expectError(mockMvc.perform(delete(SLOT_URL)), ErrorCode.DEFENSE_SLOT_NOT_SCHEDULED);

        verify(defenseScheduleService).unscheduleDefenseSlot(eq(ASSIGNMENT_ID));
    }

    // unscheduleDefenseSlot(UUID defenseAssignmentPublicId)
    @Test
    @UnitTestCase(id = "UTC017", method = "unscheduleDefenseSlot", type = Type.ABNORMAL,
            precondition = "No student assignment in the system has the requested identifier",
            input = "defenseAssignmentPublicId = non-existent assignment identifier",
            exception = "Không tìm thấy phân công sinh viên trong Hội đồng")
    void UTC017_unscheduleSlot_assignmentNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND)).given(defenseScheduleService).unscheduleDefenseSlot(ASSIGNMENT_ID);

        expectError(mockMvc.perform(delete(SLOT_URL)), ErrorCode.DEFENSE_ASSIGNMENT_NOT_FOUND);

        verify(defenseScheduleService).unscheduleDefenseSlot(eq(ASSIGNMENT_ID));
    }

    // ===== createDefenseSession =====

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "createDefenseSession", type = Type.NORMAL,
            precondition = "Council HD01 is published and has no session named \"Ca sáng 1\"",
            input = "councilPublicId = council HD01\n" +
                    "request = {name: \"Ca sáng 1\", sessionDate: 2026-12-20, startTime: 07:30, endTime: 11:30}",
            returns = "HTTP 200, code 1000, message \"Tạo ca bảo vệ thành công\"")
    void UTC018_createSession_validRequest_returnSuccess() throws Exception {
        expectSuccess(send(post(SESSION_URL), SESSION_JSON), MSG_CREATE);

        assertValidSession(capturedSession());
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "createDefenseSession", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {name: \"   \", sessionDate: 2026-12-20, startTime: 07:30, endTime: 11:30}",
            exception = "Tên ca bảo vệ không được để trống")
    void UTC019_createSession_nameBlank_returnValidationError() throws Exception {
        expectError(send(post(SESSION_URL), sessionJson("   ")), ErrorCode.DEFENSE_SESSION_NAME_EMPTY);

        verifyNoInteractions(defenseScheduleService);
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "createDefenseSession", type = Type.BOUNDARY,
            precondition = "Council HD01 is published",
            input = "councilPublicId = council HD01\n" +
                    "request = {name: 100 characters, sessionDate: 2026-12-20, startTime: 07:30, endTime: 11:30}",
            returns = "HTTP 200, code 1000, message \"Tạo ca bảo vệ thành công\"")
    void UTC020_createSession_name100_returnSuccess() throws Exception {
        expectSuccess(send(post(SESSION_URL), sessionJson("C".repeat(100))), MSG_CREATE);

        DefenseSessionRequest session = capturedSession();
        assertThat(session.getName()).hasSize(100);
        assertThat(session.getSessionDate()).isEqualTo(SESSION_DATE);
        assertThat(session.getStartTime()).isEqualTo(START);
        assertThat(session.getEndTime()).isEqualTo(END);
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "createDefenseSession", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {name: 101 characters, sessionDate: 2026-12-20, startTime: 07:30, endTime: 11:30}",
            exception = "Tên ca bảo vệ tối đa 100 ký tự")
    void UTC021_createSession_name101_returnValidationError() throws Exception {
        expectError(send(post(SESSION_URL), sessionJson("C".repeat(101))), ErrorCode.DEFENSE_SESSION_NAME_TOO_LONG);

        verifyNoInteractions(defenseScheduleService);
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "createDefenseSession", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {name: \"Ca sáng 1\", sessionDate: null, startTime: 07:30, endTime: 11:30}",
            exception = "Ngày diễn ra ca bảo vệ không được để trống")
    void UTC022_createSession_dateNull_returnValidationError() throws Exception {
        expectError(send(post(SESSION_URL), "{\"name\": \"Ca sáng 1\", \"startTime\": \"07:30\", \"endTime\": \"11:30\"}"),
                ErrorCode.DEFENSE_SESSION_DATE_NULL);

        verifyNoInteractions(defenseScheduleService);
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "createDefenseSession", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {name: \"Ca sáng 1\", sessionDate: 2026-12-20, startTime: \"25:00\", endTime: 11:30}",
            exception = "Yêu cầu không hợp lệ")
    void UTC023_createSession_invalidTime_returnInvalidRequest() throws Exception {
        expectError(send(post(SESSION_URL),
                        "{\"name\": \"Ca sáng 1\", \"sessionDate\": \"2026-12-20\", \"startTime\": \"25:00\", \"endTime\": \"11:30\"}"),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(defenseScheduleService);
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 is published",
            input = "councilPublicId = council HD01\n" +
                    "request = {name: \"Ca sáng 1\", sessionDate: 2026-12-20, startTime: 11:30, endTime: 07:30}",
            exception = "Giờ bắt đầu ca bảo vệ phải trước giờ kết thúc")
    void UTC024_createSession_endBeforeStart_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SESSION_TIME_INVALID))
                .given(defenseScheduleService).createDefenseSession(eq(COUNCIL_ID), any(DefenseSessionRequest.class));

        expectError(send(post(SESSION_URL),
                        "{\"name\": \"Ca sáng 1\", \"sessionDate\": \"2026-12-20\", \"startTime\": \"11:30\", \"endTime\": \"07:30\"}"),
                ErrorCode.DEFENSE_SESSION_TIME_INVALID);

        DefenseSessionRequest session = capturedSession();
        assertThat(session.getName()).isEqualTo(SESSION_NAME);
        assertThat(session.getSessionDate()).isEqualTo(SESSION_DATE);
        assertThat(session.getStartTime()).isEqualTo(END);
        assertThat(session.getEndTime()).isEqualTo(START);
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 already has a session named \"Ca sáng 1\"",
            input = "councilPublicId = council HD01\n" +
                    "request = {name: \"Ca sáng 1\", sessionDate: 2026-12-20, startTime: 07:30, endTime: 11:30}",
            exception = "Tên ca bảo vệ đã tồn tại trong Hội đồng")
    void UTC025_createSession_nameDuplicate_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SESSION_NAME_DUPLICATE))
                .given(defenseScheduleService).createDefenseSession(eq(COUNCIL_ID), any(DefenseSessionRequest.class));

        expectError(send(post(SESSION_URL), SESSION_JSON), ErrorCode.DEFENSE_SESSION_NAME_DUPLICATE);

        assertValidSession(capturedSession());
    }

    // createDefenseSession(UUID councilPublicId, DefenseSessionRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "createDefenseSession", type = Type.ABNORMAL,
            precondition = "Council HD01 has not been published",
            input = "councilPublicId = council HD01\n" +
                    "request = {name: \"Ca sáng 1\", sessionDate: 2026-12-20, startTime: 07:30, endTime: 11:30}",
            exception = "Hội đồng chưa được công bố")
    void UTC026_createSession_councilNotPublished_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.COUNCIL_NOT_PUBLISHED))
                .given(defenseScheduleService).createDefenseSession(eq(COUNCIL_ID), any(DefenseSessionRequest.class));

        expectError(send(post(SESSION_URL), SESSION_JSON), ErrorCode.COUNCIL_NOT_PUBLISHED);

        assertValidSession(capturedSession());
    }

    // ===== createDefenseSessionsWithStudents =====

    // createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "createDefenseSessionsWithStudents", type = Type.NORMAL,
            precondition = "Council HD01 is published and has 3 students eligible for defense",
            input = "councilPublicId = council HD01\n" +
                    "request = {sessions: [{session: \"Ca sáng 1\", defenseAssignmentPublicIds: [2 students]}, {session: \"Ca sáng 2\", defenseAssignmentPublicIds: [1 student]}]}",
            returns = "HTTP 200, code 1000, message \"Đã tạo 2 ca bảo vệ và xếp 3 sinh viên\"")
    void UTC027_autoCreate_twoSessions_returnSummaryMessage() throws Exception {
        given(defenseScheduleService.createDefenseSessionsWithStudents(eq(COUNCIL_ID), any(DefenseSessionAutoRequest.class)))
                .willReturn(3);

        String body = "{\"sessions\": ["
                + "{\"session\": " + SESSION_JSON + ", \"defenseAssignmentPublicIds\": [\"" + ASSIGNMENT_ID + "\", \"" + ASSIGNMENT_ID_2 + "\"]},"
                + "{\"session\": " + sessionJson("Ca sáng 2") + ", \"defenseAssignmentPublicIds\": [\"" + ASSIGNMENT_ID_3 + "\"]}"
                + "]}";
        expectSuccess(send(post(AUTO_URL), body), "Đã tạo 2 ca bảo vệ và xếp 3 sinh viên");

        DefenseSessionAutoRequest request = capturedAuto();
        assertThat(request.getSessions()).hasSize(2);
        assertValidSession(request.getSessions().get(0).getSession());
        assertThat(request.getSessions().get(0).getDefenseAssignmentPublicIds()).containsExactly(ASSIGNMENT_ID, ASSIGNMENT_ID_2);
        assertThat(request.getSessions().get(1).getSession().getName()).isEqualTo("Ca sáng 2");
        assertThat(request.getSessions().get(1).getDefenseAssignmentPublicIds()).containsExactly(ASSIGNMENT_ID_3);
    }

    // createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "createDefenseSessionsWithStudents", type = Type.BOUNDARY,
            precondition = "Council HD01 is published",
            input = "councilPublicId = council HD01\n" +
                    "request = {sessions: [{session: \"Ca sáng 1\", defenseAssignmentPublicIds: []}]}",
            returns = "HTTP 200, code 1000, message \"Đã tạo 1 ca bảo vệ và xếp 0 sinh viên\"")
    void UTC028_autoCreate_sessionWithoutStudents_returnSummaryMessage() throws Exception {
        given(defenseScheduleService.createDefenseSessionsWithStudents(eq(COUNCIL_ID), any(DefenseSessionAutoRequest.class)))
                .willReturn(0);

        expectSuccess(send(post(AUTO_URL),
                        "{\"sessions\": [{\"session\": " + SESSION_JSON + ", \"defenseAssignmentPublicIds\": []}]}"),
                "Đã tạo 1 ca bảo vệ và xếp 0 sinh viên");

        DefenseSessionAutoRequest request = capturedAuto();
        assertThat(request.getSessions()).hasSize(1);
        assertValidSession(request.getSessions().get(0).getSession());
        assertThat(request.getSessions().get(0).getDefenseAssignmentPublicIds()).isEmpty();
    }

    // createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {sessions: []}",
            exception = "Danh sách ca bảo vệ không hợp lệ")
    void UTC029_autoCreate_emptySessions_returnValidationError() throws Exception {
        expectError(send(post(AUTO_URL), "{\"sessions\": []}"), ErrorCode.DEFENSE_SESSION_LIST_EMPTY);

        verifyNoInteractions(defenseScheduleService);
    }

    // createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {sessions: [{session: \"Ca sáng 1\", defenseAssignmentPublicIds: null}]}",
            exception = "Danh sách ca bảo vệ không hợp lệ")
    void UTC030_autoCreate_studentListMissing_returnValidationError() throws Exception {
        expectError(send(post(AUTO_URL), "{\"sessions\": [{\"session\": " + SESSION_JSON + "}]}"),
                ErrorCode.DEFENSE_SESSION_LIST_EMPTY);

        verifyNoInteractions(defenseScheduleService);
    }

    // createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest request)
    @Test
    @UnitTestCase(id = "UTC031", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "request = {sessions: [{session: {name: \"\", sessionDate: 2026-12-20, startTime: 07:30, endTime: 11:30}, defenseAssignmentPublicIds: [Nguyễn Văn An]}]}",
            exception = "Tên ca bảo vệ không được để trống")
    void UTC031_autoCreate_nestedNameBlank_returnValidationError() throws Exception {
        expectError(send(post(AUTO_URL),
                        "{\"sessions\": [{\"session\": " + sessionJson("") + ", \"defenseAssignmentPublicIds\": [\"" + ASSIGNMENT_ID + "\"]}]}"),
                ErrorCode.DEFENSE_SESSION_NAME_EMPTY);

        verifyNoInteractions(defenseScheduleService);
    }

    // createDefenseSessionsWithStudents(UUID councilPublicId, DefenseSessionAutoRequest request)
    @Test
    @UnitTestCase(id = "UTC032", method = "createDefenseSessionsWithStudents", type = Type.ABNORMAL,
            precondition = "Council HD01 is published but has no default location",
            input = "councilPublicId = council HD01\n" +
                    "request = {sessions: [{session: \"Ca sáng 1\", defenseAssignmentPublicIds: [Nguyễn Văn An]}]}",
            exception = "Chưa nhập phòng bảo vệ và Hội đồng chưa có địa điểm mặc định")
    void UTC032_autoCreate_noDefaultRoom_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_ROOM_REQUIRED))
                .given(defenseScheduleService).createDefenseSessionsWithStudents(eq(COUNCIL_ID), any(DefenseSessionAutoRequest.class));

        expectError(send(post(AUTO_URL),
                        "{\"sessions\": [{\"session\": " + SESSION_JSON + ", \"defenseAssignmentPublicIds\": [\"" + ASSIGNMENT_ID + "\"]}]}"),
                ErrorCode.DEFENSE_ROOM_REQUIRED);

        DefenseSessionAutoRequest request = capturedAuto();
        assertThat(request.getSessions()).hasSize(1);
        assertValidSession(request.getSessions().get(0).getSession());
        assertThat(request.getSessions().get(0).getDefenseAssignmentPublicIds()).containsExactly(ASSIGNMENT_ID);
    }

    // ===== updateDefenseSession =====

    // updateDefenseSession(UUID councilPublicId, UUID sessionPublicId, DefenseSessionUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC033", method = "updateDefenseSession", type = Type.NORMAL,
            precondition = "Session \"Ca sáng 1\" of published council HD01 is on 2026-12-19 and has no council score yet",
            input = "councilPublicId = council HD01\n" +
                    "sessionPublicId = session \"Ca sáng 1\"\n" +
                    "request = {session: {\"Ca sáng 1\", 2026-12-20, 07:30-11:30}, original: {\"Ca sáng 1\", 2026-12-19, 07:30-11:30}}",
            returns = "HTTP 200, code 1000, message \"Cập nhật ca bảo vệ thành công\"")
    void UTC033_updateSession_validRequest_returnSuccess() throws Exception {
        expectSuccess(send(put(UPDATE_URL), "{\"session\": " + SESSION_JSON + ", \"original\": " + ORIGINAL_JSON + "}"),
                MSG_UPDATE);

        DefenseSessionUpdateRequest request = capturedUpdate();
        assertValidSession(request.getSession());
        assertThat(request.getOriginal().getSessionDate()).isEqualTo(LocalDate.of(2026, 12, 19));
    }

    // updateDefenseSession(UUID councilPublicId, UUID sessionPublicId, DefenseSessionUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC034", method = "updateDefenseSession", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "sessionPublicId = session \"Ca sáng 1\"\n" +
                    "request = {session: {\"Ca sáng 1\", 2026-12-20, 07:30-11:30}, original: null}",
            exception = "Dữ liệu sửa ca bảo vệ không hợp lệ")
    void UTC034_updateSession_originalMissing_returnValidationError() throws Exception {
        expectError(send(put(UPDATE_URL), "{\"session\": " + SESSION_JSON + "}"), ErrorCode.DEFENSE_SESSION_UPDATE_INVALID);

        verifyNoInteractions(defenseScheduleService);
    }

    // updateDefenseSession(UUID councilPublicId, UUID sessionPublicId, DefenseSessionUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC035", method = "updateDefenseSession", type = Type.ABNORMAL,
            input = "councilPublicId = council HD01\n" +
                    "sessionPublicId = session \"Ca sáng 1\"\n" +
                    "request = {session: {\"Ca sáng 1\", 2026-12-20, startTime 07:30, endTime null}, original: {\"Ca sáng 1\", 2026-12-19, 07:30-11:30}}",
            exception = "Giờ kết thúc ca bảo vệ không được để trống")
    void UTC035_updateSession_endTimeNull_returnValidationError() throws Exception {
        String session = "{\"name\": \"Ca sáng 1\", \"sessionDate\": \"2026-12-20\", \"startTime\": \"07:30\"}";
        expectError(send(put(UPDATE_URL), "{\"session\": " + session + ", \"original\": " + ORIGINAL_JSON + "}"),
                ErrorCode.DEFENSE_SESSION_END_NULL);

        verifyNoInteractions(defenseScheduleService);
    }

    // updateDefenseSession(UUID councilPublicId, UUID sessionPublicId, DefenseSessionUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC036", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "Another member has just changed session \"Ca sáng 1\" so it no longer matches the original values",
            input = "councilPublicId = council HD01\n" +
                    "sessionPublicId = session \"Ca sáng 1\"\n" +
                    "request = {session: {\"Ca sáng 1\", 2026-12-20, 07:30-11:30}, original: {\"Ca sáng 1\", 2026-12-19, 07:30-11:30}}",
            exception = "Ca này vừa được người khác sửa. Vui lòng đóng hộp và mở lại để xem thông tin mới nhất")
    void UTC036_updateSession_changedByOther_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SESSION_CHANGED))
                .given(defenseScheduleService).updateDefenseSession(eq(COUNCIL_ID), eq(SESSION_ID), any(DefenseSessionUpdateRequest.class));

        expectError(send(put(UPDATE_URL), "{\"session\": " + SESSION_JSON + ", \"original\": " + ORIGINAL_JSON + "}"),
                ErrorCode.DEFENSE_SESSION_CHANGED);

        DefenseSessionUpdateRequest request = capturedUpdate();
        assertValidSession(request.getSession());
        assertThat(request.getOriginal().getSessionDate()).isEqualTo(LocalDate.of(2026, 12, 19));
    }

    // updateDefenseSession(UUID councilPublicId, UUID sessionPublicId, DefenseSessionUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC037", method = "updateDefenseSession", type = Type.ABNORMAL,
            precondition = "A student in session \"Ca sáng 1\" has already been scored by the council",
            input = "councilPublicId = council HD01\n" +
                    "sessionPublicId = session \"Ca sáng 1\"\n" +
                    "request = {session: {\"Ca sáng 1\", 2026-12-20, 07:30-11:30}, original: {\"Ca sáng 1\", 2026-12-19, 07:30-11:30}}",
            exception = "Không thể đổi ngày giờ ca bảo vệ đã có sinh viên được Hội đồng chấm điểm hoặc đã hoàn tất bảo vệ")
    void UTC037_updateSession_alreadyScored_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SESSION_CANNOT_EDIT))
                .given(defenseScheduleService).updateDefenseSession(eq(COUNCIL_ID), eq(SESSION_ID), any(DefenseSessionUpdateRequest.class));

        expectError(send(put(UPDATE_URL), "{\"session\": " + SESSION_JSON + ", \"original\": " + ORIGINAL_JSON + "}"),
                ErrorCode.DEFENSE_SESSION_CANNOT_EDIT);

        DefenseSessionUpdateRequest request = capturedUpdate();
        assertValidSession(request.getSession());
        assertThat(request.getOriginal().getSessionDate()).isEqualTo(LocalDate.of(2026, 12, 19));
    }

    // ===== deleteDefenseSession =====

    // deleteDefenseSession(UUID sessionPublicId)
    @Test
    @UnitTestCase(id = "UTC038", method = "deleteDefenseSession", type = Type.NORMAL,
            precondition = "Session \"Ca sáng 1\" has no student scored by the council",
            input = "sessionPublicId = session \"Ca sáng 1\"",
            returns = "HTTP 200, code 1000, message \"Xóa ca bảo vệ thành công\"")
    void UTC038_deleteSession_notScored_returnSuccess() throws Exception {
        expectSuccess(mockMvc.perform(delete(DELETE_URL)), MSG_DELETE);

        verify(defenseScheduleService).deleteDefenseSession(eq(SESSION_ID));
    }

    // deleteDefenseSession(UUID sessionPublicId)
    @Test
    @UnitTestCase(id = "UTC039", method = "deleteDefenseSession", type = Type.ABNORMAL,
            precondition = "No session in the system has the requested identifier",
            input = "sessionPublicId = non-existent session identifier",
            exception = "Không tìm thấy ca bảo vệ")
    void UTC039_deleteSession_notFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SESSION_NOT_FOUND)).given(defenseScheduleService).deleteDefenseSession(SESSION_ID);

        expectError(mockMvc.perform(delete(DELETE_URL)), ErrorCode.DEFENSE_SESSION_NOT_FOUND);

        verify(defenseScheduleService).deleteDefenseSession(eq(SESSION_ID));
    }

    // deleteDefenseSession(UUID sessionPublicId)
    @Test
    @UnitTestCase(id = "UTC040", method = "deleteDefenseSession", type = Type.ABNORMAL,
            precondition = "A student in session \"Ca sáng 1\" has already been scored by the council",
            input = "sessionPublicId = session \"Ca sáng 1\"",
            exception = "Không thể xóa ca bảo vệ đã có sinh viên được Hội đồng chấm điểm hoặc đã hoàn tất bảo vệ")
    void UTC040_deleteSession_alreadyScored_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.DEFENSE_SESSION_CANNOT_DELETE)).given(defenseScheduleService).deleteDefenseSession(SESSION_ID);

        expectError(mockMvc.perform(delete(DELETE_URL)), ErrorCode.DEFENSE_SESSION_CANNOT_DELETE);

        verify(defenseScheduleService).deleteDefenseSession(eq(SESSION_ID));
    }
}
