# Báo Cáo Lỗi (Bug Report): Đã cấu hình hạn nộp đề cương chung nhưng `GET /topic/my-title-history` & `POST /topic/confirm-title` vẫn đọc mốc `CHOT_TEN_DE_TAI` gây lỗi "Học kỳ hiện tại chưa được cấu hình thời hạn nộp đề cương và cập nhật tên đề tài."

## 1. Thông tin chung
- **Phân hệ**: Quản lý Đề tài & Đề cương (`outline_management`)
- **Màn hình / File đã kiểm tra bên FE (`Frontend/Student`)**:
  - `src/features/outline_management/pages/StudentOutlinePage.tsx` (không có lỗi logic hiển thị — đang đối chiếu đúng theo tài liệu `API_Create_Update_topicName.md` & `API_Student_Outline.md`)
  - `src/features/outline_management/utils/outlineDeadline.ts`
- **Thành phần / API gây lỗi bên BE (`tlu_gpms_system`)**:
  - `features/outline/service/impl/TopicTitleServiceImpl.java`:
    - `confirmInitialTitle(...)` (dòng 83–84)
    - `reviewTopicTitle(...)` (dòng 248–250)
    - `getMyTopicAndHistory(...)` (dòng 284–295)
    - `processExpiredTopicConfirmationDeadlines(...)` (dòng 379–380)
    - `resolveTitleDeadline(...)` & `isInitialTitleStage(...)` (dòng 444–457)
  - `features/deadline/service/impl/DeadlineCheckServiceImpl.java` (`getChotTenDeadline` vs `getSvNopDeCuongDeadline`)
  - `features/deadline/constant/DeadlineCodeConstants.java` (`CHOT_TEN_DE_TAI` vs `SV_CHINH_SUA_NOP_LAI_DE_CUONG`)
- **Mức độ ưu tiên**: Cao (Gây mâu thuẫn ngay trên cùng một màn hình: hiển thị hạn nộp đề cương đang mở nhưng đồng thời báo chưa cấu hình thời hạn và chặn sinh viên tạo/chốt tên đề tài)

---

## 2. Mô tả lỗi (Summary)
Trên màn hình **Đề cương** của sinh viên (`/student/outline` — `StudentOutlinePage.tsx`):
- Phần **Thời hạn nộp** (Cột 2) **đã hiển thị bình thường thời hạn nộp đề cương** của học kỳ (ví dụ đang mở, lấy từ `GET /outline/my-outline`).
- **Tuy nhiên**, ở phần **Tên đề tài tốt nghiệp** (Cột 1) ngay bên cạnh lại hiển thị thông báo đỏ:
  > **`"Học kỳ hiện tại chưa được cấu hình thời hạn nộp đề cương và cập nhật tên đề tài."`**
  và khóa (`disabled`) ô nhập cùng nút gửi tên đề tài.

---

## 3. Kết quả kiểm tra phía Frontend (`Frontend/Student/src/features/outline_management`)
Đã kiểm tra toàn bộ code trong `Frontend/Student/src/features/outline_management`: **không phải lỗi do FE tính sai hoặc hardcode**. Cụ thể tại `StudentOutlinePage.tsx`:
- **Cột 1 (`Tên đề tài tốt nghiệp`, dòng 113–115 & 375–379)**:
  ```tsx
  const deadlineDisplay = getOutlineDeadlineDisplay(topicOverview)
  const isBlockedByDeadline = !deadlineDisplay.isOpenForStudent
  ```
  → Lấy `deadlineStatus` từ API **`GET /topic/my-title-history`** (`useMyTopicOverview()`).
- **Cột 2 (`Thời hạn nộp`, dòng 428–462)**:
  ```tsx
  const deadlineSource = outlineData ?? topicOverview
  const outlineDeadlineDisplay = outlineData
    ? outlineSubmitState.deadlineDisplay
    : getOutlineDeadlineDisplay(deadlineSource)
  ```
  → Ưu tiên lấy `deadlineStatus`, `deadlineStartDate`, `deadlineEndDate` từ API **`GET /outline/my-outline`** (`useMyOutline()`).
