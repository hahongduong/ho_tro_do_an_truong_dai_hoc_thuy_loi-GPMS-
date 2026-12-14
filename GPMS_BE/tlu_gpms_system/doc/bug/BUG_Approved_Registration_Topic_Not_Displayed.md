# Báo Cáo Lỗi (Bug Report): Chưa hiển thị Tên đề tài đăng ký trên Card Tổng quan sau khi GVHD và Trưởng bộ môn đã phê duyệt đơn

## 1. Thông tin chung
- **Phân hệ**: Đăng ký Giảng viên hướng dẫn (`registration_management` — Giai đoạn 1, Bước 2 & Bước 3)
- **Màn hình bị ảnh hưởng (FE)**:
  - `Frontend/Student/src/features/registration_management/components/RegistrationOverviewCard.tsx`
  - `Frontend/Student/src/features/registration_management/pages/StudentRegistrationPage.tsx`
- **API liên quan (BE)**:
  - `POST /api/student/advisor-registrations` (Sinh viên gửi đơn đăng ký GVHD kèm `topicName`)
  - API Trưởng bộ môn duyệt / chốt danh sách phân công GVHD (`HOD_APPROVED` / `ASSIGNED_BY_HOD`)
  - `GET /api/student/advisor-registrations/overview?semesterPublicId={uuid}`
- **Mức độ ưu tiên**: Trung bình – Cao (Ảnh hưởng trực tiếp đến thông tin hiển thị kết quả đăng ký của sinh viên)

---

## 2. Mô tả lỗi (Summary)
Khi sinh viên gửi đơn đăng ký giảng viên hướng dẫn **có kèm tên đề tài đăng ký (`topicName`)**, đơn đó đã được **Giảng viên hướng dẫn duyệt cấp 1 (`TEACHER_APPROVED`)** và tiếp tục được **Trưởng bộ môn phê duyệt/chốt (`HOD_APPROVED`)**, trên màn hình Đăng ký GVHD của sinh viên (`RegistrationOverviewCard.tsx`):
- Cột **"Giảng viên hướng dẫn"** đã hiển thị đúng tên giảng viên hướng dẫn.
- Tuy nhiên cột **"Đề tài đăng ký"** vẫn hiển thị **`"Chưa có"`**, chưa hiển thị tên đề tài mà sinh viên đã đăng ký và được phê duyệt trong đơn đó.

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. **Sinh viên** đăng nhập vào portal `Frontend/Student`, mở màn hình **Đăng ký GVHD** (`/student/registration`).
2. Sinh viên bấm **"Tạo đơn đăng ký GVHD"**, chọn một giảng viên hướng dẫn còn chỉ tiêu và nhập **Tên đề tài** (`topicName`, ví dụ: *"Nghiên cứu xây dựng hệ thống quản lý đồ án tốt nghiệp TLU"*), sau đó gửi đơn (`POST /api/student/advisor-registrations`).
   - Đơn chuyển sang trạng thái `PENDING`.
3. **Giảng viên hướng dẫn** đăng nhập vào portal Giảng viên và bấm **Duyệt đơn** cấp 1.
   - Đơn chuyển sang trạng thái `TEACHER_APPROVED`.
4. **Trưởng bộ môn (TBM)** thẩm định và **Phê duyệt / Chốt danh sách phân công**.
   - Đơn chuyển sang trạng thái `HOD_APPROVED`.
5. **Sinh viên** quay lại màn hình **Đăng ký GVHD** (`/student/registration`) và quan sát khung thông tin tổng quan (`RegistrationOverviewCard.tsx`).

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **Giảng viên hướng dẫn** | Hiển thị đúng tên GVHD đã được duyệt (`mentorName`). | Hiển thị đúng tên GVHD đã được duyệt. |
| **Đề tài đăng ký** | Hiển thị **`"Chưa có"`** (`registrationOverview.topicName === null`). | Hiển thị đúng **tên đề tài đăng ký (`topicName`)** trong đơn đã được GVHD và Trưởng bộ môn phê duyệt. |
| **Bảng lịch sử đăng ký** | Vẫn hiển thị `topicName` ở dòng đơn `HOD_APPROVED`. | Đồng bộ tên đề tài giữa đơn được duyệt và ô **Đề tài đăng ký** trên `RegistrationOverviewCard`. |

