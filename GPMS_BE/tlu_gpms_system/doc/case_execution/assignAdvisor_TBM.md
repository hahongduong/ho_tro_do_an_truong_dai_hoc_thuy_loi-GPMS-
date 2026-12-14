# ĐẶC TẢ KỸ THUẬT: PHÂN CÔNG GIÁO VIÊN HƯỚNG DẪN DÀNH CHO TRƯỞNG BỘ MÔN (HOD / TBM)

> **Mục đích tài liệu:** Tài liệu này cung cấp đầy đủ bối cảnh nghiệp vụ (Domain Context), thiết kế dữ liệu, luồng xử lý và đặc tả API cho tính năng **Phân công Giáo viên hướng dẫn (GVHD)** dành cho Trưởng bộ môn (Head of Department / Head of Major).
> Thiết kế giao diện dựa trên bố cục 2 cột (Sinh viên & Giảng viên) với 3 tab trạng thái sinh viên (`received`, `unassigned`, `approved`) và cơ chế phân nhóm giảng viên (`INTERNAL`, `DEPT_EXT`, `UNIV_EXT`).

---

## 0. CÁC QUYẾT ĐỊNH ĐÃ CHỐT

| # | Nội dung | Quyết định |
| :--- | :--- | :--- |
| 1 | **Vai trò thực hiện (Actor)** | Trưởng bộ môn (`HEAD_OF_DEPARTMENT`), Trưởng ngành (`HEAD_OF_MAJOR`), `ADMIN` hoặc tài khoản có quyền `ASSIGN_ADVISOR`. |
| 2 | **Kiến trúc phân chia (Modular Monolith)** | Tách riêng feature `registration`, tương tác chéo feature thông qua `Service` interface (`SemesterService`, `AdvisorService`, `ThesisTopicService`, `TeacherService`, `AuthenticationService`). Tuyệt đối không inject chéo Repository. |
| 3 | **Bố cục giao diện** | - **Cột trái (Sinh viên):** Gồm 3 tab lọc:<br>&nbsp;&nbsp;+ `received` (Đã nhận GV: GV duyệt nhận sơ bộ, chờ TBM duyệt lại).<br>&nbsp;&nbsp;+ `unassigned` (Chưa nhận GV: SV chưa đăng ký, đơn pending hoặc bị reject).<br>&nbsp;&nbsp;+ `approved` (Đã phân công: Đã chốt GVHD chính thức).<br>- **Cột phải (Giảng viên):** Danh sách GV được active trong học kỳ (`semester_advisor`), phân theo 3 nhóm: Trong bộ môn, Ngoài bộ môn, Ngoài trường. |
| 4 | **Nguồn chân lý Quota GVHD** | Cột `semester_advisor.max_students` trong học kỳ. Số lượng đang nhận được tính bằng tổng số sinh viên có đơn hợp lệ (`TEACHER_APPROVED`, `HOD_APPROVED`, `ASSIGNED_BY_HOD`). Khi gán mới hoặc đổi GV, hệ thống chặn nếu `assignedCount + số SV gán > quota` (ném mã lỗi `ADVISOR_QUOTA_EXCEEDED`). |
| 5 | **Đồng hướng dẫn (GVHD 2)** | Cho phép gán GVHD 2 từ tab "Đã phân công". GVHD 2 phải khác GVHD 1 (`CO_SUPERVISOR_SAME_AS_MAIN`). Có thể gỡ bỏ GVHD 2 bằng cách truyền `coTeacherPublicId = null`. |
| 6 | **Khóa/Mở khóa đợt phân công** | *(Đổi 2026-11-29)* Khóa **theo từng ngành** trong học kỳ, lưu ở bảng `advisor_assignment_lock` (1 dòng / học kỳ + ngành, kèm `locked_at`, `locked_by`). Cờ cũ `Semester.isAdvisorAssignmentLocked` không còn dùng (dữ liệu cũ chuyển bằng `db_update/advisor_assignment_lock.sql`). TBM chỉ khóa / mở khóa ngành mình phụ trách; Admin khóa mọi ngành có sinh viên trong kỳ, mở khóa toàn bộ. Khi ngành của sinh viên đã khóa, mọi hành động duyệt, từ chối, gán, đổi GVHD 1/2 trên sinh viên đó, sinh viên nộp/sửa đơn và GV duyệt/từ chối đơn đều bị chặn với mã lỗi `ASSIGNMENT_ALREADY_LOCKED`. Ngành của TBM đã khóa thì TBM không thêm (chọn tay / import) hoặc gỡ GVHD khỏi kỳ được. Khi khóa, đề tài được chuyển sang giai đoạn tiếp theo. |
| 8 | **Quy tắc bổ sung** | *(2026-11-29)* TBM chỉ từ chối đơn `TEACHER_APPROVED` hoặc `HOD_APPROVED` (đơn khác → `REGISTRATION_STATUS_INVALID`); khi gỡ GVHD khỏi đề tài thì gỡ luôn GVHD 2. Gán / đổi GVHD 1 không được trùng GVHD 2 hiện tại (`CO_SUPERVISOR_SAME_AS_MAIN`). Chỉ phân công cho sinh viên đã có đề tài trong kỳ (`STUDENT_NOT_IN_SEMESTER`); UUID sinh viên trùng trong request chỉ tính 1 lần. Giảng viên được tự thêm vào danh sách GVHD khi phân công phải có tài khoản đang hoạt động, role giáo viên, và được đổi role `LECTURER` → `SUPERVISOR`. |
| 9 | **Import GVHD vào học kỳ** | *(2026-12-12)* `POST` import Excel GVHD (`AdvisorServiceImpl.importAdvisorsExcel`) chạy 2 bước trong 1 transaction. **Bước 1 – kiểm tra, không ghi DB:** email, học hàm / học vị, email trùng trong file (dòng sau bỏ qua), GV đã có phải có role giáo viên (tài khoản đang khóa vẫn nhận, được **mở khóa** ở bước 2), đã trong danh sách kỳ thì bỏ qua; email thuộc tài khoản **không phải giáo viên** (sinh viên, quản trị…) → lỗi "Tài khoản không phải giáo viên, không được import"; GV **chưa có trong hệ thống** được kiểm tra bằng `TeacherService.validateNewTeachers` theo đúng quy tắc trang Giảng viên (bắt buộc Mã GV, Họ, Tên, Email `@tlu.edu.vn`/`@gmail.com`, SĐT, Đơn vị, Ngành với GV trong trường – TBM tự lấy ngành mình, Học vị; không trùng mã / email / SĐT). Dòng lỗi được báo lý do và không ghi. **Bước 2 – ghi các dòng hợp lệ:** tạo GV mới (`TeacherService.createNewTeachers`, kiểm tra lại trước khi lưu), mở khóa tài khoản GV đang khóa, đổi role `LECTURER` → `SUPERVISOR`, thêm vào danh sách GVHD của kỳ. Không bắt lỗi từng dòng ở bước 2: lỗi bất ngờ → rollback toàn bộ lần import. |
| 7 | **Mapper** | Sử dụng MapStruct `AdvisorAssignmentMapping` cho việc chuyển đổi giữa Entity và DTO. |

