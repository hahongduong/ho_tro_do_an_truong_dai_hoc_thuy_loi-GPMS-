package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.outline.dto.request.AutoAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.ManualAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentAssignmentResponseDTO;
import com.example.tlu_gpms_system.features.outline.service.CommentingAssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller phục vụ phân công Giảng viên Nhận xét (commenting_lecturer).
 */
@RestController
@RequiredArgsConstructor
public class CommentingLecturerAssignmentController {

    private final CommentingAssignmentService commentingAssignmentService;

    /**
     * Lấy danh sách giảng viên kèm số lượng sinh viên đang được phân công nhận xét trong học kỳ.
     */
    @GetMapping({"/api/v1/assignments/commenting-lecturers", "/api/v1/outlines/commenting-lecturers"})
    public APIResponse<List<CommentingLecturerResponseDTO>> getCommentingLecturers(
            @RequestParam("semesterId") String semesterId) {
        return APIResponse.<List<CommentingLecturerResponseDTO>>builder()
                .code(1000)
                .message("Lấy danh sách giảng viên nhận xét thành công")
                .data(commentingAssignmentService.getCommentingLecturersWithWorkload(semesterId))
                .build();
    }

    /**
     * Lấy danh sách sinh viên / đề tài chưa được phân công GV nhận xét trong học kỳ.
     */
    @GetMapping({"/api/v1/assignments/commenting-lecturers/unassigned-students", "/api/v1/outlines/commenting-lecturers/unassigned-students"})
    public APIResponse<List<StudentAssignmentResponseDTO>> getUnassignedStudents(
            @RequestParam("semesterId") String semesterId) {
        return APIResponse.<List<StudentAssignmentResponseDTO>>builder()
                .code(1000)
                .message("Lấy danh sách sinh viên chưa phân công GV nhận xét thành công")
                .data(commentingAssignmentService.getUnassignedStudents(semesterId))
                .build();
    }

    /**
     * Lấy danh sách toàn bộ sinh viên / đề tài trong học kỳ (hỗ trợ lọc theo trạng thái ALL, UNASSIGNED, ASSIGNED).
     */
    @GetMapping({"/api/v1/assignments/commenting-lecturers/students", "/api/v1/outlines/commenting-lecturers/students"})
    public APIResponse<List<StudentAssignmentResponseDTO>> getAllStudents(
            @RequestParam("semesterId") String semesterId,
            @RequestParam(name = "status", required = false, defaultValue = "ALL") String status) {
        return APIResponse.<List<StudentAssignmentResponseDTO>>builder()
                .code(1000)
                .message("Lấy danh sách sinh viên phân công thành công")
                .data(commentingAssignmentService.getAllStudents(semesterId, status))
                .build();
    }

    /**
     * Phân công thủ công Giảng viên nhận xét cho danh sách sinh viên / đề tài.
     */
    @PostMapping({"/api/v1/assignments/commenting-lecturers/manual", "/api/v1/outlines/commenting-lecturers/manual"})
    public APIResponse<Void> assignCommentingLecturerManual(
            @RequestBody @Valid ManualAssignCommentingLecturerRequest request) {
        commentingAssignmentService.assignCommentingLecturerManual(request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Phân công giảng viên nhận xét thành công")
                .build();
    }

    /**
     * Tự động chia đều sinh viên chưa có GV nhận xét cho các giảng viên hợp lệ trong kỳ.
     * Nếu preview = true thì trả về danh sách phân công mẫu để FE hiển thị modal xem trước.
     */
    @PostMapping({"/api/v1/assignments/commenting-lecturers/auto-distribute", "/api/v1/outlines/commenting-lecturers/auto-distribute"})
    public APIResponse<List<StudentAssignmentResponseDTO>> distributeCommentingLecturersEqually(
            @RequestBody @Valid AutoAssignCommentingLecturerRequest request) {
        List<StudentAssignmentResponseDTO> previewResults = commentingAssignmentService.distributeCommentingLecturersEqually(request);
        return APIResponse.<List<StudentAssignmentResponseDTO>>builder()
                .code(1000)
                .message(Boolean.TRUE.equals(request.getPreview())
                        ? "Tạo bản xem trước phân công chia đều thành công"
                        : "Phân công nhanh (chia đều) thành công")
                .data(previewResults)
                .build();
    }
}