---

## 5. Nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Phía Backend (`tlu_gpms_system`)
1. **Khi Trưởng bộ môn duyệt đơn / chốt phân công GVHD (`HOD_APPROVED`)**:
   - Backend cập nhật giảng viên từ đơn đăng ký vào `ThesisTopic.lecturer` (nên trường `mentorName` trong API `/api/student/advisor-registrations/overview` có dữ liệu).
   - Tuy nhiên Backend **chưa cập nhật `AdvisorRegistration.topicName` vào `ThesisTopic.name`** (hoặc `ThesisTopic.name` vẫn đang để `null` chờ Giai đoạn 2).
2. **Tại API `GET /api/student/advisor-registrations/overview?semesterPublicId={uuid}`**:
   - Trường `topicName` trong `RegistrationOverviewResponse` hiện chỉ đọc từ `ThesisTopic.name`.
   - Khi `ThesisTopic.name` là `null`, API trả về `"topicName": null` mặc dù sinh viên đã có đơn đăng ký ở trạng thái `HOD_APPROVED` (có chứa `AdvisorRegistration.topicName`).

### 5.2. Phía Frontend (`Frontend/Student`)
- Tại file `src/features/registration_management/pages/StudentRegistrationPage.tsx`:
  ```tsx
  // Thông tin GVHD và đề tài chính thức
  const mentor = registrationOverview?.mentorName ?? ''
  const topic = registrationOverview?.topicName ?? ''
  ```
- Giá trị `topic` truyền vào `RegistrationOverviewCard.tsx` chỉ lấy duy nhất từ `registrationOverview?.topicName` mà chưa có cơ chế fallback sang `assignedRegistration?.topicName` (đơn có `status === 'HOD_APPROVED'` hoặc `'ASSIGNED_BY_HOD'` trong danh sách lịch sử / đơn hiện tại).

---

## 6. Đề xuất hướng xử lý (Proposed Solution)

### Phương án 1 — Xử lý tại Backend (Khuyến nghị chính để đồng bộ dữ liệu toàn hệ thống)
1. **Khi TBM duyệt đơn đăng ký GVHD (`HOD_APPROVED`)**:
   - Nếu đơn đăng ký (`AdvisorRegistration`) có `topicName` khác `null`/rỗng và `ThesisTopic.name` đang trống (`null`), cập nhật luôn `ThesisTopic.name = registration.getTopicName()`.
2. **Hoặc tại Service xử lý `GET /api/student/advisor-registrations/overview`**:
   - Nếu `thesisTopic.getName()` đang là `null`, fallback lấy `topicName` từ đơn `AdvisorRegistration` đã được duyệt (`HOD_APPROVED` / `ASSIGNED_BY_HOD`) của sinh viên trong học kỳ đó để trả về trong `RegistrationOverviewResponse.topicName`.

### Phương án 2 — Bổ sung fallback tại Frontend (`StudentRegistrationPage.tsx`)
- Trong `Frontend/Student/src/features/registration_management/pages/StudentRegistrationPage.tsx`, cập nhật cách lấy `mentor` và `topic` để ưu tiên dữ liệu từ `registrationOverview`, nếu chưa có thì fallback sang đơn đã được duyệt (`assignedRegistration`):
  ```tsx
  const mentor =
    registrationOverview?.mentorName ||
    assignedRegistration?.teacherName ||
    ''

  const topic =
    registrationOverview?.topicName ||
    assignedRegistration?.topicName ||
    ''
  ```

