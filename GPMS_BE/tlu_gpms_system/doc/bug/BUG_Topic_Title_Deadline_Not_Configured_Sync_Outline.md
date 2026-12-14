# Báo Cáo Lỗi (Bug Report): Báo lỗi "Học kỳ hiện tại chưa được cấu hình thời hạn chốt tên đề tài." và chưa đồng nhất hạn đổi/cập nhật tên đề tài với hạn nộp đề cương

## 1. Thông tin chung
- **Phân hệ**: Quản lý Đề tài & Đề cương Sinh viên (`Frontend/Student/src/features/outline_management`)
- **Màn hình / File bị ảnh hưởng (FE)**:
  - `Frontend/Student/src/features/outline_management/pages/StudentOutlinePage.tsx`
  - `Frontend/Student/src/features/outline_management/utils/outlineDeadline.ts`
  - `Frontend/Student/src/features/outline_management/hooks/useTopicTitle.ts`
- **Thành phần / API liên quan (BE - `tlu_gpms_system`)**:
  - `GET /topic/my-title-history` (`TopicTitleController.getMyTopicAndHistory` → `TopicTitleServiceImpl.getMyTopicAndHistory`)
  - `POST /topic/confirm-title` (`TopicTitleController.confirmInitialTitle` → `TopicTitleServiceImpl.confirmInitialTitle`)
  - `POST /topic/change-title` (`TopicTitleController.requestChangeTitle` → `TopicTitleServiceImpl.requestChangeTitle`)
  - `DeadlineCheckServiceImpl.getSvNopDeCuongDeadline(semesterId)` (`DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG`)
  - `OutlineDeadlineHelper.resolve(...)`
  - `SemesterDeadlineServiceImpl.ensureTemplatesExist()` & `SemesterDeadlineRepository.findBySemesterIdAndTemplateCodeAndMajorIsNull(...)`
- **Mức độ ưu tiên**: Cao (Chặn thao tác chốt/cập nhật tên đề tài của sinh viên dù học kỳ đã có hạn nộp đề cương, và gây sai lệch nghiệp vụ giữa hạn đổi tên đề tài với hạn nộp đề cương)

---

## 2. Mô tả lỗi (Summary)
Khi sinh viên mở màn hình **Đề cương** trong `Frontend/Student/src/features/outline_management`:
1. Trên giao diện hiển thị thông báo lỗi/khóa thao tác:
   > **`"Học kỳ hiện tại chưa được cấu hình thời hạn chốt tên đề tài."`**
   (kèm trạng thái `"Chưa cấu hình thời hạn nộp"` ở cột Thời hạn nộp và khóa nút **"Chốt tên đề tài"**).
