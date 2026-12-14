# Báo Cáo Lỗi (Bug Report): Nhận xét của GVHD bị nhảy từ lần nộp "Yêu cầu chỉnh sửa" sang lần nộp mới "Đang chờ duyệt" trong bảng Lịch sử nộp đề cương

## 1. Thông tin chung
- **Phân hệ**: Quản lý & Thẩm định Đề cương (`outline` — Giai đoạn nộp, thẩm định và góp ý đề cương)
- **Màn hình bị ảnh hưởng (FE)**:
  - **Portal Sinh viên (`Frontend/Student`)**:
    - `src/features/outline_management/pages/StudentOutlinePage.tsx` (Bảng **Lịch sử nộp đề cương** — cột **Nhận xét của GVHD**, dòng 682–695, 746–748)
    - `src/features/outline_management/types/outline.types.ts` (`ThesisOutlineHistoryResponse`, dòng 5–16)
  - **Portal Giảng viên (`Frontend/Lecturer`)**:
    - `src/features/lecturer/outline_review/components/OutlineReviewModals.tsx` (Modal **Lịch sử các lần nộp đề cương** `OutlineHistoryModal` — cột **GÓP Ý CỦA GVHD**, dòng 633–648, 736–751)
- **Thành phần liên quan (BE — `tlu_gpms_system`)**:
  - `src/main/java/com/example/tlu_gpms_system/features/outline/entity/ThesisOutlineHistory.java`
  - `src/main/java/com/example/tlu_gpms_system/features/outline/entity/ThesisOutline.java`
  - `src/main/java/com/example/tlu_gpms_system/features/outline/dto/response/ThesisOutlineHistoryResponse.java`
  - `src/main/java/com/example/tlu_gpms_system/features/outline/mapper/ThesisOutlineMapping.java`
  - `src/main/java/com/example/tlu_gpms_system/features/outline/repository/ThesisOutlineHistoryRepository.java`
  - `src/main/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisOutlineServiceImpl.java`
  - API:
    - `PUT /outline/{outlinePublicId}/advisor-feedback` (`ThesisOutlineController.writeAdvisorFeedback`)
    - `POST /outline/submit` (`ThesisOutlineController.submitOutline`)
    - `GET /outline/my-outline` (`ThesisOutlineController.getMyOutline`)
    - `GET /outline/{outlinePublicId}` (`ThesisOutlineController.getOutlineDetail`)
- **Mức độ ưu tiên**: Cao (Làm sai lệch lịch sử nhận xét theo từng phiên bản đề cương trên cả màn hình Sinh viên và Giảng viên; khiến sinh viên và giảng viên hiểu nhầm GVHD đã nhận xét cho bản mới đang chờ duyệt trong khi thực tế đó là nhận xét của bản cũ bị yêu cầu chỉnh sửa).

---

## 2. Mô tả lỗi (Summary)
Khi sinh viên nộp đề cương **Lần 1**, bị Giảng viên nhận xét (GVNX) đánh giá **Yêu cầu chỉnh sửa (`REQUEST_CHANGES`)** và Giảng viên hướng dẫn (GVHD) có viết **Nhận xét / Góp ý của GVHD (`advisorFeedback`)** cho lần nộp 1.

Sau đó, sinh viên chỉnh sửa và nộp lại đề cương **Lần 2** (trạng thái **`PENDING` — Đang chờ duyệt**):
1. **Trên màn hình Sinh viên (`StudentOutlinePage.tsx`)**: Ở bảng **Lịch sử nộp đề cương**, cột **Nhận xét của GVHD** tại dòng **Lần 1 (`Yêu cầu chỉnh sửa`)** bị mất nội dung (hiển thị `—`), và nội dung nhận xét đó lại **nhảy lên dòng Lần 2 (`Đang chờ duyệt`)**.
2. **Trên màn hình Giảng viên (`OutlineReviewModals.tsx` — `OutlineHistoryModal`)**: Trong modal **Lịch sử các lần nộp đề cương**, cột **GÓP Ý CỦA GVHD** tại dòng **Lần 1 (`Yêu cầu chỉnh sửa`)** cũng hiển thị `—`, còn nhận xét của GVHD ở Lần 1 lại **nhảy sang dòng Lần 2 (`Chờ duyệt`)**.
3. **Trên bản ghi đề cương hiện tại (`ThesisOutline`)**: Khi sinh viên nộp lại bản mới (tạo phiên bản mới `PENDING` sau `REQUEST_CHANGES`), trường `advisorFeedback` (cũng như `reviewFeedback`, `reviewedAt`) trên bảng `thesis_outline` vẫn giữ nguyên dữ liệu cũ của phiên bản trước thay vì được làm mới cho lần nộp mới.

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. **Sinh viên** nộp file đề cương **Lần 1** (`POST /outline/submit`) → Bản ghi lịch sử Lần 1 được tạo với `status = PENDING`.
2. **Giảng viên nhận xét (GVNX)** chấm đề cương Lần 1 với quyết định **`REQUEST_CHANGES`** (Yêu cầu chỉnh sửa) qua `PUT /outline/{outlinePublicId}/review`.
3. **Giảng viên hướng dẫn chính (GVHD)** vào ghi nhận xét góp ý cho đề cương Lần 1 qua `PUT /outline/{outlinePublicId}/advisor-feedback` (ví dụ: *"Đồng ý với góp ý của GVNX, em cần bổ sung thêm chương 3"*).
   - Lúc này kiểm tra bảng lịch sử nộp đề cương: dòng Lần 1 (`REQUEST_CHANGES`) hiển thị đúng nhận xét của GVHD.
