package com.example.tlu_gpms_system.features.defense.controller;

import com.example.tlu_gpms_system.features.defense.dto.request.TransferAssignmentsRequest;
import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignStudentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchCreateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateDefenseDateRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import com.example.tlu_gpms_system.features.defense.service.DefenseCouncilService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class DefenseCouncilController {

    private final DefenseCouncilService councilService;

    /**
     * 1. Lấy toàn bộ dữ liệu tổng quan (Tab 1 + badge Tab 2 & Tab 3)
     */
    @GetMapping("/defense-council")
    public APIResponse<CouncilOverviewResponse> getOverview(
            @RequestParam String semesterId,
            @RequestParam String majorId) {
        return APIResponse.<CouncilOverviewResponse>builder()
                .code(1000)
                .message("Lấy tổng quan hội đồng bảo vệ thành công")
                .data(councilService.getCouncilOverview(semesterId, majorId))
                .build();
    }

    /**
     * 2. Modal "Tạo hội đồng": Tạo hàng loạt theo số lượng & sinh mã tự động
     */
    @PostMapping("/defense-council/batch")
    public APIResponse<List<DefenseCouncilResponse>> batchCreate(
            @Valid @RequestBody BatchCreateCouncilRequest request) {
        return APIResponse.<List<DefenseCouncilResponse>>builder()
                .code(1000)
                .message("Tạo danh sách hội đồng bảo vệ thành công")
                .data(councilService.batchCreateCouncils(request))
                .build();
    }

    /**
     * 3. Tab 1: Cập nhật phòng hoặc ngày giờ bảo vệ trực tiếp trên bảng
     */
    @PatchMapping("/defense-council/{councilPublicId}")
    public APIResponse<DefenseCouncilResponse> updateCouncil(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody UpdateCouncilRequest request) {
        return APIResponse.<DefenseCouncilResponse>builder()
                .code(1000)
                .message("Cập nhật hội đồng bảo vệ thành công")
                .data(councilService.updateCouncil(councilPublicId, request))
                .build();
    }

    /**
     * 4. Tab 2: Lấy danh sách giảng viên (Hỗ trợ lọc Trong BM / Ngoài BM / Ngoài trường & Tìm kiếm)
     */
    @GetMapping("/defense-council/teacher")
    public APIResponse<List<TeacherCandidateResponse>> getCandidateTeachers(
            @RequestParam String semesterId,
            @RequestParam String majorId,
            @RequestParam(defaultValue = "ALL") String scope,
            @RequestParam(defaultValue = "false") boolean assignedOnly,
            @RequestParam(required = false) String keyword) {
        return APIResponse.<List<TeacherCandidateResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giảng viên thành công")
                .data(councilService.getCandidateTeachers(semesterId, majorId, scope, assignedOnly, keyword))
                .build();
    }

    /**
     * 5. Tab 2: Lưu phân công thành viên hội đồng (Chủ tịch, Thư ký, Ủy viên)
     */
    @PutMapping("/defense-council/{councilPublicId}/member")
    public APIResponse<DefenseCouncilResponse> assignMembers(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody AssignCouncilMembersRequest request) {
        return APIResponse.<DefenseCouncilResponse>builder()
                .code(1000)
                .message("Phân công thành viên hội đồng thành công")
                .data(councilService.assignCouncilMembers(councilPublicId, request))
                .build();
    }

    /**
     * 6. Tab 3: Lấy danh sách sinh viên đủ điều kiện (không đình chỉ/hủy). Chưa gán: đúng STAGE_4_REPORT_APPROVED; Đã gán: từ STAGE_4 trở lên
     */
    @GetMapping("/defense-council/student")
    public APIResponse<Page<EligibleStudentTopicResponse>> getEligibleStudents(
            @RequestParam String semesterId,
            @RequestParam String majorId,
            @RequestParam(defaultValue = "false") boolean assigned,
            // Không gửi page/size -> trang 0, 10 dòng/trang (Spring mặc định 20)
            @PageableDefault(size = 10) Pageable pageable) {
        return APIResponse.<Page<EligibleStudentTopicResponse>>builder()
                .code(1000)
                .message("Lấy danh sách sinh viên đủ điều kiện thành công")
                .data(councilService.getEligibleStudents(semesterId, majorId, assigned, pageable))
                .build();
    }

    /**
     * 7. Tab 3: Gán danh sách sinh viên vào hội đồng
     */
    @PostMapping("/defense-council/{councilPublicId}/assignment")
    public APIResponse<DefenseCouncilResponse> assignStudents(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody AssignStudentsRequest request) {
        return APIResponse.<DefenseCouncilResponse>builder()
                .code(1000)
                .message("Gán đề tài sinh viên vào hội đồng thành công")
                .data(councilService.assignStudentsToCouncil(councilPublicId, request))
                .build();
    }

    /**
     * 8b. Tab 3: Chuyển sinh viên sang hội đồng khác
     */
    @PutMapping("/defense-council/{councilPublicId}/assignment/transfer")
    public APIResponse<DefenseCouncilResponse> transferAssignments(
            @PathVariable UUID councilPublicId,
            @Valid @RequestBody TransferAssignmentsRequest request) {
        return APIResponse.<DefenseCouncilResponse>builder()
                .code(1000)
                .message("Chuyển sinh viên sang hội đồng khác thành công")
                .data(councilService.transferAssignments(councilPublicId, request))
                .build();
    }

    /**
     * 8. Tab 3: Gỡ sinh viên khỏi hội đồng
     */
    @DeleteMapping("/defense-council/{councilPublicId}/assignment/{assignmentPublicId}")
    public APIResponse<Void> removeStudentAssignment(
            @PathVariable UUID councilPublicId,
            @PathVariable UUID assignmentPublicId) {
        councilService.removeStudentAssignment(councilPublicId, assignmentPublicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Gỡ sinh viên khỏi hội đồng thành công")
                .build();
    }

    /**
     * 9. Tab 1: Sửa ngày bảo vệ chung cho tất cả hội đồng của ngành trong học kỳ
     */
    @PatchMapping("/defense-council/defense-date")
    public APIResponse<List<DefenseCouncilResponse>> updateCommonDefenseDate(
            @Valid @RequestBody UpdateDefenseDateRequest request) {
        return APIResponse.<List<DefenseCouncilResponse>>builder()
                .code(1000)
                .message("Cập nhật ngày bảo vệ chung của các hội đồng thành công")
                .data(councilService.updateCommonDefenseDate(request))
                .build();
    }

    /**
     * 10. Tab 1: Xóa hội đồng
     */
    @DeleteMapping("/defense-council/{councilPublicId}")
    public APIResponse<Void> deleteCouncil(@PathVariable UUID councilPublicId) {
        councilService.deleteCouncil(councilPublicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Xóa hội đồng bảo vệ thành công")
                .build();
    }
}