- Khi Backend trả về:
  - `GET /outline/my-outline` → `deadlineStatus: "OPEN"` (nên Cột 2 hiển thị hạn nộp đề cương đang mở).
  - `GET /topic/my-title-history` → `deadlineStatus: "NOT_CONFIGURED"` (vì Backend truy vấn mốc khác),
  hàm `getOutlineDeadlineDisplay(topicOverview)` tại `outlineDeadline.ts` (dòng 83–92) xử lý đúng thiết kế:
  - `isOpenForStudent: false`
  - `lockedReason: "Học kỳ hiện tại chưa được cấu hình thời hạn nộp đề cương và cập nhật tên đề tài."`
- Ngoài ra, kể cả nếu FE không khóa giao diện ở Cột 1, khi sinh viên bấm gửi lên **`POST /topic/confirm-title`**, Backend vẫn ném lỗi `TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND` (`3053`) vì hàm kiểm tra ở Backend cũng đang đọc nhầm mốc `CHOT_TEN_DE_TAI`.

---

## 4. Nguyên nhân gốc rễ phía Backend (`TopicTitleServiceImpl.java`)
Theo thống nhất nghiệp vụ (đã ghi rõ trong `Frontend/Student/doc/API_Create_Update_topicName.md`), một mốc thời hạn nộp đề cương duy nhất (**`SV_CHINH_SUA_NOP_LAI_DE_CUONG`**) được dùng chung cho **tất cả**: chốt/tạo tên đề tài lần đầu, đổi/cập nhật tên đề tài và nộp đề cương.

Tuy nhiên trong **`TopicTitleServiceImpl.java`** hiện tại đang tách làm **2 mốc khác nhau**:
1. **`resolveTitleDeadline(...)` & `isInitialTitleStage(...)` (dòng 444–457)**:
   ```java
   /**
    * Chốt tên lần đầu dùng mốc CHOT_TEN_DE_TAI; đổi tên (đề tài đã có tên chính thức) dùng mốc đề cương SV_CHINH_SUA_NOP_LAI_DE_CUONG.
    */
   private Optional<SemesterDeadline> resolveTitleDeadline(Long semesterId, boolean isInitialConfirmation) {
       return isInitialConfirmation
               ? deadlineCheckService.getChotTenDeadline(semesterId)
               : deadlineCheckService.getSvNopDeCuongDeadline(semesterId);
   }

   private boolean isInitialTitleStage(ThesisTopic topic) {
       return topic.getCurrentStage() == null
               || topic.getCurrentStage().getOrder() < ThesisStage.STAGE_2_TOPIC_CONFIRMED.getOrder()
               || topic.getName() == null;
   }
   ```
2. **Hệ quả trên các hàm xử lý khi đề tài chưa có `thesis_topic.name` (`isInitialTitleStage(topic) == true`)**:
   - `getMyTopicAndHistory(...)` (dòng 286 & 294): gọi `resolveTitleDeadline(semester.getId(), true / isInitialTitleStage(topic))` → truy vấn **`CHOT_TEN_DE_TAI`** thay vì **`SV_CHINH_SUA_NOP_LAI_DE_CUONG`**.
   - `confirmInitialTitle(...)` (dòng 83–84): gọi `checkTopicConfirmationDeadlineOpen(semester.getId(), true)` → kiểm tra **`CHOT_TEN_DE_TAI`**.
   - `reviewTopicTitle(...)` (dòng 248–250): nhánh `isInitialConfirmation` gọi `checkConfirmationDeadlineForTeacherReview(..., true, now)` → kiểm tra **`CHOT_TEN_DE_TAI`**.
   - `processExpiredTopicConfirmationDeadlines(...)` (dòng 380): gọi `deadlineCheckService.getChotTenDeadline(semester.getId())` → quét theo **`CHOT_TEN_DE_TAI`**.
3. **Trong khi đó, ở `ThesisOutlineServiceImpl.getMyOutline(...)` (dòng 275–277)** và `requestChangeTitle(...)`:
   - Vẫn dùng `deadlineCheckService.getSvNopDeCuongDeadline(semester.getId())` (**`SV_CHINH_SUA_NOP_LAI_DE_CUONG`**).
4. Vì học kỳ chỉ cấu hình mốc hạn nộp đề cương **`SV_CHINH_SUA_NOP_LAI_DE_CUONG`** (không cấu hình bản ghi deadline riêng cho **`CHOT_TEN_DE_TAI`**), nên:
   - `GET /outline/my-outline` trả hạn đang mở (`OPEN`) → FE hiển thị hạn nộp đề cương ở Cột 2.
   - `GET /topic/my-title-history` trả `deadlineStatus: "NOT_CONFIGURED"` → FE hiển thị lỗi chưa cấu hình ở Cột 1 và khóa thao tác chốt/tạo tên đề tài.

