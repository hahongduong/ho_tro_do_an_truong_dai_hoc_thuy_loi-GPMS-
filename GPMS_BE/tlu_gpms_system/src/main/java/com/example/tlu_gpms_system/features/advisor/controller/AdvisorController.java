package com.example.tlu_gpms_system.features.advisor.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.common.utils.excel.ExcelTemplateHelper;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.request.AssignAdvisorsRequest;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.dto.response.TeacherImportResponse;
import com.example.tlu_gpms_system.features.advisor.service.AdvisorService;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorPayloadParser;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * REST Controller tiếp nhận các yêu cầu HTTP liên quan đến Giảng viên hướng dẫn (Advisor) trong học kỳ:
 * <ul>
 *     <li>GET /semesters/{semesterId}/advisors, /api/advisors - Lấy danh sách GVHD trong kỳ</li>
 *     <li>POST /semesters/{semesterId}/advisors, /api/advisors/assign - Phân công GV làm GVHD kỳ này</li>
 *     <li>POST /semesters/{semesterId}/advisors/import-excel, /api/advisors/import-excel - Import Excel danh sách GVHD kỳ này</li>
 *     <li>GET /api/advisors/import/template - Tải file Excel mẫu import GVHD (.xlsx)</li>
 *     <li>GET /api/advisors/export, /semesters/{semesterId}/advisors/export - Xuất danh sách GVHD ra file .xlsx</li>
 *     <li>POST /api/advisors/finalize, /semesters/{semesterId}/advisors/finalize - Chốt danh sách GVHD và lưu vào thesis_topic</li>
 *     <li>GET /semesters/{semesterId}/advisor-quotas - Lấy hạn mức theo chức danh khoa học của kỳ</li>
 *     <li>PUT /semesters/{semesterId}/advisor-quotas - Lưu hạn mức theo chức danh khoa học của kỳ</li>
 *     <li>PUT /semesters/{semesterId}/advisors/{teacherId}/quota - Sửa hạn mức cho 1 GVHD cụ thể trong kỳ</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
public class AdvisorController {

    private static final String ADVISOR_TEMPLATE_FILE_NAME = "mau_import_gvhd.xlsx";
    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final AdvisorService advisorService;
    private final AdvisorAssignmentService advisorAssignmentService;

    /**
     * API lấy danh sách giảng viên hướng dẫn đã được phân công trong học kỳ kèm hạn mức và thông tin chi tiết.
     */
    @GetMapping({"/semesters/{semesterId}/advisors", "/api/advisors"})
    public APIResponse<List<SemesterAdvisorResponse>> getAssignedAdvisors(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @RequestParam(name = "keyword", required = false) String keyword
    ) {
        String semesterId = pathSemesterId != null ? pathSemesterId : paramSemesterId;
        return APIResponse.<List<SemesterAdvisorResponse>>builder()
                .code(1000)
                .message("Lấy danh sách giáo viên hướng dẫn trong kỳ thành công")
                .data(advisorService.getAssignedAdvisors(semesterId, keyword))
                .build();
    }

    /**
     * Tải file Excel mẫu Import Giảng viên hướng dẫn (.xlsx).
     * 8 cột chuẩn sinh bằng Apache POI.
     */
    @GetMapping({"/api/advisors/import/template", "/semesters/advisors/import/template", "/semesters/{semesterId}/advisors/import/template"})
    public ResponseEntity<byte[]> getImportTemplate() {
        byte[] file = ExcelTemplateHelper.generateSupervisorImportTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(ADVISOR_TEMPLATE_FILE_NAME).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }

