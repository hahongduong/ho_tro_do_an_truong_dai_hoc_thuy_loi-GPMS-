package com.example.tlu_gpms_system.features.account.service;

import com.example.tlu_gpms_system.features.account.dto.request.StudentAccountUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentMyInfoUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.StudentUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.StudentAccountResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.StudentImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentDetailResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentMyInfoResponse;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface StudentService {
    // Danh sách sinh viên có thesis_topic trong học kỳ semesterId (null -> học kỳ hiện tại; không có kỳ hiện tại -> trang rỗng).
    // keyword tìm theo mã SV / họ tên / email, majorId là publicId ngành lấy từ GET /major.
    // status: mã StudentListStatus (tên ThesisStage, STAGE_1_ADVISOR_REQUESTED, DISQUALIFIED / CANCELLED), sai -> STUDENT_STATUS_FILTER_INVALID.
    // Chỉ sort được theo các trường trong whitelist, trường khác ném INVALID_SORT_FIELD
    Page<StudentResponse> getAllStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status,
                                         Pageable pageable);
    // Xuất file .xlsx toàn bộ sinh viên khớp bộ lọc (giống getAllStudents nhưng không phân trang).
    // Không giới hạn phạm vi ngành: Trưởng ngành xuất được sinh viên mọi ngành
    byte[] exportStudents(UUID semesterId, String keyword, String batch, UUID majorId, String status, Sort sort);
    // Popup chi tiết 1 sinh viên. publicId sai định dạng hoặc không có -> STUDENT_NOT_FOUND
    StudentDetailResponse getStudentDetail(String publicId);

    // Sinh viên tự xem thông tin của mình, đề tài lấy theo học kỳ hiện tại
    StudentMyInfoResponse getMyInfo();

    // Sinh viên tự sửa Họ, Tên, Số điện thoại. Không đổi gì -> 1103 (HTTP 200); SĐT trùng tài khoản khác -> 3014
    StudentCreationResult updateMyInfo(StudentMyInfoUpdateRequest request);

    // Cách 1: import danh sách sinh viên từ file Excel vào học kỳ hiện tại (lưu một phần: dòng hợp lệ vẫn được lưu)
    StudentImportResponse importStudents(MultipartFile file);
    // Cách 2: nhập thủ công danh sách sinh viên vào học kỳ hiện tại. Cùng quy tắc kiểm tra và cùng kiểu kết quả với import
    // (lưu một phần: dòng hợp lệ vẫn được lưu). Danh sách rỗng -> STUDENT_LIST_EMPTY
    // Ngành của TBM tự điền vào mọi dòng, ngành trong request bị bỏ qua
    StudentImportResponse createStudents(List<StudentCreationRequest> requests);
    // Ngành TBM đang phụ trách (popup Thêm sinh viên hiển thị chỉ đọc). Không phụ trách ngành nào -> MAJOR_NOT_IN_SCOPE
    MajorResponse getMyMajor();

    // Các khóa đang có sinh viên trong học kỳ (dropdown "Tất cả khóa"), lọc thêm theo ngành nếu có majorId.
    // semesterId null -> học kỳ hiện tại; không có kỳ hiện tại -> danh sách rỗng
    List<String> getBatches(UUID semesterId, UUID majorId);
    // Màn hình Admin quản lý tài khoản sinh viên: mọi sinh viên trong hệ thống (không theo học kỳ).
    // keyword tìm theo mã SV / họ tên / email, batch lấy từ GET /student/batch/all, majorId là publicId ngành lấy từ GET /major,
    // status: true = Hoạt động, false = Không hoạt động, null = tất cả. Sort ngoài whitelist ném INVALID_SORT_FIELD
    Page<StudentAccountResponse> getAllStudentAccounts(String keyword, String batch, UUID majorId, Boolean status,
                                                       Pageable pageable);
    // Admin xuất file .xlsx toàn bộ tài khoản sinh viên khớp bộ lọc (giống getAllStudentAccounts nhưng không phân trang)
    byte[] exportStudentAccounts(String keyword, String batch, UUID majorId, Boolean status, Sort sort);
    // Admin tạo 1 tài khoản sinh viên, không gắn vào học kỳ nào. Mã SV / email / SĐT đã có -> ACCOUNT_DUPLICATED.
    // Trả về message cho FE, lỗi thì ném AppException
    String createStudentAccount(StudentCreationRequest request);
    // Admin import file Excel (cùng file mẫu với TBM) chỉ để tạo tài khoản, không gắn học kỳ. Lưu một phần: dòng hợp lệ vẫn được lưu
    StudentImportResponse importStudentAccounts(MultipartFile file);
    // Admin sửa 8 trường (có Ngành) + mở / khóa tài khoản. Đổi ngành khi đang làm đồ án -> 3033.
    // Không đổi gì -> 1103 (HTTP 200), lỗi validate / trùng -> AppException
    StudentCreationResult updateStudentAccount(String publicId, StudentAccountUpdateRequest request);
    // Popup chi tiết khi Admin bấm vào 1 sinh viên trên màn hình quản lý tài khoản.
    // publicId sai định dạng hoặc không có -> STUDENT_NOT_FOUND
    StudentDetailResponse getStudentAccountDetail(String publicId);
    // Admin bấm icon thùng rác: chưa có thesis_topic nào -> xóa hẳn hồ sơ + tài khoản;
    // đã có thesis_topic (đã tham gia đồ án) -> chỉ khóa tài khoản. Trả về message cho FE
    String deleteStudentAccount(String publicId);
    // Tất cả khóa của mọi sinh viên trong hệ thống, sắp tăng dần (không theo học kỳ, không lọc phạm vi ngành)
    List<String> getAllBatches();
    // Sửa 7 trường của sinh viên (trừ Ngành), không đổi trạng thái tài khoản. Không đổi gì -> 1103 (HTTP 200), lỗi validate / trùng -> AppException
    StudentCreationResult updateStudent(String publicId, StudentUpdateRequest request);
    // Xóa sinh viên khỏi học kỳ semesterId khi chưa đăng ký GVHD / đề tài (TBM import nhầm).
    // Không còn đồ án ở kỳ nào khác thì xóa luôn hồ sơ + tài khoản. Trả về message cho FE
    String deleteStudent(String publicId, UUID semesterId);
}
