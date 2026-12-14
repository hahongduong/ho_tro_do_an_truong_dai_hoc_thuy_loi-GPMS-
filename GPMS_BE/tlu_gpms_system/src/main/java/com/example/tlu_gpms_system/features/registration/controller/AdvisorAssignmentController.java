package com.example.tlu_gpms_system.features.registration.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.registration.dto.request.*;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorAssignmentWorkspaceResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.LecturerAssignmentItemResponse;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controller phục vụ màn hình Phân công Giảng viên Hướng dẫn của Trưởng bộ môn
 * (TBM).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/semesters/{semesterId}/advisor-assignments")
public class AdvisorAssignmentController {

        private final AdvisorAssignmentService advisorAssignmentService;

        /**
         * Lấy toàn bộ dữ liệu màn hình phân công 2 cột (Sinh viên & Giảng viên) của học
         * kỳ.
         * Hỗ trợ lọc danh sách giảng viên theo ngành, đơn vị trong/ngoài trường, danh
         * mục (trong/ngoài bộ môn), từ khóa.
         */
        @GetMapping
        public APIResponse<AdvisorAssignmentWorkspaceResponse> getWorkspace(
                        @PathVariable("semesterId") String semesterId,
                        @RequestParam(name = "majorId", required = false) String majorId,
                        @RequestParam(name = "unitType", required = false) String unitType,
                        @RequestParam(name = "category", required = false) String category,
                        @RequestParam(name = "keyword", required = false) String keyword) {
                return APIResponse.<AdvisorAssignmentWorkspaceResponse>builder()
                                .code(1000)
                                .message("Lấy dữ liệu phân công GVHD thành công")
                                .data(advisorAssignmentService.getWorkspace(semesterId, majorId, unitType, category,
                                                keyword))
                                .build();
        }

        /**
         * Lấy danh sách giảng viên phân công trong học kỳ (có lọc theo ngành, trong
         * trường / ngoài trường, danh mục, từ khóa).
         */
        @GetMapping("/lecturers")
        public APIResponse<List<LecturerAssignmentItemResponse>> getLecturers(
                        @PathVariable("semesterId") String semesterId,
                        @RequestParam(name = "majorId", required = false) String majorId,
                        @RequestParam(name = "unitType", required = false) String unitType,
                        @RequestParam(name = "category", required = false) String category,
                        @RequestParam(name = "keyword", required = false) String keyword) {
                return APIResponse.<List<LecturerAssignmentItemResponse>>builder()
                                .code(1000)
                                .message("Lấy danh sách giảng viên phân công thành công")
                                .data(advisorAssignmentService.getLecturers(semesterId, majorId, unitType, category,
                                                keyword))
                                .build();
        }

        /**
         * TBM phê duyệt từng đơn lẻ hoặc hàng loạt các đơn đăng ký GVHD đã được giảng
         * viên chấp thuận (TEACHER_APPROVED).
         * Chuyển trạng thái đơn sang HOD_APPROVED và cập nhật thông tin GVHD vào đề tài
         * (thesis_topic).
         */
        @PutMapping("/approve")
        public APIResponse<Void> approveRegistrations(
                        @PathVariable("semesterId") String semesterId,
                        @RequestBody @Valid ApproveRegistrationsRequest request) {
                advisorAssignmentService.approveRegistrations(semesterId, request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message("Phê duyệt danh sách phân công GVHD thành công")
                                .build();
        }

        /**
         * TBM từ chối giảng viên nhận sinh viên (tab Đã nhận GV -> chuyển sang
         * REJECTED, đưa về Chưa nhận GV).
         */
        @PutMapping("/reject")
        public APIResponse<Void> rejectRegistrations(
                        @PathVariable("semesterId") String semesterId,
                        @RequestBody @Valid RejectRegistrationsRequest request) {
                advisorAssignmentService.rejectRegistrations(semesterId, request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message("Từ chối phân công sinh viên thành công")
                                .build();
        }

        /**
         * TBM trực tiếp chỉ định/gán GVHD cho các sinh viên chưa có GV nhận hoặc bị
         * reject (ASSIGNED_BY_HOD).
         */
        @PostMapping("/assign")
        public APIResponse<Void> assignAdvisor(
                        @PathVariable("semesterId") String semesterId,
                        @RequestBody @Valid AssignAdvisorRequest request) {
                advisorAssignmentService.assignAdvisor(semesterId, request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message("Phân công giảng viên hướng dẫn cho sinh viên thành công")
                                .build();
        }

        /**
         * TBM thay đổi GVHD 1 (chính) cho sinh viên trong nhóm đã phân công.
         */
        @PutMapping("/students/{studentPublicId}/supervisor")
        public APIResponse<Void> changeSupervisor(
                        @PathVariable("semesterId") String semesterId,
                        @PathVariable("studentPublicId") UUID studentPublicId,
                        @RequestBody @Valid ChangeSupervisorRequest request) {
                advisorAssignmentService.changeSupervisor(semesterId, studentPublicId, request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message("Thay đổi giảng viên hướng dẫn chính thành công")
                                .build();
        }

        /**
         * TBM thêm, thay đổi hoặc gỡ bỏ GVHD 2 (đồng hướng dẫn) cho sinh viên.
         */
        @PutMapping("/students/{studentPublicId}/co-supervisor")
        public APIResponse<Void> changeCoSupervisor(
                        @PathVariable("semesterId") String semesterId,
                        @PathVariable("studentPublicId") UUID studentPublicId,
                        @RequestBody @Valid ChangeCoSupervisorRequest request) {
                advisorAssignmentService.changeCoSupervisor(semesterId, studentPublicId, request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message(request.getCoTeacherPublicId() != null
                                                ? "Cập nhật giảng viên đồng hướng dẫn thành công"
                                                : "Gỡ bỏ giảng viên đồng hướng dẫn thành công")
                                .build();
        }

        /**
         * TBM khóa hoặc mở khóa danh sách phân công GVHD trong học kỳ.
         */
        @PutMapping("/lock-status")
        public APIResponse<Void> toggleLockAssignment(
                        @PathVariable("semesterId") String semesterId,
                        @RequestBody @Valid ToggleLockAssignmentRequest request) {
                advisorAssignmentService.toggleLockAssignment(semesterId, request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message(Boolean.TRUE.equals(request.getIsLocked())
                                                ? "Khóa danh sách phân công GVHD thành công"
                                                : "Mở khóa danh sách phân công GVHD thành công")
                                .build();
        }
}
