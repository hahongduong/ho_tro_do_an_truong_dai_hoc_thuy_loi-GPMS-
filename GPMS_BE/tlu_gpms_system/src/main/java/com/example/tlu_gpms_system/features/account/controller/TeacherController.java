package com.example.tlu_gpms_system.features.account.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.common.utils.excel.ExcelTemplateHelper;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherCreationRequest;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherMyInfoUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.request.TeacherUpdateRequest;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherCreationResult;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherMyInfoResponse;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.service.TeacherService;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorPayloadParser;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import feign.Body;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * REST Controller cho màn hình Quản lý giáo viên (/department/lecturers) và danh mục giáo viên.
 * Hỗ trợ cả 2 bộ prefix URI (/teacher và /api/teachers) theo chuẩn API Contract.
 */
@RestController
@RequiredArgsConstructor
public class TeacherController {

    private static final String TEACHER_TEMPLATE_FILE_NAME = "mau_import_giang_vien.xlsx";
    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final TeacherService teacherService;
    private final AdvisorService advisorService;

    /**
     * Lấy danh sách toàn bộ giáo viên hệ thống (có phân trang, tìm kiếm, lọc theo ngành, lọc đơn vị trong/ngoài trường).
     * Mặc định sắp xếp giảng viên mới nhất lên đầu (id DESC).
     */
    @GetMapping({"/teacher", "/api/teachers"})
    public APIResponse<Page<TeacherResponse>> getAllTeachers(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "unitType", required = false) String unitType,
            @RequestParam(name = "isAssigned", required = false) Boolean isAssigned,
            @PageableDefault(size = 15, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return APIResponse.<Page<TeacherResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giảng viên thành công")
                .data(teacherService.getAllTeachers(semesterId, keyword, majorId, unitType, isAssigned, pageable))
                .build();
    }