4. **Sinh viên** sửa bài và nộp lại file đề cương **Lần 2** (`POST /outline/submit`) → Hệ thống tạo bản ghi lịch sử Lần 2 với `status = PENDING` (Đang chờ duyệt).
5. **Sinh viên** mở màn hình **Đề cương** (`/student/outline`) hoặc **Giảng viên (GVHD / GVNX)** bấm nút **Lịch sử** trên màn hình **Duyệt đề cương** (`/lecturer/outline-review`) và quan sát cột **Nhận xét của GVHD / Góp ý của GVHD**.

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Vị trí / Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **Dòng lịch sử Lần 1 (`REQUEST_CHANGES`)** | Cột **Nhận xét của GVHD** bị trống (`—`), mất nhận xét mà GVHD đã góp ý ở Lần 1. | Giữ nguyên nhận xét của GVHD đã góp ý cho Lần 1 (`"Đồng ý với góp ý của GVNX, em cần bổ sung thêm chương 3"`). |
| **Dòng lịch sử Lần 2 (`PENDING` — mới nộp lại)** | Cột **Nhận xét của GVHD** tự động hiển thị nhận xét cũ của GVHD từ Lần 1 dù GVHD chưa hề nhận xét cho bản Lần 2. | Hiển thị `—` (chưa có nhận xét của GVHD cho lần nộp mới), chỉ hiển thị khi GVHD thực sự gửi góp ý cho lần nộp 2. |
| **API `GET /outline/my-outline` & `GET /outline/{id}` (`histories[]`)** | Các phần tử trong `histories[]` (`ThesisOutlineHistoryResponse`) **không có trường `advisorFeedback`**. | Mỗi phần tử trong `histories[]` trả về đúng `advisorFeedback` gắn với lần nộp đó. |
| **Trường `outline.advisorFeedback` khi vừa nộp lại bản mới (`PENDING` sau `REQUEST_CHANGES`)** | Vẫn giữ nguyên chuỗi `advisorFeedback` của lần nộp trước trên `ThesisOutline`. | Được reset về `null` trên `ThesisOutline` khi tạo lượt nộp mới sau `REQUEST_CHANGES` (lịch sử cũ đã được bảo toàn trong `ThesisOutlineHistory` của lần trước). |

---

## 5. Nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Nguyên nhân gốc từ phía Backend (`tlu_gpms_system`)

1. **Entity `ThesisOutlineHistory` chưa có cột lưu nhận xét của GVHD theo từng lần nộp**:
   - Trong `ThesisOutlineHistory.java` (dòng 60–71), bảng `thesis_outline_history` hiện chỉ lưu thông tin chấm của GVNX (`reviewer`, `review_feedback`, `reviewed_at`), **không có cột `advisor_feedback`**:
     ```java
     // Thông tin người tạo
     @ManyToOne(fetch = FetchType.LAZY)
     @JoinColumn(name = "reviewer_id")
     Teacher reviewer;

     // Ý kiến nhận xét của GV ở lần nộp này
     @Column(name = "review_feedback", columnDefinition = "TEXT")
     String reviewFeedback;

     // Thời điểm GV nhận xét lần nộp này
     @Column(name = "reviewed_at")
     LocalDateTime reviewedAt;
     ```
   - Trường `advisorFeedback` chỉ tồn tại duy nhất trên bảng cha `ThesisOutline` (`ThesisOutline.java`, dòng 86–88):
     ```java
     // Ý kiến nhận xét / phản hồi của giáo viên hướng dẫn
     @Column(name = "advisor_feedback", columnDefinition = "TEXT")
     String advisorFeedback;
     ```

