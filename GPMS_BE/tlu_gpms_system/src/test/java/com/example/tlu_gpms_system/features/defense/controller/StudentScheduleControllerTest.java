package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.configuration.exception.GlobalException;
import com.example.tlu_gpms_system.features.defense.dto.response.StudentScheduleItemResponse;
import com.example.tlu_gpms_system.features.defense.enums.StudentScheduleType;
import com.example.tlu_gpms_system.features.defense.service.StudentScheduleService;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class StudentScheduleControllerTest {

    // Lịch của sinh viên Nguyễn Văn An trong Hội đồng HD01
    private static final String URL = "/student-schedule/my";
    private static final String MSG_SUCCESS = "Lấy lịch của sinh viên thành công";
    private static final String COUNCIL_CODE = "HD01";

    @Mock
    StudentScheduleService studentScheduleService;

    @InjectMocks
    StudentScheduleController controller;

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

    // ===== getMySchedule =====

    // getMySchedule(String semesterId)
    @Test
    @UnitTestCase(id = "UTC001", method = "getMySchedule", type = Type.NORMAL,
            precondition = "Student Nguyễn Văn An has review 1 on 2026-12-10 08:00-10:00 at P.201 and a defense in council HD01 in semester 12",
            input = "semesterId = \"12\"",
            returns = "HTTP 200, code 1000, message \"Lấy lịch của sinh viên thành công\", returns 2 schedules: \"Phản biện 1\" from 08:00 and \"Bảo vệ đồ án\"")
    void UTC001_getMySchedule_reviewAndDefense_returnTwoItems() throws Exception {
        given(studentScheduleService.getMySchedule("12")).willReturn(List.of(
                StudentScheduleItemResponse.builder().type(StudentScheduleType.REVIEW).title("Phản biện 1").examinerOrder(1)
                        .councilCode(COUNCIL_CODE).scheduled(true).date(LocalDate.of(2026, 12, 10))
                        .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(10, 0)).location("P.201").build(),
                StudentScheduleItemResponse.builder().type(StudentScheduleType.DEFENSE).title("Bảo vệ đồ án")
                        .councilCode(COUNCIL_CODE).scheduled(true).build()));

        mockMvc.perform(get(URL).param("semesterId", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SUCCESS))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].type").value("REVIEW"))
                .andExpect(jsonPath("$.data[0].title").value("Phản biện 1"))
                .andExpect(jsonPath("$.data[0].examinerOrder").value(1))
                .andExpect(jsonPath("$.data[0].startTime").value("08:00"))
                .andExpect(jsonPath("$.data[0].endTime").value("10:00"))
                .andExpect(jsonPath("$.data[1].type").value("DEFENSE"))
                .andExpect(jsonPath("$.data[1].title").value("Bảo vệ đồ án"));

        verify(studentScheduleService).getMySchedule(eq("12"));
    }

    // getMySchedule(String semesterId)
    @Test
    @UnitTestCase(id = "UTC002", method = "getMySchedule", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An has no review or defense schedule",
            input = "semesterId = null",
            returns = "HTTP 200, code 1000, message \"Lấy lịch của sinh viên thành công\", returns an empty list")
    void UTC002_getMySchedule_noSemester_returnEmptyList() throws Exception {
        given(studentScheduleService.getMySchedule(isNull())).willReturn(List.of());

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SUCCESS))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(studentScheduleService).getMySchedule(isNull());
    }

    // getMySchedule(String semesterId)
    @Test
    @UnitTestCase(id = "UTC003", method = "getMySchedule", type = Type.BOUNDARY,
            precondition = "Student Nguyễn Văn An has no review or defense schedule",
            input = "semesterId = \"\"",
            returns = "HTTP 200, code 1000, message \"Lấy lịch của sinh viên thành công\", returns an empty list")
    void UTC003_getMySchedule_blankSemester_returnEmptyList() throws Exception {
        given(studentScheduleService.getMySchedule("")).willReturn(List.of());

        mockMvc.perform(get(URL).param("semesterId", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value(MSG_SUCCESS))
                .andExpect(jsonPath("$.data.length()").value(0));

        verify(studentScheduleService).getMySchedule(eq(""));
    }

    // getMySchedule(String semesterId)
    @Test
    @UnitTestCase(id = "UTC004", method = "getMySchedule", type = Type.BOUNDARY,
            precondition = "Examiner 2 of Nguyễn Văn An has not scheduled the review yet",
            input = "semesterId = \"12\"",
            returns = "HTTP 200, code 1000, returns \"Phản biện 2\" as not scheduled with no date")
    void UTC004_getMySchedule_reviewNotScheduled_returnUnscheduledItem() throws Exception {
        given(studentScheduleService.getMySchedule("12")).willReturn(List.of(
                StudentScheduleItemResponse.builder().type(StudentScheduleType.REVIEW).title("Phản biện 2").examinerOrder(2)
                        .councilCode(COUNCIL_CODE).scheduled(false).build()));

        mockMvc.perform(get(URL).param("semesterId", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Phản biện 2"))
                .andExpect(jsonPath("$.data[0].scheduled").value(false))
                .andExpect(jsonPath("$.data[0].date").isEmpty());

        verify(studentScheduleService).getMySchedule(eq("12"));
    }

    // getMySchedule(String semesterId)
    @Test
    @UnitTestCase(id = "UTC005", method = "getMySchedule", type = Type.ABNORMAL,
            precondition = "No semester in the system has number 999",
            input = "semesterId = \"999\"",
            exception = "Không tìm thấy học kỳ yêu cầu")
    void UTC005_getMySchedule_semesterNotFound_returnNotFound() throws Exception {
        willThrow(new AppException(ErrorCode.SEMESTER_NOT_FOUND)).given(studentScheduleService).getMySchedule("999");

        expectError(mockMvc.perform(get(URL).param("semesterId", "999")), ErrorCode.SEMESTER_NOT_FOUND);

        verify(studentScheduleService).getMySchedule(eq("999"));
    }

    // getMySchedule(String semesterId)
    @Test
    @UnitTestCase(id = "UTC006", method = "getMySchedule", type = Type.ABNORMAL,
            precondition = "The current account is a lecturer, not a student",
            input = "semesterId = \"12\"",
            exception = "Bạn không có quyền truy cập (access denied)")
    void UTC006_getMySchedule_notStudent_returnForbidden() throws Exception {
        willThrow(new AccessDeniedException("Access Denied")).given(studentScheduleService).getMySchedule("12");

        expectError(mockMvc.perform(get(URL).param("semesterId", "12")), ErrorCode.FORBIDDEN);

        verify(studentScheduleService).getMySchedule(eq("12"));
    }
}