2. Theo thống nhất nghiệp vụ của hệ thống:
   - **Hạn chốt tên đề tài lần đầu, hạn đổi/cập nhật tên đề tài và hạn nộp đề cương đều dùng chung một mốc thời hạn** (mốc nộp đề cương của học kỳ: `SV_CHINH_SUA_NOP_LAI_DE_CUONG`).
   - Tuy nhiên hiện tại:
     - Hoặc hệ thống không nhận diện được cấu hình hạn nộp đề cương đang có nên rơi về trạng thái `NOT_CONFIGURED` (`"Học kỳ hiện tại chưa được cấu hình thời hạn chốt tên đề tài."`).
     - Đồng thời, ở phía Backend, API xin đổi/cập nhật tên đề tài (`POST /topic/change-title`) **chưa gắn/kiểm tra cùng hạn nộp đề cương** như đã thống nhất, dẫn đến tách rời logic giữa chốt tên lần đầu, đổi tên đề tài và nộp đề cương.

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. Trưởng bộ môn (TBM) / Admin kiểm tra hoặc cấu hình thời hạn nộp đề cương trong học kỳ hiện tại (`ONGOING`).
2. Sinh viên đăng nhập vào portal `Frontend/Student`, vào mục **Đề cương** (`/student/outline`, tương ứng `StudentOutlinePage.tsx`).
3. Quan sát khu vực **Cột 1 (Tên đề tài tốt nghiệp)** và **Cột 2 (Thời hạn nộp)** lấy dữ liệu từ `GET /topic/my-title-history`.
4. Kiểm tra phản hồi thực tế của `GET /topic/my-title-history`, thao tác `POST /topic/confirm-title` và `POST /topic/change-title`.

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **Hiển thị thời hạn tại `outline_management`** | Hiển thị `"Chưa cấu hình thời hạn nộp"` và dòng khóa `"Học kỳ hiện tại chưa được cấu hình thời hạn chốt tên đề tài."`, nút chốt tên bị `disabled`. | Lấy đúng thời hạn nộp đề cương của học kỳ `ONGOING` từ Backend và hiển thị thời gian mở/đóng thực tế. |
| **Chốt tên lần đầu (`POST /topic/confirm-title`) & Đổi/Cập nhật tên (`POST /topic/change-title`)** | - `confirm-title` kiểm tra mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` nhưng thông báo lỗi ghi riêng `"thời hạn chốt tên đề tài"`.<br>- `change-title` không kiểm tra hạn nộp đề cương (cho phép đổi tên kể cả khi chưa mở hoặc đã hết hạn nộp đề cương). | Cả thao tác **chốt tên lần đầu**, **đổi/cập nhật tên đề tài** và **nộp đề cương** đều dùng chung một mốc thời hạn nộp đề cương; cho phép thao tác khi mốc đang mở và khóa/báo lỗi thống nhất khi ngoài hạn. |
| **Đồng bộ dữ liệu mốc thời hạn** | Khi BE trả `deadlineStatus` là `NOT_CONFIGURED` / `undefined` (dù đã cấu hình ở nơi khác hoặc DB có code cũ), FE khóa thao tác và báo chưa cấu hình. | API trả đầy đủ `deadlineStartDate`, `deadlineEndDate`, `deadlineStatus` đúng theo mốc nộp đề cương đã cấu hình cho học kỳ `ONGOING`. |

---

## 5. Phân tích nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Nguyên nhân khiến `GET /topic/my-title-history` rơi vào trạng thái chưa cấu hình (`NOT_CONFIGURED` / `undefined`)
1. **Phía Backend chưa build/restart bản cập nhật DTO mới (nếu đang chạy bản cũ)**:
   - Các thay đổi bổ sung 5 trường deadline (`deadlineName`, `deadlineStartDate`, `deadlineEndDate`, `deadlineActive`, `deadlineStatus`) vào `StudentTopicOverviewResponse`, `TopicTitleMapping`, `TopicTitleServiceImpl` và `OutlineDeadlineHelper` hiện đang nằm ở trạng thái chỉnh sửa cục bộ trong repo BE (`tlu_gpms_system`).
   - Nếu tiến trình Spring Boot đang chạy vẫn là bản trước khi sửa, response JSON của `GET /topic/my-title-history` **không có trường `deadlineStatus` (`undefined`)**.
   - Khi `deadlineStatus` là `undefined`, hàm `getOutlineDeadlineDisplay()` trong `Frontend/Student/src/features/outline_management/utils/outlineDeadline.ts` rơi vào nhánh `default:` và trả về:
     `lockedReason: 'Học kỳ hiện tại chưa được cấu hình thời hạn chốt tên đề tài.'`.
2. **Dữ liệu `deadline_templates` / `semester_deadlines` trong CSDL không khớp điều kiện truy vấn của Backend**:
   - Backend truy vấn mốc qua `DeadlineCheckServiceImpl.getSvNopDeCuongDeadline(semesterId)` → `findBySemesterIdAndTemplateCodeAndMajorIsNull(semesterId, "SV_CHINH_SUA_NOP_LAI_DE_CUONG")`.
   - Truy vấn này sẽ trả về `Optional.empty()` → `OutlineDeadlineHelper.resolve(...)` trả `deadlineStatus = "NOT_CONFIGURED"` trong các trường hợp sau:
     - **Chưa khởi tạo hoặc sai mã `code` trong `deadline_templates`**: Trong `SemesterDeadlineServiceImpl.ensureTemplatesExist()` (dòng 274), nếu bảng `deadline_templates` đã có sẵn dữ liệu cũ (`count() > 0`) — ví dụ có mã cũ như `NOP_DE_CUONG` (được nhắc trong comment của `DeadlineTemplate.java` dòng 38) — thì BE không tự thêm/đồng bộ mã `"SV_CHINH_SUA_NOP_LAI_DE_CUONG"`.
     - **Bản ghi `semester_deadlines` bị thiếu `start_date` / `end_date` hoặc gán nhầm `major_id != NULL`**: Truy vấn yêu cầu `sd.major IS NULL` và ít nhất một mốc ngày khác `null` (`INACTIVE` nếu chỉ có 1 mốc, `NOT_CONFIGURED` nếu cả hai `null`). Lưu ý trên FE Giảng viên (`Frontend/Lecturer/src/features/department/schedule_management/hooks/useScheduleManagement.ts` dòng 246), payload từng truyền `majorId: pendingConfirm.item.majorId || selectedMajorId || undefined`.
     - **Học kỳ `ONGOING` không khớp với học kỳ TBM vừa cấu hình**: `TopicTitleServiceImpl.getMyTopicAndHistory(null)` lấy học kỳ có `status = ONGOING` (`findOngoingSemester()`). Nếu TBM cấu hình deadline cho một học kỳ khác không ở trạng thái `ONGOING`, student sẽ thấy `NOT_CONFIGURED`.

### 5.2. Nguyên nhân chưa đồng nhất nghiệp vụ giữa Hạn đổi/cập nhật tên đề tài và Hạn nộp đề cương
1. **Tại Backend (`TopicTitleServiceImpl.java`)**:
   - `confirmInitialTitle` (`POST /topic/confirm-title`, dòng 83) có gọi `checkTopicConfirmationDeadlineOpen(semester.getId())` (kiểm tra `SV_CHINH_SUA_NOP_LAI_DE_CUONG`), nhưng dùng `ErrorCode.TOPIC_CONFIRMATION_DEADLINE_NOT_FOUND` / `TOPIC_CONFIRMATION_DEADLINE_CLOSED` với câu thông báo riêng *"Chưa cấu hình thời hạn chốt tên đề tài cho học kỳ này"*.
   - `requestChangeTitle` (`POST /topic/change-title`, dòng 115–176) **hiện không kiểm tra bất kỳ mốc thời hạn nào** (comment dòng 42 ở `TopicTitleController.java`: *"không gắn Deadline"*), nên **không đồng nhất** với quy ước *"hạn đổi tên và cập nhật tên đề tài trùng với hạn nộp đề cương"*.
   - `reviewTopicTitle` (`PUT /topic/title-request/{publicId}/review`, dòng 249–258) nhánh đổi tên ở giai đoạn `>= STAGE_2_TOPIC_CONFIRMED` cũng chưa kiểm tra hạn nộp đề cương.
2. **Tại Frontend (`Frontend/Student/src/features/outline_management`)**:
   - Thông báo khóa trong `outlineDeadline.ts` (dòng 39 & 105) đang ghi `"Học kỳ hiện tại chưa được cấu hình thời hạn chốt tên đề tài."`, tách biệt cách gọi so với `"thời hạn nộp đề cương"`.
   - `StudentOutlinePage.tsx` mới chỉ kiểm tra khóa theo deadline ở luồng `isInitial` (`isConfirmationBlockedByDeadline`), chưa áp dụng cùng điều kiện hạn nộp đề cương cho luồng xin đổi/cập nhật tên đề tài (`isChange`).

---

## 6. Đề xuất hướng xử lý (Proposed Solution)

### 6.1. Kiểm tra & đồng bộ Backend (`tlu_gpms_system`)
1. **Đảm bảo Backend chạy đúng code mới & kiểm tra dữ liệu DB**:
   - Biên dịch và khởi động lại Backend để `GET /topic/my-title-history` trả đầy đủ 5 trường `deadlineName`, `deadlineStartDate`, `deadlineEndDate`, `deadlineActive`, `deadlineStatus`.
   - Kiểm tra bảng `deadline_templates` và `semester_deadlines` cho học kỳ đang `ONGOING`: đảm bảo có template `code = 'SV_CHINH_SUA_NOP_LAI_DE_CUONG'` (`scope = 'GLOBAL'`) và bản ghi `semester_deadlines` tương ứng có `major_id IS NULL`, `start_date IS NOT NULL`, `end_date IS NOT NULL`.
2. **Thống nhất kiểm tra chung mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` cho cả Chốt tên, Đổi/Cập nhật tên đề tài và Nộp đề cương**:
   - Trong `TopicTitleServiceImpl.requestChangeTitle(...)` (và nhánh duyệt đổi tên trong `reviewTopicTitle(...)` nếu áp dụng): bổ sung kiểm tra mốc thời hạn nộp đề cương (`deadlineCheckService.getSvNopDeCuongDeadline(semester.getId())`), tránh tình trạng `confirm-title` kiểm tra hạn còn `change-title` bỏ qua hạn.
   - Đồng nhất thông báo lỗi tại `ErrorCode` và `TopicTitleServiceImpl` theo tên mốc chung (ví dụ: *"Chưa cấu hình thời hạn nộp đề cương / cập nhật tên đề tài cho học kỳ này"*).
   - Xác định rõ trạng thái `EXTENDED` (gia hạn chấm cho giảng viên) có khóa luôn thao tác chốt/đổi tên của sinh viên giống như `POST /outline/submit` (`deadlineStatus === 'OPEN'` mới cho phép sinh viên thao tác) để hành vi giữa tên đề tài và file đề cương hoàn toàn đồng nhất.

### 6.2. Cập nhật Frontend (`Frontend/Student/src/features/outline_management`)
1. Cập nhật `utils/outlineDeadline.ts`:
   - Sửa câu thông báo thống nhất theo hạn nộp đề cương (ví dụ: `"Học kỳ hiện tại chưa được cấu hình thời hạn nộp đề cương và cập nhật tên đề tài."`).
   - Phân biệt rõ trường hợp BE không trả `deadlineStatus` (hoặc `NOT_CONFIGURED` / `INACTIVE`) để dễ kiểm tra khi tích hợp.
2. Cập nhật `StudentOutlinePage.tsx`:
   - Áp dụng cùng điều kiện khóa theo hạn nộp đề cương cho cả **Chốt tên lần đầu** và **Đổi/Cập nhật tên đề tài** (`!deadlineDisplay.isSubmissionOpen` hoặc `!deadlineDisplay.isConfirmationOpen` theo chốt cuối từ BE) kèm dòng giải thích rõ ràng.

