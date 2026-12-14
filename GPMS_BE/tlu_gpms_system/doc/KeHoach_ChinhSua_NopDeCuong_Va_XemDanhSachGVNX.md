# Kế hoạch chỉnh sửa: Nộp đề cương trước khi phân công GVNX & Giảng viên nhận xét xem danh sách sinh viên được phân công

> **Mục tiêu thay đổi nghiệp vụ:**
> 1. Sau khi sinh viên **được phân công giảng viên hướng dẫn (GVHD)** và **đã có tên đề tài**, sinh viên **có thể nộp đề cương mà chưa cần có giảng viên nhận xét (GVNX)**.
> 2. Sau khi **Trưởng bộ môn (TBM) phân công giảng viên nhận xét**, giảng viên nhận xét **có thể xem được danh sách sinh viên được phân công nhận xét** (bao gồm cả sinh viên đã nộp đề cương trước đó lẫn sinh viên chưa nộp đề cương).

---

## 1. Đối chiếu hiện trạng Code & Tài liệu nghiệp vụ

Qua kiểm tra mã nguồn hiện tại và đặc tả [GD2_LamDoAn.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/GD2_LamDoAn.md), có 4 điểm lệch chính cần xử lý:

| Hạng mục | Hiện trạng trong code / tài liệu | Yêu cầu mới | Ảnh hưởng cần chỉnh sửa |
| :--- | :--- | :--- | :--- |
| **1. Điều kiện có GVNX khi nộp đề cương** | `ThesisOutlineServiceImpl.submitOutline` (dòng 103–105) kiểm tra `assignedReviewer == null` $\rightarrow$ ném lỗi `OUTLINE_REVIEWER_NOT_ASSIGNED (3079)`. | Sinh viên **không cần** có GVNX vẫn nộp được đề cương. | Bỏ kiểm tra `assignedReviewer == null`; cho phép tạo mới `ThesisOutline` với `reviewer = null`; guard null khi gửi thông báo SSE. |
| **2. Điều kiện có GVHD & tên đề tài khi nộp đề cương** | `validateTopicEligibleForSubmission` (dòng 512–522) chỉ check `currentStage >= STAGE_1_ADVISOR_ASSIGNED`. Đồng thời `AdvisorAssignmentServiceImpl` (dòng 943–947) đẩy tất cả đề tài lên `STAGE_2_TOPIC_CONFIRMED` kể cả khi `topic.name == null`. Do đó SV **chưa có tên đề tài vẫn nộp được đề cương**. | Sinh viên phải **được phân công GVHD** (`lecturer != null`) **và đã có tên đề tài** (`name != null && !name.isBlank()`) mới được nộp đề cương. | Siết điều kiện trong `submitOutline`: kiểm tra `topic.getLecturer() != null` và `topic.getName()` đã có giá trị hợp lệ (không rỗng/null). |
| **3. Phân công GVNX sau khi SV đã nộp đề cương** | `CommentingAssignmentServiceImpl` đã có nhánh `if (outline != null) outline.setReviewer(commentingTeacher)`. Tuy nhiên quy tắc hiện tại không gửi thông báo cho GVNX khi phân công (kể cả khi SV đã nộp bài `PENDING` trước đó). | TBM phân công GVNX bình thường trước hoặc sau khi SV nộp; GVNX thấy ngay sinh viên đó để thẩm định. | Giữ nguyên gán `reviewer` vào `ThesisOutline` hiện có; cân nhắc gửi thông báo cho GVNX nếu `outline.status == PENDING`. |
| **4. GVNX xem danh sách SV được phân công** | `GET /outline/review-list` (`getOutlinesForReviewer`) trả về `ThesisOutlineResponse` lọc theo `o.reviewer.id = :teacherId` (bao gồm cả `status == null` khi SV chưa nộp). Tuy nhiên: (a) không trả kèm deadline học kỳ, (b) `canReview` gán cứng `true` kể cả khi SV chưa nộp (`status == null`), (c) GVNX vừa được gán role `COMMENTING_LECTURER` nếu dùng JWT cũ vẫn xem được danh sách (vì `@PreAuthorize` đang tắt) nhưng sẽ bị 403 khi gọi `PUT /outline/{publicId}/review` nếu chưa refresh token. | Sau khi TBM phân công, GVNX xem được danh sách sinh viên được phân công nhận xét (dù SV đã nộp hay chưa nộp). | Bổ sung thông tin `deadline` vào kết quả trả về, chuẩn hóa `canReview` / hiển thị trạng thái "Chưa nộp" (`status == null`), rà soát quyền truy cập `GET /outline/review-list` và thông báo nhắc refresh token/phân quyền. |

