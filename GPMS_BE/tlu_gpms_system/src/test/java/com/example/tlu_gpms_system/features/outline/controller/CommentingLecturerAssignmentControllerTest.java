package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.outline.dto.request.AutoAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.ManualAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentAssignmentResponseDTO;
import com.example.tlu_gpms_system.features.outline.service.CommentingAssignmentService;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class CommentingLecturerAssignmentControllerTest {

    private static final String ASSIGN_BASE = "/api/v1/assignments/commenting-lecturers";
    private static final String OUTLINE_BASE = "/api/v1/outlines/commenting-lecturers";

    private static final String SEMESTER_ID = "12";
    private static final String LECTURER_NAME = "Trần Quốc Bảo";
    private static final String STUDENT_NAME = "Nguyễn Văn An";
    private static final String TOPIC_TITLE = "Hệ thống quản lý đồ án tốt nghiệp";

    // Giảng viên nhận xét và đề tài dùng định danh UUID (UTC017)
    private static final UUID LECTURER_PUBLIC_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-111111111111");
    private static final UUID TOPIC_PUBLIC_ID = UUID.fromString("0190a1b2-c3d4-7e5f-8a9b-222222222222");

    private static final String MSG_LECTURERS = "Lấy danh sách giảng viên nhận xét thành công";
    private static final String MSG_UNASSIGNED = "Lấy danh sách sinh viên chưa phân công GV nhận xét thành công";
    private static final String MSG_ALL_STUDENTS = "Lấy danh sách sinh viên phân công thành công";
    private static final String MSG_MANUAL = "Phân công giảng viên nhận xét thành công";
    private static final String MSG_PREVIEW = "Tạo bản xem trước phân công chia đều thành công";
    private static final String MSG_DISTRIBUTE = "Phân công nhanh (chia đều) thành công";

    private static final String MANUAL_BODY = "{\"commentingLecturerId\": 15, \"studentOrTopicIds\": [101, 102]}";

    @Mock
    CommentingAssignmentService commentingAssignmentService;

    @InjectMocks
    CommentingLecturerAssignmentController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalException())
                .build();
    }

    // ===== Helper =====

    private CommentingLecturerResponseDTO lecturer() {
        return CommentingLecturerResponseDTO.builder()
                .id(15L).code("GV015").fullName(LECTURER_NAME).currentCommentingCount(3L).build();
    }

    private StudentAssignmentResponseDTO student(String commentingLecturerName) {
        return StudentAssignmentResponseDTO.builder()
                .studentId(101L).studentCode("2151060001").studentName(STUDENT_NAME)
                .topicId(501L).topicTitle(TOPIC_TITLE)
                .commentingLecturerName(commentingLecturerName).build();
    }

    private void expectError(ResultActions actions, ErrorCode errorCode) throws Exception {
        actions.andExpect(status().is(errorCode.getHttpStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.getCode()))
                .andExpect(jsonPath("$.message").value(errorCode.getMessage()));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ManualAssignCommentingLecturerRequest capturedManual() {
        ArgumentCaptor<ManualAssignCommentingLecturerRequest> captor =
                ArgumentCaptor.forClass(ManualAssignCommentingLecturerRequest.class);
        verify(commentingAssignmentService).assignCommentingLecturerManual(captor.capture());
        return captor.getValue();
    }

    private AutoAssignCommentingLecturerRequest capturedAuto() {
        ArgumentCaptor<AutoAssignCommentingLecturerRequest> captor =
                ArgumentCaptor.forClass(AutoAssignCommentingLecturerRequest.class);
        verify(commentingAssignmentService).distributeCommentingLecturersEqually(captor.capture());
        return captor.getValue();
    }

    // ===== getCommentingLecturers =====

    // getCommentingLecturers(String semesterId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getCommentingLecturers", type = Type.NORMAL,
            precondition = "Semester 12 has lecturer Trần Quốc Bảo reviewing 3 students",
            input = "semesterId = \"12\"",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách giảng viên nhận xét thành công\", returns 1 lecturer \"Trần Quốc Bảo\" with 3 students")
    void UTC001_getCommentingLecturers_hasLecturer_returnList() throws Exception {
        given(commentingAssignmentService.getCommentingLecturersWithWorkload(SEMESTER_ID)).willReturn(List.of(lecturer()));

        mockMvc.perform(get(ASSIGN_BASE).param("semesterId", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_LECTURERS))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].fullName").value(LECTURER_NAME))
                .andExpect(jsonPath("$.data[0].currentCommentingCount").value(3));

        verify(commentingAssignmentService).getCommentingLecturersWithWorkload(eq(SEMESTER_ID));
    }

    // getCommentingLecturers(String semesterId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getCommentingLecturers", type = Type.BOUNDARY,
            precondition = "The current semester has no eligible lecturer",
            input = "semesterId = \"current\"",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC002_getCommentingLecturers_noLecturer_returnEmptyList() throws Exception {
        given(commentingAssignmentService.getCommentingLecturersWithWorkload("current")).willReturn(List.of());

        mockMvc.perform(get(OUTLINE_BASE).param("semesterId", "current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(commentingAssignmentService).getCommentingLecturersWithWorkload(eq("current"));
    }

    // getCommentingLecturers(String semesterId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getCommentingLecturers", type = Type.ABNORMAL,
            input = "semesterId = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC003_getCommentingLecturers_semesterMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(ASSIGN_BASE)), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(commentingAssignmentService);
    }

    // getCommentingLecturers(String semesterId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getCommentingLecturers", type = Type.ABNORMAL,
            precondition = "No semester in the system has number 999",
            input = "semesterId = \"999\"",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC004_getCommentingLecturers_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND))
                .given(commentingAssignmentService).getCommentingLecturersWithWorkload("999");

        expectError(mockMvc.perform(get(ASSIGN_BASE).param("semesterId", "999")), ErrorCode.SEMESTER_NOT_FOUND);

        verify(commentingAssignmentService).getCommentingLecturersWithWorkload(eq("999"));
    }

    // ===== getUnassignedStudents =====

    // getUnassignedStudents(String semesterId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getUnassignedStudents", type = Type.NORMAL,
            precondition = "In semester 12, student Nguyễn Văn An has no commenting lecturer yet",
            input = "semesterId = \"12\"",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách sinh viên chưa phân công GV nhận xét thành công\", returns 1 student \"Nguyễn Văn An\"")
    void UTC005_getUnassignedStudents_hasStudent_returnList() throws Exception {
        given(commentingAssignmentService.getUnassignedStudents(SEMESTER_ID)).willReturn(List.of(student(null)));

        mockMvc.perform(get(ASSIGN_BASE + "/unassigned-students").param("semesterId", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_UNASSIGNED))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].studentName").value(STUDENT_NAME));

        verify(commentingAssignmentService).getUnassignedStudents(eq(SEMESTER_ID));
    }

    // getUnassignedStudents(String semesterId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getUnassignedStudents", type = Type.BOUNDARY,
            precondition = "Every student in semester 12 already has a commenting lecturer",
            input = "semesterId = \"12\"",
            returns = "HTTP 200, code 1000, returns an empty list")
    void UTC006_getUnassignedStudents_allAssigned_returnEmptyList() throws Exception {
        given(commentingAssignmentService.getUnassignedStudents(SEMESTER_ID)).willReturn(List.of());

        mockMvc.perform(get(OUTLINE_BASE + "/unassigned-students").param("semesterId", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(commentingAssignmentService).getUnassignedStudents(eq(SEMESTER_ID));
    }

    // getUnassignedStudents(String semesterId)
    @Test
    @UnitTestCase(id = "UTC007", method = "getUnassignedStudents", type = Type.ABNORMAL,
            input = "semesterId = not sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC007_getUnassignedStudents_semesterMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(ASSIGN_BASE + "/unassigned-students")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(commentingAssignmentService);
    }

    // getUnassignedStudents(String semesterId)
    @Test
    @UnitTestCase(id = "UTC008", method = "getUnassignedStudents", type = Type.ABNORMAL,
            precondition = "No semester is currently in progress",
            input = "semesterId = \"current\"",
            exception = "Hiện chưa có học kỳ nào đang diễn ra, không thể thêm sinh viên")
    void UTC008_getUnassignedStudents_noCurrentSemester_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.CURRENT_SEMESTER_NOT_FOUND))
                .given(commentingAssignmentService).getUnassignedStudents("current");

        expectError(mockMvc.perform(get(ASSIGN_BASE + "/unassigned-students").param("semesterId", "current")),
                ErrorCode.CURRENT_SEMESTER_NOT_FOUND);

        verify(commentingAssignmentService).getUnassignedStudents(eq("current"));
    }

    // ===== getAllStudents =====

    // getAllStudents(String semesterId, String status)
    @Test
    @UnitTestCase(id = "UTC009", method = "getAllStudents", type = Type.NORMAL,
            precondition = "In semester 12, student Nguyễn Văn An is reviewed by lecturer Trần Quốc Bảo",
            input = "semesterId = \"12\"\n" +
                    "status = \"ASSIGNED\"",
            returns = "HTTP 200, code 1000, message \"Lấy danh sách sinh viên phân công thành công\", returns 1 assigned student")
    void UTC009_getAllStudents_statusAssigned_returnList() throws Exception {
        given(commentingAssignmentService.getAllStudents(SEMESTER_ID, "ASSIGNED"))
                .willReturn(List.of(student(LECTURER_NAME)));

        mockMvc.perform(get(ASSIGN_BASE + "/students")
                        .param("semesterId", SEMESTER_ID)
                        .param("status", "ASSIGNED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_ALL_STUDENTS))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].commentingLecturerName").value(LECTURER_NAME));

        verify(commentingAssignmentService).getAllStudents(eq(SEMESTER_ID), eq("ASSIGNED"));
    }

    // getAllStudents(String semesterId, String status)
    @Test
    @UnitTestCase(id = "UTC010", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "Semester 12 has student Nguyễn Văn An",
            input = "semesterId = \"12\"\n" +
                    "status = not sent",
            returns = "HTTP 200, code 1000, all students are listed (status defaults to ALL)")
    void UTC010_getAllStudents_statusMissing_useAll() throws Exception {
        given(commentingAssignmentService.getAllStudents(SEMESTER_ID, "ALL")).willReturn(List.of(student(null)));

        mockMvc.perform(get(OUTLINE_BASE + "/students").param("semesterId", SEMESTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1));

        verify(commentingAssignmentService).getAllStudents(eq(SEMESTER_ID), eq("ALL"));
    }

    // getAllStudents(String semesterId, String status)
    @Test
    @UnitTestCase(id = "UTC011", method = "getAllStudents", type = Type.BOUNDARY,
            precondition = "Semester 12 has student Nguyễn Văn An",
            input = "semesterId = \"12\"\n" +
                    "status = \"xyz\"",
            returns = "HTTP 200, code 1000, the unknown status is passed to the service unchanged and all students are listed")
    void UTC011_getAllStudents_unknownStatus_passThrough() throws Exception {
        given(commentingAssignmentService.getAllStudents(SEMESTER_ID, "xyz")).willReturn(List.of(student(null)));

        mockMvc.perform(get(ASSIGN_BASE + "/students")
                        .param("semesterId", SEMESTER_ID)
                        .param("status", "xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1));

        verify(commentingAssignmentService).getAllStudents(eq(SEMESTER_ID), eq("xyz"));
    }

    // getAllStudents(String semesterId, String status)
    @Test
    @UnitTestCase(id = "UTC012", method = "getAllStudents", type = Type.ABNORMAL,
            input = "semesterId = not sent\n" +
                    "status = \"ALL\"",
            exception = "Yêu cầu không hợp lệ")
    void UTC012_getAllStudents_semesterMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(get(ASSIGN_BASE + "/students").param("status", "ALL")), ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(commentingAssignmentService);
    }

    // ===== assignCommentingLecturerManual =====

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "assignCommentingLecturerManual", type = Type.NORMAL,
            precondition = "Lecturer number 15 does not supervise topics 101 and 102, which are confirmed and in progress",
            input = "request = {commentingLecturerId: 15, studentOrTopicIds: [101, 102]}",
            returns = "HTTP 200, code 1000, message \"Phân công giảng viên nhận xét thành công\"")
    void UTC013_assignManual_validRequest_returnSuccess() throws Exception {
        postJson(ASSIGN_BASE + "/manual", MANUAL_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_MANUAL));

        ManualAssignCommentingLecturerRequest request = capturedManual();
        assertThat(request.getCommentingLecturerId()).isEqualTo(15L);
        assertThat(request.getStudentOrTopicIds()).containsExactly(101L, 102L);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "assignCommentingLecturerManual", type = Type.BOUNDARY,
            precondition = "Lecturer number 15 does not supervise topic 101, which is confirmed and in progress",
            input = "request = {commentingLecturerId: 15, studentOrTopicIds: [101]}",
            returns = "HTTP 200, code 1000, message \"Phân công giảng viên nhận xét thành công\" for a single topic")
    void UTC014_assignManual_singleTopic_returnSuccess() throws Exception {
        postJson(OUTLINE_BASE + "/manual", "{\"commentingLecturerId\": 15, \"studentOrTopicIds\": [101]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_MANUAL));

        ManualAssignCommentingLecturerRequest request = capturedManual();
        assertThat(request.getCommentingLecturerId()).isEqualTo(15L);
        assertThat(request.getStudentOrTopicIds()).containsExactly(101L);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            input = "request = {commentingLecturerId: null, studentOrTopicIds: [101, 102]}",
            exception = "Mã giảng viên nhận xét không được để trống")
    void UTC015_assignManual_lecturerMissing_returnValidationError() throws Exception {
        expectError(postJson(ASSIGN_BASE + "/manual", "{\"studentOrTopicIds\": [101, 102]}"),
                ErrorCode.COMMENTING_LECTURER_ID_REQUIRED);

        verifyNoInteractions(commentingAssignmentService);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            input = "request = {commentingLecturerId: 15, studentOrTopicIds: []}",
            exception = "Danh sách sinh viên hoặc đề tài không được để trống")
    void UTC016_assignManual_emptyList_returnValidationError() throws Exception {
        expectError(postJson(ASSIGN_BASE + "/manual", "{\"commentingLecturerId\": 15, \"studentOrTopicIds\": []}"),
                ErrorCode.STUDENT_OR_TOPIC_LIST_EMPTY);

        verifyNoInteractions(commentingAssignmentService);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "assignCommentingLecturerManual", type = Type.BOUNDARY,
            precondition = "The lecturer and the topic are identified by their public identifiers; the lecturer does not supervise the topic",
            input = "request = {commentingLecturerId: null, commentingLecturerPublicId: lecturer public identifier, studentOrTopicIds: null, publicIds: [topic public identifier]}",
            returns = "HTTP 200, code 1000, message \"Phân công giảng viên nhận xét thành công\"; the public identifiers are passed to the service")
    void UTC017_assignManual_onlyPublicIds_returnSuccess() throws Exception {
        postJson(ASSIGN_BASE + "/manual", "{\"commentingLecturerPublicId\": \"" + LECTURER_PUBLIC_ID
                + "\", \"publicIds\": [\"" + TOPIC_PUBLIC_ID + "\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_MANUAL));

        ManualAssignCommentingLecturerRequest request = capturedManual();
        assertThat(request.getCommentingLecturerId()).isNull();
        assertThat(request.getCommentingLecturerPublicId()).isEqualTo(LECTURER_PUBLIC_ID);
        assertThat(request.getStudentOrTopicIds()).isNull();
        assertThat(request.getPublicIds()).containsExactly(TOPIC_PUBLIC_ID);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Lecturer number 15 is the supervisor of topic 101",
            input = "request = {commentingLecturerId: 15, studentOrTopicIds: [101, 102]}",
            exception = "Giảng viên nhận xét không được trùng với giảng viên hướng dẫn của sinh viên")
    void UTC018_assignManual_conflictWithSupervisor_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR))
                .given(commentingAssignmentService).assignCommentingLecturerManual(any(ManualAssignCommentingLecturerRequest.class));

        expectError(postJson(ASSIGN_BASE + "/manual", MANUAL_BODY), ErrorCode.COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR);

        ManualAssignCommentingLecturerRequest request = capturedManual();
        assertThat(request.getCommentingLecturerId()).isEqualTo(15L);
        assertThat(request.getStudentOrTopicIds()).containsExactly(101L, 102L);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "No lecturer in the system has number 15",
            input = "request = {commentingLecturerId: 15, studentOrTopicIds: [101, 102]}",
            exception = "Không tìm thấy giảng viên nhận xét")
    void UTC019_assignManual_lecturerNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.COMMENTING_LECTURER_NOT_FOUND))
                .given(commentingAssignmentService).assignCommentingLecturerManual(any(ManualAssignCommentingLecturerRequest.class));

        expectError(postJson(OUTLINE_BASE + "/manual", MANUAL_BODY), ErrorCode.COMMENTING_LECTURER_NOT_FOUND);

        assertThat(capturedManual().getCommentingLecturerId()).isEqualTo(15L);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            precondition = "Topic 101 has not had its title confirmed yet",
            input = "request = {commentingLecturerId: 15, studentOrTopicIds: [101, 102]}",
            exception = "Chỉ phân công giảng viên nhận xét cho đề tài đã chốt tên (từ giai đoạn 2 trở lên)")
    void UTC020_assignManual_topicNotConfirmed_returnConflict() throws Exception {
        willThrow(new AppException(ErrorCode.COMMENTING_TOPIC_NOT_CONFIRMED))
                .given(commentingAssignmentService).assignCommentingLecturerManual(any(ManualAssignCommentingLecturerRequest.class));

        expectError(postJson(ASSIGN_BASE + "/manual", MANUAL_BODY), ErrorCode.COMMENTING_TOPIC_NOT_CONFIRMED);

        assertThat(capturedManual().getStudentOrTopicIds()).containsExactly(101L, 102L);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            input = "request = no request body sent",
            exception = "Yêu cầu không hợp lệ")
    void UTC021_assignManual_bodyMissing_returnInvalidRequest() throws Exception {
        expectError(mockMvc.perform(post(ASSIGN_BASE + "/manual").contentType(MediaType.APPLICATION_JSON)),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(commentingAssignmentService);
    }

    // assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC022", method = "assignCommentingLecturerManual", type = Type.ABNORMAL,
            input = "request = {commentingLecturerId: 15, studentOrTopicIds: [\"abc\"]}",
            exception = "Yêu cầu không hợp lệ")
    void UTC022_assignManual_idNotNumber_returnInvalidRequest() throws Exception {
        expectError(postJson(ASSIGN_BASE + "/manual", "{\"commentingLecturerId\": 15, \"studentOrTopicIds\": [\"abc\"]}"),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(commentingAssignmentService);
    }

    // ===== distributeCommentingLecturersEqually =====

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC023", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "Semester 12 has 2 unassigned students and eligible lecturers",
            input = "request = {semesterId: \"12\", departmentId: null, preview: true}",
            returns = "HTTP 200, code 1000, message \"Tạo bản xem trước phân công chia đều thành công\", returns 2 proposed assignments")
    void UTC023_distribute_preview_returnPreviewList() throws Exception {
        given(commentingAssignmentService.distributeCommentingLecturersEqually(any(AutoAssignCommentingLecturerRequest.class)))
                .willReturn(List.of(student(LECTURER_NAME), student(LECTURER_NAME)));

        postJson(ASSIGN_BASE + "/auto-distribute", "{\"semesterId\": \"12\", \"preview\": true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_PREVIEW))
                .andExpect(jsonPath("$.data.length()").value(2));

        AutoAssignCommentingLecturerRequest request = capturedAuto();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getDepartmentId()).isNull();
        assertThat(request.getPreview()).isTrue();
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC024", method = "distributeCommentingLecturersEqually", type = Type.NORMAL,
            precondition = "Semester 12 has 2 unassigned students and eligible lecturers",
            input = "request = {semesterId: \"12\", departmentId: null, preview: false}",
            returns = "HTTP 200, code 1000, message \"Phân công nhanh (chia đều) thành công\", returns 2 saved assignments")
    void UTC024_distribute_save_returnSuccess() throws Exception {
        given(commentingAssignmentService.distributeCommentingLecturersEqually(any(AutoAssignCommentingLecturerRequest.class)))
                .willReturn(List.of(student(LECTURER_NAME), student(LECTURER_NAME)));

        postJson(OUTLINE_BASE + "/auto-distribute", "{\"semesterId\": \"12\", \"preview\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DISTRIBUTE))
                .andExpect(jsonPath("$.data.length()").value(2));

        AutoAssignCommentingLecturerRequest request = capturedAuto();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getDepartmentId()).isNull();
        assertThat(request.getPreview()).isFalse();
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC025", method = "distributeCommentingLecturersEqually", type = Type.BOUNDARY,
            precondition = "Semester 12 has unassigned students and eligible lecturers",
            input = "request = {semesterId: \"12\", departmentId: null, preview: not sent}",
            returns = "HTTP 200, code 1000, message \"Phân công nhanh (chia đều) thành công\" (preview defaults to false)")
    void UTC025_distribute_previewMissing_defaultSave() throws Exception {
        given(commentingAssignmentService.distributeCommentingLecturersEqually(any(AutoAssignCommentingLecturerRequest.class)))
                .willReturn(List.of(student(LECTURER_NAME)));

        postJson(ASSIGN_BASE + "/auto-distribute", "{\"semesterId\": \"12\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DISTRIBUTE));

        AutoAssignCommentingLecturerRequest request = capturedAuto();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getDepartmentId()).isNull();
        assertThat(request.getPreview()).isFalse();
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "distributeCommentingLecturersEqually", type = Type.BOUNDARY,
            precondition = "Semester 12 has unassigned students and eligible lecturers",
            input = "request = {semesterId: \"12\", departmentId: null, preview: null}",
            returns = "HTTP 200, code 1000, message \"Phân công nhanh (chia đều) thành công\" (a null preview is treated as saving)")
    void UTC026_distribute_previewNull_treatAsSave() throws Exception {
        given(commentingAssignmentService.distributeCommentingLecturersEqually(any(AutoAssignCommentingLecturerRequest.class)))
                .willReturn(List.of(student(LECTURER_NAME)));

        postJson(OUTLINE_BASE + "/auto-distribute", "{\"semesterId\": \"12\", \"preview\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_DISTRIBUTE));

        AutoAssignCommentingLecturerRequest request = capturedAuto();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getDepartmentId()).isNull();
        assertThat(request.getPreview()).isNull();
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            input = "request = {semesterId: \"\", preview: true}",
            exception = "Mã học kỳ không được để trống")
    void UTC027_distribute_semesterBlank_returnValidationError() throws Exception {
        expectError(postJson(ASSIGN_BASE + "/auto-distribute", "{\"semesterId\": \"\", \"preview\": true}"),
                ErrorCode.SEMESTER_ID_REQUIRED);

        verifyNoInteractions(commentingAssignmentService);
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            precondition = "Semester 12 has no eligible commenting lecturer",
            input = "request = {semesterId: \"12\", preview: false}",
            exception = "Không có giảng viên nhận xét hợp lệ để phân công")
    void UTC028_distribute_noLecturer_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE))
                .given(commentingAssignmentService).distributeCommentingLecturersEqually(any(AutoAssignCommentingLecturerRequest.class));

        expectError(postJson(ASSIGN_BASE + "/auto-distribute", "{\"semesterId\": \"12\", \"preview\": false}"),
                ErrorCode.NO_VALID_COMMENTING_LECTURER_AVAILABLE);

        AutoAssignCommentingLecturerRequest request = capturedAuto();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getPreview()).isFalse();
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            precondition = "Every student in semester 12 already has a commenting lecturer",
            input = "request = {semesterId: \"12\", preview: false}",
            exception = "Không còn sinh viên nào cần phân công giảng viên nhận xét")
    void UTC029_distribute_noUnassignedStudent_returnError() throws Exception {
        willThrow(new AppException(ErrorCode.NO_UNASSIGNED_STUDENTS_TO_DISTRIBUTE))
                .given(commentingAssignmentService).distributeCommentingLecturersEqually(any(AutoAssignCommentingLecturerRequest.class));

        expectError(postJson(OUTLINE_BASE + "/auto-distribute", "{\"semesterId\": \"12\", \"preview\": false}"),
                ErrorCode.NO_UNASSIGNED_STUDENTS_TO_DISTRIBUTE);

        AutoAssignCommentingLecturerRequest request = capturedAuto();
        assertThat(request.getSemesterId()).isEqualTo(SEMESTER_ID);
        assertThat(request.getPreview()).isFalse();
    }

    // distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request)
    @Test
    @UnitTestCase(id = "UTC030", method = "distributeCommentingLecturersEqually", type = Type.ABNORMAL,
            input = "request = {semesterId: \"12\", preview: \"abc\"}",
            exception = "Yêu cầu không hợp lệ")
    void UTC030_distribute_previewNotBoolean_returnInvalidRequest() throws Exception {
        expectError(postJson(ASSIGN_BASE + "/auto-distribute", "{\"semesterId\": \"12\", \"preview\": \"abc\"}"),
                ErrorCode.INVALID_REQUEST);

        verifyNoInteractions(commentingAssignmentService);
    }
}
