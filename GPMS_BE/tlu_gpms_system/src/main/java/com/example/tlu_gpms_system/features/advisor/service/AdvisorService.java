package com.example.tlu_gpms_system.features.advisor.service;

import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service xử lý các nghiệp vụ liên quan đến Giảng viên hướng dẫn (Advisor) trong học kỳ:
 * <ul>
 *     <li>Phân công giảng viên hướng dẫn thủ công vào học kỳ.</li>
 *     <li>Import danh sách giảng viên hướng dẫn từ file Excel.</li>
 *     <li>Lấy danh sách giảng viên hướng dẫn đã được phân công trong học kỳ.</li>
 *     <li>Quản lý cấu hình hạn mức hướng dẫn (quota) theo học hàm / học vị.</li>
 *     <li>Cập nhật hạn mức số lượng sinh viên hướng dẫn tối đa cho từng giảng viên.</li>
 * </ul>
 */
public interface AdvisorService {

    /**
     * Phân công danh sách giảng viên làm giảng viên hướng dẫn trong học kỳ.
     *
     * @param semesterId ID học kỳ (chuỗi ID số hoặc UUID)
     * @param request    Chứa danh sách ID giảng viên và hạn mức số sinh viên tối đa (nếu có cấu hình đè)
     */
    void assignAdvisors(String semesterId, AssignAdvisorsRequest request);

    /**
     * Import danh sách giảng viên hướng dẫn vào học kỳ từ file Excel (.xlsx).
     * Tự động thêm tài khoản, vai trò hoặc tạo giảng viên mới nếu chưa tồn tại trong hệ thống.
     *
     * @param semesterId ID học kỳ
     * @param file       File Excel (.xlsx) chứa danh sách giảng viên
     * @return Kết quả import chi tiết (tổng số dòng, thành công, bỏ qua, thất bại kèm lý do)
     */
    TeacherImportResponse importAdvisorsExcel(String semesterId, MultipartFile file);

    /**
     * Lấy danh sách giảng viên đã được phân công làm GVHD trong học kỳ, hỗ trợ tìm kiếm theo từ khóa.
     *
     * @param semesterId ID học kỳ
     * @param keyword    Từ khóa tìm kiếm (họ tên, email, mã GV, đơn vị công tác)
     * @return Danh sách DTO SemesterAdvisorResponse
     */
    List<SemesterAdvisorResponse> getAssignedAdvisors(String semesterId, String keyword);

    /**
     * Lấy danh sách cấu hình hạn mức sinh viên hướng dẫn theo học hàm / học vị của học kỳ.
     * Nếu học kỳ chưa có cấu hình riêng, sẽ lấy cấu hình mặc định (semester is null) hoặc hệ thống.
     *
     * @param semesterId ID học kỳ (hoặc "current" / null để lấy mặc định)
     * @return Danh sách hạn mức theo chức danh (AdvisorTitleQuotaDTO)
     */
    List<AdvisorTitleQuotaDTO> getAdvisorTitleQuotas(String semesterId);

    List<AdvisorTitleQuotaDTO> getAdvisorTitleQuotas(String semesterId, String majorId);

    /**
     * Lưu/Cập nhật cấu hình hạn mức hướng dẫn theo học hàm / học vị cho học kỳ,
     * đồng thời tự động đồng bộ lại hạn mức cho các giảng viên đã được phân công trong kỳ đó.
     *
     * @param semesterId ID học kỳ
     * @param quotas     Danh sách DTO hạn mức cần lưu
     * @return Danh sách DTO hạn mức sau khi lưu
     */
    List<AdvisorTitleQuotaDTO> saveAdvisorTitleQuotas(String semesterId, List<AdvisorTitleQuotaDTO> quotas);

    List<AdvisorTitleQuotaDTO> saveAdvisorTitleQuotas(String semesterId, String majorId, List<AdvisorTitleQuotaDTO> quotas);

    /**
     * Cập nhật hạn mức số sinh viên hướng dẫn tối đa cho một giảng viên cụ thể trong học kỳ.
     *
     * @param semesterId         ID học kỳ
     * @param teacherOrAdvisorId ID giảng viên (Teacher ID), hoặc ID phân công (SemesterAdvisor ID), hoặc mã GV/email/UUID
     * @param maxStudents        Số lượng sinh viên hướng dẫn tối đa mới
     * @return Thông tin phân công sau khi cập nhật (SemesterAdvisorResponse)
     */
    SemesterAdvisorResponse updateAdvisorQuota(String semesterId, String teacherOrAdvisorId, Integer maxStudents);

    List<SemesterAdvisor> getActiveSemesterAdvisors(Long semesterId);

    Optional<SemesterAdvisor> findSemesterAdvisorByTeacherPublicId(Long semesterId, UUID teacherPublicId);

    SemesterAdvisor ensureSemesterAdvisor(Long semesterId, UUID teacherPublicId);

    Integer resolveQuota(com.example.tlu_gpms_system.features.account.entity.Teacher teacher, com.example.tlu_gpms_system.features.semester.entity.Semester semester, Integer requestedQuota);

    /**
     * Loại bỏ giảng viên khỏi danh sách GVHD của học kỳ.
     * Ràng buộc: Giảng viên chưa có sinh viên đăng ký hoặc được phân công hướng dẫn trong kỳ.
     *
     * @param semesterId         ID học kỳ (hoặc null nếu tìm theo advisorId)
     * @param teacherOrAdvisorId ID giảng viên hoặc ID phân công
     */
    void removeAdvisor(String semesterId, String teacherOrAdvisorId);

    /**
     * Loại bỏ giảng viên khỏi danh sách GVHD theo ID bản ghi phân công (semester_advisor.id hoặc publicId).
     */
    void removeAdvisorById(String advisorId);

    /**
     * Xuất danh sách Giảng viên hướng dẫn trong học kỳ ra file Excel (.xlsx).
     *
     * @param semesterId ID học kỳ
     * @param keyword    Từ khóa tìm kiếm
     * @param department Đơn vị / Bộ môn
     * @param unitType   Loại đơn vị ("INTERNAL" / "EXTERNAL")
     * @param status     Trạng thái ("ACTIVE" / "busy" / ...)
     * @return Mảng byte của file .xlsx
     */
    byte[] exportSupervisors(String semesterId, String keyword, String department, String unitType, String status);
}