---

## 2. Luồng nghiệp vụ mục tiêu

```mermaid
flowchart TD
    A["Cuối GĐ 1: TBM chốt danh sách GVHD (finalizeSupervisors)"] --> B{"Đề tài đã có tên<br/>(topic.name != null)?"}
    B -- "Đã có tên (Trường hợp A)" --> C["SV đủ điều kiện nộp đề cương ngay<br/>(kể cả khi chưa có GVNX)"]
    B -- "Chưa có tên (Trường hợp B)" --> D["Chặn nộp đề cương cho tới khi<br/>SV gửi tên & GVHD xác nhận (APPROVED)"]
    D --> C

    C --> E["SV nộp/nộp đè đề cương (POST /outline/submit)"]
    E --> F{"Đã có GVNX<br/>(outline.reviewer != null)?"}
    F -- "Chưa có GVNX" --> G["Tạo/cập nhật ThesisOutline (reviewer = null, status = PENDING)<br/>+ ThesisOutlineHistory (PENDING)"]
    F -- "Đã có GVNX" --> H["Cập nhật ThesisOutline (status = PENDING)<br/>+ History + Push Notification cho GVNX"]

    I["TBM phân công GVNX (manual / auto-distribute)"] --> J{"SV đã nộp đề cương trước đó<br/>(outline != null)?"}
    J -- "Chưa nộp (outline == null)" --> K["Tạo ThesisOutline (reviewer = GVNX, status = null)"]
    J -- "Đã nộp (outline != null, status = PENDING)" --> L["Cập nhật outline.reviewer = GVNX<br/>(giữ nguyên file, status = PENDING, histories)"]

    K --> M["GVNX xem danh sách (GET /outline/review-list)<br/>Thấy đủ SV đã nộp & chưa nộp được phân công"]
    L --> M
    H --> M
```

---

## 3. Kế hoạch chỉnh sửa chi tiết theo từng thành phần

### 3.1. Tài liệu đặc tả nghiệp vụ (`doc/work_flow/`)
* **File:** [GD2_LamDoAn.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/GD2_LamDoAn.md)
* **Nội dung cập nhật:**
  1. **Quy tắc chung (dòng 25–29) & GĐ 3 Điều kiện tiên quyết (dòng 183):**
     * Cập nhật lại quy tắc: Sinh viên **phải được phân công GVHD** và **đã có tên đề tài chính thức** (`thesis_topic.name != null`) mới được nộp đề cương; **không bắt buộc** phải có giảng viên nhận xét trước khi nộp.
     * Làm rõ: nếu sinh viên đang có yêu cầu **xin đổi tên** (`old_name != null`, `status = PENDING`), đề tài vẫn đã có tên hiện hữu nên sinh viên vẫn được nộp đề cương, nhưng GV nhận xét vẫn bị chặn duyệt `APPROVED` cho tới khi yêu cầu đổi tên được GVHD xử lý xong (giữ nguyên quy tắc ở Pha 3).
  2. **GĐ 3 Pha 1 (dòng 194–195):**
     * Bổ sung trường hợp TBM phân công GVNX **sau** khi sinh viên đã nộp đề cương: hệ thống giữ nguyên bản ghi `ThesisOutline` và `ThesisOutlineHistory` đã nộp, chỉ cập nhật `outline.reviewer = commentingTeacher`.
     * Làm rõ việc GVNX xem danh sách sinh viên được phân công qua `GET /outline/review-list` bao gồm cả sinh viên chưa nộp (`status = null`) và đã nộp (`PENDING`, `REQUEST_CHANGES`, `APPROVED`, `REJECTED`).
  3. **GĐ 3 Pha 2 (dòng 211–226):**
     * Bỏ điều kiện `outline != null && outline.reviewer != null`.
     * Thay bằng điều kiện `topic.lecturer != null`, `topic.currentStage == STAGE_2_TOPIC_CONFIRMED`, `topic.name != null && !topic.name.isBlank()`.
     * Cập nhật mục gửi thông báo: chỉ gửi thông báo cho GVNX nếu `outline.reviewer != null`.