---

## 1. BỐI CẢNH NGHIỆP VỤ (DOMAIN CONTEXT)

1. **Giai đoạn trước**: Sinh viên nộp đơn đăng ký giáo viên hướng dẫn (`AdvisorRegistration`). Giảng viên duyệt đơn của sinh viên và chuyển trạng thái thành `TEACHER_APPROVED`.
2. **Giai đoạn TBM duyệt & phân công**:
   - **Tab "Đã nhận GV" (`received`)**: TBM rà soát danh sách sinh viên mà GVHD đã đồng ý hướng dẫn (`TEACHER_APPROVED`).
     - Nếu đồng ý: TBM bấm **Duyệt lại** $\rightarrow$ Trạng thái chuyển thành `HOD_APPROVED`, sinh viên chuyển sang tab "Đã phân công", cập nhật GVHD vào đề tài `ThesisTopic`.
     - Nếu không đồng ý: TBM bấm **Từ chối** kèm lý do $\rightarrow$ Trạng thái chuyển thành `REJECTED`, sinh viên chuyển về tab "Chưa nhận GV".
   - **Tab "Chưa nhận GV" (`unassigned`)**: Hiển thị sinh viên chưa có GV nhận hoặc bị TBM từ chối.
     - TBM tích chọn một hoặc nhiều sinh viên ở cột trái $\rightarrow$ Chọn 1 giảng viên ở cột phải $\rightarrow$ Bấm **Gán GVHD**.
     - Hệ thống kiểm tra chỉ tiêu của giảng viên được chọn $\rightarrow$ Cập nhật đơn thành `ASSIGNED_BY_HOD`, gán vào `ThesisTopic`, chuyển sinh viên sang tab "Đã phân công".
   - **Tab "Đã phân công" (`approved`)**:
     - Hiển thị sinh viên đã có GVHD chính thức (`HOD_APPROVED` hoặc `ASSIGNED_BY_HOD`).
     - TBM có thể **Đổi GVHD 1** (kiểm tra lại quota).
     - TBM có thể **Thêm / Đổi / Gỡ bỏ GVHD 2** (Đồng hướng dẫn).
   - **Khóa danh sách**:
     - Sau khi hoàn tất phân công, TBM bấm nút **Khóa đợt phân công**.

