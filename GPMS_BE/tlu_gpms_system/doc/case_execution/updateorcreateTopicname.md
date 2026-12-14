# Kế hoạch triển khai Phần 3: Giai đoạn 2 — Chốt tên đề tài chính thức & Đổi tên đề tài

Tài liệu tham chiếu: [GD2_LamDoAn.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/GD2_LamDoAn.md#L70-L129) và [Tong_Quan_3GDoan.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/Tong_Quan_3GDoan.md#L110-L136).

---

## 1. Kiến trúc & Phạm vi các thành phần cần tạo/cập nhật

Toàn bộ nghiệp vụ Giai đoạn 2 nằm trong module `features/outline`, tuân thủ quy tắc độc lập giữa các feature (chỉ gọi `AuthenticationService`, `StudentService`/`TeacherService`, `SemesterService`, `DeadlineService`, `NotificationService`, không inject chéo Repository của feature khác).

```mermaid
flowchart TD
    subgraph StudentConfirmFlow["1A. Chốt tên đề tài lần đầu (POST /topic/confirm-title)"]
        SC1["SV gửi newName"] --> SC2["Kiểm tra: status == IN_PROGRESS, currentStage in [STAGE_1, STAGE_2], name == null"]
        SC2 --> SC3["Kiểm tra Deadline SV_CHINH_SUA_NOP_LAI_DE_CUONG đang mở (now <= endDate)"]
        SC3 --> SC4["Kiểm tra không có yêu cầu PENDING trùng lặp"]
        SC4 --> SC5["Lưu TopicTitleHistory (oldName = null, newName, status = PENDING)"]
    end

    subgraph StudentChangeFlow["1B. Xin đổi tên đề tài (POST /topic/change-title)"]
        CH1["SV gửi newName"] --> CH2["Kiểm tra: status == IN_PROGRESS, currentStage == STAGE_2_TOPIC_CONFIRMED, name != null"]
        CH2 --> CH3["Kiểm tra Deadline; kiểm tra newName != oldName và không có yêu cầu PENDING"]
        CH3 --> CH4["Lưu TopicTitleHistory (oldName = topic.name, newName, status = PENDING)"]
    end

    subgraph TeacherFlow["2. Luồng GVHD chính xác nhận / từ chối (PUT /topic/title-request/{publicId}/review)"]
        T1["Kiểm tra người gọi là GVHD chính (teacher.id == topic.lecturer.id)"] --> T2{"Loại yêu cầu?"}
        T2 -- "Chốt tên lần đầu (history.oldName == null hoặc topic.name == null)" --> T3["Kiểm tra Deadline hợp lệ"]
        T3 -- "APPROVED" --> T4["History = APPROVED, topic.name = newName, stage = STAGE_2_TOPIC_CONFIRMED"]
        T3 -- "REJECTED (thời gian nộp)" --> T5["History = REJECTED, SV được gửi lại tên khác"]
        T3 -- "REJECTED (thời gian chấm)" --> T6["History = REJECTED, Job quét áp dụng vi phạm"]
        T2 -- "Xin đổi tên (đã có tên chính thức)" --> T9{"Decision?"}
        T9 -- "APPROVED" --> T10["History = APPROVED, topic.name = newName"]
        T9 -- "REJECTED" --> T11["History = REJECTED, giữ nguyên topic.name cũ"]
    end
```

---

## 2. Chi tiết từng tầng triển khai

### 2.1. Bổ sung mã lỗi trong [ErrorCode.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/configuration/exception/ErrorCode.java)
Thêm các mã lỗi nghiệp vụ và validation (nối tiếp dãy `3049+` và `4000`):
- **Validation Request DTO (`4000`)**:
  - `TOPIC_NAME_EMPTY(4000, "Tên đề tài không được để trống", HttpStatus.BAD_REQUEST)`
  - `TOPIC_TITLE_DECISION_NULL(4000, "Vui lòng chọn quyết định phê duyệt hoặc từ chối", HttpStatus.BAD_REQUEST)`
  - `TOPIC_TITLE_DECISION_INVALID(4000, "Quyết định chỉ được nhận giá trị APPROVED hoặc REJECTED", HttpStatus.BAD_REQUEST)`
- **Business Logic (`3049+`)**:
  - `THESIS_TOPIC_NOT_FOUND(3049, "Không tìm thấy đề tài đồ án", HttpStatus.NOT_FOUND)`
  - `TOPIC_TITLE_HISTORY_NOT_FOUND(3050, "Không tìm thấy yêu cầu chốt/đổi tên đề tài", HttpStatus.NOT_FOUND)`
  - `TOPIC_TITLE_PENDING_EXISTS(3051, "Đề tài đang có yêu cầu chờ giảng viên hướng dẫn xác nhận", HttpStatus.CONFLICT)`
  - `TOPIC_TITLE_NOT_PENDING(3052, "Yêu cầu này đã được xử lý trước đó", HttpStatus.CONFLICT)`
  - `TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND(3053, "Chưa cấu hình thời hạn chốt tên đề tài cho học kỳ này", HttpStatus.NOT_FOUND)`
  - `TOPIC_CONFIRMATION_DEADLINE_CLOSED(3054, "Thời hạn gửi tên đề tài đã kết thúc hoặc chưa mở", HttpStatus.FORBIDDEN)`
  - `TOPIC_CONFIRMATION_GRADING_CLOSED(3055, "Đã quá thời hạn giảng viên xác nhận tên đề tài, vui lòng liên hệ Trưởng bộ môn gia hạn chấm", HttpStatus.FORBIDDEN)`
  - `TOPIC_STAGE_INVALID_FOR_TITLE(3056, "Đề tài không ở giai đoạn hợp lệ để thực hiện thao tác này", HttpStatus.CONFLICT)`
  - `TOPIC_NOT_IN_PROGRESS(3057, "Đề tài không ở trạng thái đang thực hiện", HttpStatus.CONFLICT)`
  - `TOPIC_NEW_NAME_UNCHANGED(3058, "Tên đề tài mới trùng với tên đề tài hiện tại", HttpStatus.BAD_REQUEST)`

---

### 2.2. Tầng Repository (`features/outline/repository/`)
1. **Tạo mới `TopicTitleHistoryRepository.java`**:
   - `Optional<TopicTitleHistory> findByPublicId(UUID publicId)` (có `JOIN FETCH` `thesisTopic`, `student`, `lecturer`, `coLecturer`, `semester`, `advisorRegistration`).
   - `boolean existsByThesisTopicIdAndStatus(Long thesisTopicId, TopicTitleChangeStatus status)` (kiểm tra chống gửi trùng lặp `PENDING`).
   - `List<TopicTitleHistory> findAllByThesisTopicIdOrderByRequestedAtDesc(Long thesisTopicId)` (lịch sử chốt/đổi tên của 1 đề tài).
   - `List<TopicTitleHistory> findForAdvisorView(Long teacherId, UUID semesterPublicId, TopicTitleChangeStatus status)` — lọc các yêu cầu mà giảng viên là **GVHD chính (`t.lecturer.id = :teacherId`) HOẶC đồng GVHD (`t.coLecturer.id = :teacherId`)** để phục vụ quyền xem của cả GVHD chính và `coLecturer`.
   - `Set<Long> findTopicIdsWithStatusInSemester(Long semesterId, TopicTitleChangeStatus status)` (phục vụ Job quét bỏ qua các đề tài có bản `PENDING`).
2. **Cập nhật [ThesisTopicRepository.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/repository/ThesisTopicRepository.java)**:
   - Thêm `Optional<ThesisTopic> findByPublicId(UUID publicId)` (kèm `LEFT JOIN FETCH` `student`, `lecturer`, `coLecturer`, `semester`, `advisorRegistration`).
   - Thêm query lấy các đề tài trong học kỳ có `status = IN_PROGRESS` và `currentStage = STAGE_1_ADVISOR_ASSIGNED` kèm `advisorRegistration` để phục vụ Job quét hết hạn chốt tên.

---

### 2.3. Tầng DTO & Mapper (`features/outline/dto/`, `features/outline/mapper/`)
1. **Request DTOs**:
   - `TopicTitleSubmitRequest` (dùng cho cả chốt tên lần đầu và xin đổi tên):
     - `String newName` (`@NotBlank(message = "TOPIC_NAME_EMPTY")`, `@Size(max = 500, message = "ADVISOR_TOPIC_NAME_TOO_LONG")`).
   - `TopicTitleReviewRequest`:
     - `TopicTitleChangeStatus decision` (`@NotNull(message = "TOPIC_TITLE_DECISION_NULL")`).
2. **Response DTOs**:
   - `TopicTitleHistoryResponse`: `publicId`, `topicPublicId`, `studentPublicId`, `studentCode`, `studentName`, `oldName`, `newName`, `status`, `statusDescription`, `requestedAt`, `reviewedAt`, `reviewerPublicId`, `reviewerName`, `canReview` (boolean cho FE biết giảng viên đang xem là GVHD chính có quyền duyệt hay `coLecturer` chỉ có quyền xem).
   - `StudentTopicOverviewResponse`: thông tin đề tài hiện tại của sinh viên (`topicPublicId`, `officialName`, `provisionalName`, `currentStage`, `status`, `disqualificationReason`, `lecturerName`, `coLecturerName`, `histories`).
3. **Mapper**:
   - `TopicTitleMapping` (MapStruct `@Mapper(componentModel = "spring", ...)`): chuyển đổi `TopicTitleHistory` $\rightarrow$ `TopicTitleHistoryResponse` và `ThesisTopic` $\rightarrow$ `StudentTopicOverviewResponse`.

---

### 2.4. Tầng Service (`features/outline/service/`)
Tạo interface `TopicTitleService` và implementation `TopicTitleServiceImpl`:

1. **`confirmInitialTitle(TopicTitleSubmitRequest request)` (Chốt tên đề tài lần đầu)**:
   - `@PreAuthorize("hasAuthority('REGISTER_TOPIC') or hasRole('STUDENT')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - Điều kiện tiên quyết:
     - `thesisTopic.status == TopicStatus.IN_PROGRESS` (nếu không $\rightarrow$ `TOPIC_NOT_IN_PROGRESS`).
     - `thesisTopic.currentStage == ThesisStage.STAGE_1_ADVISOR_ASSIGNED` và `thesisTopic.name == null` (nếu không $\rightarrow$ `TOPIC_STAGE_INVALID_FOR_TITLE`).
     - Không có bản ghi `PENDING` trong `topic_title_history` (nếu có $\rightarrow$ `TOPIC_TITLE_PENDING_EXISTS`).
     - Tìm Deadline `TOPIC_CONFIRMATION` của học kỳ hiện tại; kiểm tra `deadline.isOpen(now)` (`now <= endDate`).
   - Thực thi:
     - Lưu `TopicTitleHistory` (`oldName = null`, `newName = normalizedName`, `status = PENDING`, `requestedAt = LocalDateTime.now()`).
     - Gửi thông báo qua `NotificationService` cho GVHD chính.

2. **`requestChangeTitle(TopicTitleSubmitRequest request)` (Xin đổi tên đề tài)**:
   - `@PreAuthorize("hasAuthority('UPDATE_TOPIC') or hasRole('STUDENT')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - Điều kiện tiên quyết:
     - `thesisTopic.status == TopicStatus.IN_PROGRESS` (nếu không $\rightarrow$ `TOPIC_NOT_IN_PROGRESS`).
     - `thesisTopic.currentStage.getOrder() >= ThesisStage.STAGE_2_TOPIC_CONFIRMED.getOrder()` và `thesisTopic.name != null` (nếu không $\rightarrow$ `TOPIC_STAGE_INVALID_FOR_TITLE`).
     - Không gắn với Deadline `TOPIC_CONFIRMATION`.
     - Không có bản ghi `PENDING` trong `topic_title_history` (nếu có $\rightarrow$ `TOPIC_TITLE_PENDING_EXISTS`).
     - Kiểm tra `normalizedName` khác `thesisTopic.name` hiện tại (nếu trùng $\rightarrow$ `TOPIC_NEW_NAME_UNCHANGED`).
   - Thực thi:
     - Lưu `TopicTitleHistory` (`oldName = thesisTopic.name`, `newName = normalizedName`, `status = PENDING`, `requestedAt = LocalDateTime.now()`).
     - Giữ nguyên `thesisTopic.name` trong thời gian chờ duyệt.
     - Gửi thông báo qua `NotificationService` cho GVHD chính.

3. **`reviewTopicTitle(UUID historyPublicId, TopicTitleReviewRequest request)`**:
   - `@PreAuthorize("hasAuthority('REVIEW_TOPIC') or hasRole('SUPERVISOR')")`
   - `@Transactional(rollbackFor = Exception.class)`
   - **Kiểm tra quyền duyệt chặt chẽ**:
     - Giảng viên đăng nhập **bắt buộc phải là GVHD chính** (`topic.getLecturer() != null && topic.getLecturer().getId().equals(currentTeacher.getId())`). Nếu là giảng viên khác hoặc chỉ là đồng GVHD (`coLecturer`) $\rightarrow$ ném `AppException(ErrorCode.FORBIDDEN)` (vì `coLecturer` chỉ có quyền xem, không có quyền duyệt).
   - Kiểm tra `topic.status == IN_PROGRESS`, `history.status == PENDING`, và `decision` là `APPROVED` hoặc `REJECTED`.
   - **Nếu đề tài ở `STAGE_1_ADVISOR_ASSIGNED` (Duyệt chốt tên lần đầu)**:
     - Kiểm tra Deadline `TOPIC_CONFIRMATION`: bắt buộc `deadline.isGradingOpen(now)` (`now <= effectiveGradingEndDate`). Nếu quá hạn chấm $\rightarrow$ `TOPIC_CONFIRMATION_GRADING_CLOSED`.
     - Nếu `APPROVED`:
       - `history.status = APPROVED`, `history.reviewer = currentTeacher`, `history.reviewedAt = LocalDateTime.now()`.
       - `topic.name = history.newName`, `topic.currentStage = STAGE_2_TOPIC_CONFIRMED`.
     - Nếu `REJECTED`:
       - `history.status = REJECTED`, `history.reviewer = currentTeacher`, `history.reviewedAt = LocalDateTime.now()`.
       - Nếu đang trong **thời gian nộp** (`now <= deadline.endDate`): giữ nguyên `topic.name = null` và `currentStage = STAGE_1_ADVISOR_ASSIGNED` để sinh viên gửi lại tên khác.
       - Nếu đang trong **thời gian chấm** (`deadline.isInGradingPeriod(now)`, tức `endDate < now <= gradingEndDate`): áp dụng ngay quy tắc *"không có tên được xác nhận"*:
         - Nếu `topic.advisorRegistration != null` và `topic.advisorRegistration.topicName` có nội dung: gán `topic.name = topic.advisorRegistration.topicName`, chuyển `topic.currentStage = STAGE_2_TOPIC_CONFIRMED`.
         - Ngược lại: giữ `currentStage = STAGE_1_ADVISOR_ASSIGNED`, chuyển `topic.status = DISQUALIFIED`, `topic.disqualificationReason = "Không chốt tên đề tài đúng hạn"`.
   - **Nếu đề tài ở `>= STAGE_2_TOPIC_CONFIRMED` (Duyệt xin đổi tên)**:
     - Không kiểm tra Deadline.
     - Nếu `APPROVED`: cập nhật `history.status = APPROVED`, `history.reviewer = currentTeacher`, `history.reviewedAt = LocalDateTime.now()`, cập nhật `topic.name = history.newName`.
     - Nếu `REJECTED`: cập nhật `history.status = REJECTED`, `history.reviewer = currentTeacher`, `history.reviewedAt = LocalDateTime.now()`, giữ nguyên `topic.name`.
   - Gửi thông báo kết quả cho tài khoản Sinh viên.

4. **Các method truy vấn (Read-only)**:
   - **`getMyTopicAndHistory(UUID semesterPublicId)` (Sinh viên)**:
     - `@PreAuthorize("hasAuthority('VIEW_TOPIC') or hasRole('STUDENT')")`
     - `@Transactional(readOnly = true)`
   - **`getRequestsForSupervisor(UUID semesterPublicId, TopicTitleChangeStatus status)` & `getTopicHistoryForSupervisor(UUID topicPublicId)` (GVHD chính & Đồng GVHD)**:
     - `@PreAuthorize("hasAuthority('VIEW_ADVISED_STUDENT') or hasAuthority('REVIEW_TOPIC') or hasRole('SUPERVISOR')")`
     - `@Transactional(readOnly = true)`
     - Cho phép cả **GVHD chính (`lecturer`)** và **Đồng GVHD (`coLecturer`)** xem danh sách và chi tiết lịch sử tên đề tài của sinh viên mình hướng dẫn.

5. **`processExpiredTopicConfirmationDeadlines()` (Hàm cho Job quét tự động)**:
   - `@Transactional(rollbackFor = Exception.class)`
   - Tìm các Deadline `TOPIC_CONFIRMATION` đang active và đã quá `endDate` của học kỳ `ONGOING`.
   - Tìm các `ThesisTopic` trong học kỳ có `status == IN_PROGRESS` và `currentStage == STAGE_1_ADVISOR_ASSIGNED`.
   - **Ưu tiên 1**: Bỏ qua mọi đề tài đang có bản ghi `topic_title_history` ở trạng thái `PENDING`.
   - **Ưu tiên 2**: Với các đề tài còn lại (chưa có tên được xác nhận và không có bản `PENDING`):
     - Nếu có `advisorRegistration.topicName`: gán `topic.name = advisorRegistration.topicName`, chuyển `topic.currentStage = STAGE_2_TOPIC_CONFIRMED`.
     - Nếu không có: chuyển `topic.status = DISQUALIFIED`, `topic.disqualificationReason = "Không chốt tên đề tài đúng hạn"`.

---

### 2.5. Tầng Controller & Scheduler
1. **`TopicTitleController.java` (`features/outline/controller/`)**:
   - Tuân thủ convention: **Không** dùng `@RequestMapping` cấp class, trả về `APIResponse<T>`, không đặt `@PreAuthorize` ở Controller:
     - `POST /topic/confirm-title` — Sinh viên gửi tên đề tài chính thức lần đầu (GĐ 2).
     - `POST /topic/change-title` — Sinh viên gửi yêu cầu xin đổi tên đề tài (sau khi đã chốt tên lần đầu).
     - `GET /topic/my-title-history` — Sinh viên xem thông tin đề tài và lịch sử tên đề tài của mình.
     - `GET /topic/title-request` — GVHD chính & Đồng GVHD (`coLecturer`) xem danh sách yêu cầu chốt/đổi tên đề tài của sinh viên mình hướng dẫn.
     - `GET /topic/{topicPublicId}/title-history` — GVHD chính & Đồng GVHD (`coLecturer`) xem lịch sử tên của một đề tài cụ thể.
     - `PUT /topic/title-request/{publicId}/review` — Chỉ GVHD chính phê duyệt (`APPROVED`) hoặc từ chối (`REJECTED`) yêu cầu.
2. **Scheduler (`configuration/schedule/StageDeadlineSchedule.java` hoặc tích hợp cùng `SemesterSchedule`)**:
   - Chạy định kỳ gọi `topicTitleService.processExpiredTopicConfirmationDeadlines()`.

---

## 3. Quyết định thiết kế đã xác nhận
- **Tách 2 endpoint riêng biệt cho Sinh viên**: `POST /topic/confirm-title` (chốt tên lần đầu có kiểm tra Deadline `TOPIC_CONFIRMATION`) và `POST /topic/change-title` (xin đổi tên đề tài không gắn Deadline).
- **Phân quyền giữa GVHD chính (`lecturer`) và Đồng GVHD (`coLecturer`)**:
  - **GVHD chính (`teacher.id == thesis_topic.lecturer_id`)**: Được quyền xem và **duyệt/từ chối** yêu cầu chốt/đổi tên đề tài.
  - **Đồng GVHD (`teacher.id == thesis_topic.co_lecturer_id`)**: Chỉ được **quyền xem** danh sách và lịch sử tên đề tài, bị chặn (`FORBIDDEN`) nếu gọi API duyệt/từ chối.