* **File:** [Tong_Quan_3GDoan.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/Tong_Quan_3GDoan.md) và [outline.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/case_execution/outline.md) — đồng bộ lại mô tả điều kiện nộp đề cương và sơ đồ Mermaid cho khớp.

---

### 3.2. Tầng Exception / ErrorCode
* **File:** [ErrorCode.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/configuration/exception/ErrorCode.java) (dòng 407–443)
* **Chỉnh sửa đề xuất:**
  1. **Kiểm tra điều kiện chưa có GVHD / chưa có tên đề tài khi nộp đề cương:**
     * Nếu `topic.getLecturer() == null` hoặc `currentStage < STAGE_1_ADVISOR_ASSIGNED` hoặc `currentStage > STAGE_2_TOPIC_CONFIRMED`: ném `OUTLINE_STAGE_INVALID (3080)` (hoặc tách thông điệp rõ: `"Đề tài chưa được phân công giảng viên hướng dẫn hoặc không ở giai đoạn nộp đề cương"`).
     * Nếu đã có GVHD nhưng chưa có tên đề tài (`topic.getName() == null || topic.getName().isBlank()`):
       * **Phương án khuyến nghị:** Thêm mã lỗi mới `OUTLINE_TOPIC_TITLE_REQUIRED(3101, "Đề tài chưa có tên chính thức, vui lòng chốt tên đề tài trước khi nộp đề cương", HttpStatus.CONFLICT)` (hoặc tái sử dụng `OUTLINE_TOPIC_TITLE_NOT_CONFIRMED (3100)` — tuy nhiên tách riêng `3101` giúp FE phân biệt rõ lỗi khi SV nộp đề cương vs lỗi `3100` khi GVNX duyệt ĐẠT).
  2. **Mã `OUTLINE_REVIEWER_NOT_ASSIGNED (3079)`:**
     * Không ném ở `submitOutline` nữa. Giữ lại trong `ErrorCode.java` (hoặc đánh dấu `@Deprecated` comment) để không phá vỡ backward compatibility / enum ordinal nếu có chỗ tham chiếu.

---

