
package com.example.tlu_gpms_system.features.outline.service;

import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Feature khác (account) truy cập thesis_topic qua service này, không inject ThesisTopicRepository.
// Không gắn quyền: method gọi tới đã kiểm tra quyền
public interface ThesisTopicService {

    // Toàn bộ đề tài (mọi học kỳ) của các sinh viên,
    // key là id sinh viên. Sinh viên chưa có đề tài thì không có key
    Map<Long, List<ThesisTopic>> getTopicsByStudentIds(Collection<Long> studentIds);

    // Lưu đề tài mới (sinh viên được thêm vào học kỳ) và đề tài được khôi phục
    void saveAll(Collection<ThesisTopic> topics);

    // Sinh viên đã gửi đơn đăng ký GVHD trong học kỳ chưa (mọi trạng thái đơn)
    boolean hasAdvisorRegistration(Long studentId, Long semesterId);

    // Xóa đề tài của sinh viên trong 1 học kỳ (TBM xóa sinh viên thêm nhầm)
    void delete(ThesisTopic topic);

    // Lấy danh sách đề tài trong học kỳ kèm thông tin chi tiết
    List<ThesisTopic> getTopicsInSemesterWithDetails(Long semesterId);

    // Tìm đề tài theo học kỳ và sinh viên (phiên bản GitHub)
    Optional<ThesisTopic> getTopicBySemesterAndStudent(Long semesterId, Long studentId);

    // Lấy danh sách đề tài theo học kỳ và danh sách sinh viên
    List<ThesisTopic> getTopicsBySemesterAndStudentIds(Long semesterId, Collection<Long> studentIds);

    // Lưu một đề tài
    void save(ThesisTopic topic);

    // Tìm đề tài theo sinh viên và học kỳ (phiên bản local)
    Optional<ThesisTopic> getTopicByStudentIdAndSemesterId(Long studentId, Long semesterId);

    // Tìm đề tài theo publicId
    Optional<ThesisTopic> getTopicByPublicId(UUID publicId);

    // Tìm đề tài theo accountId của sinh viên và semesterId
    Optional<ThesisTopic> getTopicByStudentAccountIdAndSemesterId(Long accountId, Long semesterId);

    // Lấy danh sách đề tài đang ở STAGE_3_OUTLINE_APPROVED & IN_PROGRESS trong học kỳ (Job quét hạn báo cáo)
    List<ThesisTopic> getStage3TopicsForReportScan(Long semesterId);

    // Lấy danh sách đề tài trong học kỳ mà giảng viên là GVHD chính hoặc đồng hướng dẫn
    List<ThesisTopic> getTopicsForSupervisorInSemester(Long teacherId, UUID semesterPublicId);
    // Kiểm tra giảng viên có đề tài đồ án liên quan không (GVHD, đồng HD, hoặc nhận xét)
    boolean hasTopicsWithTeacher(Long teacherId);

    // Đề tài đủ điều kiện ra Hội đồng (STAGE_4_REPORT_APPROVED, không đình chỉ/hủy), lọc theo đã/chưa gán Hội đồng
    org.springframework.data.domain.Page<ThesisTopic> getEligibleTopicsForDefense(
            Long semesterId, Long majorId, boolean assigned, org.springframework.data.domain.Pageable pageable);

    // Đếm đề tài đủ điều kiện nhưng chưa được gán vào Hội đồng
    long countWaitingTopicsForDefense(Long semesterId, Long majorId);
}
