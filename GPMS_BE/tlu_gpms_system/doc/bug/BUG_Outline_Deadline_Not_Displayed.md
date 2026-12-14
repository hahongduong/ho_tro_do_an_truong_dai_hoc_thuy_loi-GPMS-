# Báo Cáo Lỗi (Bug Report): Chưa hiển thị Hạn nộp Đề tài / Đề cương từ Backend trên giao diện Đề cương Sinh viên

## 1. Thông tin chung
- **Phân hệ**: Quản lý Đề tài & Đề cương (`outline_management` — Giai đoạn 1 & 2: Chốt tên đề tài chính thức và Nộp đề cương)
- **Màn hình bị ảnh hưởng (FE)**:
  - `Frontend/Student/src/features/outline_management/pages/StudentOutlinePreviewPage.tsx` (`/student/outline/preview` — Màn hình xem trước đề cương)
  - `Frontend/Student/src/features/outline_management/pages/StudentOutlinePage.tsx` (`/student/outline` — Màn hình Đề cương chính của sinh viên)
- **API / Thành phần liên quan (BE)**:
  - `GET /topic/my-title-history` (`TopicTitleController.getMyTopicAndHistory` → `StudentTopicOverviewResponse`)
  - `GET /outline/my-outline` (`ThesisOutlineController.getMyOutline` → `ThesisOutlineResponse`)
  - `POST /topic/confirm-title` (`TopicTitleController.confirmInitialTitle`)
  - `POST /outline/submit` (`ThesisOutlineController.submitOutline`)
  - `GET /api/v1/deadlines?semesterId={semesterId}` (`DeadlineController.getDeadlines` → `DeadlineGroupedResponse`, mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG`)
- **Mức độ ưu tiên**: Trung bình – Cao (Sinh viên không xem được hạn chốt tên đề tài và hạn nộp đề cương thực tế do Trưởng bộ môn cấu hình; dễ dẫn đến quá hạn và bị hệ thống tự động đình chỉ đồ án `DISQUALIFIED`)

---

## 2. Mô tả lỗi (Summary)
Khi sinh viên truy cập phân hệ **Đề cương** trong portal `Frontend/Student`:
1. **Tại `StudentOutlinePreviewPage.tsx` (`/student/outline/preview`)**:
   - Màn hình xem trước đề cương hiện mới chỉ lấy được `topicName`, `lecturerName`, `studentName`, `studentCode` từ API `GET /topic/my-title-history` (`useMyTopicOverview`).
   - **Hạn nộp đề tài / đề cương chưa được hiển thị lên giao diện**; phần metadata thời gian hiện đang gán cứng chuỗi tĩnh `"Từ 01/10/2026 đến 15/01/2027"` (dòng 172–174) và chưa có trường hiển thị hạn nộp thực tế từ Backend.
2. **Tại `StudentOutlinePage.tsx` (`/student/outline`)**:
   - Khu vực **"Thời hạn nộp"** (`#outlineDeadlineText`, dòng 162–163 & 448–450) hiện đang hiển thị dữ liệu giả gán cứng từ `getTermInfo(term)` (`TERM_DEADLINES` trong `src/shared/contexts/semester.constants.ts`) với giá trị fallback `'28/10/2026 23:59:55'`, không phản ánh thời hạn thật đã cấu hình trên Backend.

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. **Trưởng bộ môn (TBM)** / **Admin** cấu hình thời gian cho mốc **`SV_CHINH_SUA_NOP_LAI_DE_CUONG`** (*"Hạn sinh viên chỉnh sửa & nộp lại đề cương"*) của học kỳ hiện tại (`ONGOING`) qua màn hình Kế hoạch & Mốc thời hạn (`PUT /api/v1/deadlines/batch-update`).
2. **Sinh viên** đăng nhập vào portal `Frontend/Student`, truy cập màn hình **Đề cương** (`/student/outline`) và/hoặc mở màn hình **Xem trước đề cương** (`/student/outline/preview`).
3. Quan sát thông tin **Hạn nộp đề tài / đề cương** hiển thị trên giao diện và kiểm tra response của API `GET /topic/my-title-history` / `GET /outline/my-outline`.

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Vị trí / Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **`StudentOutlinePreviewPage.tsx`** (`/student/outline/preview`) | Không hiển thị hạn nộp đề tài / đề cương trên giao diện; vùng thời gian đang hardcode `"Từ 01/10/2026 đến 15/01/2027"`. | Hiển thị rõ **hạn nộp đề tài / đề cương** (`startDate`, `endDate`, trạng thái mở/đóng) lấy từ dữ liệu thật của Backend. |
| **`StudentOutlinePage.tsx`** (`/student/outline`) | Mục **"Thời hạn nộp"** hiển thị dữ liệu giả hardcode (`TERM_DEADLINES` / `'28/10/2026 23:59:55'`). | Hiển thị đúng thời gian mở/đóng và trạng thái của mốc nộp đề tài / đề cương theo học kỳ đang mở trên Backend; tự động khóa thao tác kèm lý do nếu chưa mở hoặc đã quá hạn. |
| **API `GET /topic/my-title-history`** | `StudentTopicOverviewResponse` không có bất kỳ trường deadline nào. | Trả kèm thông tin hạn chốt tên đề tài / nộp đề cương (hoặc có API/tài liệu hướng dẫn rõ ràng để FE lấy mốc thời hạn này). |
| **API `GET /outline/my-outline`** | `ThesisOutlineResponse` không có trường deadline, và trả về `data: null` khi sinh viên chưa có bản ghi `ThesisOutline`. | Trả kèm thông tin hạn nộp đề cương (hoặc cung cấp endpoint chuyên biệt cho sinh viên không phụ thuộc vào việc đã có `ThesisOutline` hay chưa). |

---

## 5. Nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Phía Backend (`tlu_gpms_system`)
1. **Hai nghiệp vụ chốt tên đề tài và nộp đề cương dùng chung một mốc deadline nhưng các API đọc của sinh viên chưa trả về mốc này**:
   - Trong `TopicTitleServiceImpl.getConfiguredConfirmationDeadline(...)` (dòng 437–448) và `ThesisOutlineServiceImpl.getConfiguredOutlineDeadline(...)` (dòng 429–438), Backend đều lấy hạn từ `deadlineCheckService.getSvNopDeCuongDeadline(semesterId)` — tương ứng mã mốc `DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG` (`"SV_CHINH_SUA_NOP_LAI_DE_CUONG"`).
   - Tuy nhiên, cả hai DTO trả về cho sinh viên là:
     - `StudentTopicOverviewResponse` (của `GET /topic/my-title-history`)
     - `ThesisOutlineResponse` (của `GET /outline/my-outline`)
     đều **chưa có trường chứa thông tin deadline** (`deadlineName`, `deadlineStartDate`, `deadlineEndDate`, `deadlineStatus`...).
2. **`GET /outline/my-outline` trả `null` khi chưa có bản ghi đề cương**:
   - Tại `ThesisOutlineServiceImpl.getMyOutline` (dòng 267–270), nếu sinh viên mới ở `STAGE_1_ADVISOR_ASSIGNED` (chờ chốt tên đề tài) hoặc chưa được phân công giảng viên nhận xét đề cương (`thesisOutlineRepository.findByThesisTopicId(...)` rỗng), API trả về `data: null`. Do đó kể cả có gắn trường deadline vào `ThesisOutlineResponse` thì ở giai đoạn đầu vẫn sẽ bị thiếu nếu không trả riêng.
3. **Endpoint `GET /api/v1/deadlines` chưa được chuẩn hóa/tài liệu hóa cho luồng Student Đề cương**:
   - Trong `SemesterDeadlineServiceImpl.getDeadlines` (dòng 60), phương thức có `@PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR', 'SUPERVISOR', 'STUDENT') or hasAuthority('VIEW_SCHEDULE')")`, cho phép `STUDENT` gọi.
   - Tuy nhiên `DeadlineController.getDeadlines` yêu cầu `@RequestParam("semesterId") String semesterId` (bắt buộc, không tự lấy kỳ `ONGOING` như `/topic/my-title-history`), trả về toàn bộ `DeadlineGroupedResponse` của cả 3 giai đoạn, và **chưa được đề cập trong tài liệu tích hợp API cho Student** (`Frontend/Student/doc/API_Create_Update_topicName.md`), khác với phân hệ Đăng ký GVHD vốn trả trực tiếp `deadlineName`, `deadlineStartDate`, `deadlineEndDate`, `deadlineStatus` ngay trong `RegistrationOverviewResponse` (`/api/student/advisor-registrations/overview`).

### 5.2. Phía Frontend (`Frontend/Student`)
1. **Tại `StudentOutlinePreviewPage.tsx`**:
   - Component mới chỉ gọi `useMyTopicOverview()` (`GET /topic/my-title-history`), chưa gọi API lấy thông tin hạn nộp hoặc chi tiết đề cương; chưa có UI hiển thị hạn nộp đề tài / đề cương và vẫn giữ chuỗi tĩnh `"Từ 01/10/2026 đến 15/01/2027"` (dòng 172–174).
2. **Tại `StudentOutlinePage.tsx`**:
   - Chưa kết nối API lấy hạn nộp đề cương từ BE; đang lấy hạn giả từ `getTermInfo(term)` (`TERM_DEADLINES` trong `src/shared/contexts/semester.constants.ts`) và fallback cứng `'28/10/2026 23:59:55'` (dòng 162–163).

---

## 6. Đề xuất hướng xử lý (Proposed Solution)

### Phương án 1 — Bổ sung thông tin Deadline trực tiếp vào API cho Sinh viên tại Backend (Khuyến nghị)
1. **Trên `StudentTopicOverviewResponse` (`GET /topic/my-title-history`)** (và/hoặc tạo endpoint/mở rộng `GET /outline/my-outline` không trả `null` phần deadline):
   - Tra cứu `deadlineCheckService.getSvNopDeCuongDeadline(semester.getId())` và trả kèm các trường nhất quán với `RegistrationOverviewResponse` ở Giai đoạn 1:
     - `deadlineName` (`String | null`)
     - `deadlineStartDate` (`LocalDateTime | null`)
     - `deadlineEndDate` (`LocalDateTime | null`)
     - `deadlineStatus` (`NOT_CONFIGURED` | `INACTIVE` | `NOT_STARTED` | `OPEN` | `CLOSED` | `EXTENDED`)
2. Cập nhật tài liệu tích hợp API cho FE Student (`API_Create_Update_topicName.md` / tài liệu API `ThesisOutlineController`) để FE xóa hoàn toàn dữ liệu giả và nối thẳng dữ liệu thật.

### Phương án 2 — Frontend sử dụng endpoint `GET /api/v1/deadlines` hiện có
1. Nếu BE giữ nguyên DTO hiện tại và dùng chung `GET /api/v1/deadlines`:
   - FE gọi `GET /semester/current` để lấy `semester.publicId`, sau đó gọi `GET /api/v1/deadlines?semesterId={publicId}`.
   - Lọc trong `data.giaoNhanDeadlines` phần tử có `code === 'SV_CHINH_SUA_NOP_LAI_DE_CUONG'` để lấy `startDate`, `endDate`, `status`.
2. **Cập nhật giao diện Frontend (`outline_management`)**:
   - Tại **`StudentOutlinePreviewPage.tsx`**: Bổ sung dòng hiển thị **Hạn nộp đề tài / đề cương** từ dữ liệu thật của BE và bỏ chuỗi hardcode thời gian thực hiện.
   - Tại **`StudentOutlinePage.tsx`**: Thay thế `getTermInfo(term).outlineDeadline || '28/10/2026 23:59:55'` bằng dữ liệu thật từ BE; hiển thị rõ trạng thái (chưa cấu hình / chưa mở / đang mở / đã hết hạn / gia hạn) và khóa nút tương ứng khi chưa mở hoặc quá hạn.

