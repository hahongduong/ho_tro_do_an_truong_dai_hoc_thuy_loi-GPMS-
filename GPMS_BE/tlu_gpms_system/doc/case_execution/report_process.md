# Kế hoạch triển khai Giai đoạn 4: Thực hiện Đồ án, Phiếu theo dõi tiến độ & Báo cáo Final

Tài liệu tham chiếu: [GD2_LamDoAn.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/GD2_LamDoAn.md#L272-L417) và [Tong_Quan_3GDoan.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/Tong_Quan_3GDoan.md#L184-L203).

---

## 1. Kiến trúc & Phạm vi triển khai

Toàn bộ nghiệp vụ Giai đoạn 4 được đặt trong module `features/report/`, tuân thủ kiến trúc **Modular Monolith** của dự án:
- Giao tiếp liên feature qua Service interface: `ThesisTopicService` (không inject trực tiếp `ThesisTopicRepository` trong `features/report`), `AuthenticationService`, `TeacherService`, `SemesterService`, `DeadlineCheckService`, `NotificationService`, `CloudinaryFunction`.
- Tái sử dụng [DocumentFileValidator.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/common/utils/file/DocumentFileValidator.java) để kiểm tra file tải lên (`.doc`, `.docx`, `.pdf`, `< 10 MB`) và [OutlineDeadlineHelper.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/service/helper/OutlineDeadlineHelper.java) (hoặc helper tương đương) để trích xuất snapshot mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI`.

```mermaid
flowchart TD
    subgraph Pha1["Pha 1: GVHD chính nộp Phiếu tiến độ (POST /report/progress-report)"]
        P1["GVHD chính gửi topicPublicId + file + supervisorNote"] --> P2["Kiểm tra: GVHD chính (coLecturer bị chặn FORBIDDEN)"]
        P2 --> P3["Kiểm tra: topic.status == IN_PROGRESS & currentStage == STAGE_3_OUTLINE_APPROVED"]
        P3 --> P4["Kiểm tra mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI:<br/>startDate <= now <= endDate & status != COMPLETED (cho phép cả EXTENDED)"]
        P4 --> P5["Validate file (.doc/.docx/.pdf, < 10MB) & Upload Cloudinary"]
        P5 --> P6["Tạo mới hoặc cập nhật ThesisProgressReport (1-1 với topic) & Gửi SSE cho SV"]
    end

    subgraph Pha2["Pha 2: Sinh viên nộp Báo cáo Final (POST /report/submit)"]
        S1["SV gửi file Báo cáo Final"] --> S2["Kiểm tra: Chủ đề tài, status == IN_PROGRESS, currentStage >= STAGE_3_OUTLINE_APPROVED"]
        S2 --> S3["Kiểm tra mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI đang mở nộp:<br/>startDate <= now <= endDate & status != EXTENDED, COMPLETED"]
        S3 --> S4["Kiểm tra FinalReport chưa nộp hoặc thuộc {PENDING, REQUEST_CHANGES}"]
        S4 --> S5["Validate file & Upload Cloudinary -> Lưu ThesisFinalReport + ThesisFinalReportHistory (PENDING) & Gửi SSE cho GVHD"]
    end

    subgraph Pha3["Pha 3: GVHD chính thẩm định Báo cáo & Đạo văn (PUT /report/{publicId}/review)"]
        R1["GVHD chính gửi decision + plagiarismRate + plagiarismFile + feedback"] --> R2["Kiểm tra: GVHD chính, topic IN_PROGRESS, report.status == PENDING"]
        R2 --> R3["Kiểm tra điều kiện tiên quyết: Đã nộp ThesisProgressReport"]
        R3 --> R4["Validate 0 <= plagiarismRate <= 100 & plagiarismFile (.doc/.docx/.pdf, < 10MB)"]
        R4 --> R5{"Kiểm tra hạn chấm<br/>(startDate <= now <= endDate & != COMPLETED)"}
        R5 -- "Thời gian nộp (!= EXTENDED)" --> R6["Chỉ nhận APPROVED hoặc REQUEST_CHANGES"]
        R5 -- "Gia hạn chấm (== EXTENDED)" --> R7["Chỉ nhận APPROVED hoặc REJECTED"]
        R6 --> R8["Upload plagiarismFile, cập nhật History & FinalReport"]
        R7 --> R8
        R8 --> R9["APPROVED -> STAGE_4_REPORT_APPROVED<br/>REQUEST_CHANGES -> giữ STAGE_3_OUTLINE_APPROVED<br/>REJECTED -> topic DISQUALIFIED"]
    end

    subgraph Pha4["Pha 4: Job tự động quét quá hạn nộp Báo cáo (StageDeadlineSchedule)"]
        J1["Quét kỳ ONGOING khi mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI đã đóng với SV"] --> J2["Lấy ThesisTopic ở STAGE_3_OUTLINE_APPROVED & status == IN_PROGRESS"]
        J2 --> J3{"Trạng thái ThesisFinalReport?"}
        J3 -- "PENDING hoặc APPROVED" --> J4["Ưu tiên 1: Bỏ qua hoàn toàn (kể cả khi GVHD chưa nộp phiếu tiến độ)"]
        J3 -- "Chưa nộp (null) hoặc REQUEST_CHANGES" --> J5["Ưu tiên 2: Nếu REQUEST_CHANGES -> REJECTED;<br/>topic.status = DISQUALIFIED & Gửi SSE cho SV"]
    end
```

---

## 2. Chi tiết từng bước triển khai trong Code

### Bước 1: Bổ sung mã lỗi vào [ErrorCode.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/configuration/exception/ErrorCode.java)
Thêm nhóm mã lỗi GĐ 4 theo đúng bảng đã chốt trong tài liệu (`4000` cho validation và `3089`–`3099` cho business logic):
- **Validation (`4000`, `HttpStatus.BAD_REQUEST`)**:
  - `REPORT_FILE_EMPTY`: *"File tải lên không được để trống"*
  - `REPORT_FILE_INVALID_FORMAT`: *"File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf"*
  - `REPORT_FILE_TOO_LARGE`: *"File tải lên phải nhỏ hơn 10MB"*
  - `FINAL_REPORT_DECISION_NULL`: *"Vui lòng chọn kết quả thẩm định báo cáo"*
  - `PLAGIARISM_RATE_REQUIRED`: *"Vui lòng nhập tỷ lệ đạo văn"*
  - `PLAGIARISM_RATE_INVALID`: *"Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100%"*
- **Business Logic (`3089`–`3099`)**:
  - `THESIS_FINAL_REPORT_NOT_FOUND(3089, "Không tìm thấy báo cáo Final của đề tài", HttpStatus.NOT_FOUND)`
  - `REPORT_STAGE_INVALID(3090, "Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo", HttpStatus.CONFLICT)`
  - `FINAL_REPORT_ALREADY_FINALIZED(3091, "Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại", HttpStatus.CONFLICT)`
  - `FINAL_REPORT_NOT_PENDING(3092, "Báo cáo không ở trạng thái chờ thẩm định", HttpStatus.CONFLICT)`
  - `PROGRESS_REPORT_NOT_SUBMITTED(3093, "GVHD chưa nộp phiếu theo dõi tiến độ cho đề tài này", HttpStatus.CONFLICT)`
  - `REPORT_DEADLINE_NOT_FOUND(3094, "Chưa cấu hình thời hạn nộp báo cáo cho học kỳ này", HttpStatus.NOT_FOUND)`
  - `FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED(3095, "Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc", HttpStatus.FORBIDDEN)`
  - `PROGRESS_REPORT_DEADLINE_CLOSED(3096, "Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc", HttpStatus.FORBIDDEN)`
  - `FINAL_REPORT_GRADING_CLOSED(3097, "Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn", HttpStatus.FORBIDDEN)`
  - `FINAL_REPORT_DECISION_INVALID_IN_SUBMISSION_PERIOD(3098, "Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)", HttpStatus.BAD_REQUEST)`
  - `FINAL_REPORT_DECISION_INVALID_IN_GRADING_PERIOD(3099, "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)", HttpStatus.BAD_REQUEST)`

---

### Bước 2: Mở rộng `ThesisTopicRepository` & `ThesisTopicService` (`features/outline/`)
Để module `features/report/` truy cập `ThesisTopic` qua `ThesisTopicService` (đúng quy tắc Modular Monolith, không inject `ThesisTopicRepository` sang `report`):
1. **[ThesisTopicRepository.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/repository/ThesisTopicRepository.java)**:
   - Thêm `findStage3TopicsForReportScan(@Param("semesterId") Long semesterId)`: lấy các đề tài trong học kỳ có `currentStage = STAGE_3_OUTLINE_APPROVED` và `status = IN_PROGRESS` (kèm `JOIN FETCH student`, `account`, `semester`).
   - Thêm `findForSupervisorInSemester(@Param("teacherId") Long teacherId, @Param("semesterPublicId") UUID semesterPublicId)`: lấy các đề tài trong kỳ mà giảng viên là GVHD chính (`lecturer`) hoặc đồng hướng dẫn (`coLecturer`) để GVHD xem danh sách sinh viên ở GĐ 4 kể cả khi sinh viên chưa nộp báo cáo.
2. **[ThesisTopicService.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/service/ThesisTopicService.java) & [ThesisTopicServiceImpl.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisTopicServiceImpl.java)**:
   - Bổ sung các method ủy quyền:
     - `Optional<ThesisTopic> getTopicByPublicId(UUID publicId)`
     - `Optional<ThesisTopic> getTopicByStudentAccountIdAndSemesterId(Long accountId, Long semesterId)`
     - `List<ThesisTopic> getStage3TopicsForReportScan(Long semesterId)`
     - `List<ThesisTopic> getTopicsForSupervisorInSemester(Long teacherId, UUID semesterPublicId)`

---

### Bước 3: Kiểm tra Entity & Tạo tầng Repository (`features/report/`)
1. **Kiểm tra 3 Entity có sẵn trong `features/report/entity/`**:
   - [ThesisProgressReport.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/report/entity/ThesisProgressReport.java), [ThesisFinalReport.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/report/entity/ThesisFinalReport.java), [ThesisFinalReportHistory.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/report/entity/ThesisFinalReportHistory.java): thêm `@FieldDefaults(level = AccessLevel.PRIVATE)` theo chuẩn convention Entity của dự án (giữ nguyên tên bảng và các cột hiện có).
2. **Tạo 3 Repository trong `features/report/repository/`**:
   - `ThesisProgressReportRepository.java`:
     - `Optional<ThesisProgressReport> findByThesisTopicId(Long thesisTopicId)` (kèm `LEFT JOIN FETCH supervisor`, `account`)
     - `List<ThesisProgressReport> findAllByThesisTopicIdIn(Collection<Long> topicIds)`
     - `boolean existsByThesisTopicId(Long thesisTopicId)`
   - `ThesisFinalReportRepository.java`:
     - `Optional<ThesisFinalReport> findByPublicId(UUID publicId)` (`JOIN FETCH` đầy đủ `thesisTopic`, `student`, `account`, `semester`, `lecturer`, `coLecturer`, `supervisor`, `deadline`)
     - `Optional<ThesisFinalReport> findByThesisTopicId(Long thesisTopicId)` (kèm `JOIN FETCH` chi tiết)
     - `List<ThesisFinalReport> findForSupervisorView(Long supervisorTeacherId, UUID semesterPublicId, FinalReportStatus status)` (lấy danh sách báo cáo mà giảng viên là `topic.lecturer` hoặc `topic.coLecturer`)
     - `List<ThesisFinalReport> findAllByThesisTopicIdIn(Collection<Long> topicIds)` (phục vụ Job quét hạn và danh sách của GVHD)
   - `ThesisFinalReportHistoryRepository.java`:
     - `List<ThesisFinalReportHistory> findAllByFinalReportIdOrderBySubmittedAtDesc(Long finalReportId)`
     - `Optional<ThesisFinalReportHistory> findFirstByFinalReportIdAndStatusOrderBySubmittedAtDesc(Long finalReportId, FinalReportStatus status)`

---

### Bước 4: Tầng DTO & Mapper (`features/report/dto/`, `features/report/mapper/`)
1. **Response DTOs (`features/report/dto/response/`)**:
   - `ThesisProgressReportResponse.java`:
     - `UUID publicId`, `UUID topicPublicId`, `UUID supervisorPublicId`, `String supervisorName`, `String progressFile`, `String supervisorNote`, `LocalDateTime submittedAt`.
   - `ThesisFinalReportHistoryResponse.java`:
     - `UUID publicId`, `String finalHistoryFile`, `Double plagiarismRate`, `String plagiarismHistoryFile`, `FinalReportStatus status`, `String statusDescription`, `String supervisorFeedback`, `LocalDateTime submittedAt`, `LocalDateTime reviewedAt`.
   - `ThesisFinalReportResponse.java` (đồng nhất cấu trúc với `ThesisOutlineResponse`):
     - Thông tin đề tài & sinh viên: `UUID publicId`, `UUID topicPublicId`, `String topicName`, `ThesisStage currentStage`, `TopicStatus topicStatus`, `String disqualificationReason`, `UUID studentPublicId`, `String studentCode`, `String studentName`.
     - Thông tin GVHD: `UUID lecturerPublicId`, `String lecturerName`, `UUID coLecturerPublicId`, `String coLecturerName`.
     - Thông tin Báo cáo Final: `String finalReportFile`, `Double plagiarismRate`, `String plagiarismFile`, `String supervisorFeedback`, `FinalReportStatus status`, `String statusDescription`, `LocalDateTime submittedAt`, `LocalDateTime reviewedAt`.
     - Thông tin Phiếu theo dõi tiến độ đính kèm: `ThesisProgressReportResponse progressReport` (hoặc `null` nếu GVHD chưa nộp).
     - Cờ quyền thao tác cho FE: `boolean canSubmitProgressReport`, `boolean canReview` (`true` khi người xem là GVHD chính).
     - Thông tin Deadline (`NOP_BAO_CAO_VA_PHIEU_THEO_DOI`): `String deadlineName`, `LocalDateTime deadlineStartDate`, `LocalDateTime deadlineEndDate`, `Boolean deadlineActive`, `String deadlineStatus`.
     - Lịch sử nộp: `List<ThesisFinalReportHistoryResponse> histories`.
2. **Mapper (`features/report/mapper/ThesisReportMapping.java`)**:
   - Dùng MapStruct `@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)` chuyển đổi `ThesisProgressReport`, `ThesisFinalReport`, `ThesisFinalReportHistory` và `ThesisTopic` + Deadline snapshot sang Response DTO.

---

### Bước 5: Tầng Service (`features/report/service/`)
Tạo `ThesisReportService.java` và `impl/ThesisReportServiceImpl.java`:

1. **Pha 1 — `submitProgressReport(UUID topicPublicId, MultipartFile file, String supervisorNote)`**:
   - `@PreAuthorize("hasAuthority('SUBMIT_PROGRESS_FORM') or hasRole('SUPERVISOR')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - Kiểm tra đề tài tồn tại (`THESIS_TOPIC_NOT_FOUND`), người gọi là **GVHD chính** (`topic.lecturer.id == currentTeacher.id`; nếu là `coLecturer` hoặc giảng viên khác $\rightarrow$ `FORBIDDEN`).
   - Kiểm tra `topic.status == IN_PROGRESS` (`TOPIC_NOT_IN_PROGRESS`), học kỳ đang `ONGOING`, và `topic.currentStage == STAGE_3_OUTLINE_APPROVED` (`REPORT_STAGE_INVALID`).
   - Kiểm tra mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` (`deadlineCheckService.getNopBaoCaoVaPhieuTheoDoiDeadline(semesterId)`): chưa cấu hình $\rightarrow$ `REPORT_DEADLINE_NOT_FOUND`; trước `startDate`, sau `endDate` hoặc `status == COMPLETED` $\rightarrow$ `PROGRESS_REPORT_DEADLINE_CLOSED` (cho phép nộp cả khi `EXTENDED`).
   - Validate file qua `DocumentFileValidator.validateDocumentFile(file, REPORT_FILE_EMPTY, REPORT_FILE_INVALID_FORMAT, REPORT_FILE_TOO_LARGE)`.
   - Upload Cloudinary $\rightarrow$ tìm hoặc tạo mới `ThesisProgressReport` theo `topic.id`, cập nhật `progressFile`, `supervisorNote`, `submittedAt = now` $\rightarrow$ lưu DB.
   - Gửi thông báo SSE cho sinh viên: *"GVHD đã nộp phiếu theo dõi tiến độ"*.

2. **Pha 2 — `submitFinalReport(MultipartFile file)`**:
   - `@PreAuthorize("hasAuthority('SUBMIT_REPORT') or hasRole('STUDENT')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - Validate file qua `DocumentFileValidator` (`REPORT_FILE_EMPTY`, `REPORT_FILE_INVALID_FORMAT`, `REPORT_FILE_TOO_LARGE`).
   - Lấy tài khoản sinh viên hiện tại và học kỳ `ONGOING`, tìm `ThesisTopic` của sinh viên (không có $\rightarrow$ `FORBIDDEN`).
   - Kiểm tra `topic.status == IN_PROGRESS` (`TOPIC_NOT_IN_PROGRESS`) và `topic.currentStage.getOrder() >= STAGE_3_OUTLINE_APPROVED.getOrder()` (`REPORT_STAGE_INVALID`).
   - Tìm `ThesisFinalReport` theo `topic.id`: nếu đã ở `APPROVED` hoặc `REJECTED` $\rightarrow$ `FINAL_REPORT_ALREADY_FINALIZED`.
   - Kiểm tra mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI`: chưa có $\rightarrow$ `REPORT_DEADLINE_NOT_FOUND`; ngoài `[startDate, endDate]` hoặc `status` là `EXTENDED` / `COMPLETED` $\rightarrow$ `FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED`.
   - Upload file lên Cloudinary $\rightarrow$ tạo mới hoặc cập nhật `ThesisFinalReport` (`supervisor = topic.getLecturer()`, `deadline` = mốc của học kỳ ở lần nộp đầu, `finalReportFile = fileUrl`, `status = PENDING`, `submittedAt = now`).
   - Tạo bản ghi `ThesisFinalReportHistory` mới (`finalHistoryFile = fileUrl`, `status = PENDING`, `submittedAt = now`).
   - Gửi thông báo SSE cho GVHD chính: *"Sinh viên đã nộp báo cáo hoàn thiện (Final Report)"*.

3. **Pha 3 — `reviewFinalReport(UUID finalReportPublicId, Double plagiarismRate, MultipartFile plagiarismFile, FinalReportStatus decision, String feedback)`**:
   - `@PreAuthorize("hasAuthority('REVIEW_REPORT') or hasRole('SUPERVISOR')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - Kiểm tra input:
     - `decision == null` $\rightarrow$ `FINAL_REPORT_DECISION_NULL`
     - `plagiarismRate == null` $\rightarrow$ `PLAGIARISM_RATE_REQUIRED`
     - `plagiarismRate < 0 || plagiarismRate > 100 || plagiarismRate.isNaN() || plagiarismRate.isInfinite()` $\rightarrow$ `PLAGIARISM_RATE_INVALID`
     - Validate `plagiarismFile` qua `DocumentFileValidator` (`REPORT_FILE_EMPTY`, `REPORT_FILE_INVALID_FORMAT`, `REPORT_FILE_TOO_LARGE`).
   - Tìm `ThesisFinalReport` theo `finalReportPublicId` (`THESIS_FINAL_REPORT_NOT_FOUND`), lấy `topic = report.getThesisTopic()`.
   - Kiểm tra người duyệt là **GVHD chính** (`topic.lecturer.id == currentTeacher.id`; nếu là `coLecturer` hoặc giảng viên khác $\rightarrow$ `FORBIDDEN`).
   - Kiểm tra `topic.status == IN_PROGRESS` (`TOPIC_NOT_IN_PROGRESS`), học kỳ đang `ONGOING`, và `report.status == FinalReportStatus.PENDING` (`FINAL_REPORT_NOT_PENDING`).
   - Kiểm tra hạn chấm (từ `report.getDeadline()`, nếu `null` thì lấy mốc học kỳ):
     - Chưa có mốc $\rightarrow$ `REPORT_DEADLINE_NOT_FOUND`.
     - `now.isBefore(startDate)` $\rightarrow$ `FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED`.
     - `now.isAfter(endDate)` hoặc `status == COMPLETED` $\rightarrow$ `FINAL_REPORT_GRADING_CLOSED`.
     - Nếu `status != EXTENDED` (thời gian nộp): chỉ nhận `APPROVED` hoặc `REQUEST_CHANGES` (khác $\rightarrow$ `FINAL_REPORT_DECISION_INVALID_IN_SUBMISSION_PERIOD`).
     - Nếu `status == EXTENDED` (thời gian chấm): chỉ nhận `APPROVED` hoặc `REJECTED` (khác $\rightarrow$ `FINAL_REPORT_DECISION_INVALID_IN_GRADING_PERIOD`).
   - Kiểm tra điều kiện tiên quyết: `thesisProgressReportRepository.existsByThesisTopicId(topic.getId())` phải `true`, nếu chưa có $\rightarrow$ `PROGRESS_REPORT_NOT_SUBMITTED`.
   - Upload `plagiarismFile` lên Cloudinary $\rightarrow$ cập nhật bản ghi `ThesisFinalReportHistory` đang `PENDING` gần nhất và bản ghi `ThesisFinalReport` chính (`plagiarismRate`, `plagiarismFile`, `supervisorFeedback`, `status = decision`, `reviewedAt = now`).
   - Rẽ nhánh cập nhật `ThesisTopic` qua `thesisTopicService.save(topic)`:
     - `APPROVED` $\rightarrow$ `topic.setCurrentStage(ThesisStage.STAGE_4_REPORT_APPROVED)`.
     - `REQUEST_CHANGES` $\rightarrow$ giữ nguyên `STAGE_3_OUTLINE_APPROVED`.
     - `REJECTED` $\rightarrow$ `topic.setStatus(TopicStatus.DISQUALIFIED)`, `topic.setDisqualificationReason("Không hoàn thành phê duyệt báo cáo đúng hạn")`.
   - Gửi thông báo SSE cho sinh viên nêu kết quả, tỷ lệ đạo văn và nhận xét của GVHD.

4. **Các hàm Xem (Read-only — `@Transactional(readOnly = true)`)**:
   - `getMyFinalReport(UUID semesterPublicId)`:
     - `@PreAuthorize("hasAuthority('VIEW_TOPIC') or hasAuthority('SUBMIT_REPORT') or hasRole('STUDENT')")`
     - Trả về thông tin báo cáo Final, lịch sử các lần nộp (`histories`, danh sách rỗng nếu chưa nộp) và phiếu theo dõi tiến độ (`progressReport`, `null` nếu chưa nộp) của sinh viên đang đăng nhập; nếu chưa nộp báo cáo vẫn trả về thông tin đề tài + deadline + `progressReport` (hoặc `null` nếu chưa có đề tài), không báo lỗi.
   - `getMyProgressReport(UUID semesterPublicId)`:
     - `@PreAuthorize("hasAuthority('VIEW_TOPIC') or hasAuthority('SUBMIT_REPORT') or hasRole('STUDENT')")`
     - Trả về `ThesisProgressReportResponse` của sinh viên (hoặc `null` nếu GVHD chưa nộp phiếu).
   - `getFinalReportsForSupervisor(UUID semesterPublicId, FinalReportStatus status)`:
     - `@PreAuthorize("hasAuthority('VIEW_REPORT') or hasRole('SUPERVISOR')")`
     - Cho phép cả GVHD chính (`topic.lecturer`) và GVHD đồng hướng dẫn (`topic.coLecturer`) xem danh sách báo cáo Final (kèm thông tin phiếu tiến độ) của các sinh viên mình hướng dẫn trong kỳ.
   - `getFinalReportDetail(UUID finalReportPublicId)`:
     - `@PreAuthorize("hasAnyRole('STUDENT', 'SUPERVISOR') or hasAnyAuthority('VIEW_TOPIC', 'SUBMIT_REPORT', 'VIEW_REPORT')")`
     - Kiểm tra người xem là sinh viên chủ đề tài, GVHD chính hoặc GVHD đồng hướng dẫn (sai người $\rightarrow$ `FORBIDDEN`), trả về chi tiết báo cáo kèm `histories` và `progressReport`.

5. **Pha 4 — `processExpiredReportSubmissionDeadlines()`**:
   - `@Transactional(rollbackFor = Exception.class)`
   - Quét các học kỳ `ONGOING` có mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` đã đóng với sinh viên (`!now.isBefore(startDate)` và (`now.isAfter(endDate)` hoặc `status` là `EXTENDED` / `COMPLETED`)).
   - Lấy danh sách đề tài `STAGE_3_OUTLINE_APPROVED` & `IN_PROGRESS` qua `thesisTopicService.getStage3TopicsForReportScan(semester.getId())`.
   - Với từng đề tài:
     - **Ưu tiên 1**: Nếu `report != null && (report.getStatus() == FinalReportStatus.PENDING || report.getStatus() == FinalReportStatus.APPROVED)` $\rightarrow$ bỏ qua hoàn toàn (kể cả khi GVHD chưa nộp Phiếu theo dõi tiến độ).
     - **Ưu tiên 2**: Nếu chưa nộp (`report == null || report.getStatus() == null`) hoặc đang `REQUEST_CHANGES`:
       - Nếu `report != null && report.getStatus() == FinalReportStatus.REQUEST_CHANGES` $\rightarrow$ chuyển `report.setStatus(FinalReportStatus.REJECTED)`, lưu `report`.
       - Chuyển `topic.setStatus(TopicStatus.DISQUALIFIED)`, `topic.setDisqualificationReason("Không hoàn thành phê duyệt báo cáo đúng hạn")`, lưu qua `thesisTopicService.save(topic)`.
       - Gửi thông báo SSE cho sinh viên của đề tài vi phạm.

---

### Bước 6: Tầng Controller & Scheduler
1. **`ThesisReportController.java` (`features/report/controller/`)**:
   - Không dùng `@RequestMapping` ở cấp class, mọi endpoint trả về `APIResponse<T>`:
     - `POST /report/progress-report` (`consumes = MediaType.MULTIPART_FORM_DATA_VALUE`): GVHD chính nộp/cập nhật phiếu theo dõi tiến độ (`@RequestParam("topicPublicId") UUID topicPublicId`, `@RequestPart("file") MultipartFile file`, `@RequestParam(name = "supervisorNote", required = false) String supervisorNote`).
     - `POST /report/submit` (`consumes = MediaType.MULTIPART_FORM_DATA_VALUE`): Sinh viên nộp/nộp lại báo cáo Final (`@RequestPart("file") MultipartFile file`).
     - `PUT /report/{publicId}/review` (`consumes = MediaType.MULTIPART_FORM_DATA_VALUE`): GVHD chính thẩm định báo cáo Final & đạo văn (`@PathVariable UUID publicId`, `@RequestParam(name = "plagiarismRate", required = false) Double plagiarismRate`, `@RequestPart(name = "plagiarismFile", required = false) MultipartFile plagiarismFile`, `@RequestParam(name = "decision", required = false) FinalReportStatus decision`, `@RequestParam(name = "feedback", required = false) String feedback`).
     - `GET /report/my-report`: Sinh viên xem báo cáo Final, lịch sử nộp và phiếu theo dõi tiến độ của mình.
     - `GET /report/my-progress-report`: Sinh viên xem phiếu theo dõi tiến độ của mình.
     - `GET /report/supervisor-list`: GVHD (chính & phụ) xem danh sách báo cáo Final của các sinh viên mình hướng dẫn.
     - `GET /report/{publicId}`: Xem chi tiết báo cáo Final kèm lịch sử nộp và phiếu tiến độ.
2. **Cập nhật [StageDeadlineSchedule.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/configuration/schedule/StageDeadlineSchedule.java)**:
   - Inject `ThesisReportService` và thêm hàm `scheduleReportSubmissionDeadlineScan()` chạy định kỳ mỗi 5 phút (`@Scheduled(cron = "0 */5 * * * ?")`) gọi `thesisReportService.processExpiredReportSubmissionDeadlines()`.

---

## 3. Kiểm tra & Xác nhận
- Chạy `.\mvnw.cmd clean compile` để đảm bảo MapStruct sinh code và toàn bộ project biên dịch thành công không lỗi.
- Viết Unit Test chuẩn UTC cho `ThesisReportServiceImplTest` (nếu bạn yêu cầu sau khi hoàn thành code).