### 3.3. Tầng Service: Cho phép SV nộp đề cương khi đã có GVHD + tên đề tài, chưa cần GVNX
* **File:** [ThesisOutlineServiceImpl.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisOutlineServiceImpl.java)
* **Chi tiết thay đổi trong `submitOutline` (dòng 76–213) & `validateTopicEligibleForSubmission` (dòng 512–522):**
  1. **Cập nhật `validateTopicEligibleForSubmission(ThesisTopic topic)`:**
     * Kiểm tra `topic.getStatus() == TopicStatus.IN_PROGRESS` $\rightarrow$ sai ném `TOPIC_NOT_IN_PROGRESS`.
     * Kiểm tra đã được phân công GVHD: `topic.getLecturer() != null` và `topic.getCurrentStage() != null && topic.getCurrentStage().getOrder() >= ThesisStage.STAGE_1_ADVISOR_ASSIGNED.getOrder()` $\rightarrow$ sai ném `OUTLINE_STAGE_INVALID`.
     * Kiểm tra thứ tự sau `OUTLINE_ALREADY_FINALIZED` (giữ nguyên lý do: đề tài đã `STAGE_3_OUTLINE_APPROVED` vẫn trả `OUTLINE_ALREADY_FINALIZED` trước khi check cận trên `STAGE_2_TOPIC_CONFIRMED`).
     * Kiểm tra đã có tên đề tài chính thức:
       * `topic.getName() != null && !topic.getName().isBlank()` và `topic.getCurrentStage() == ThesisStage.STAGE_2_TOPIC_CONFIRMED`.
       * Nếu chưa có tên (`topic.getName() == null || topic.getName().isBlank()`): ném `OUTLINE_TOPIC_TITLE_REQUIRED` (hoặc `OUTLINE_STAGE_INVALID` tùy phương án chọn ở mục 3.2).
       * *Lưu ý trường hợp đang xin chốt tên lần đầu (`PENDING` trong `topic_title_history`):* khi chưa được GVHD duyệt, `topic.getName()` vẫn là `null`, nên tự động bị chặn đúng nghiệp vụ. Khi đang xin **đổi tên** (`topic.getName() != null` và có `TopicTitleHistory` `PENDING`), SV vẫn được nộp đề cương theo tên hiện có; GVNX chỉ không được duyệt `APPROVED` cho đến khi đổi tên xong (`validateTopicTitleConfirmedForApproval` vẫn giữ nguyên).
  2. **Bỏ chặn khi chưa có GVNX (dòng 101–105):**
     * Xóa đoạn:
       ```java
       if (assignedReviewer == null) {
           throw new AppException(ErrorCode.OUTLINE_REVIEWER_NOT_ASSIGNED);
       }
       ```
     * Khi `outline == null`: `ThesisOutline.builder()` khởi tạo với `reviewer(null)`, `deadline(deadline)`.
     * Khi `outline != null`: giữ `targetOutline.getReviewer()` (có thể là `null` hoặc đã có GVNX nếu được TBM gán trước đó).
  3. **Sửa lỗi NullPointerException khi gửi thông báo (dòng 207–212):**
     * Đổi từ `if (assignedReviewer.getAccount() != null)` thành:
       ```java
       if (assignedReviewer != null && assignedReviewer.getAccount() != null) {
           notificationService.pushNotification(
                   "Sinh viên " + getStudentName(topic) + " đã nộp đề cương chờ bạn thẩm định.",
                   assignedReviewer.getAccount()
           );
       }
       ```
     * *(Cân nhắc bổ sung)*: Nếu chưa có GVNX (`assignedReviewer == null`), có thể không gửi thông báo cho GVNX (đợi lúc TBM phân công) hoặc gửi thông báo cho GVHD chính biết sinh viên đã nộp đề cương để GVHD vào góp ý (Pha 3b).
  4. **Đơn giản hóa `resolveOutlineTitle` (dòng 660–674):**
     * Vì đã bắt buộc `topic.getName() != null` và ở `STAGE_2_TOPIC_CONFIRMED`, nếu SV không nhập `title` riêng thì luôn kế thừa `topic.getName()`.

---

### 3.4. Tầng Service & Repository: Giảng viên nhận xét xem danh sách sinh viên được phân công
* **Các file liên quan:**
  * [ThesisOutlineController.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/controller/ThesisOutlineController.java)
  * [ThesisOutlineServiceImpl.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisOutlineServiceImpl.java)
  * [ThesisOutlineRepository.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/repository/ThesisOutlineRepository.java)
  * [ThesisOutlineMapping.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/mapper/ThesisOutlineMapping.java)

