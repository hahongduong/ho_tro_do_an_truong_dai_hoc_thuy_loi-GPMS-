package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.common.utils.excel.ExcelTemplateHelper;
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
import com.example.tlu_gpms_system.features.account.service.StudentService;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class StudentController {

    private static final String EXPORT_FILE_NAME = "danh_sach_sinh_vien.xlsx";
    private static final String ACCOUNT_EXPORT_FILE_NAME = "danh_sach_tai_khoan_sinh_vien.xlsx";
    private static final String STUDENT_TEMPLATE_FILE_NAME = "mau_import_sinh_vien.xlsx";
    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final StudentService studentService;

    /**
     * Tải file Excel mẫu Import Sinh viên (.xlsx) gồm 8 cột:
     * Mã sinh viên, Họ, Tên, Email, Số điện thoại, Khóa, Lớp, Ngành.
     */
    @GetMapping({"/student/import/template", "/api/students/import/template"})
    public ResponseEntity<byte[]> getImportTemplate() {
        byte[] file = ExcelTemplateHelper.generateStudentImportTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(STUDENT_TEMPLATE_FILE_NAME).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }


//=======================================TBM=======================================================


    // Danh sách sinh viên tham gia đồ án trong 1 học kỳ.
    // Ví dụ: /student?semesterId=<publicId học kỳ>&keyword=đức&majorId=<publicId ngành>&status=STAGE_1_ADVISOR_ASSIGNED&sort=name,asc
    // semesterId bỏ trống -> học kỳ hiện tại. status: mã StudentListStatus (tên ThesisStage, STAGE_1_ADVISOR_REQUESTED, DISQUALIFIED / CANCELLED)
    // sort: studentCode | name | majorName | className | batch
    @GetMapping({"/student", "/api/students"})
    public APIResponse<Page<StudentResponse>> getAllStudent(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "batch", required = false) String batch,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "status", required = false) String status,
            @PageableDefault(size = 15) Pageable pageable) {
        return APIResponse.<Page<StudentResponse>>builder()
                .code(1000)
                .data(studentService.getAllStudents(semesterId, keyword, batch, majorId, status, pageable))
                .build();
    }

    // Xuất Excel danh sách sinh viên theo đúng bộ lọc + sort đang chọn trên màn hình, không phân trang.
    // Ví dụ: /student/export?semesterId=<publicId học kỳ>&majorId=<publicId ngành>&sort=name,asc
    // Ngoại lệ của quy ước APIResponse: trả thẳng file; lỗi vẫn trả APIResponse qua GlobalException
    @GetMapping({"/student/export", "/api/students/export"})
    public ResponseEntity<byte[]> exportStudents(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "batch", required = false) String batch,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "status", required = false) String status,
            Sort sort) {
        byte[] file = studentService.exportStudents(semesterId, keyword, batch, majorId, status, sort);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(EXPORT_FILE_NAME).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }

    // Sinh viên tự xem thông tin của mình: đề tài, GVHD, đồng hướng dẫn (học kỳ hiện tại) + hồ sơ, Bộ môn, Khoa
    @GetMapping("/student/my-info")
    public APIResponse<StudentMyInfoResponse> getMyInfo() {
        return APIResponse.<StudentMyInfoResponse>builder()
                .code(1000)
                .data(studentService.getMyInfo())
                .build();
    }

    // Sinh viên tự sửa Họ, Tên, Số điện thoại. Không đổi gì -> 1103, HTTP 200 để FE báo vàng
    @PutMapping("/student/my-info")
    public APIResponse<Void> updateMyInfo(@RequestBody StudentMyInfoUpdateRequest request) {
        StudentCreationResult result = studentService.updateMyInfo(request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }

    // Popup chi tiết khi bấm vào 1 dòng trên danh sách sinh viên
    @GetMapping({"/student/{publicId}", "/api/students/{publicId}"})
    public APIResponse<StudentDetailResponse> getStudentDetail(@PathVariable(name = "publicId") String publicId) {
        return APIResponse.<StudentDetailResponse>builder()
                .code(1000)
                .data(studentService.getStudentDetail(publicId))
                .build();
    }

    // Cách 1: import Excel vào học kỳ hiện tại (BE tự xác định). Luôn trả 200 kèm kết quả từng dòng
    // (lỗi mức toàn file / chưa có học kỳ hiện tại mới trả lỗi)
    @PostMapping(value = {"/student/import", "/api/students/import"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<StudentImportResponse> importStudents(
            @RequestPart("file") MultipartFile file) {
        return APIResponse.<StudentImportResponse>builder()
                .code(1000)
                .message("Xử lý file import hoàn tất")
                .data(studentService.importStudents(file))
                .build();
    }

    // Cách 2: nhập thủ công danh sách sinh viên vào học kỳ hiện tại. Giống import: luôn trả 200 kèm kết quả từng dòng
    // (message tùy kết quả, 1101 / 1102 thành WARNING, lỗi validate / trùng thành ERROR). Danh sách rỗng -> 4000
    @PostMapping({"/student", "/api/students"})
    public APIResponse<StudentImportResponse> createStudents(@RequestBody List<StudentCreationRequest> requests) {
        return APIResponse.<StudentImportResponse>builder()
                .code(1000)
                .message("Xử lý danh sách sinh viên hoàn tất")
                .data(studentService.createStudents(requests))
                .build();
    }

    // Ngành TBM đang phụ trách: popup Thêm sinh viên hiển thị chỉ đọc, BE tự điền ngành này khi thêm
    @GetMapping("/student/my-major")
    public APIResponse<MajorResponse> getMyMajor() {
        return APIResponse.<MajorResponse>builder()
                .code(1000)
                .data(studentService.getMyMajor())
                .build();
    }

    // Dropdown "Tất cả khóa": các khóa đang có sinh viên trong học kỳ (semesterId bỏ trống -> kỳ hiện tại), sắp tăng dần
    @GetMapping("/student/batch")
    public APIResponse<List<String>> getBatches(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "majorId", required = false) UUID majorId) {
        return APIResponse.<List<String>>builder()
                .code(1000)
                .data(studentService.getBatches(semesterId, majorId))
                .build();
    }

    // Tất cả khóa của mọi sinh viên trong hệ thống (không theo học kỳ, không lọc phạm vi ngành), sắp tăng dần
    @GetMapping("/student/batch/all")
    public APIResponse<List<String>> getAllBatches() {
        return APIResponse.<List<String>>builder()
                .code(1000)
                .data(studentService.getAllBatches())
                .build();
    }

    // Sửa thông tin sinh viên (7 trường như form thêm trừ Ngành, không sửa trạng thái tài khoản).
    // Không đổi gì -> 1103, HTTP 200 để FE báo vàng
    @PutMapping({"/student/{publicId}", "/api/students/{publicId}"})
    public APIResponse<Void> updateStudent(@PathVariable(name = "publicId") String publicId,
                                           @RequestBody StudentUpdateRequest request) {
        StudentCreationResult result = studentService.updateStudent(publicId, request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }

    // Xóa sinh viên TBM import nhầm khỏi học kỳ semesterId (chỉ khi chưa đăng ký GVHD / đề tài).
    // Không còn đề tài ở kỳ khác -> xóa hẳn hồ sơ + tài khoản; còn đề tài ở kỳ trước -> khóa đăng nhập
    @DeleteMapping({"/student/{publicId}", "/api/students/{publicId}"})
    public APIResponse<Void> deleteStudent(@PathVariable(name = "publicId") String publicId,
                                           @RequestParam(name = "semesterId", required = false) UUID semesterId) {
        return APIResponse.<Void>builder()
                .code(1000)
                .message(studentService.deleteStudent(publicId, semesterId))
                .build();
    }

//============================================= ADMIN =============================================


// Màn hình Admin quản lý tài khoản sinh viên (admin/accounts-students): mọi sinh viên trong hệ thống, không theo học kỳ.
// Ví dụ: /student/account?keyword=đức&batch=K65&majorId=<publicId ngành>&status=true&page=0&size=10&sort=name,asc
// status: true = Hoạt động, false = Không hoạt động, bỏ trống = tất cả
// sort: studentCode | name | email | majorName | className | batch | accountStatus
    @GetMapping("/student/account")
    public APIResponse<Page<StudentAccountResponse>> getAllStudentAccounts(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "batch", required = false) String batch,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "status", required = false) Boolean status,
            @PageableDefault(size = 10) Pageable pageable) {
        return APIResponse.<Page<StudentAccountResponse>>builder()
                .code(1000)
                .data(studentService.getAllStudentAccounts(keyword, batch, majorId, status, pageable))
                .build();
    }

    // Admin xuất Excel tài khoản sinh viên theo đúng bộ lọc + sort của GET /student/account, không phân trang.
    // Ví dụ: /student/account/export?keyword=đức&batch=K65&majorId=<publicId ngành>&status=true&sort=name,asc
    // Ngoại lệ của quy ước APIResponse: trả thẳng file; lỗi vẫn trả APIResponse qua GlobalException
    @GetMapping("/student/account/export")
    public ResponseEntity<byte[]> exportStudentAccounts(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "batch", required = false) String batch,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "status", required = false) Boolean status,
            Sort sort) {
        byte[] file = studentService.exportStudentAccounts(keyword, batch, majorId, status, sort);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(ACCOUNT_EXPORT_FILE_NAME).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }

    // Admin thêm thủ công 1 tài khoản sinh viên (8 trường như form của TBM), không gắn vào học kỳ nào.
    // Mã SV / email / SĐT đã có -> 3014 kèm danh sách trường bị trùng
    @PostMapping("/student/account")
    public APIResponse<Void> createStudentAccount(@RequestBody StudentCreationRequest request) {
        return APIResponse.<Void>builder()
                .code(1000)
                .message(studentService.createStudentAccount(request))
                .build();
    }

    // Admin import Excel (cùng file mẫu với TBM) chỉ để tạo tài khoản, không gắn học kỳ. Luôn trả 200 kèm kết quả từng dòng
    @PostMapping(value = "/student/account/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<StudentImportResponse> importStudentAccounts(@RequestPart("file") MultipartFile file) {
        return APIResponse.<StudentImportResponse>builder()
                .code(1000)
                .message("Xử lý file import hoàn tất")
                .data(studentService.importStudentAccounts(file))
                .build();
    }

    // Admin bấm bút chì: sửa 8 trường (có Ngành) + mở / khóa tài khoản (accountStatus null = giữ nguyên).
    // Đổi ngành khi sinh viên đang làm đồ án -> 3033. Không đổi gì -> 1103, HTTP 200 để FE báo vàng
    @PutMapping("/student/account/{publicId}")
    public APIResponse<Void> updateStudentAccount(@PathVariable(name = "publicId") String publicId,
                                                  @RequestBody StudentAccountUpdateRequest request) {
        StudentCreationResult result = studentService.updateStudentAccount(publicId, request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }

    // Popup chi tiết khi Admin bấm vào 1 sinh viên trên màn hình quản lý tài khoản (admin/accounts-students)
    // Trả về: Họ và tên, Mã SV, Bộ môn, Lớp / Khóa, Email, SĐT, Trạng thái tài khoản
    @GetMapping("/student/account/{publicId}")
    public APIResponse<StudentDetailResponse> getStudentAccountDetail(@PathVariable(name = "publicId") String publicId) {
        return APIResponse.<StudentDetailResponse>builder()
                .code(1000)
                .data(studentService.getStudentAccountDetail(publicId))
                .build();
    }

    // Admin bấm icon thùng rác trên màn hình quản lý tài khoản. Không theo học kỳ, khác DELETE /student/{publicId} của TBM:
    // chưa có thesis_topic -> xóa hẳn hồ sơ + tài khoản; đã có -> chỉ khóa tài khoản. Message cho biết đã làm gì
    @DeleteMapping("/student/account/{publicId}")
    public APIResponse<Void> deleteStudentAccount(@PathVariable(name = "publicId") String publicId) {
        return APIResponse.<Void>builder()
                .code(1000)
                .message(studentService.deleteStudentAccount(publicId))
                .build();
    }

}