2. **DTO `ThesisOutlineHistoryResponse` và `ThesisOutlineMapping` không có trường `advisorFeedback`**:
   - `ThesisOutlineHistoryResponse.java` (dòng 16–31) và `ThesisOutlineMapping.toHistoryResponse(...)` (dòng 20–40) chỉ trả về `reviewerPublicId`, `reviewerName`, `reviewFeedback`, `reviewedAt`, hoàn toàn không có `advisorFeedback` cho từng bản ghi lịch sử.

3. **Khi GVHD viết nhận xét (`writeAdvisorFeedback`), Backend chỉ lưu vào `ThesisOutline` mà không lưu vào `ThesisOutlineHistory`**:
   - Tại `ThesisOutlineServiceImpl.writeAdvisorFeedback(...)` (dòng 305–306):
     ```java
     // Nhận xét của GVHD chỉ mang tính góp ý, không đổi trạng thái hay mốc tiến trình
     outline.setAdvisorFeedback(request.getFeedback().trim());
     thesisOutlineRepository.save(outline);
     ```
   - Backend không cập nhật `advisorFeedback` vào bản ghi `ThesisOutlineHistory` mới nhất của đề cương hiện tại.

4. **Khi sinh viên nộp lại đề cương mới sau `REQUEST_CHANGES` (`submitOutline`), Backend không làm mới `advisorFeedback` trên `ThesisOutline`**:
   - Tại `ThesisOutlineServiceImpl.submitOutline(...)` (dòng 143–185):
     ```java
     boolean isPendingBefore = targetOutline.getStatus() == OutlineStatus.PENDING;

     targetOutline.setOutlineFile(fileUrl);
     targetOutline.setTitle(resolvedTitle);
     targetOutline.setStatus(OutlineStatus.PENDING);
     targetOutline.setSubmittedAt(now);
     ThesisOutline persistedOutline = thesisOutlineRepository.save(targetOutline);
     ```
   - Khi `!isPendingBefore` (sinh viên nộp lại bản mới sau khi bị `REQUEST_CHANGES`), Backend tạo một bản ghi `ThesisOutlineHistory` mới (`status = PENDING`), đổi `targetOutline.outlineFile` sang file mới, nhưng **`targetOutline.advisorFeedback` (cũng như `reviewFeedback`, `reviewedAt`) vẫn giữ giá trị của lần nộp cũ**.

### 5.2. Cơ chế hiển thị phía Frontend (`Frontend/Student` & `Frontend/Lecturer`) làm bộc lộ lỗi

Do API Backend không trả về `advisorFeedback` trong từng phần tử của `histories[]`, cả hai portal Sinh viên và Giảng viên đã phải gắn `outlineData.advisorFeedback` / `detailData.advisorFeedback` vào **dòng lịch sử mới nhất (`isLatestRow`)** (dòng khớp `outlineHistoryFile === outlineFile` hoặc `idx === 0`):

- **Tại `Frontend/Student/src/features/outline_management/pages/StudentOutlinePage.tsx` (dòng 685–691)**:
  ```tsx
  const isLatestRow = hasExactOutlineFileMatch
    ? row.outlineHistoryFile === outlineData?.outlineFile
    : idx === 0
  const rowAdvisorFeedback =
    isLatestRow && outlineData?.advisorFeedback
      ? outlineData.advisorFeedback
      : null
  ```
- **Tại `Frontend/Lecturer/src/features/lecturer/outline_review/components/OutlineReviewModals.tsx` (dòng 639–647)**:
  ```tsx
  const hasExactOutlineFileMatch = histories.some(
    (row) => row.outlineHistoryFile === detailData?.outlineFile,
  )
  const isLatestRow = hasExactOutlineFileMatch
    ? h.outlineHistoryFile === detailData?.outlineFile
    : i === 0
  const rowAdvisorFeedback =
    h.advisorFeedback ||
    (isLatestRow ? detailData?.advisorFeedback : null)
  ```

Khi sinh viên nộp lại bản mới (**Lần 2 — `PENDING`**):
- `outlineData.outlineFile` đổi sang URL file của **Lần 2**.
- Dòng **Lần 2 (`PENDING`)** trở thành `isLatestRow = true` → nhận `outlineData.advisorFeedback` (vốn là nhận xét của GVHD ở Lần 1 chưa được xóa).
- Dòng **Lần 1 (`REQUEST_CHANGES`)** trở thành `isLatestRow = false` và không có `row.advisorFeedback` từ BE → hiển thị `—`.
- Hệ quả: Nhận xét của GVHD bị nhảy từ dòng Lần 1 (`REQUEST_CHANGES`) sang dòng Lần 2 (`PENDING`).

---

## 6. Đề xuất hướng xử lý (Proposed Solution)

### 6.1. Phía Backend (`tlu_gpms_system`) — **Bắt buộc**