* **Phân tích & Chỉnh sửa chi tiết:**
  1. **Kiểm tra khả năng xem danh sách ngay sau khi TBM phân công (`GET /outline/review-list`):**
     * Hiện tại `ThesisOutlineRepository.findForReviewerView(teacherId, semesterPublicId, status)` truy vấn bảng `thesis_outline` với điều kiện `r IS NOT NULL AND r.id = :reviewerTeacherId AND se.publicId = :semesterPublicId AND (:status IS NULL OR o.status = :status)`.
     * Khi TBM phân công GVNX:
       * Nếu SV **chưa nộp đề cương**: `CommentingAssignmentServiceImpl` tạo `ThesisOutline(thesisTopic, reviewer, status = null)`. Khi GVNX gọi `GET /outline/review-list` (không truyền `status`), kết quả **đã bao gồm** sinh viên này (với `status = null`, `outlineFile = null`).
       * Nếu SV **đã nộp đề cương trước đó**: `CommentingAssignmentServiceImpl` gán `reviewer` vào `ThesisOutline` đang có `status = PENDING`. Khi GVNX gọi `GET /outline/review-list`, kết quả **bao gồm** sinh viên này kèm `outlineFile`, `submittedAt`, `status = PENDING`.
     * **Cần đảm bảo không bật `@PreAuthorize` chặn role trên `getOutlinesForReviewer` (dòng 378) và `getOutlineDetail` (dòng 413):**
       * Lý do 1: Khi TBM vừa gọi API phân công GVNX, role `COMMENTING_LECTURER` mới được ghi vào DB (`user_role`), nhưng **JWT hiện tại của giảng viên chưa có role này** cho đến khi đăng nhập lại / refresh token. Không đặt `@PreAuthorize` trên API đọc (chỉ check `getCurrentTeacher()` + lọc theo `r.id = teacher.getId()`) giúp GVNX **xem được ngay danh sách sinh viên được phân công** sau khi TBM phân công xong.
       * Lý do 2: Phù hợp với security test hiện có (`TC_SEC_035` trong `DuyetDeCuongIntegrationTest` yêu cầu `SUPERVISOR` gọi `GET /outline/review-list` trả về `200` với `data = []`, và sinh viên gọi trả về `403` `"Tài khoản hiện tại không phải là giảng viên"`).
       * *Lưu ý thêm:* Nếu muốn GVNX mới được phân công **bấm duyệt (`PUT /outline/{publicId}/review`)** mà không cần đăng xuất đăng nhập lại, cần cân nhắc xem `reviewOutline` có giữ `@PreAuthorize("hasAuthority('REVIEW_OUTLINE') or hasRole('COMMENTING_LECTURER')")` (yêu cầu refresh token như comment dòng 450 ở `CommentingAssignmentServiceImpl`) hay chuyển sang cho phép role `SUPERVISOR` / `TEACHER` vào hàm rồi Service kiểm tra `outline.getReviewer().getId().equals(currentTeacher.getId())` (lưu ý nếu đổi `@PreAuthorize` trên `reviewOutline` thì `TC_SEC_033` và `TC_SEC_035` sẽ cần rà soát lại). Trước mắt **giữ nguyên `@PreAuthorize` trên `reviewOutline`**, chỉ đảm bảo xem danh sách & xem chi tiết hoạt động ngay lập tức.
  2. **Bổ sung deadline & chuẩn hóa `canReview` trong `getOutlinesForReviewer`:**
     * Trong `getOutlinesForReviewer`:
       * Truyền `OutlineDeadlineHelper.DeadlineSnapshot` của học kỳ vào `thesisOutlineMapping.toResponse(...)` (giống `getMyOutline`), giúp màn hình GVNX biết luôn trạng thái hạn nộp/chấm mà không bị thiếu thông tin deadline nếu cần.
     * **Chuẩn hóa `canReview` với bản ghi chưa nộp (`status == null`) vs đã nộp:**
       * Khi `outline.getStatus() == null` (SV chưa nộp đề cương): nên trả `canReview = false` (vì chưa có file đề cương để thẩm định), còn với các trạng thái đã nộp (`PENDING`, `REQUEST_CHANGES`, `APPROVED`, `REJECTED`) giữ hành vi hiện tại (`canReview = true` theo `ITC068` của `DuyetDeCuongIntegrationTest`, hoặc tách rõ cờ mới nếu FE cần phân biệt nút bấm).
  3. **Kiểm tra sắp xếp trong `ThesisOutlineRepository.findForReviewerView`:**
     * Kiểm tra `ORDER BY CASE WHEN o.submittedAt IS NULL THEN 1 ELSE 0 END, o.submittedAt DESC, o.id DESC` để chắc chắn mọi DB/dialect đều xếp bài đã nộp lên trước, sinh viên chưa nộp (`submittedAt IS NULL`) xuống dưới ổn định theo `o.id DESC`.
  4. **Hỗ trợ lọc sinh viên chưa nộp (tùy chọn mở rộng API):**
     * `GET /outline/review-list` hiện nhận `status` (`PENDING`, `REQUEST_CHANGES`, `APPROVED`, `REJECTED`). Khi `status == null` trả về tất cả (cả chưa nộp lẫn đã nộp).
     * Nếu FE muốn có tab riêng `"Chưa nộp đề cương"` hoặc lọc riêng, có thể bổ sung query param tùy chọn `@RequestParam(name = "submitted", required = false) Boolean submitted` (`true`: `o.status IS NOT NULL`, `false`: `o.status IS NULL`, `null`: tất cả) mà vẫn tương thích 100% với các client hiện tại.

---

