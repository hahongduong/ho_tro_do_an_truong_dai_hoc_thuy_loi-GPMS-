# Báo Cáo Lỗi (Bug Report): `approvedCount` trong API danh sách đơn đăng ký GVHD chưa đếm trạng thái `HOD_APPROVED`

## 1. Thông tin chung
- **Phân hệ**: Quản lý đơn đăng ký Giảng viên hướng dẫn — Phía Giảng viên (Giai đoạn 1, Bước 3)
- **Màn hình bị ảnh hưởng (FE)**:
  - `Frontend/Lecturer/src/features/lecturer/supervisor_registration/pages/SupervisorRequestsPage.tsx` (badge đếm trên tab **"Đã duyệt"**)
- **API & File liên quan (BE)**:
  - `GET /api/teacher/advisor-registrations?semesterPublicId={uuid}&status=...&keyword=...`
  - `TeacherAdvisorRegistrationController.java` (`getAllRegistrations`, dòng 23–33)
  - `TeacherAdvisorRegistrationServiceImpl.java` (`getAllRegistrations`, dòng 206–267)
  - `AdvisorRegistrationRepository.java` (`countByLecturer_IdAndSemester_PublicIdAndStatus`, dòng 236–240; `findByTeacherAndSemesterAndStatus`, dòng 201–227)
  - `TeacherAdvisorRegistrationListResponse.java` (`approvedCount`, dòng 18)
- **Mức độ ưu tiên**: Trung bình – Cao (Số đếm trên badge tab **"Đã duyệt"** hiển thị sai lệch so với dữ liệu thực tế trong bảng)

---

## 2. Mô tả lỗi (Summary)
Trên màn hình **Đăng ký GVHD** phía Giảng viên (`SupervisorRequestsPage.tsx`), tab **"Đã duyệt"** hiển thị các đơn mà giảng viên đã đồng ý hướng dẫn ở trạng thái `TEACHER_APPROVED` **và** các đơn đã được Trưởng bộ môn phê duyệt tiếp ở trạng thái `HOD_APPROVED`.

Tuy nhiên, trường `approvedCount` do Backend trả về trong `TeacherAdvisorRegistrationListResponse` chỉ đếm mỗi trạng thái `TEACHER_APPROVED`, **không đếm trạng thái `HOD_APPROVED`**. Khi Trưởng bộ môn duyệt đơn từ `TEACHER_APPROVED` sang `HOD_APPROVED`, tab **"Đã duyệt"** vẫn có đơn hiển thị nhưng số đếm trên badge cạnh tên tab bị giảm đi (hoặc về `0`).

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. **Sinh viên** gửi đơn đăng ký GVHD cho giảng viên A (`status = PENDING`).
2. **Giảng viên A** đăng nhập portal Lecturer, mở màn hình **Đăng ký GVHD** và bấm **Duyệt** đơn của sinh viên đó.
   - Đơn chuyển sang `TEACHER_APPROVED`.
   - Badge tab **"Đã duyệt"** hiển thị `1`.
3. **Trưởng bộ môn (TBM)** đăng nhập portal Department và **Phê duyệt / Chốt** đơn của sinh viên đó.
   - Đơn chuyển từ `TEACHER_APPROVED` sang `HOD_APPROVED`.
4. **Giảng viên A** tải lại màn hình **Đăng ký GVHD** và chọn tab **"Đã duyệt"**.
5. Quan sát bảng dữ liệu và số đếm trên badge của tab **"Đã duyệt"**.

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **Danh sách trong tab "Đã duyệt"** | Hiển thị đơn `HOD_APPROVED` (vì FE hiển thị cả `TEACHER_APPROVED` và `HOD_APPROVED`). | Hiển thị đầy đủ các đơn `TEACHER_APPROVED` và `HOD_APPROVED`. |
| **Số đếm `approvedCount` cạnh tab "Đã duyệt"** | Trả về `0` (chỉ đếm `TEACHER_APPROVED`, bỏ sót `HOD_APPROVED`). | Trả về `1` (đếm tổng số đơn thuộc `TEACHER_APPROVED` và `HOD_APPROVED` của giảng viên trong học kỳ). |
| **Lọc theo `status` trên API** | Param `status` chỉ nhận 1 enum `RegistrationStatus` đơn lẻ nên nếu truyền `status=TEACHER_APPROVED` sẽ không lấy được `HOD_APPROVED`. | Có thể hỗ trợ lọc gộp `TEACHER_APPROVED` + `HOD_APPROVED` (hoặc tài liệu hóa rõ quy ước `status`) để đồng bộ với `approvedCount`. |

