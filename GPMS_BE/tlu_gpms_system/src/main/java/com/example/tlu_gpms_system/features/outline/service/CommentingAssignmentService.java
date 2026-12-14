package com.example.tlu_gpms_system.features.outline.service;

import com.example.tlu_gpms_system.features.outline.dto.request.AutoAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.ManualAssignCommentingLecturerRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.CommentingLecturerResponseDTO;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentAssignmentResponseDTO;

import java.util.List;

public interface CommentingAssignmentService {

    /**
     * Lấy danh sách giảng viên đủ điều kiện làm GV nhận xét trong học kỳ kèm số lượng sinh viên đang được phân công nhận xét.
     */
    List<CommentingLecturerResponseDTO> getCommentingLecturersWithWorkload(String semesterId);

    /**
     * Lấy danh sách các sinh viên/đề tài chưa được phân công Giảng viên nhận xét trong học kỳ.
     */
    List<StudentAssignmentResponseDTO> getUnassignedStudents(String semesterId);

    /**
     * Lấy toàn bộ danh sách sinh viên/đề tài trong học kỳ (hỗ trợ lọc theo trạng thái: ALL, UNASSIGNED, ASSIGNED).
     */
    List<StudentAssignmentResponseDTO> getAllStudents(String semesterId, String status);

    /**
     * Phân công thủ công Giảng viên nhận xét cho danh sách sinh viên / đề tài được chọn.
     * Validate điều kiện: commentingLecturerId != supervisorId (và coSupervisorId).
     */
    void assignCommentingLecturerManual(ManualAssignCommentingLecturerRequest request);

    /**
     * Tự động chia đều sinh viên chưa có GV nhận xét cho các giảng viên hợp lệ trong kỳ.
     * Cân bằng số lượng nhận xét, loại trừ GVHD của từng sinh viên.
     * Hỗ trợ cờ preview (chỉ trả về danh sách phân công giả định mà không lưu DB).
     */
    List<StudentAssignmentResponseDTO> distributeCommentingLecturersEqually(AutoAssignCommentingLecturerRequest request);

    /**
     * Job hệ thống (không gắn quyền, chỉ gọi từ scheduler): thu hồi role COMMENTING_LECTURER của các tài khoản
     * không còn nhận xét đề cương nào trong học kỳ chưa kết thúc.
     *
     * @return số tài khoản bị thu hồi role
     */
    int revokeExpiredCommentingLecturerRoles();
}