### 3.5. Tầng phân công GVNX (`CommentingAssignmentServiceImpl` & `ThesisTopicRepository`)
* **Các file liên quan:**
  * [CommentingAssignmentServiceImpl.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/service/impl/CommentingAssignmentServiceImpl.java)
  * [ThesisTopicRepository.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/repository/ThesisTopicRepository.java)
* **Các điểm cần rà soát & chỉnh sửa:**
  1. **Gán GVNX cho đề tài đã nộp đề cương trước (`outline != null && outline.reviewer == null`):**
     * Trong `ThesisTopicRepository.findUnassignedTopicsBySemesterId`: điều kiện `(o.id IS NULL OR o.reviewer IS NULL)` đã bao gồm cả trường hợp SV đã nộp đề cương trước khi có GVNX. Cần kiểm tra giữ nguyên điều kiện này.
     * Trong `assignCommentingLecturerManual` và `distributeCommentingLecturersEqually`: khi `outline != null`, hiện tại code chỉ gọi `outline.setReviewer(commentingTeacher)` và save — đảm bảo **không** ghi đè `status`, `outlineFile`, `submittedAt`, `title`, `deadline`, `histories`.
  2. **Thông báo khi TBM phân công GVNX cho đề tài đã có đề cương `PENDING` (cân nhắc nghiệp vụ):**
     * Hiện tại `GD2_LamDoAn.md` quy định không gửi thông báo khi phân công GVNX.
     * Tuy nhiên, nếu SV nộp đề cương *trước* khi TBM phân công GVNX, lúc SV nộp không gửi được thông báo cho GVNX (vì lúc đó `reviewer == null`). Khi TBM phân công sau đó, nên cân nhắc:
       * **Phương án A (giữ nguyên quy tắc không thông báo):** GVNX vào màn hình danh sách (`GET /outline/review-list`) sẽ thấy các đề cương `PENDING` đang chờ chấm.
       * **Phương án B (gửi thông báo khi có bài chờ chấm):** Chỉ gửi thông báo cho GVNX được phân công nếu trong batch phân công có đề tài đang ở `outline.status == PENDING` (ví dụ: *"Bạn được phân công nhận xét X đề cương đang chờ thẩm định"*). *(Nếu chọn Phương án B, cần cập nhật `GD2_LamDoAn.md` mục Thông báo Pha 1 và kiểm tra `PhanCongGVNXIntegrationTest`).*
  3. **Kiểm tra điều kiện tên đề tài khi TBM phân công GVNX (`isEligibleForCommenting` / `assignCommentingLecturerManual` / `findUnassignedTopicsBySemesterId`):**
     * Hiện tại `CommentingAssignmentServiceImpl` kiểm tra `topic.getCurrentStage().getOrder() >= STAGE_2_TOPIC_CONFIRMED.getOrder()` nhưng không kiểm tra `topic.getName() != null`.
     * Theo cấu trúc hiện tại (`finalizeSupervisors` đưa cả SV chưa có tên lên `STAGE_2_TOPIC_CONFIRMED`), TBM vẫn phân công GVNX trước được cho mọi SV đã có GVHD, hoặc nếu muốn TBM chỉ phân công sau khi SV có tên đề tài thì bổ sung điều kiện `topic.getName() != null && !topic.getName().isBlank()`. **Khuyến nghị:** giữ cho phép TBM phân công GVNX cho tất cả SV `IN_PROGRESS` đã có GVHD (không chặn phân công nếu chưa có tên), vì quy trình mới tách độc lập việc SV nộp đề cương (cần GVHD + tên đề tài) với việc TBM phân công GVNX (có thể làm trước hoặc sau).
  4. **Trường hợp TBM xem danh sách phân công (`getAllStudents`):**
     * `StudentAssignmentResponseDTO` có thể bổ sung thêm trạng thái đề cương (`outlineStatus`) nếu màn hình phân công của TBM cần thấy sinh viên nào đã nộp đề cương đang chờ gán GVNX (tùy chọn).

---