1. **Bổ sung cột `advisor_feedback` vào `ThesisOutlineHistory.java`**:
   ```java
   // Ý kiến nhận xét / góp ý của giảng viên hướng dẫn ở lần nộp này
   @Column(name = "advisor_feedback", columnDefinition = "TEXT")
   String advisorFeedback;
   ```
2. **Bổ sung trường `advisorFeedback` vào `ThesisOutlineHistoryResponse.java` và `ThesisOutlineMapping.java`**:
   - Trong `ThesisOutlineHistoryResponse.java`:
     ```java
     String advisorFeedback;
     ```
   - Trong `ThesisOutlineMapping.toHistoryResponse(ThesisOutlineHistory history)`:
     ```java
     .advisorFeedback(history.getAdvisorFeedback())
     ```
3. **Bổ sung phương thức lấy bản ghi lịch sử mới nhất trong `ThesisOutlineHistoryRepository.java`**:
   ```java
   Optional<ThesisOutlineHistory> findFirstByThesisOutlineIdOrderBySubmittedAtDesc(Long thesisOutlineId);
   ```
4. **Cập nhật `ThesisOutlineServiceImpl.writeAdvisorFeedback(...)`**:
   - Khi GVHD gửi góp ý, ngoài việc lưu `outline.setAdvisorFeedback(trimmedFeedback)`, đồng thời cập nhật `advisorFeedback` vào bản ghi `ThesisOutlineHistory` mới nhất của đề cương đó (`findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())`):
     ```java
     String trimmedFeedback = request.getFeedback().trim();
     outline.setAdvisorFeedback(trimmedFeedback);
     thesisOutlineRepository.save(outline);

     thesisOutlineHistoryRepository
             .findFirstByThesisOutlineIdOrderBySubmittedAtDesc(outline.getId())
             .ifPresent(latestHistory -> {
                 latestHistory.setAdvisorFeedback(trimmedFeedback);
                 thesisOutlineHistoryRepository.save(latestHistory);
             });
     ```
5. **Cập nhật `ThesisOutlineServiceImpl.submitOutline(...)` khi sinh viên nộp lượt mới sau `REQUEST_CHANGES`**:
   - Trường hợp **nộp đè khi đang `PENDING`** (`isPendingBefore == true`): giữ nguyên hành vi cập nhật file/ghi chú trên bản ghi history `PENDING` hiện tại (giữ lại `advisorFeedback` nếu GVHD đã góp ý trong lúc đang chờ duyệt).
   - Trường hợp **nộp lại bản mới sau `REQUEST_CHANGES`** (`isPendingBefore == false` và `outline != null`):
     - Trước khi reset `targetOutline.setAdvisorFeedback(null)`, nếu bản ghi lịch sử gần nhất chưa có `advisorFeedback` mà `targetOutline.getAdvisorFeedback() != null` (tương thích dữ liệu cũ trước khi nâng cấp), gán `latestHistory.setAdvisorFeedback(targetOutline.getAdvisorFeedback())` để không làm mất dữ liệu cũ.
     - Reset nhận xét của lượt cũ trên `targetOutline` cho phiên bản mới:
       ```java
       targetOutline.setAdvisorFeedback(null);
       targetOutline.setReviewFeedback(null);
       targetOutline.setReviewedAt(null);
       ```
     - Tạo bản ghi `ThesisOutlineHistory` mới với `status = OutlineStatus.PENDING` và `advisorFeedback = null`.

### 6.2. Phía Frontend (`Frontend/Student` & `Frontend/Lecturer`) — **Cập nhật đồng bộ sau khi BE sửa**

1. **Tại `Frontend/Student`**:
   - Bổ sung `advisorFeedback: string | null` vào `ThesisOutlineHistoryResponse` trong `src/features/outline_management/types/outline.types.ts`.
   - Tại `src/features/outline_management/pages/StudentOutlinePage.tsx` (dòng 685–691), đọc trực tiếp `row.advisorFeedback` từ từng bản ghi lịch sử thay vì gán cứng `outlineData.advisorFeedback` vào `isLatestRow`:
     ```tsx
     const rowAdvisorFeedback = row.advisorFeedback?.trim() || null
     ```
2. **Tại `Frontend/Lecturer`**:
   - Tại `src/features/lecturer/outline_review/components/OutlineReviewModals.tsx` (`OutlineHistoryModal`, dòng 645–647), chỉ hiển thị `h.advisorFeedback` của chính lần nộp đó (chỉ fallback sang `detailData?.advisorFeedback` khi `detailData.histories` rỗng và đang dựng dòng giả từ `item`):
     ```tsx
     const rowAdvisorFeedback = h.advisorFeedback?.trim() || null
     ```