    /**
     * Lấy toàn bộ danh sách giáo viên hệ thống không phân trang (có tìm kiếm, lọc theo ngành, lọc đơn vị trong/ngoài trường).
     */
    @GetMapping({"/teacher/all", "/api/teachers/all"})
    public APIResponse<List<TeacherResponse>> getAllTeachersList(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "unitType", required = false) String unitType,
            @RequestParam(name = "isAssigned", required = false) Boolean isAssigned) {
        return APIResponse.<List<TeacherResponse>>builder()
                .code(1000)
                .message("Lấy toàn bộ danh sách giảng viên thành công")
                .data(teacherService.getAllTeachersList(semesterId, keyword, majorId, unitType, isAssigned))
                .build();
    }

    /**
     * Xuất danh sách giảng viên ra file Excel (.xlsx), cùng bộ lọc với GET /teacher/all
     * (học kỳ, từ khóa, ngành, trong/ngoài trường, trạng thái phân công).
     */
    @GetMapping({"/teacher/export", "/api/teachers/export"})
    public ResponseEntity<byte[]> exportTeachers(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "majorId", required = false) UUID majorId,
            @RequestParam(name = "unitType", required = false) String unitType,
            @RequestParam(name = "isAssigned", required = false) Boolean isAssigned) {
        byte[] file = teacherService.exportTeachers(semesterId, keyword, majorId, unitType, isAssigned);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("danh_sach_giang_vien.xlsx").build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }

    /**
     * Thêm mới 1 giáo viên thủ công.
     */
    @PostMapping({"/teacher", "/api/teachers"})
    public APIResponse<Void> createTeacher(@RequestBody @Valid TeacherCreationRequest request) {
        TeacherCreationResult result = teacherService.createTeacher(request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }

    /**
     * Xem thông tin chi tiết 1 giáo viên theo publicId hoặc ID.
     */
    @GetMapping({"/teacher/{publicId}", "/api/teachers/{publicId}"})
    public APIResponse<TeacherResponse> getTeacher(@PathVariable("publicId") String publicId) {
        UUID uuid;
        try {
            uuid = UUID.fromString(publicId);
        } catch (IllegalArgumentException e) {
            // Nếu truyền ID dạng số
            long id;
            try {
                id = Long.parseLong(publicId);
            } catch (NumberFormatException ex) {
                // Không phải UUID cũng không phải số -> yêu cầu không hợp lệ (400) thay vì lỗi hệ thống (500)
                throw new AppException(ErrorCode.INVALID_REQUEST);
            }
            return APIResponse.<TeacherResponse>builder()
                    .code(1000)
                    .message("Lấy thông tin chi tiết giáo viên thành công")
                    .data(teacherService.getTeacherById(id))
                    .build();
        }
        return APIResponse.<TeacherResponse>builder()
                .code(1000)
                .message("Lấy thông tin chi tiết giáo viên thành công")
                .data(teacherService.getTeacher(uuid))
                .build();
    }

    /**
     * Cập nhật thông tin giảng viên (PUT /api/teachers/{id} hoặc PUT /teacher/{id}).
     * Cho phép sửa teacherCode, firstName, lastName, email, phone, academicTitleId, organization, majorId.
     */
    @PutMapping({"/teacher/{id}", "/api/teachers/{id}"})
    public APIResponse<Void> updateTeacher(
            @PathVariable("id") String id,
            @RequestBody @Valid TeacherUpdateRequest request) {
        teacherService.updateTeacher(id, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật thông tin giảng viên thành công")
                .build();
    }

    /**
     * Xóa giảng viên (DELETE /api/teachers/{id} hoặc DELETE /teacher/{id}).
     * Kiểm tra ràng buộc nếu giảng viên đang có sinh viên hướng dẫn hoặc dữ liệu liên quan sẽ throw exception.
     */
    @DeleteMapping({"/teacher/{id}", "/api/teachers/{id}"})
    public APIResponse<Void> deleteTeacher(@PathVariable("id") String id) {
        teacherService.deleteTeacher(id);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Xóa giảng viên thành công")
                .build();
    }

    /**
     * Tải file Excel mẫu Import Giảng viên (.xlsx).
     * 8 cột: Mã giảng viên, Họ và tên đệm, Tên, Email, Số điện thoại, Đơn vị công tác, Ngành, Học hàm/Học vị.
     */
    @GetMapping({"/teacher/import/template", "/api/teachers/import/template"})
    public ResponseEntity<byte[]> getImportTemplate() {
        byte[] file = ExcelTemplateHelper.generateTeacherImportTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(TEACHER_TEMPLATE_FILE_NAME).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }

    /**
     * Sửa hạn mức mặc định của giáo viên (cập nhật hạn mức trong học kỳ đang diễn ra).
     */
    @PatchMapping({"/teacher/{publicId}/amount", "/api/teachers/{publicId}/amount"})
    public APIResponse<SemesterAdvisorResponse> updateTeacherAmount(
            @PathVariable("publicId") UUID publicId,
            @RequestBody(required = false) Object payload
    ) {
        Integer amount = AdvisorPayloadParser.extractMaxStudents(payload);
        SemesterAdvisorResponse response = advisorService.updateAdvisorQuota(null, publicId.toString(), amount);
        return APIResponse.<SemesterAdvisorResponse>builder()
                .code(1000)
                .message("Cập nhật số lượng hướng dẫn thành công")
                .data(response)
                .build();
    }

    /**
     * Import Excel danh sách giáo viên hệ thống.
     */
    @PostMapping(value = {"/teacher/import", "/api/teachers/import"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<TeacherImportResponse> importTeachers(
            @RequestPart("file") MultipartFile file) {
        return APIResponse.<TeacherImportResponse>builder()
                .code(1000)
                .message("Xử lý file import hoàn tất")
                .data(teacherService.importTeachers(file))
                .build();
    }

    /**
     * Lấy danh sách giáo viên khả dụng (chưa phân công làm GVHD trong kỳ).
     */
    @GetMapping({"/teacher/available", "/api/teachers/available"})
    public APIResponse<List<TeacherResponse>> getAvailableTeachers(
            @RequestParam(name = "semesterId", required = false) UUID semesterId,
            @RequestParam(name = "keyword", required = false) String keyword) {
        return APIResponse.<List<TeacherResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giáo viên khả dụng thành công")
                .data(teacherService.getAvailableTeachers(semesterId, keyword))
                .build();
    }

    /**
     * Lấy danh mục học hàm, học vị (ThS., TS., PGS.TS., GS.TS.).
     */
    @GetMapping({"/teacher/academic-titles", "/api/teachers/academic-titles"})
    public APIResponse<List<AcademicTitle>> getAcademicTitles() {
        return APIResponse.<List<AcademicTitle>>builder()
                .code(1000)
                .message("Lấy danh mục học hàm, học vị thành công")
                .data(teacherService.getAcademicTitles())
                .build();
    }

    /**
     * Lấy ngành mà người dùng hiện tại (Trưởng bộ môn) đang phụ trách quản lý.
     */
    @GetMapping({"/teacher/managed-major", "/api/teachers/managed-major"})
    public APIResponse<MajorResponse> getManagedMajor() {
        return APIResponse.<MajorResponse>builder()
                .code(1000)
                .message("Lấy ngành phụ trách thành công")
                .data(teacherService.getManagedMajor())
                .build();
    }

    // Giáo viên tự xem thông tin của mình: mã GV, học hàm học vị, họ tên, email, SĐT, đơn vị công tác, Bộ môn, Khoa
    @GetMapping("/teacher/my-info")
    public APIResponse<TeacherMyInfoResponse> getMyInfo() {
        return APIResponse.<TeacherMyInfoResponse>builder()
                .code(1000)
                .data(teacherService.getMyInfo())
                .build();
    }

    // Giáo viên / TBM tự sửa Họ, Tên, Số điện thoại. Không đổi gì -> 1104, HTTP 200 để FE báo vàng
    @PutMapping("/teacher/my-info")
    public APIResponse<Void> updateMyInfo(@RequestBody TeacherMyInfoUpdateRequest request) {
        TeacherCreationResult result = teacherService.updateMyInfo(request);
        return APIResponse.<Void>builder()
                .code(result.getCode())
                .message(result.getMessage())
                .build();
    }
}