---

## 5. Kết quả thực tế vs. Kết quả mong đợi

| Thành phần / API | Kết quả thực tế (Actual) | Kết quả mong đợi (Expected) |
|---|---|---|
| **`GET /outline/my-outline`** | Trả mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` (`OPEN`) → Cột 2 hiển thị đúng hạn nộp đề cương. | Trả mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` (`OPEN`). |
| **`GET /topic/my-title-history`** | Khi `topic.name == null` hoặc `< STAGE_2_TOPIC_CONFIRMED`, BE đọc `CHOT_TEN_DE_TAI` → trả `NOT_CONFIGURED` dù học kỳ đã cấu hình hạn nộp đề cương dùng chung. | Luôn trả chung mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` (`OPEN` / `NOT_STARTED` / `EXTENDED` / `CLOSED`...), khớp hoàn toàn với `GET /outline/my-outline`. |
| **`POST /topic/confirm-title` & duyệt chốt tên** | Kiểm tra `CHOT_TEN_DE_TAI` → báo lỗi chưa cấu hình hạn (`TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND` - `3053`). | Kiểm tra chung mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG`, cho phép sinh viên gửi tên khi mốc đang `OPEN`. |
| **Giao diện `StudentOutlinePage.tsx`** | Cột 2 hiện hạn nộp đề cương đang mở, nhưng Cột 1 báo `"Học kỳ hiện tại chưa được cấu hình thời hạn nộp đề cương và cập nhật tên đề tài."`. | Cả Cột 1 và Cột 2 hiển thị thống nhất trạng thái thời hạn nộp đề cương; khi đang mở (`OPEN`), sinh viên nhập/gửi tên đề tài bình thường. |

---

## 6. Đề xuất hướng xử lý (Proposed Solution)
Trong **Backend (`tlu_gpms_system`)**:
1. **Thống nhất dùng chung `deadlineCheckService.getSvNopDeCuongDeadline(semesterId)` (`SV_CHINH_SUA_NOP_LAI_DE_CUONG`) trong toàn bộ `TopicTitleServiceImpl.java`**:
   - Ở `resolveTitleDeadline(...)` (hoặc bỏ hẳn phân nhánh `CHOT_TEN_DE_TAI` ở `getMyTopicAndHistory`, `confirmInitialTitle`, `reviewTopicTitle`, `processExpiredTopicConfirmationDeadlines`): gọi thống nhất `deadlineCheckService.getSvNopDeCuongDeadline(semesterId)`.
   - Cập nhật lại comment tại `TopicTitleServiceImpl.java` (dòng 83, 248, 445) và các unit test tương ứng trong `TopicTitleServiceImplTest.java` (đang mock `getChotTenDeadline` ở các dòng 287, 318, 347, 378, 409, 441, 478, 514, 900, 933, 973, 1013, 1262, 1294, 1438, 1469, 1498).
   - *(Nếu dự án có dự định bỏ hoàn toàn template `CHOT_TEN_DE_TAI` trong `SemesterDeadlineServiceImpl.java` dòng 232 & `StageDeadlineSchedule.java`, rà soát dọn dẹp đồng bộ; nếu giữ lại trong DB cho tương thích cũ thì không dùng trong `TopicTitleServiceImpl`.)*
2. **Kiểm tra lại kết quả sau khi sửa BE**:
   - Đảm bảo `GET /topic/my-title-history` và `GET /outline/my-outline` trả về cùng `deadlineName`, `deadlineStartDate`, `deadlineEndDate`, `deadlineActive`, `deadlineStatus`.
   - Khi học kỳ đã mở hạn nộp đề cương (`SV_CHINH_SUA_NOP_LAI_DE_CUONG` ở trạng thái `OPEN`), lỗi `"Học kỳ hiện tại chưa được cấu hình thời hạn nộp đề cương và cập nhật tên đề tài."` trên `StudentOutlinePage.tsx` sẽ tự động biến mất và sinh viên có thể chốt/đổi tên đề tài bình thường.