### 3.6. Job tự động quét hạn (`StageDeadlineSchedule` & `processExpiredOutlineSubmissionDeadlines`)
* **File:** [ThesisOutlineServiceImpl.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisOutlineServiceImpl.java) (dòng 449–506)
* **Kiểm tra tương thích:**
  * `StageDeadlineSchedule` chạy Job chốt tên (`processExpiredTopicConfirmationDeadlines`) **trước** Job đề cương (`processExpiredOutlineSubmissionDeadlines`).
  * Nếu SV chưa có tên đề tài (`topic.name == null`) và không có yêu cầu chốt tên `PENDING` $\rightarrow$ bị Job chốt tên loại (`DISQUALIFIED` vì không chốt tên đúng hạn) trước, Job đề cương bỏ qua.
  * Nếu SV đã có tên đề tài và đã nộp đề cương (`outline.status == PENDING`) dù **chưa có GVNX** (`reviewer == null`) $\rightarrow$ Job đề cương **bỏ qua (`Ưu tiên 1: PENDING`)**, SV không bị loại oan; TBM chuyển mốc sang `EXTENDED`, phân công GVNX và GVNX thực hiện chấm bình thường.
  * Nếu SV đã có tên đề tài nhưng chưa nộp hoặc đang `REQUEST_CHANGES` khi hết hạn $\rightarrow$ Job đề cương chuyển `DISQUALIFIED` như cũ.
  * **Kết luận:** Logic Job quét hạn hiện tại **đã tương thích**, không cần sửa thuật toán quét, chỉ kiểm tra lại unit test cho case `outline.status == PENDING && outline.reviewer == null`.

---

## 4. Kế hoạch cập nhật Unit Test & Integration Test

Khi thay đổi logic `submitOutline` và `getOutlinesForReviewer`, cần cập nhật các bộ test hiện có và bổ sung case mới:

1. **[ThesisOutlineServiceImplTest.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisOutlineServiceImplTest.java):**
   * **`UTC003_submitOutline_stage1NullTitle_doesNotInheritTentativeName` (dòng 371):** Cập nhật/thay thế vì theo nghiệp vụ mới, đề tài ở `STAGE_1` hoặc chưa có tên đề tài không được nộp đề cương.
   * **`UTC016_submitOutline_topicBeforeAdvisorAssigned_throwOutlineStageInvalid` (dòng 774):** Bổ sung case `lecturer == null` và case `currentStage == STAGE_2_TOPIC_CONFIRMED` nhưng `topic.name == null` (hoặc blank) $\rightarrow$ bị chặn với mã lỗi tương ứng.
   * **`UTC017_submitOutline_reviewerNotAssigned_throwOutlineReviewerNotAssigned` (dòng 800):** **Đổi sang test NORMAL:** khi `thesisOutlineRepository.findByThesisTopicId` trả về `Optional.empty()` (hoặc `outline.reviewer == null`), `submitOutline` **thành công**, lưu `ThesisOutline` (`reviewer = null`, `status = PENDING`), tạo `ThesisOutlineHistory`, và **không** gọi `notificationService.pushNotification` (không NPE).
   * **`UTC024_reviewOutline_requestChangesAtStage1_updateOutlineKeepTopicUnchanged` (dòng 1028):** Rà soát nếu đề tài không còn nộp ở `STAGE_1` nữa.
   * **Nhóm `getOutlinesForReviewer` (`UTC050–UTC052`, dòng 1807+):** Bổ sung test case GVNX xem danh sách bao gồm cả bản ghi `status == null` (được phân công khi SV chưa nộp) và bản ghi `PENDING` (được phân công sau khi SV đã nộp), kiểm tra `canReview` và thông tin deadline nếu thêm.
   * **Nhóm `processExpiredOutlineSubmissionDeadlines` (`UTC063`):** Bổ sung xác nhận `outline.status == PENDING` với `reviewer == null` vẫn được bỏ qua.

