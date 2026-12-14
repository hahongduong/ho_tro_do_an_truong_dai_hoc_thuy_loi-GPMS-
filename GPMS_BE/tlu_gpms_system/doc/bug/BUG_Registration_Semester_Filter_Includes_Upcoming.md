# Báo Cáo Lỗi (Bug Report): Bộ lọc Năm học & Học kỳ tại màn hình Đăng ký GVHD đang lấy cả học kỳ `UPCOMING`

## 1. Thông tin chung
- **Phân hệ**: Đăng ký Giảng viên hướng dẫn (`registration_management`) — Bộ lọc **Năm học** & **Học kỳ**
- **Màn hình / File bị ảnh hưởng (FE)**:
  - `Frontend/Student/src/features/registration_management/pages/StudentRegistrationPage.tsx`
  - `Frontend/Student/src/features/registration_management/services/semester.service.ts`
  - `Frontend/Student/src/features/registration_management/components/RegistrationOverviewCard.tsx`
- **API / File liên quan (BE)**:
  - `GET /semester` (`SemesterController.getAll`)
  - `SemesterServiceImpl.getAll` (`src/main/java/com/example/tlu_gpms_system/features/semester/service/impl/SemesterServiceImpl.java`)
  - `SemesterRepository.findAllWithFilter` (`src/main/java/com/example/tlu_gpms_system/features/semester/repository/SemesterRepository.java`)
  - `SemesterStatus` (`UPCOMING`, `ONGOING`, `COMPLETED`)
- **Mức độ ưu tiên**: Trung bình

---

## 2. Mô tả lỗi (Summary)
Trên thanh bộ lọc **Năm học** và **Học kỳ** tại màn hình Đăng ký GVHD (`Frontend/Student/src/features/registration_management`), danh sách học kỳ lấy về hiện bao gồm cả **3 trạng thái**:
- `COMPLETED` (Kết thúc)
- `ONGOING` (Đang diễn ra)
- `UPCOMING` (Chưa bắt đầu)

Theo nghiệp vụ dành cho sinh viên, bộ lọc **Năm học** và **Học kỳ** trên màn hình này **chỉ được phép hiển thị các học kỳ có trạng thái `COMPLETED` và `ONGOING`**, **không hiển thị các học kỳ `UPCOMING`** (và không hiển thị các năm học chỉ toàn học kỳ `UPCOMING`).

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. Trong hệ thống đã có sẵn các học kỳ ở cả 3 trạng thái: `COMPLETED`, `ONGOING` và các học kỳ tương lai ở trạng thái `UPCOMING` (ví dụ do `autoSyncSemesters` tạo sẵn).
2. Sinh viên đăng nhập vào portal `Frontend/Student`, truy cập màn hình **Đăng ký GVHD** (`/student` hoặc `/student/registration`).
3. Mở dropdown **Năm học** (`#registration-academic-year`) và dropdown **Học kỳ** (`#registration-semester`) trong `RegistrationOverviewCard`.
4. Quan sát danh sách lựa chọn hiển thị.

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **Danh sách học kỳ hiển thị** | Hiển thị tất cả học kỳ gồm `COMPLETED`, `ONGOING` **và `UPCOMING`**. | Chỉ hiển thị các học kỳ có trạng thái **`COMPLETED`** và **`ONGOING`**; **loại bỏ `UPCOMING`**. |
| **Danh sách năm học hiển thị** | Bao gồm cả các năm học tương lai chỉ chứa học kỳ `UPCOMING`. | Chỉ hiển thị các năm học có ít nhất một học kỳ `COMPLETED` hoặc `ONGOING`. |
| **Khi chọn học kỳ** | Sinh viên có thể chọn vào các học kỳ `UPCOMING` chưa mở/chưa diễn ra và gọi `/overview`, `/advisor-registrations` cho kỳ tương lai đó. | Sinh viên chỉ xem được tổng quan & lịch sử của các kỳ đã kết thúc (`COMPLETED`) và kỳ hiện tại (`ONGOING`). |

