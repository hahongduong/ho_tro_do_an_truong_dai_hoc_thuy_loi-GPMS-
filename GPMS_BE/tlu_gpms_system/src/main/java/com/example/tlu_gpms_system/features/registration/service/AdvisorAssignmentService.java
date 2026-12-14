package com.example.tlu_gpms_system.features.registration.service;

import com.example.tlu_gpms_system.features.registration.dto.request.*;
import com.example.tlu_gpms_system.features.registration.dto.response.AdvisorAssignmentWorkspaceResponse;
import com.example.tlu_gpms_system.features.registration.dto.response.LecturerAssignmentItemResponse;

import java.util.List;
import java.util.UUID;

public interface AdvisorAssignmentService {

    /**
     * Lấy toàn bộ dữ liệu màn hình phân công GVHD 2 cột của TBM trong học kỳ.
     */
    default AdvisorAssignmentWorkspaceResponse getWorkspace(String semesterId) {
        return getWorkspace(semesterId, null, null, null, null);
    }

    /**
     * Lấy toàn bộ dữ liệu màn hình phân công GVHD 2 cột có lọc danh sách giảng viên (theo ngành, trong/ngoài trường, danh mục, từ khóa).
     */
    AdvisorAssignmentWorkspaceResponse getWorkspace(
            String semesterId,
            String majorId,
            String unitType,
            String category,
            String keyword
    );

    /**
     * Lấy danh sách giảng viên phân công trong học kỳ (có lọc theo ngành, trong trường / ngoài trường, danh mục, từ khóa).
     */
    List<LecturerAssignmentItemResponse> getLecturers(
            String semesterId,
            String majorId,
            String unitType,
            String category,
            String keyword
    );

    /**
     * TBM phê duyệt lại các giảng viên đã nhận sinh viên (TEACHER_APPROVED -> HOD_APPROVED).
     */
    void approveRegistrations(String semesterId, ApproveRegistrationsRequest request);

    /**
     * TBM từ chối giảng viên nhận sinh viên (chuyển sang REJECTED, đưa SV về nhóm Chưa nhận GV).
     */
    void rejectRegistrations(String semesterId, RejectRegistrationsRequest request);

    /**
     * TBM trực tiếp chỉ định/gán GVHD cho các sinh viên chưa có GV nhận hoặc bị reject (ASSIGNED_BY_HOD).
     */
    void assignAdvisor(String semesterId, AssignAdvisorRequest request);

    /**
     * TBM thay đổi GVHD 1 (chính) cho sinh viên trong nhóm đã phân công.
     */
    void changeSupervisor(String semesterId, UUID studentPublicId, ChangeSupervisorRequest request);

    /**
     * TBM thêm, thay đổi hoặc gỡ bỏ GVHD 2 (đồng hướng dẫn) cho sinh viên.
     */
    void changeCoSupervisor(String semesterId, UUID studentPublicId, ChangeCoSupervisorRequest request);

    /**
     * TBM khóa hoặc mở khóa danh sách phân công GVHD trong học kỳ.
     */
    void toggleLockAssignment(String semesterId, ToggleLockAssignmentRequest request);

    /**
     * Chốt danh sách GVHD chính thức cho học kỳ (POST /api/supervisors/finalize):
     * Duyệt toàn bộ sinh viên đã được duyệt/phân công GVHD trong học kỳ và thực hiện lưu
     * thông tin teacher_id, student_id, semester_id và topic_name vào bảng thesis_topic.
     */
    void finalizeSupervisors(String semesterId);

    /**
     * TBM phân công GVHD cho sinh viên (POST /api/registrations/assign-student):
     * Lưu lịch sử (không ghi đè đơn cũ).
     * - Nếu SV có đơn cũ: chuyển đơn cũ sang HOD_REJECTED / REJECTED.
     * - INSERT bản ghi mới với trạng thái ASSIGNED_BY_HOD ("Được phân công (TBM phân công)").
     */
    void assignStudent(AssignStudentRegistrationRequest request);
}

