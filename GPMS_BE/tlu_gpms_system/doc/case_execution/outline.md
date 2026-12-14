# Kế hoạch triển khai Giai đoạn 3: Nộp Đề cương, Thẩm định Đề cương, GVHD Nhận xét & Job Quét Deadline

Tài liệu tham chiếu: [GD2_LamDoAn.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/GD2_LamDoAn.md#L132-L230) và [Tong_Quan_3GDoan.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/Tong_Quan_3GDoan.md#L139-L168).

---

## 1. Kiến trúc & Phạm vi các tính năng triển khai

Toàn bộ nghiệp vụ thuộc module `features/outline`, tuân thủ kiến trúc Modular Monolith của dự án (giao tiếp liên feature qua `AuthenticationService`, `TeacherService`, `SemesterService`, `DeadlineCheckService`, `NotificationService`, `CloudinaryFunction`; không inject chéo Repository của feature khác).

### Phạm vi 4 luồng nghiệp vụ chính + Truy vấn (GET):
1. **Sinh viên nộp / nộp lại đề cương (`submitOutline` — Pha 2)** & Xem đề cương + lịch sử nộp của mình.
2. **Giảng viên nhận xét thẩm định đề cương (`reviewOutline` — Pha 3)** & Xem danh sách / chi tiết đề cương được phân công nhận xét.
3. **Giảng viên hướng dẫn viết nhận xét góp ý đề cương (`writeAdvisorFeedback` — Pha 3b)** & Xem danh sách / chi tiết đề cương của sinh viên mình hướng dẫn.
4. **Job tự động quét khi hết hạn nộp đề cương (`processExpiredOutlineSubmissionDeadlines` — Pha 4)**.

```mermaid
flowchart TD
    subgraph StudentFlow["1. Sinh viên nộp đề cương (POST /outline/submit)"]
        S1["SV gửi file (MultipartFile) + submissionNote + title (tùy chọn)"] --> S2["Kiểm tra: topic.status == IN_PROGRESS & currentStage == STAGE_2_TOPIC_CONFIRMED"]
        S2 --> S3["Kiểm tra đã được phân công bản ghi ThesisOutline (reviewer != null)"]
        S3 --> S4["Kiểm tra Deadline SV_CHINH_SUA_NOP_LAI_DE_CUONG:<br/>startDate <= now <= endDate VÀ status != EXTENDED"]
        S4 --> S5["Kiểm tra outline.status thuộc {null, PENDING, REQUEST_CHANGES}"]
        S5 --> S6["Upload file lên Cloudinary -> Lưu ThesisOutlineHistory (PENDING) & cập nhật ThesisOutline (PENDING)"]
    end

    subgraph ReviewerFlow["2. GV nhận xét thẩm định đề cương (PUT /outline/{publicId}/review)"]
        R1["GV nhận xét gửi decision + feedback"] --> R2["Kiểm tra currentTeacher.id == outline.reviewer.id"]
        R2 --> R3["Kiểm tra outline.status == PENDING & topic.status == IN_PROGRESS"]
        R3 --> R4{"Kiểm tra trạng thái Deadline<br/>(now <= endDate)?"}
        R4 -- "Đang nhận bài (status != EXTENDED)" --> R5{"Decision?"}
        R5 -- "APPROVED" --> R6["History & Outline -> APPROVED<br/>topic.currentStage = STAGE_3_OUTLINE_APPROVED"]
        R5 -- "REQUEST_CHANGES" --> R7["History & Outline -> REQUEST_CHANGES<br/>Giữ nguyên STAGE_2_TOPIC_CONFIRMED"]
        R4 -- "Gia hạn chấm (status == EXTENDED)" --> R8{"Decision?"}
        R8 -- "APPROVED" --> R6
        R8 -- "REJECTED" --> R9["History & Outline -> REJECTED<br/>topic.status = DISQUALIFIED<br/>reason = 'Không hoàn thành phê duyệt đề cương đúng hạn'"]
        R4 -- "Quá hạn (now > endDate)" --> R10["Chặn thao tác (OUTLINE_GRADING_CLOSED)"]
    end

    subgraph AdvisorFlow["3. GVHD chính góp ý đề cương (PUT /outline/{publicId}/advisor-feedback)"]
        A1["GVHD chính gửi feedback"] --> A2["Kiểm tra currentTeacher.id == topic.lecturer.id (đồng GVHD chỉ được xem)"]
        A2 --> A3["Kiểm tra topic.status == IN_PROGRESS & outline.status != null (SV đã nộp file)"]
        A3 --> A4["Kiểm tra còn hạn chấm (startDate <= now <= endDate, kể cả IN_PROGRESS hoặc EXTENDED)"]
        A4 --> A5["Ghi đè ThesisOutline.advisorFeedback (không đổi status / currentStage)"]
    end

    subgraph JobFlow["4. Job tự động quét quá hạn nộp đề cương (StageDeadlineSchedule)"]
        J1["Quét kỳ ONGOING khi now > endDate HOẶC deadline.status == EXTENDED"] --> J2["Lấy ThesisTopic ở STAGE_2_TOPIC_CONFIRMED & status == IN_PROGRESS"]
        J2 --> J3{"Trạng thái ThesisOutline?"}
        J3 -- "status == PENDING" --> J4["Ưu tiên 1: Bỏ qua hoàn toàn (SV không bị loại)"]
        J3 -- "Chưa nộp (null) hoặc status == NULL" --> J5["Ưu tiên 2: topic.status = DISQUALIFIED"]
        J3 -- "status == REQUEST_CHANGES" --> J6["Ưu tiên 2: outline.status = REJECTED & topic.status = DISQUALIFIED"]
    end
```

---

## 2. Quy ước đồng bộ với Schema `SemesterDeadline` (Đã xác nhận — Phương án A)

Giữ nguyên cấu trúc bảng `semester_deadlines` hiện tại ([SemesterDeadline.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/deadline/entity/SemesterDeadline.java)) giống `TopicTitleServiceImpl`, sử dụng mốc `DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG` (`deadlineCheckService.getSvNopDeCuongDeadline(semesterId)`):

1. **Thời gian nộp bài của Sinh viên (Pha 2 — `submitOutline`)**:
   - Hợp lệ khi: `startDate != null && endDate != null`, `!now.isBefore(startDate) && !now.isAfter(endDate)` **VÀ** `deadline.getStatus() != DeadlineStatus.EXTENDED`.
   - Nếu `deadline.getStatus() == DeadlineStatus.EXTENDED` (TBM đang mở gia hạn chỉ để giảng viên chấm nốt các bài `PENDING`) hoặc `now.isAfter(endDate)`: chặn sinh viên nộp bài (`OUTLINE_SUBMISSION_DEADLINE_CLOSED`).
2. **Thời gian thẩm định của GV nhận xét (Pha 3 — `reviewOutline`)**:
   - Hợp lệ khi: `!now.isBefore(startDate) && !now.isAfter(endDate)`:
     - Khi **`deadline.getStatus() != DeadlineStatus.EXTENDED`** (đang trong thời gian nộp): GV nhận xét chỉ được chọn `APPROVED` hoặc `REQUEST_CHANGES`.
     - Khi **`deadline.getStatus() == DeadlineStatus.EXTENDED`** (đang trong thời gian gia hạn chấm): GV nhận xét chỉ xử lý bản `PENDING` và chỉ được chọn `APPROVED` hoặc `REJECTED` (nếu `REJECTED` $\rightarrow$ `topic.status = DISQUALIFIED` ngay).
   - Khi `now.isAfter(endDate)`: chặn chấm (`OUTLINE_GRADING_CLOSED`), TBM phải gia hạn mốc (`status = EXTENDED`, lùi `endDate`) để GV chấm tiếp.
3. **Thời gian nhận xét góp ý của GVHD chính (Pha 3b — `writeAdvisorFeedback`)**:
   - Hợp lệ cả trong thời gian nộp lẫn thời gian gia hạn chấm (`!now.isBefore(startDate) && !now.isAfter(endDate)`, không phân biệt `IN_PROGRESS` hay `EXTENDED`), miễn là sinh viên đã nộp đề cương (`outline.getStatus() != null`).
4. **Thời điểm kích hoạt Job quét vi phạm hạn nộp của Sinh viên (Pha 4)**:
   - Kích hoạt khi thời gian nộp của sinh viên đã khép lại: `now.isAfter(deadline.getEndDate())` **HOẶC** `deadline.getStatus() == DeadlineStatus.EXTENDED` (khi TBM đã chuyển mốc sang giai đoạn gia hạn chấm cho giảng viên).

---

## 3. Chi tiết từng tầng triển khai trong Code

### 3.1. Bổ sung mã lỗi trong [ErrorCode.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/configuration/exception/ErrorCode.java)
Thêm các mã lỗi validation (`4000`) và mã lỗi nghiệp vụ nối tiếp dãy `3078+`:

- **Validation Request DTO (`4000`)**:
  - `OUTLINE_FILE_EMPTY(4000, "File đề cương tải lên không được để trống", HttpStatus.BAD_REQUEST)`
  - `OUTLINE_TITLE_TOO_LONG(4000, "Tiêu đề đề cương không được vượt quá 500 ký tự", HttpStatus.BAD_REQUEST)`
  - `OUTLINE_DECISION_NULL(4000, "Vui lòng chọn kết quả thẩm định đề cương", HttpStatus.BAD_REQUEST)`
  - `OUTLINE_FEEDBACK_EMPTY(4000, "Vui lòng nhập ý kiến nhận xét đề cương", HttpStatus.BAD_REQUEST)`
- **Business Logic (`3078+`)**:
  - `THESIS_OUTLINE_NOT_FOUND(3078, "Không tìm thấy thông tin đề cương đồ án", HttpStatus.NOT_FOUND)`
  - `OUTLINE_REVIEWER_NOT_ASSIGNED(3079, "Đề tài chưa được phân công giảng viên nhận xét đề cương", HttpStatus.CONFLICT)`
  - `OUTLINE_STAGE_INVALID(3080, "Đề tài chưa hoàn thành chốt tên chính thức hoặc không ở giai đoạn nộp đề cương", HttpStatus.CONFLICT)`
  - `OUTLINE_ALREADY_FINALIZED(3081, "Đề cương đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại", HttpStatus.CONFLICT)`
  - `OUTLINE_NOT_SUBMITTED(3082, "Sinh viên chưa nộp file đề cương", HttpStatus.CONFLICT)`
  - `OUTLINE_NOT_PENDING(3083, "Đề cương không ở trạng thái chờ thẩm định", HttpStatus.CONFLICT)`
  - `OUTLINE_DEADLINE_NOT_FOUND(3084, "Chưa cấu hình thời hạn nộp đề cương cho học kỳ này", HttpStatus.NOT_FOUND)`
  - `OUTLINE_SUBMISSION_DEADLINE_CLOSED(3085, "Thời hạn sinh viên nộp đề cương chưa mở hoặc đã kết thúc", HttpStatus.FORBIDDEN)`
  - `OUTLINE_GRADING_CLOSED(3086, "Đã quá thời hạn giảng viên nhận xét đề cương, vui lòng liên hệ Trưởng bộ môn gia hạn", HttpStatus.FORBIDDEN)`
  - `OUTLINE_DECISION_INVALID_IN_SUBMISSION_PERIOD(3087, "Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES)", HttpStatus.BAD_REQUEST)`
  - `OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD(3088, "Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED)", HttpStatus.BAD_REQUEST)`

---

### 3.2. Tầng Repository (`features/outline/repository/`)

1. **Tạo mới `ThesisOutlineRepository.java`**:
   - `Optional<ThesisOutline> findByPublicId(UUID publicId)` (`JOIN FETCH` đầy đủ `thesisTopic t`, `t.student s`, `s.account`, `t.semester`, `LEFT JOIN FETCH t.lecturer l`, `LEFT JOIN FETCH l.account`, `LEFT JOIN FETCH t.coLecturer cl`, `LEFT JOIN FETCH cl.account`, `LEFT JOIN FETCH o.reviewer r`, `LEFT JOIN FETCH r.account`, `LEFT JOIN FETCH o.deadline`).
   - `Optional<ThesisOutline> findByThesisTopicId(Long thesisTopicId)` (kèm `JOIN FETCH` chi tiết).
   - `List<ThesisOutline> findForReviewerView(Long reviewerTeacherId, UUID semesterPublicId, OutlineStatus status)`:
     - Lấy danh sách đề cương mà giảng viên được phân công làm `reviewer` trong học kỳ, lọc tùy chọn theo `status`.
   - `List<ThesisOutline> findForSupervisorView(Long supervisorTeacherId, UUID semesterPublicId, OutlineStatus status)`:
     - Lấy danh sách đề cương của các đề tài mà giảng viên là GVHD chính (`t.lecturer.id = :teacherId`) hoặc đồng GVHD (`t.coLecturer.id = :teacherId`).
   - `List<ThesisOutline> findAllByThesisTopicIdIn(Collection<Long> topicIds)`:
     - Phục vụ Job quét hạn đề cương theo batch.

2. **Tạo mới `ThesisOutlineHistoryRepository.java`**:
   - `List<ThesisOutlineHistory> findAllByThesisOutlineIdOrderBySubmittedAtDesc(Long thesisOutlineId)` (kèm `LEFT JOIN FETCH h.reviewer r`, `LEFT JOIN FETCH r.account`).
   - `Optional<ThesisOutlineHistory> findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc(Long thesisOutlineId, OutlineStatus status)`:
     - Lấy bản nộp `PENDING` mới nhất để ghi kết quả khi GV nhận xét chấm.

3. **Cập nhật [ThesisTopicRepository.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/repository/ThesisTopicRepository.java)**:
   - Thêm query `findStage2TopicsForOutlineScan(@Param("semesterId") Long semesterId)` lấy các đề tài đang ở `STAGE_2_TOPIC_CONFIRMED` và `status == TopicStatus.IN_PROGRESS`.

---

### 3.3. Tầng DTO & Mapper (`features/outline/dto/`, `features/outline/mapper/`)

1. **Request DTOs (`features/outline/dto/request/`)**:
   - `OutlineReviewRequest.java` (dùng cho GV nhận xét chấm đề cương — Pha 3):
     - `OutlineStatus decision` (`@NotNull(message = "OUTLINE_DECISION_NULL")`)
     - `String feedback` (`@NotBlank(message = "OUTLINE_FEEDBACK_EMPTY")`)
   - `OutlineAdvisorFeedbackRequest.java` (dùng cho GVHD chính viết góp ý — Pha 3b):
     - `String feedback` (`@NotBlank(message = "OUTLINE_FEEDBACK_EMPTY")`)

2. **Response DTOs (`features/outline/dto/response/`)**:
   - `ThesisOutlineHistoryResponse.java`:
     - `UUID publicId`, `String outlineHistoryFile`, `String submissionNote`, `OutlineStatus status`, `String statusDescription`, `LocalDateTime submittedAt`, `UUID reviewerPublicId`, `String reviewerName`, `String reviewFeedback`, `LocalDateTime reviewedAt`.
   - `ThesisOutlineResponse.java`:
     - `UUID publicId`, `UUID topicPublicId`, `String topicName`, `ThesisStage currentStage`, `TopicStatus topicStatus`, `String disqualificationReason`
     - `UUID studentPublicId`, `String studentCode`, `String studentName`
     - `UUID lecturerPublicId`, `String lecturerName`, `UUID coLecturerPublicId`, `String coLecturerName`
     - `UUID reviewerPublicId`, `String reviewerName`
     - `String title`, `String outlineFile`, `OutlineStatus status`, `String statusDescription`, `String reviewFeedback`, `String advisorFeedback`, `LocalDateTime submittedAt`, `LocalDateTime reviewedAt`
     - `boolean canReview` (true nếu người xem là `reviewer`), `boolean canWriteAdvisorFeedback` (true nếu người xem là GVHD chính `lecturer`)
     - `List<ThesisOutlineHistoryResponse> histories`

3. **Mapper (`features/outline/mapper/ThesisOutlineMapping.java`)**:
   - Dùng MapStruct `@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)` chuyển đổi `ThesisOutline` và `ThesisOutlineHistory` sang các Response DTO.

---

### 3.4. Tầng Service (`features/outline/service/`)

Tạo interface `ThesisOutlineService` và implementation `ThesisOutlineServiceImpl`:

1. **`submitOutline(MultipartFile file, String submissionNote, String title)` (Pha 2 — Sinh viên nộp / nộp lại đề cương)**:
   - `@PreAuthorize("hasAuthority('SUBMIT_OUTLINE') or hasRole('STUDENT')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - **Luồng xử lý**:
     - Xác thực tài khoản sinh viên đang đăng nhập và lấy học kỳ `ONGOING`.
     - Tìm `ThesisTopic` của sinh viên trong học kỳ:
       - Kiểm tra `topic.status == TopicStatus.IN_PROGRESS` (nếu đã `DISQUALIFIED` $\rightarrow$ `TOPIC_NOT_IN_PROGRESS`).
       - Kiểm tra `topic.currentStage == ThesisStage.STAGE_2_TOPIC_CONFIRMED` (nếu chưa chốt tên hoặc đã duyệt xong đề cương $\rightarrow$ `OUTLINE_STAGE_INVALID`).
     - Tìm `ThesisOutline` gắn với `topic`:
       - Nếu chưa có hoặc `outline.getReviewer() == null` $\rightarrow$ ném `OUTLINE_REVIEWER_NOT_ASSIGNED`.
       - Kiểm tra `outline.getStatus()` chỉ được thuộc `{null, PENDING, REQUEST_CHANGES}` (nếu `APPROVED` hoặc `REJECTED` $\rightarrow$ `OUTLINE_ALREADY_FINALIZED`).
     - Kiểm tra Deadline `SV_CHINH_SUA_NOP_LAI_DE_CUONG`:
       - Phải đang mở trong khoảng `[startDate, endDate]` **và** `deadline.getStatus() != DeadlineStatus.EXTENDED` (nếu vi phạm $\rightarrow$ `OUTLINE_SUBMISSION_DEADLINE_CLOSED`).
       - Nếu `outline.getDeadline() == null`, gán `outline.setDeadline(deadline)`.
     - Kiểm tra `file != null && !file.isEmpty()` (nếu trống $\rightarrow$ `OUTLINE_FILE_EMPTY`), gọi `cloudinaryFunction.uploadFile(file)` lấy `fileUrl`.
     - Tạo bản ghi `ThesisOutlineHistory` mới (`outlineHistoryFile = fileUrl`, `submissionNote`, `status = OutlineStatus.PENDING`, `submittedAt = now`).
     - Cập nhật `ThesisOutline`: `outlineFile = fileUrl`, `title = (title != null && !title.isBlank() ? title.trim() : topic.getName())`, `status = OutlineStatus.PENDING`, `submittedAt = now`.
     - Gửi thông báo qua `NotificationService` cho GV nhận xét (`outline.getReviewer()`).

2. **`reviewOutline(UUID outlinePublicId, OutlineReviewRequest request)` (Pha 3 — GV nhận xét thẩm định đề cương)**:
   - `@PreAuthorize("hasAuthority('REVIEW_OUTLINE') or hasRole('COMMENTING_LECTURER')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - **Luồng xử lý**:
     - Kiểm tra giảng viên đăng nhập đúng là `outline.getReviewer()` (nếu không $\rightarrow$ `FORBIDDEN`).
     - Kiểm tra `outline.getStatus() == OutlineStatus.PENDING` (`OUTLINE_NOT_PENDING`) và `topic.getStatus() == TopicStatus.IN_PROGRESS` (`TOPIC_NOT_IN_PROGRESS`).
     - Kiểm tra Deadline (`outline.getDeadline()` hoặc `deadlineCheckService.getSvNopDeCuongDeadline(semesterId)`):
       - Nếu `now.isBefore(deadline.getStartDate())` $\rightarrow$ `OUTLINE_SUBMISSION_DEADLINE_CLOSED`.
       - Nếu `now.isAfter(deadline.getEndDate())` $\rightarrow$ `OUTLINE_GRADING_CLOSED`.
       - Nếu `deadline.getStatus() != DeadlineStatus.EXTENDED` (thời gian nộp): chỉ chấp nhận `APPROVED` hoặc `REQUEST_CHANGES` (khác $\rightarrow$ `OUTLINE_DECISION_INVALID_IN_SUBMISSION_PERIOD`).
       - Nếu `deadline.getStatus() == DeadlineStatus.EXTENDED` (thời gian gia hạn chấm): chỉ chấp nhận `APPROVED` hoặc `REJECTED` (khác $\rightarrow$ `OUTLINE_DECISION_INVALID_IN_GRADING_PERIOD`).
     - Cập nhật bản ghi `ThesisOutlineHistory` gần nhất đang `PENDING`: `reviewer = currentTeacher`, `reviewFeedback = feedback.trim()`, `status = decision`, `reviewedAt = now`.
     - Cập nhật `ThesisOutline`: `status = decision`, `reviewFeedback = feedback.trim()`, `reviewedAt = now`.
     - Rẽ nhánh `ThesisTopic`:
       - `APPROVED` $\rightarrow$ `topic.setCurrentStage(ThesisStage.STAGE_3_OUTLINE_APPROVED)`.
       - `REQUEST_CHANGES` $\rightarrow$ giữ nguyên `STAGE_2_TOPIC_CONFIRMED`.
       - `REJECTED` $\rightarrow$ `topic.setStatus(TopicStatus.DISQUALIFIED)`, `topic.setDisqualificationReason("Không hoàn thành phê duyệt đề cương đúng hạn")`.
     - Gửi thông báo kết quả thẩm định cho Sinh viên.

3. **`writeAdvisorFeedback(UUID outlinePublicId, OutlineAdvisorFeedbackRequest request)` (Pha 3b — GVHD chính viết nhận xét góp ý)**:
   - `@PreAuthorize("hasAuthority('VIEW_ADVISED_STUDENT') or hasRole('SUPERVISOR')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - **Luồng xử lý**:
     - Kiểm tra quyền: Chỉ **GVHD chính (`topic.getLecturer()`)** được phép viết nhận xét góp ý; nếu là đồng GVHD (`coLecturer`) hoặc giảng viên khác $\rightarrow$ ném `AppException(ErrorCode.FORBIDDEN)`.
     - Kiểm tra `topic.getStatus() == TopicStatus.IN_PROGRESS` (`TOPIC_NOT_IN_PROGRESS`).
     - Kiểm tra sinh viên đã nộp đề cương: `outline.getStatus() != null && outline.getOutlineFile() != null` (nếu chưa nộp $\rightarrow$ `OUTLINE_NOT_SUBMITTED`).
     - Kiểm tra hạn chấm: `!now.isBefore(deadline.getStartDate()) && !now.isAfter(deadline.getEndDate())` (nếu quá hạn $\rightarrow$ `OUTLINE_GRADING_CLOSED`).
     - Ghi đè `outline.setAdvisorFeedback(request.getFeedback().trim())` và lưu `ThesisOutline` (không đổi `outline.status`, không đổi `topic.currentStage`, không ghi vào `ThesisOutlineHistory`).
     - Gửi thông báo cho Sinh viên: *"Giảng viên hướng dẫn đã gửi nhận xét góp ý cho đề cương của bạn."*

4. **Các hàm Truy vấn (Read-only — `@Transactional(readOnly = true)`)**:
   - `getMyOutline(UUID semesterPublicId)` (Sinh viên — `@PreAuthorize("hasAuthority('VIEW_TOPIC') or hasAuthority('SUBMIT_OUTLINE') or hasRole('STUDENT')")`): xem thông tin đề cương và danh sách lịch sử nộp của mình.
   - `getOutlinesForReviewer(UUID semesterPublicId, OutlineStatus status)` (GV nhận xét — `@PreAuthorize("hasAuthority('VIEW_REVIEW_STUDENT') or hasAuthority('REVIEW_OUTLINE') or hasRole('COMMENTING_LECTURER')")`): xem danh sách đề cương mình được phân công nhận xét.
   - `getOutlinesForSupervisor(UUID semesterPublicId, OutlineStatus status)` (GVHD chính & đồng GVHD — `@PreAuthorize("hasAuthority('VIEW_ADVISED_STUDENT') or hasRole('SUPERVISOR')")`): xem danh sách đề cương của sinh viên mình hướng dẫn.
   - `getOutlineDetail(UUID outlinePublicId)` (Cho phép Sinh viên sở hữu đề tài, GV nhận xét của đề cương, hoặc GVHD chính / đồng GVHD của đề tài xem chi tiết kèm lịch sử các lần nộp).

5. **`processExpiredOutlineSubmissionDeadlines()` (Pha 4 — Job tự động quét hạn đề cương)**:
   - `@Transactional(rollbackFor = Exception.class)`
   - Quét các học kỳ `ONGOING` có Deadline `SV_CHINH_SUA_NOP_LAI_DE_CUONG` đã hết thời gian nộp của sinh viên (`now.isAfter(deadline.getEndDate())` hoặc `deadline.getStatus() == DeadlineStatus.EXTENDED`).
   - Với các đề tài ở `STAGE_2_TOPIC_CONFIRMED` và `status == IN_PROGRESS`:
     - **Ưu tiên 1**: Nếu `outline != null && outline.getStatus() == OutlineStatus.PENDING` $\rightarrow$ bỏ qua hoàn toàn.
     - **Ưu tiên 2**: Nếu chưa nộp (`outline == null || outline.getStatus() == null`) hoặc đang `REQUEST_CHANGES`:
       - Nếu `outline != null && outline.getStatus() == OutlineStatus.REQUEST_CHANGES` $\rightarrow$ `outline.setStatus(OutlineStatus.REJECTED)`.
       - Chuyển `topic.setStatus(TopicStatus.DISQUALIFIED)`, `topic.setDisqualificationReason("Không hoàn thành phê duyệt đề cương đúng hạn")`.
       - Gửi thông báo đình chỉ đồ án cho Sinh viên.

---

### 3.5. Tầng Controller & Scheduler

1. **`ThesisOutlineController.java` (`features/outline/controller/`)**:
   - Tuân thủ convention: không dùng `@RequestMapping` cấp class, trả về `APIResponse<T>`, không đặt `@PreAuthorize` ở Controller:
     - `POST /outline/submit` (`consumes = MediaType.MULTIPART_FORM_DATA_VALUE`) — Sinh viên nộp / nộp lại file đề cương (`@RequestPart("file") MultipartFile file`, `@RequestParam(required = false) String submissionNote`, `@RequestParam(required = false) String title`).
     - `GET /outline/my-outline` — Sinh viên xem đề cương và lịch sử nộp của mình.
     - `GET /outline/review-list` — Giảng viên nhận xét xem danh sách đề cương được phân công nhận xét.
     - `GET /outline/supervisor-list` — Giảng viên hướng dẫn (chính & phụ) xem danh sách đề cương của sinh viên mình hướng dẫn.
     - `GET /outline/{publicId}` — Xem chi tiết đề cương và lịch sử các lần nộp (SV sở hữu, GV nhận xét, GVHD chính/phụ).
     - `PUT /outline/{publicId}/review` — Giảng viên nhận xét thẩm định đề cương (`APPROVED` / `REQUEST_CHANGES` / `REJECTED`).
     - `PUT /outline/{publicId}/advisor-feedback` — Giảng viên hướng dẫn chính viết nhận xét góp ý đề cương.

2. **Cập nhật [StageDeadlineSchedule.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/configuration/schedule/StageDeadlineSchedule.java)**:
   - Bổ sung `scheduleOutlineSubmissionDeadlineScan()` chạy định kỳ mỗi 5 phút (`@Scheduled(cron = "0 */5 * * * ?")`) gọi `thesisOutlineService.processExpiredOutlineSubmissionDeadlines()`.