    /**
     * Xuất danh sách Giảng viên hướng dẫn trong học kỳ ra file Excel (.xlsx) bằng Apache POI.
     * 10 cột gồm: STT, Mã GV, Học vị, Họ và tên, Email, Đơn vị / Bộ môn, Hạn mức tối đa, Đã phân công, Còn lại, Trạng thái.
     */
    @GetMapping({"/api/advisors/export", "/semesters/{semesterId}/advisors/export"})
    public ResponseEntity<byte[]> exportAdvisors(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "department", required = false) String department,
            @RequestParam(name = "unitType", required = false) String unitType,
            @RequestParam(name = "status", required = false) String status
    ) {
        String semesterId = pathSemesterId != null ? pathSemesterId : paramSemesterId;
        byte[] file = advisorService.exportSupervisors(semesterId, keyword, department, unitType, status);
        String filename = String.format("danh_sach_gvhd_%s.xlsx", semesterId != null ? semesterId : "hoc_ky");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(MediaType.parseMediaType(XLSX_CONTENT_TYPE))
                .body(file);
    }

    /**
     * API phân công danh sách giảng viên làm GVHD trong học kỳ.
     * Tự động áp dụng hạn mức Quota mặc định theo chức danh (academic_title_id) và loại đơn vị (trong/ngoài trường).
     */
    @PostMapping({"/semesters/{semesterId}/advisors", "/api/advisors/assign"})
    public APIResponse<Void> assignAdvisors(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @RequestBody @Valid AssignAdvisorsRequest request
    ) {
        // @RequestBody bắt buộc nên request luôn khác null (thiếu body -> 400 trước khi vào method)
        String semesterId = pathSemesterId != null
                ? pathSemesterId
                : (paramSemesterId != null ? paramSemesterId : request.getSemesterId());
        advisorService.assignAdvisors(semesterId, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cấu hình danh sách giáo viên hướng dẫn thành công")
                .build();
    }

    /**
     * Chốt danh sách GVHD chính thức cho học kỳ:
     * Duyệt toàn bộ sinh viên đã được duyệt/phân công GVHD trong học kỳ và thực hiện lưu thông tin
     * teacher_id, student_id, semester_id và topic_name (tên đề tài dự kiến lúc đăng ký) vào bảng thesis_topic.
     */
    @PostMapping({"/api/advisors/finalize", "/semesters/{semesterId}/advisors/finalize"})
    public APIResponse<Void> finalizeAdvisors(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @RequestBody(required = false) Map<String, Object> payload
    ) {
        String semesterId = pathSemesterId != null ? pathSemesterId : paramSemesterId;
        // Body {"semesterId": null} nghĩa là không chọn học kỳ -> giữ null để service dùng kỳ hiện tại (không đổi thành chuỗi "null")
        if ((semesterId == null || semesterId.isBlank()) && payload != null && payload.get("semesterId") != null) {
            semesterId = String.valueOf(payload.get("semesterId"));
        }
        advisorAssignmentService.finalizeSupervisors(semesterId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Chốt danh sách giảng viên hướng dẫn thành công")
                .build();
    }

    /**
     * API import danh sách giảng viên hướng dẫn vào học kỳ từ file Excel (.xlsx).
     */
    @PostMapping(value = {"/semesters/{semesterId}/advisors/import-excel", "/api/advisors/import-excel"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<TeacherImportResponse> importAdvisorsExcel(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @RequestParam("file") MultipartFile file
    ) {
        String semesterId = pathSemesterId != null ? pathSemesterId : paramSemesterId;
        TeacherImportResponse response = advisorService.importAdvisorsExcel(semesterId, file);
        return APIResponse.<TeacherImportResponse>builder()
                .code(1000)
                .message("Nhập danh sách giáo viên hướng dẫn từ Excel hoàn tất")
                .data(response)
                .build();
    }

    /**
     * API lấy danh sách cấu hình hạn mức sinh viên hướng dẫn theo chức danh khoa học của kỳ.
     */
    @GetMapping({"/semesters/{semesterId}/advisor-quotas", "/api/advisors/quotas"})
    public APIResponse<List<AdvisorTitleQuotaDTO>> getAdvisorTitleQuotas(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @RequestParam(name = "majorId", required = false) String majorId
    ) {
        String semesterId = pathSemesterId != null ? pathSemesterId : paramSemesterId;
        return APIResponse.<List<AdvisorTitleQuotaDTO>>builder()
                .code(1000)
                .message("Lấy thiết lập hạn mức theo chức danh thành công")
                .data(advisorService.getAdvisorTitleQuotas(semesterId, majorId))
                .build();
    }

    /**
     * API lưu/cập nhật cấu hình hạn mức hướng dẫn theo chức danh khoa học của kỳ.
     */
    @PutMapping({"/semesters/{semesterId}/advisor-quotas", "/api/advisors/quotas"})
    public APIResponse<List<AdvisorTitleQuotaDTO>> saveAdvisorTitleQuotas(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @RequestParam(name = "majorId", required = false) String majorId,
            @RequestBody(required = false) Object payload
    ) {
        String semesterId = pathSemesterId != null ? pathSemesterId : paramSemesterId;
        List<AdvisorTitleQuotaDTO> list = AdvisorPayloadParser.extractAdvisorTitleQuotaList(payload);
        List<AdvisorTitleQuotaDTO> saved = advisorService.saveAdvisorTitleQuotas(semesterId, majorId, list);
        return APIResponse.<List<AdvisorTitleQuotaDTO>>builder()
                .code(1000)
                .message("Lưu thiết lập hạn mức theo chức danh thành công")
                .data(saved)
                .build();
    }

    /**
     * API cập nhật số lượng sinh viên hướng dẫn tối đa cho một giảng viên cụ thể trong học kỳ.
     */
    @PutMapping({"/semesters/{semesterId}/advisors/{teacherId}/quota", "/api/advisors/{teacherId}/quota"})
    public APIResponse<SemesterAdvisorResponse> updateAdvisorQuota(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @PathVariable("teacherId") String teacherId,
            @RequestBody(required = false) Object payload
    ) {
        String semesterId = pathSemesterId != null ? pathSemesterId : paramSemesterId;
        Integer maxStudents = AdvisorPayloadParser.extractMaxStudents(payload);
        SemesterAdvisorResponse response = advisorService.updateAdvisorQuota(semesterId, teacherId, maxStudents);
        return APIResponse.<SemesterAdvisorResponse>builder()
                .code(1000)
                .message("Cập nhật hạn mức hướng dẫn cho giáo viên thành công")
                .data(response)
                .build();
    }

    /**
     * API loại bỏ giảng viên khỏi danh sách GVHD của học kỳ.
     * Ràng buộc: Giảng viên chưa có sinh viên đăng ký hoặc phân công hướng dẫn trong kỳ.
     */
    @DeleteMapping({"/semesters/{semesterId}/advisors/{teacherId}", "/api/advisors/{teacherId}"})
    public APIResponse<Void> removeAdvisor(
            @PathVariable(name = "semesterId", required = false) String pathSemesterId,
            @RequestParam(name = "semesterId", required = false) String paramSemesterId,
            @PathVariable("teacherId") String teacherId
    ) {
        String semesterId = pathSemesterId != null ? pathSemesterId : paramSemesterId;
        advisorService.removeAdvisor(semesterId, teacherId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công")
                .build();
    }

    /**
     * Alias API loại bỏ giảng viên theo ID phân công (advisorId).
     */
    @DeleteMapping({"/semesters/advisors/{advisorId}", "/api/advisors/by-id/{advisorId}"})
    public APIResponse<Void> removeAdvisorById(
            @PathVariable("advisorId") String advisorId
    ) {
        advisorService.removeAdvisorById(advisorId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Loại bỏ giảng viên hướng dẫn khỏi học kỳ thành công")
                .build();
    }
}