2. **[NopDeCuongIntegrationTest.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/features/outline/controller/NopDeCuongIntegrationTest.java):**
   * **`ITC047_submitOutline_whenReviewerNotAssigned_returns409` (dòng 978):** Chuyển sang test thành công (HTTP 200, code 1000): SV có GVHD + có tên đề tài chính thức nhưng **chưa có GVNX** nộp đề cương thành công, tạo `ThesisOutline` (`commenting_lecture_id IS NULL`, `status = PENDING`) và 1 `ThesisOutlineHistory` (`PENDING`), không lỗi NPE thông báo.
   * **Bổ sung test case mới:** SV đã được phân công GVHD (`STAGE_2_TOPIC_CONFIRMED`) nhưng **`topic.name == null`** (chưa có tên đề tài, hoặc mới gửi chốt tên đang `PENDING`) gọi `POST /outline/submit` $\rightarrow$ bị chặn (HTTP 409).
   * **Bổ sung test case end-to-end liên thông:** SV nộp đề cương khi chưa có GVNX $\rightarrow$ TBM phân công GVNX $\rightarrow$ GVNX gọi `GET /outline/review-list` thấy ngay SV đó kèm file đề cương đã nộp.

3. **[DuyetDeCuongIntegrationTest.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/features/outline/controller/DuyetDeCuongIntegrationTest.java):**
   * Giữ nguyên `ITC068`, `ITC069`, `TC_SEC_035`.
   * Bổ sung case GVNX được TBM phân công khi SV **chưa nộp đề cương** (`status == null`): gọi `GET /outline/review-list` (không truyền `status`) thấy SV đó trong danh sách; nếu gọi với `status = PENDING` thì không thấy SV chưa nộp.

4. **[CommentingAssignmentServiceImplTest.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/features/outline/service/impl/CommentingAssignmentServiceImplTest.java) & [PhanCongGVNXIntegrationTest.java](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/src/test/java/com/example/tlu_gpms_system/features/outline/controller/PhanCongGVNXIntegrationTest.java):**
   * Bổ sung case TBM phân công thủ công / tự động cho đề tài đã có `ThesisOutline` (`status = PENDING`, `outlineFile != null`, `reviewer = null`): xác nhận cập nhật đúng `reviewer` mà **giữ nguyên** `status`, `outlineFile`, `title`, `submittedAt`.

---

## 5. Thứ tự thực hiện đề xuất & Các điểm cần xác nhận trước khi code

### Thứ tự thực hiện
1. Chốt 3 câu hỏi nghiệp vụ nhỏ bên dưới (nếu cần điều chỉnh theo ý muốn).
2. Cập nhật tài liệu [GD2_LamDoAn.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/GD2_LamDoAn.md) (và [Tong_Quan_3GDoan.md](file:///d:/Đồ%20án/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/Tong_Quan_3GDoan.md)).
3. Cập nhật `ErrorCode.java` và `ThesisOutlineServiceImpl.java` (`submitOutline`, `validateTopicEligibleForSubmission`, `getOutlinesForReviewer`).
4. Cập nhật `ThesisOutlineMapping.java` và `ThesisOutlineRepository.java` (truyền `deadline`, sắp xếp `submittedAt IS NULL` xuống cuối).
5. Rà soát/cập nhật `CommentingAssignmentServiceImpl.java` (nếu có thông báo khi phân công đề tài đã nộp `PENDING`).
6. Cập nhật & chạy toàn bộ unit test + integration test trong `features/outline` (kiểm tra cả test báo cáo `Report` nếu có dùng chung fixture).

### Các điểm cần chốt nhanh trước khi triển khai code
1. **Mã lỗi khi SV chưa có tên đề tài mà bấm nộp đề cương:** Dùng riêng mã mới `OUTLINE_TOPIC_TITLE_REQUIRED (3101)` hay dùng lại `OUTLINE_STAGE_INVALID (3080)`? *(Đề xuất: thêm mã `3101` để FE hiển thị thông báo chính xác cho SV).*
2. **Khi SV đã nộp đề cương (`PENDING`) rồi TBM mới phân công GVNX:** Có cần bắn thông báo SSE cho GVNX ngay lúc TBM phân công không, hay giữ quy tắc không thông báo khi phân công?
3. **Khi GVNX xem danh sách `GET /outline/review-list` mà có SV chưa nộp đề cương (`status == null`):** Trường `canReview` nên trả về `false` (chỉ được xem, chưa duyệt được vì chưa có bài) hay giữ `true`? *(Lưu ý: `ITC068` chỉ test 4 trạng thái đã nộp `PENDING/REQUEST_CHANGES/APPROVED/REJECTED`, nên trả `false` khi `status == null` sẽ không làm hỏng `ITC068` và giúp FE ẩn nút "Duyệt" hợp lý).*
