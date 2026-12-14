# ĐẶC TẢ KỸ THUẬT: QUẢN LÝ TÀI KHOẢN SINH VIÊN (ADMIN)

> **Mục đích tài liệu:** Đặc tả nghiệp vụ và kỹ thuật của màn hình **Admin quản lý tài khoản sinh viên** (`/admin/accounts-students`).
> Luồng này **tách riêng hoàn toàn** khỏi luồng Trưởng bộ môn ở `addStudent_TBM.md`.

> **Trạng thái:** Đã triển khai (2026-10-31). Có unit test UTC240 – UTC251 trong `StudentServiceImplTest`.
> Đặc tả cho FE: `Frontend/Lecturer/readme.md/admin/api_accountStudent.md`.

---

## 1. TỔNG QUAN NGHIỆP VỤ

Admin quản lý **mọi tài khoản sinh viên trong hệ thống**, không phụ thuộc học kì:

| Thao tác | Admin | Trưởng bộ môn (để đối chiếu) |
| :--- | :--- | :--- |
| Danh sách / chi tiết / xuất Excel | Mọi sinh viên có tài khoản, không lọc học kì | Sinh viên có `thesis_topic` trong học kì được chọn |
| Thêm / Import | **Chỉ tạo tài khoản**, không gắn học kì, không tạo `thesis_topic` | Thêm vào học kì hiện tại, tạo / khôi phục `thesis_topic` |
| Sinh viên đã có khi thêm / import | **Báo lỗi** trùng `3014`, không cập nhật | Cập nhật hoặc báo vàng `1101` / `1102` (TH4) |
| Sửa | 8 trường **có Ngành** + mở / khóa tài khoản | 7 trường, không đổi ngành, không khóa / mở khóa |
| Phạm vi ngành | Không giới hạn (không dùng `MajorScopeResolver`) | Chỉ ngành mình phụ trách khi ghi |
| Xóa | Chưa có đồ án → xóa hẳn; đã có → chỉ khóa | Xóa khỏi 1 học kì khi import nhầm |

---

## 2. DANH SÁCH API

| Method | Endpoint | Permission | Service method |
| :--- | :--- | :--- | :--- |
| GET | `/student/account` | `VIEW_ACCOUNT` | `getAllStudentAccounts` |
| GET | `/student/account/export` | `VIEW_ACCOUNT` | `exportStudentAccounts` |
| GET | `/student/account/{publicId}` | `VIEW_ACCOUNT` | `getStudentAccountDetail` |
| POST | `/student/account` | `CREATE_ACCOUNT` | `createStudentAccount` |
| POST | `/student/account/import` | `CREATE_ACCOUNT` | `importStudentAccounts` |
| PUT | `/student/account/{publicId}` | `UPDATE_ACCOUNT` | `updateStudentAccount` |
| DELETE | `/student/account/{publicId}` | `DELETE_ACCOUNT` | `deleteStudentAccount` |

- `@PreAuthorize("hasAuthority('...')")` đặt ở `StudentServiceImpl`. Permission `UPDATE_ACCOUNT` đã thêm vào DB và `DB_UPDATE/DATA_ROLE_PERMISSION.txt`.
- `GET /student/account/export` khai báo **trước** `GET /student/account/{publicId}` trong `StudentController` để không bị khớp nhầm `publicId = "export"`.

---

## 3. XUẤT EXCEL – `GET /student/account/export`

- Nhận đúng bộ lọc của `GET /student/account`: `keyword`, `batch`, `majorId`, `status` (`Boolean`), `sort`. Không phân trang.
- Chuẩn hóa giống API danh sách: `keyword` qua `TextNormalizer.normalize` (rỗng → `null`), `batch` qua `toUpperKey`;
  sort qua whitelist `STUDENT_ACCOUNT_*` (trường ngoài whitelist → `INVALID_SORT_FIELD` 1008), luôn thêm `s.id` làm tiêu chí phụ.
- Query: dùng lại `studentRepository.findAllStudentAccounts(..., Pageable.unpaged(sort))`.
- File do `helper/student/StudentAccountExcelWriter` ghi: sheet "Tài khoản sinh viên", 8 cột
  `STT, Mã sinh viên, Họ tên, Email, Lớp, Khóa, Ngành, Trạng thái tài khoản` ("Hoạt động" / "Không hoạt động"). Lỗi IO → `FILE_EXPORT_FAIL`.
- Controller trả `ResponseEntity<byte[]>`, file `danh_sach_tai_khoan_sinh_vien.xlsx` (ngoại lệ của quy ước `APIResponse`).

---

## 4. THÊM / IMPORT – CHỈ TẠO TÀI KHOẢN

### 4.1 Đầu vào

- `POST /student/account`: body `StudentCreationRequest` (cùng DTO với Trưởng bộ môn). Thành công → `APIResponse<Void>` code 1000, message "Tạo tài khoản sinh viên thành công"; lỗi → ném `AppException` (code + message của dòng).
- `POST /student/account/import`: part `file`, cùng file mẫu và `StudentExcelReader` với Trưởng bộ môn (lỗi mức file `4000` như cũ).
  Trả `StudentImportResponse`, message "Xử lý file import hoàn tất". Lưu một phần: dòng hợp lệ vẫn được tạo.

### 4.2 Luồng xử lý chung (`processAccountRows`)

Nhập tay được coi như file 1 dòng (`StudentRowData.fromRequest` → `processAccountRows(List.of(row)).get(0)`).