---

## 5. Nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Kiểm tra phía Frontend (`Frontend/Lecturer`)
- Trong `supervisorRegistration.service.ts` (dòng 98–103), FE lấy trực tiếp `counts.approved = data?.approvedCount ?? 0` từ response của BE (`TeacherAdvisorRegistrationListResponse`), không tự gán cứng hay chỉnh sửa số đếm. Do đó đây **không phải lỗi hiển thị của Frontend**.

### 5.2. Lỗi tại Backend (`tlu_gpms_system`)
- Trong `TeacherAdvisorRegistrationServiceImpl.java` (`getAllRegistrations`, dòng 231–237):
  ```java
  // Đếm số lượng đơn đã được duyệt.
  long approvedCount =
          registrationRepository.countByLecturer_IdAndSemester_PublicIdAndStatus(
                  teacher.getId(),
                  semesterPublicId,
                  RegistrationStatus.TEACHER_APPROVED
          );
  ```
- Câu truy vấn chỉ đếm duy nhất `RegistrationStatus.TEACHER_APPROVED`, chưa bao gồm `RegistrationStatus.HOD_APPROVED`.
- Ngoài ra, tại `AdvisorRegistrationRepository.java` (dòng 212) trong query `findByTeacherAndSemesterAndStatus`:
  ```sql
  AND (:status IS NULL OR ar.status = :status)
  ```
  tham số `status` chỉ lọc theo 1 giá trị đơn lẻ, nên khi BE đếm cả `TEACHER_APPROVED` và `HOD_APPROVED` cho `approvedCount` thì việc lọc `status=TEACHER_APPROVED` cũng sẽ trả ít bản ghi hơn `approvedCount` (hiện tại FE đang phải bỏ `status` và tự lọc `TEACHER_APPROVED` + `HOD_APPROVED` ở client).

---

## 6. Đề xuất hướng xử lý (Proposed Solution)
1. **Cập nhật logic đếm `approvedCount` trong `TeacherAdvisorRegistrationServiceImpl.java`**:
   - Bổ sung phương thức đếm theo tập trạng thái trong `AdvisorRegistrationRepository.java` (ví dụ `countByLecturer_IdAndSemester_PublicIdAndStatusIn(Long teacherId, UUID semesterPublicId, Collection<RegistrationStatus> statuses)`).
   - Truyền danh sách `List.of(RegistrationStatus.TEACHER_APPROVED, RegistrationStatus.HOD_APPROVED)` khi tính `approvedCount` (cân nhắc xem có gộp `ASSIGNED_BY_HOD` hay không theo thống nhất nghiệp vụ; theo yêu cầu hiển thị tab **"Đã duyệt"** hiện tại là `TEACHER_APPROVED` và `HOD_APPROVED`).
2. **Xem xét hỗ trợ lọc tab "Đã duyệt" tại API `GET /api/teacher/advisor-registrations`** *(tùy chọn)*:
   - Cho phép truyền nhiều trạng thái (`List<RegistrationStatus> statuses` hoặc xử lý quy ước khi `status == TEACHER_APPROVED` / thêm filter phù hợp) để danh sách BE trả về khớp 1:1 với `approvedCount`, giúp FE không phải tải toàn bộ rồi lọc ở client.
3. **Cập nhật Unit Test** trong `TeacherAdvisorRegistrationServiceImplTest.java` bổ sung case có đơn `HOD_APPROVED` để kiểm tra `approvedCount`.

