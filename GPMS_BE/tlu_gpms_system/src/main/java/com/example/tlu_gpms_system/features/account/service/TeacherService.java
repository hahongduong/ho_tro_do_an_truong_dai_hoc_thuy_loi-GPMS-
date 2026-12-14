package com.example.tlu_gpms_system.features.account.service;

import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TeacherService {

    // Lấy danh sách giảng viên quản lý (hỗ trợ phân trang, tìm kiếm, lọc theo ngành, lọc theo trong/ngoài trường, trạng thái phân công GVHD)
    Page<TeacherResponse> getAllTeachers(
            UUID semesterId,
            String keyword,
            UUID majorId,
            String unitType,
            Boolean isAssigned,
            Pageable pageable
    );

    // Lấy toàn bộ danh sách giảng viên hệ thống không phân trang (hỗ trợ tìm kiếm, lọc theo ngành, lọc theo trong/ngoài trường, trạng thái phân công GVHD)
    List<TeacherResponse> getAllTeachersList(
            UUID semesterId,
            String keyword,
            UUID majorId,
            String unitType,
            Boolean isAssigned
    );

    // Xuất danh sách giảng viên ra file Excel (.xlsx), áp dụng cùng bộ lọc với getAllTeachersList
    byte[] exportTeachers(
            UUID semesterId,
            String keyword,
            UUID majorId,
            String unitType,
            Boolean isAssigned
    );

    // Cách 1: import danh sách giáo viên từ file Excel (lưu một phần: dòng hợp lệ vẫn được lưu)
    TeacherImportResponse importTeachers(MultipartFile file);

    // Cách 2: nhập thủ công 1 giáo viên. Trả về code + message cho FE (xanh/vàng), lỗi thì ném AppException
    TeacherCreationResult createTeacher(TeacherCreationRequest request);

    // Import GVHD (bước kiểm tra): kiểm tra giáo viên CHƯA có trong hệ thống theo đúng quy tắc thêm giáo viên,
    // KHÔNG ghi DB. Trả về lý do lỗi của từng phần tử (null = hợp lệ), cùng thứ tự với danh sách truyền vào
    List<String> validateNewTeachers(List<TeacherCreationRequest> requests);

    // Import GVHD (bước ghi): tạo các giáo viên mới đã qua validateNewTeachers, chạy trong transaction của nơi gọi.
    // Còn phần tử không hợp lệ thì ném AppException để rollback. Trả về giáo viên đã lưu, cùng thứ tự
    List<Teacher> createNewTeachers(List<TeacherCreationRequest> requests);

    // Lấy tất cả giáo viên chưa làm GVHD trong học kỳ (nếu không truyền semesterId thì lấy kỳ hiện tại)
    List<TeacherResponse> getAvailableTeachers(UUID semesterId, String keyword);

    default List<TeacherResponse> getAvailableTeachers(String semesterId, String keyword) {
        if (semesterId == null || semesterId.isBlank() || "current".equalsIgnoreCase(semesterId)) {
            return getAvailableTeachers((UUID) null, keyword);
        }
        try {
            return getAvailableTeachers(UUID.fromString(semesterId), keyword);
        } catch (IllegalArgumentException e) {
            return getAvailableTeachers((UUID) null, keyword);
        }
    }

    // Lấy danh mục học hàm, học vị
    List<AcademicTitle> getAcademicTitles();

    // Lấy thông tin chi tiết của 1 giáo viên theo publicId
    TeacherResponse getTeacher(UUID publicId);

    // Lấy thông tin chi tiết của 1 giáo viên theo ID số
    TeacherResponse getTeacherById(Long id);

    Teacher getTeacherEntity(UUID publicId);

    // Lấy toàn bộ thực thể giáo viên đang hoạt động trong hệ thống
    List<Teacher> getAllActiveTeacherEntities();

    // Lấy thông tin ngành mà người dùng hiện tại (Trưởng bộ môn) đang phụ trách quản lý
    MajorResponse getManagedMajor();

    // Cập nhật thông tin giảng viên (PUT /api/teachers/{id})
    void updateTeacher(String id, com.example.tlu_gpms_system.features.account.dto.request.TeacherUpdateRequest request);

    // Xóa giảng viên (DELETE /api/teachers/{id})
    void deleteTeacher(String id);

    //Lấy thông tin gv theo email
    Optional<Teacher> findTeacherByEmail(String email);

    // Giáo viên tự xem thông tin của mình (GET /teacher/my-info)
    com.example.tlu_gpms_system.features.account.dto.response.TeacherMyInfoResponse getMyInfo();

    // Giáo viên / TBM tự sửa Họ, Tên, Số điện thoại. Không đổi gì -> 1104 (HTTP 200); SĐT trùng tài khoản khác -> 3014
    com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult updateMyInfo(
            com.example.tlu_gpms_system.features.account.dto.request.TeacherMyInfoUpdateRequest request);
}