---

## 2. DANH SÁCH API ENDPOINTS

Base URL: `/semesters/{semesterId}/advisor-assignments`

### 2.1. Lấy toàn bộ không gian làm việc (Workspace)
- **Method / URL**: `GET /semesters/{semesterId}/advisor-assignments`
- **Quyền**: `hasAuthority('ASSIGN_ADVISOR') or hasRole('ADMIN') or hasRole('HEAD_OF_DEPARTMENT') or hasRole('HEAD_OF_MAJOR')`
- **Response**: `APIResponse<AdvisorAssignmentWorkspaceResponse>`
  - `semester`: Mã kỳ, tên kỳ, trạng thái khóa `isLocked`, `lockedAt`, `lockedBy`.
  - `counts`: `total`, `receivedCount`, `unassignedCount`, `approvedCount`.
  - `students`: Danh sách sinh viên theo 3 nhóm `received`, `unassigned`, `approved`.
  - `lecturers`: Danh sách giảng viên kèm chỉ tiêu `quota`, số lượng đã nhận `assignedCount`, trạng thái `isFull`, phân nhóm `category` (`INTERNAL`, `DEPT_EXT`, `UNIV_EXT`).

### 2.2. TBM Phê duyệt lại các đơn GVHD đã nhận (Bulk Approve)
- **Method / URL**: `PUT /semesters/{semesterId}/advisor-assignments/approve`
- **Request Body**:
  ```json
  {
    "registrationPublicIds": ["uuid-1", "uuid-2"]
  }
  ```
- **Xử lý**:
  - Kiểm tra đợt chưa bị khóa (`ASSIGNMENT_ALREADY_LOCKED`).
  - Kiểm tra trạng thái đơn phải là `TEACHER_APPROVED` (`REGISTRATION_STATUS_INVALID`).
  - Chuyển `AdvisorRegistration.status = HOD_APPROVED`.
  - Cập nhật `ThesisTopic.lecturer = registration.lecturer`.

### 2.3. TBM Từ chối đơn đăng ký (Bulk Reject)
- **Method / URL**: `PUT /semesters/{semesterId}/advisor-assignments/reject`
- **Request Body**:
  ```json
  {
    "registrationPublicIds": ["uuid-1"],
    "reason": "Bộ môn điều chỉnh phân công lại"
  }
  ```
- **Xử lý**:
  - Kiểm tra ngành của sinh viên chưa bị khóa.
  - Chỉ nhận đơn `TEACHER_APPROVED` hoặc `HOD_APPROVED` (`REGISTRATION_STATUS_INVALID`).
  - Chuyển `AdvisorRegistration.status = HOD_REJECTED` (không lưu lý do). Nếu GVHD trên đề tài trùng GV của đơn: gỡ GVHD, đơn liên kết và GVHD 2 khỏi đề tài. Sinh viên sẽ quay lại tab `unassigned`.

### 2.4. TBM Gán GVHD cho sinh viên chưa nhận GV (Assign)
- **Method / URL**: `POST /semesters/{semesterId}/advisor-assignments/assign`
- **Request Body**:
  ```json
  {
    "studentPublicIds": ["uuid-sv-1", "uuid-sv-2"],
    "teacherPublicId": "uuid-teacher"
  }
  ```