1. Validate từng dòng bằng `StudentRowValidator` + `majorMap` (ngành không có → `MAJOR_INVALID`). **Không** kiểm tra phạm vi ngành.
2. Đánh dấu trùng trong file cho mã SV / email / SĐT (`markDuplicates`).
3. Gom mã SV, email, SĐT của các dòng hợp lệ rồi query theo lô (không N+1):
   `findAllByStudentCodeIn`, `findAllByEmailIn`, nhóm tài khoản theo SĐT, và role `STUDENT`.
4. Từng dòng:
   - Có lỗi → `ERROR` với lỗi đầu tiên / thông báo gộp.
   - Mã SV, email hoặc SĐT đã thuộc tài khoản có sẵn → `ERROR` `ACCOUNT_DUPLICATED` (3014),
     message `<Mã sinh viên, Email, Số điện thoại> trùng với tài khoản đã tồn tại trong hệ thống` (chỉ liệt kê trường trùng, giữ thứ tự này).
   - Còn lại → `newStudent(row, major, studentRole)`: `Account` (`status = true`, roles `{STUDENT}`) + `Student`, `SUCCESS`.
5. `accountRepository.saveAll` rồi `studentRepository.saveAll`.

**Không** gọi `SemesterService`, `ThesisTopicService`, `MajorScopeResolver`: không cần học kì hiện tại, không có `3023`/`3024`/`3025`/`3030`, không có kết quả `WARNING`.

---

## 5. SỬA – `PUT /student/account/{publicId}`

### 5.1 Request `StudentAccountUpdateRequest`

`studentCode, firstName, lastName, email, phone, batch, className, major` (tên ngành) + `Boolean accountStatus`
(`true` mở khóa, `false` khóa, `null` = giữ nguyên).

### 5.2 Luồng xử lý

1. `publicId` sai định dạng / không có → `STUDENT_NOT_FOUND` (404 3008). Không kiểm tra phạm vi ngành.
2. Validate 8 trường như 1 dòng import (`StudentRowData.fromRequest(StudentAccountUpdateRequest)`); lỗi → `AppException` 4000.
3. Mã SV / email / SĐT đã thuộc tài khoản khác → `ACCOUNT_DUPLICATED` 3014 (`ensureNotTakenByOthers`, dùng chung với Trưởng bộ môn).
4. Gom các trường thay đổi (`collectChangedFields`), thêm "Ngành" nếu ngành khác, "Trạng thái tài khoản" nếu `accountStatus != null` và khác hiện tại.
   Không có gì đổi → `STUDENT_UPDATE_NO_CHANGE` **1103** (HTTP 200), không lưu.
5. **Đổi ngành khi đang làm đồ án** → `STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR` (**409 3033**), không lưu.
   "Đang làm đồ án" = có `thesis_topic` ở **bất kỳ học kì nào** mà `StudentTopicRules.isActive` (trạng thái khác `COMPLETED`, `DISQUALIFIED`, `CANCELLED`).
   Chỉ kiểm tra khi ngành thay đổi.
6. Mở khóa **tự do**, không kiểm tra học kì / đề tài.
7. Áp thay đổi (`applyRow` + `setMajor` + `setStatus`), lưu account + student, trả code 1000 `Đã cập nhật: <các trường>`
   (Mã sinh viên, Họ, Tên, Email, Số điện thoại, Khóa, Lớp, Ngành, Trạng thái tài khoản).

---

## 6. MÃ LỖI

| Code | HTTP | Key | Khi nào |
| :--- | :--- | :--- | :--- |
| 1103 | 200 | `STUDENT_UPDATE_NO_CHANGE` | Sửa nhưng không đổi gì |
| 1008 | 400 | `INVALID_SORT_FIELD` | Sort ngoài whitelist (danh sách, export) |
| 3008 | 404 | `STUDENT_NOT_FOUND` | `publicId` sai / không có |
| 3014 | 409 | `ACCOUNT_DUPLICATED` | Trùng mã SV / email / SĐT khi thêm, import, sửa |
| **3033** | 409 | `STUDENT_THESIS_IN_PROGRESS_CANNOT_CHANGE_MAJOR` | **Mới:** đổi ngành khi đang làm đồ án |
| 4000 | 400 | các lỗi định dạng, `MAJOR_INVALID`, lỗi file | Dữ liệu thêm / sửa / import sai |
| 4000 | 500 | `FILE_EXPORT_FAIL` | Lỗi ghi file export |

---

## 7. CÁC FILE LIÊN QUAN

- `features/account/controller/StudentController.java` – 4 endpoint mới
- `features/account/service/StudentService.java`, `impl/StudentServiceImpl.java` – `exportStudentAccounts`, `createStudentAccount`,
  `importStudentAccounts`, `updateStudentAccount`, helper riêng `processAccountRows`, `newStudent`, `toImportResponse`;
  helper dùng chung với `updateStudent` của Trưởng bộ môn: `ensureNotTakenByOthers`, `collectChangedFields`, `applyRow`
- `features/account/dto/request/StudentAccountUpdateRequest.java` – DTO mới
- `features/account/service/helper/student/StudentAccountExcelWriter.java` – mới
- `features/account/service/helper/student/StudentRowData.java` – thêm `fromRequest(StudentAccountUpdateRequest)`
- `features/account/service/helper/student/StudentTopicRules.java` – thêm `isActive`
- `configuration/exception/ErrorCode.java` – thêm `3033`