---

## 5. Nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Phía Backend (`tlu_gpms_system`)
- Tại `SemesterController.getAll` (`GET /semester`):
  - Chỉ nhận một tham số `@RequestParam(name = "status", required = false) String status` (tương ứng một giá trị `SemesterStatus` đơn lẻ hoặc `ALL`/`null`).
  - Tại `SemesterServiceImpl.getAll` và `SemesterRepository.findAllWithFilter`, khi không truyền `status`, câu query trả về **toàn bộ** bản ghi trong bảng `semesters` (bao gồm cả `UPCOMING`).
  - Hiện chưa hỗ trợ truyền nhiều trạng thái (ví dụ `statuses=COMPLETED,ONGOING`) hoặc loại trừ trạng thái `UPCOMING`.

### 5.2. Phía Frontend (`Frontend/Student`)
1. **`src/features/registration_management/services/semester.service.ts` (`semesterService.getAll`)**:
   - Đang gọi `GET /semester` với `{ page: 0, size: 100, sortBy: 'startDate', sortDir: 'DESC' }` mà không truyền tham số lọc trạng thái.
2. **`src/features/registration_management/pages/StudentRegistrationPage.tsx`**:
   - Biến `semesterOptions` (dòng 165–173) gộp trực tiếp kết quả từ `useSemesters()` và `useCurrentSemester()`, sau đó suy diễn thẳng `academicYears` (dòng 181–191) và `termsOfYear` (dòng 209–218) mà **chưa lọc bỏ các học kỳ có `statusCode === 'UPCOMING'`** (chỉ giữ `statusCode === 'COMPLETED' || statusCode === 'ONGOING'`).

> **Lưu ý phạm vi**: Hook `useSemesters()` hiện cũng được feature `lecturer_list` (`useSemesterScope.ts`) dùng chung. Nếu sửa lọc trực tiếp trong `semesterService.getAll()` hoặc tạo hàm mới cần cân nhắc để không ảnh hưởng ngoài ý muốn tới các màn hình khác nếu màn hình đó cần danh sách gốc.

---

## 6. Đề xuất hướng xử lý (Proposed Solution)

### Phương án 1 — Mở rộng API Backend `GET /semester` hỗ trợ lọc theo danh sách trạng thái
1. Tại `SemesterController.getAll`:
   - Bổ sung tham số tùy chọn `@RequestParam(name = "statuses", required = false) List<SemesterStatus> statuses` (hoặc giữ tương thích ngược với `status` hiện tại).
2. Tại `SemesterServiceImpl.getAll` & `SemesterRepository.findAllWithFilter`:
   - Cho phép lọc `(:statuses IS NULL OR s.status IN :statuses)`.
   - Khi FE màn hình sinh viên gọi `GET /semester?statuses=COMPLETED,ONGOING`, Backend chỉ trả về đúng các học kỳ `COMPLETED` và `ONGOING` (kể cả khi `size` nhỏ cũng không bị chiếm chỗ phân trang bởi các học kỳ `UPCOMING`).

### Phương án 2 — Lọc trực tiếp tại Frontend (`StudentRegistrationPage.tsx` hoặc `semesterService`)
- Tại `StudentRegistrationPage.tsx`, khi tạo `semesterOptions` từ dữ liệu trả về của `useSemesters()` và `useCurrentSemester()`, lọc chỉ giữ các học kỳ có `statusCode === 'COMPLETED' || statusCode === 'ONGOING'` (loại bỏ `UPCOMING`):
  ```ts
  const visibleSemesters = mergedSemesters.filter(
    (item) =>
      item.statusCode === 'COMPLETED' || item.statusCode === 'ONGOING',
  )
  ```
- Kết hợp truyền tham số `statuses` (nếu BE bổ sung ở Phương án 1) và lọc ở FE để đảm bảo chắc chắn danh sách **Năm học** (`academicYears`) và **Học kỳ** (`termsOfYear`) trên thanh lọc không bao giờ hiển thị kỳ `UPCOMING`.