- **Xử lý**:
  - Kiểm tra đợt chưa bị khóa.
  - Kiểm tra giảng viên có active trong kỳ (`TEACHER_NOT_ASSIGNED_IN_SEMESTER`).
  - Kiểm tra số lượng gán không vượt quá `quota - assignedCount` (`ADVISOR_QUOTA_EXCEEDED`).
  - Cập nhật/tạo đơn `AdvisorRegistration` thành `ASSIGNED_BY_HOD`.
  - Gán giảng viên vào `ThesisTopic.lecturer`.

### 2.5. Thay đổi GVHD 1 (Chính)
- **Method / URL**: `PUT /semesters/{semesterId}/advisor-assignments/students/{studentPublicId}/supervisor`
- **Request Body**:
  ```json
  {
    "newTeacherPublicId": "uuid-teacher-moi"
  }
  ```
- **Xử lý**:
  - Kiểm tra quota GV mới. Cập nhật `ThesisTopic.lecturer`.

### 2.6. Thêm / Thay đổi / Gỡ bỏ GVHD 2 (Đồng hướng dẫn)
- **Method / URL**: `PUT /semesters/{semesterId}/advisor-assignments/students/{studentPublicId}/co-supervisor`
- **Request Body**:
  ```json
  {
    "coTeacherPublicId": "uuid-teacher-phu" // hoặc null để gỡ bỏ
  }
  ```
- **Xử lý**:
  - Không được trùng GVHD 1 (`CO_SUPERVISOR_SAME_AS_MAIN`). Cập nhật `ThesisTopic.coLecturer`.

### 2.7. Khóa / Mở khóa đợt phân công
- **Method / URL**: `PUT /semesters/{semesterId}/advisor-assignments/lock-status`
- **Request Body**:
  ```json
  {
    "isLocked": true
  }
  ```
- **Xử lý**:
  - Khóa: tạo dòng `advisor_assignment_lock` cho các ngành trong phạm vi chưa khóa (mọi ngành đã khóa → `ASSIGNMENT_ALREADY_LOCKED`). Điều kiện (không còn đơn `PENDING`, 100% sinh viên có GVHD) chỉ xét sinh viên của các ngành sắp khóa.
  - Mở khóa: xóa dòng khóa của các ngành trong phạm vi (Admin: mọi ngành của kỳ).
  - Khi khóa: Chuyển các đề tài của ngành vừa khóa sang giai đoạn tiếp theo.
  - `POST /semesters/{semesterId}/advisors/finalize`: khóa các ngành trong phạm vi còn chưa khóa, rồi đồng bộ đề tài **chỉ cho sinh viên thuộc ngành trong phạm vi đã khóa**.

---

## 3. BẢNG MÃ LỖI (ERROR CODES BỔ SUNG)

| Code | Key Enum | HTTP Status | Thông báo |
| :--- | :--- | :--- | :--- |
| 3027 | `STUDENT_NOT_IN_SEMESTER` | 400 Bad Request | Sinh viên không thuộc học kỳ này |
| 3030 | `REGISTRATION_NOT_FOUND` | 404 Not Found | Không tìm thấy đơn đăng ký giáo viên hướng dẫn |
| 3031 | `REGISTRATION_STATUS_INVALID` | 400 Bad Request | Trạng thái đơn đăng ký không hợp lệ cho thao tác này |
| 3032 | `ASSIGNMENT_ALREADY_LOCKED` | 400 Bad Request | Đợt phân công giáo viên hướng dẫn đã bị khóa |
| 3033 | `ADVISOR_QUOTA_EXCEEDED` | 400 Bad Request | Vượt quá hạn mức số lượng sinh viên hướng dẫn tối đa của giảng viên |
| 3034 | `CO_SUPERVISOR_SAME_AS_MAIN` | 400 Bad Request | Giảng viên đồng hướng dẫn không được trùng với giảng viên hướng dẫn chính |
| 3035 | `REGISTRATION_LIST_EMPTY` | 400 Bad Request | Danh sách đơn đăng ký không được để trống |
| 3036 | `STUDENT_LIST_EMPTY` | 400 Bad Request | Danh sách sinh viên không được để trống |
| 3037 | `TEACHER_NOT_ASSIGNED_IN_SEMESTER` | 400 Bad Request | Giảng viên chưa được phân công tham gia hướng dẫn trong học kỳ này |

