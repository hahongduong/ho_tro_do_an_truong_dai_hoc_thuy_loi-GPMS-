# Class Diagram — Tính năng Phân công giảng viên vào hội đồng

Tài liệu này mô tả kiến trúc và luồng xử lý cốt lõi từ **Frontend (FE)** đến **Backend (BE)** cho tính năng **Phân công giảng viên vào hội đồng bảo vệ** (`GET /defense-council/teacher` và `PUT /defense-council/{councilPublicId}/member`), dựa trên mã nguồn thực tế trong dự án.

---

## Phần 1: Danh sách class được xác định

### 1.1. Frontend (FE) — `Frontend/Lecturer`

| Layer | Class Name | Stereotype | Methods liên quan | Vai trò trong tính năng |
|:---|:---|:---|:---|:---|
| FE Page | `DefenseCouncilPage` | `<<boundary>>` | *(Không liệt kê hàm)* | Page chính Quản lý Hội đồng bảo vệ (`/department/councils`), nơi người dùng (`ADMIN` / `HEAD_OF_MAJOR`) thao tác tại tab **Gán giảng viên vào hội đồng** để lọc giảng viên, gán/đổi vai trò (Chủ tịch, Thư ký, Ủy viên) hoặc thay thế thành viên hội đồng |
| FE Service | `defenseCouncilApi` | `<<service>>` | `getTeachers(params)`<br>`updateMembers(councilPublicId, data)` | Gọi REST API `GET /defense-council/teacher` để lấy danh sách giảng viên ứng viên và `PUT /defense-council/{councilPublicId}/member` để lưu phân công thành viên hội đồng |

---

### 1.2. Backend (BE) — `GPMS_BE/tlu_gpms_system`

| Layer | Class Name | Stereotype | Methods liên quan | Vai trò trong tính năng |
|:---|:---|:---|:---|:---|
| BE Controller | `DefenseCouncilController` | `<<controller>>` | `getCandidateTeachers(semesterId, majorId, scope, assignedOnly, keyword)`<br>`assignMembers(councilPublicId, request)` | Tiếp nhận HTTP `GET /defense-council/teacher` và `PUT /defense-council/{councilPublicId}/member`, validate request và ủy quyền xử lý cho `DefenseCouncilService` |
| BE Service (Interface) | `DefenseCouncilService` | `<<service>>` | `getCandidateTeachers(semesterId, majorId, scope, assignedOnly, keyword)`<br>`assignCouncilMembers(councilPublicId, request)` | Interface khai báo nghiệp vụ lấy danh sách giảng viên ứng viên và phân công thành viên hội đồng |
| BE Service (Impl) | `DefenseCouncilServiceImpl` | `<<service>>` | `getCandidateTeachers(semesterId, majorId, scope, assignedOnly, keyword)`<br>`assignCouncilMembers(councilPublicId, req)` | Thực thi lọc giảng viên theo phạm vi (`IN_MAJOR`/`OUT_MAJOR`/`EXTERNAL`) và từ khóa; kiểm tra trạng thái hội đồng, mốc thời hạn, giới hạn vai trò (tối đa 1 Chủ tịch, 1 Thư ký, 3 Ủy viên), chặn trùng giảng viên, giới hạn giảng viên ngoài trường (`< 1/2` quy mô chuẩn 5 thành viên), chặn gỡ thành viên đã làm GVPB hoặc đã có phiếu chấm `COUNCIL`, tự kích hoạt tài khoản giảng viên chưa kích hoạt, lưu thành viên và cập nhật trạng thái `PUBLISHED` khi đủ 5/5 thành viên |
| BE Service (Liên kết) | `SemesterService` | `<<service>>` | `resolveSemesterEntity(semesterIdStr)` | Phân giải thực thể học kỳ (`Semester`) từ `semesterId` |
| BE Service (Liên kết) | `MajorService` | `<<service>>` | `getMajorEntityByIdOrCode(idOrCode)` | Phân giải thực thể ngành/bộ môn (`Major`) từ `majorId` hoặc mã ngành |
| BE Service (Liên kết) | `DeadlineCheckService` | `<<service>>` | `checkThanhLapHoiDong(semester)` | Kiểm tra mốc thời hạn `THANH_LAP_HOI_DONG` đang mở trong học kỳ |
| BE Service (Liên kết) | `AccountQueryService` | `<<service>>` | `findAllTeachersWithDetails()`<br>`findTeacherById(teacherId)` | Lấy toàn bộ hồ sơ giảng viên kèm tài khoản/ngành/học hàm khi lọc ứng viên và truy vấn từng giảng viên theo `teacherId` khi phân công |
| BE Service (Liên kết) | `AccountRoleService` | `<<service>>` | `activateAccount(accountId)` | Kích hoạt tài khoản (`status = true`) nếu giảng viên được gán vào hội đồng đang ở trạng thái chưa kích hoạt |
| BE Repository | `DefenseCouncilRepository` | `<<repository>>` | `findByPublicId(publicId)`<br>`save(entity)` | Truy vấn `DefenseCouncil` theo `publicId` và lưu cập nhật trạng thái (`DRAFT` / `PUBLISHED`, `publishedAt`) |
| BE Repository | `DefenseCouncilMemberRepository` | `<<repository>>` | `findAllByCouncilSemesterId(semesterId)`<br>`findAllByCouncilIdWithTeacherDetails(councilId)`<br>`existsCouncilSheetByTeacherInCouncil(councilId, teacherId)`<br>`deleteAll(entities)`<br>`flush()`<br>`save(entity)` | Truy vấn thành viên đã gán trong học kỳ/hội đồng, kiểm tra giảng viên đã có phiếu chấm `COUNCIL` chưa, xóa thành viên bị gỡ và lưu thành viên mới/cập nhật vai trò |
| BE Repository | `ExaminerAssignmentRepository` | `<<repository>>` | `existsByCouncilMemberId(councilMemberId)` | Kiểm tra thành viên hội đồng bị gỡ đã được phân công làm GVPB (`ExaminerAssignment`) hay chưa để chặn gỡ |
| BE Repository | `DefenseAssignmentRepository` | `<<repository>>` | `countByCouncilId(councilId)` | Đếm số lượng sinh viên đã gán trong hội đồng để dựng `DefenseCouncilResponse` trả về |
| DTO | `TeacherCandidateResponse` | `<<dto>>` | — | DTO response được `DefenseCouncilController` và `DefenseCouncilService` trả về cho danh sách giảng viên ứng viên |
| DTO | `AssignCouncilMembersRequest` | `<<dto>>` | — | DTO request được `DefenseCouncilController` và `DefenseCouncilService` tiếp nhận khi lưu phân công thành viên hội đồng |
| DTO | `DefenseCouncilResponse` | `<<dto>>` | — | DTO response được `DefenseCouncilController` và `DefenseCouncilService` trả về sau khi phân công thành viên hội đồng |
| Entity | `DefenseCouncil` | `<<entity>>` | — | Thực thể Hội đồng bảo vệ (quản lý bởi `DefenseCouncilRepository`) |
| Entity | `DefenseCouncilMember` | `<<entity>>` | — | Thực thể Thành viên thuộc Hội đồng (quản lý bởi `DefenseCouncilMemberRepository`) |
| Entity | `ExaminerAssignment` | `<<entity>>` | — | Thực thể Phân công Giảng viên phản biện (truy vấn bởi `ExaminerAssignmentRepository`) |
| Entity | `DefenseAssignment` | `<<entity>>` | — | Thực thể Gán sinh viên/đề tài vào Hội đồng (truy vấn bởi `DefenseAssignmentRepository`) |

---

## Phần 2: Giải thích luồng xử lý

### Bước 1: Tải danh sách giảng viên ứng viên để phân công
1. **Người dùng thao tác tại FE Page (`DefenseCouncilPage`)**:
   - Quản trị viên (`ADMIN`) hoặc Trưởng bộ môn (`HEAD_OF_MAJOR`) mở `DefenseCouncilPage` (`/department/councils`), chọn học kỳ, bộ môn, chuyển sang tab **Gán giảng viên vào hội đồng** và chọn hội đồng cần phân công.
2. **FE Page gọi FE Service (`defenseCouncilApi`)**:
   - Giao diện tab phân công giảng viên (qua hook `useCandidateTeachers`) gọi `defenseCouncilApi.getTeachers(params)` với `semesterId`, `majorId`, `scope: 'ALL'`, `assignedOnly: false`.
3. **FE Service gửi HTTP Request đến BE Controller (`DefenseCouncilController`)**:
   - `defenseCouncilApi.getTeachers` gửi `HTTP GET /defense-council/teacher` tới `DefenseCouncilController.getCandidateTeachers(semesterId, majorId, scope, assignedOnly, keyword)`.
4. **Controller gọi BE Service (`DefenseCouncilService` / `DefenseCouncilServiceImpl`)**:
   - `DefenseCouncilController.getCandidateTeachers` gọi `DefenseCouncilService.getCandidateTeachers(...)`, thực thi tại `DefenseCouncilServiceImpl.getCandidateTeachers(...)`.
5. **Service xử lý nghiệp vụ, gọi Service liên kết & Repository**:
   - Gọi `SemesterService.resolveSemesterEntity(semesterId)` để lấy `Semester` và `MajorService.getMajorEntityByIdOrCode(majorId)` (qua hàm nội bộ `resolveMajor`) để lấy `Major`.
   - Gọi `DefenseCouncilMemberRepository.findAllByCouncilSemesterId(semester.getId())` để lập bản đồ các mã hội đồng mà từng giảng viên đang tham gia trong học kỳ.
   - Gọi `AccountQueryService.findAllTeachersWithDetails()` để lấy danh sách toàn bộ `Teacher` kèm `Account`, `Major`, `AcademicTitle`.
   - Lọc theo `scope` (`ALL`, `IN_MAJOR`, `OUT_MAJOR`, `EXTERNAL`), `assignedOnly`, `keyword`, sắp xếp theo họ tên và trả về `List<TeacherCandidateResponse>`.

### Bước 2: Lưu phân công / cập nhật / thay thế thành viên hội đồng
1. **Người dùng thao tác tại FE Page (`DefenseCouncilPage`)**:
   - Người dùng tích chọn giảng viên, gán vai trò **Chủ tịch** (`CHAIRPERSON`), **Thư ký** (`SECRETARY`), **Ủy viên** (`COUNCIL_MEMBER`) và bấm lưu phân công (hoặc đổi vai trò / thay thế thành viên ở sub-tab Đã gán HĐ).
2. **FE Page gọi FE Service (`defenseCouncilApi`)**:
   - Luồng FE (qua hook `useUpdateCouncilMembers`) gọi `defenseCouncilApi.updateMembers(councilPublicId, data)` với payload `UpdateCouncilMembersRequest` gồm danh sách `{ teacherId, role }`.
3. **FE Service gửi HTTP Request đến BE Controller (`DefenseCouncilController`)**:
   - `defenseCouncilApi.updateMembers` gửi `HTTP PUT /defense-council/{councilPublicId}/member` tới `DefenseCouncilController.assignMembers(councilPublicId, request)`.
4. **Controller gọi BE Service (`DefenseCouncilService` / `DefenseCouncilServiceImpl`)**:
   - `DefenseCouncilController.assignMembers` gọi `DefenseCouncilService.assignCouncilMembers(councilPublicId, request)`, thực thi tại `DefenseCouncilServiceImpl.assignCouncilMembers(councilPublicId, req)`.
5. **Service xử lý nghiệp vụ, gọi Service liên kết & Repository**:
   - Tìm `DefenseCouncil` qua `DefenseCouncilRepository.findByPublicId(councilPublicId)`.
   - Kiểm tra trạng thái hội đồng không phải `COMPLETED`/`CANCELLED` và gọi `DeadlineCheckService.checkThanhLapHoiDong(council.getSemester())`.
   - Kiểm tra số lượng theo vai trò (tối đa 1 `CHAIRPERSON`, 1 `SECRETARY`, 3 `COUNCIL_MEMBER`), kiểm tra không trùng `teacherId`.
   - Với từng slot trong `req.members()`, gọi `AccountQueryService.findTeacherById(slot.teacherId())` để đếm giảng viên ngoài trường và chặn nếu `externalCount * 2 >= 5` (tối đa 2 giảng viên ngoài trường).
   - Nếu hội đồng đang `PUBLISHED`, bắt buộc danh sách mới phải đủ 5 thành viên (1 Chủ tịch, 1 Thư ký, 3 Ủy viên).
   - Lấy danh sách thành viên hiện tại qua `DefenseCouncilMemberRepository.findAllByCouncilIdWithTeacherDetails(council.getId())`:
     - Với những thành viên bị gỡ: kiểm tra `ExaminerAssignmentRepository.existsByCouncilMemberId(removed.getId())` và `DefenseCouncilMemberRepository.existsCouncilSheetByTeacherInCouncil(council.getId(), removed.getTeacher().getId())`; nếu đã phát sinh thì ném lỗi chặn gỡ. Nếu hợp lệ thì xóa bằng `DefenseCouncilMemberRepository.deleteAll(removedMembers)` và `flush()`.
     - Với những thành viên giữ lại nhưng đổi vai trò: cập nhật `role` và lưu qua `DefenseCouncilMemberRepository.save(existing)`.
     - Với thành viên mới thêm: gọi `AccountQueryService.findTeacherById(slot.teacherId())`; nếu tài khoản giảng viên có `status != true`, gọi `AccountRoleService.activateAccount(teacherAccount.getId())`; khởi tạo `DefenseCouncilMember` và lưu qua `DefenseCouncilMemberRepository.save(member)`.
   - Nếu đủ 5 thành viên (1 Chủ tịch + 1 Thư ký + 3 Ủy viên), chuyển trạng thái `DefenseCouncil` sang `CouncilStatus.PUBLISHED` (gán `publishedAt` nếu chưa có), ngược lại giữ `CouncilStatus.DRAFT`, rồi lưu qua `DefenseCouncilRepository.save(council)`.
   - Gọi `DefenseAssignmentRepository.countByCouncilId(council.getId())` để lấy số sinh viên trong hội đồng và trả về `APIResponse<DefenseCouncilResponse>`.

---

## Phần 3: Vẽ Class Diagram (Mermaid)

```mermaid
classDiagram
    direction TB

    %% ===================== FRONTEND (FE) =====================
    class DefenseCouncilPage {
        <<boundary>>
    }

    class defenseCouncilApi {
        <<service>>
        +getTeachers(CandidateTeacherParams params) Promise~CandidateTeacher[]~
        +updateMembers(string councilPublicId, UpdateCouncilMembersRequest data) Promise~DefenseCouncil~
    }

    %% ===================== BE CONTROLLER =====================
    class DefenseCouncilController {
        <<controller>>
        +getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword) APIResponse~List~TeacherCandidateResponse~~
        +assignMembers(UUID councilPublicId, AssignCouncilMembersRequest request) APIResponse~DefenseCouncilResponse~
    }

    %% ===================== BE DTO =====================
    class TeacherCandidateResponse {
        <<dto>>
    }

    class AssignCouncilMembersRequest {
        <<dto>>
    }

    class DefenseCouncilResponse {
        <<dto>>
    }

    %% ===================== BE SERVICE =====================
    class DefenseCouncilService {
        <<service>>
        +getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword) List~TeacherCandidateResponse~
        +assignCouncilMembers(UUID councilPublicId, AssignCouncilMembersRequest request) DefenseCouncilResponse
    }

    class DefenseCouncilServiceImpl {
        <<service>>
        +getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword) List~TeacherCandidateResponse~
        +assignCouncilMembers(UUID councilPublicId, AssignCouncilMembersRequest req) DefenseCouncilResponse
    }

    class SemesterService {
        <<service>>
        +resolveSemesterEntity(String semesterIdStr) Semester
    }

    class MajorService {
        <<service>>
        +getMajorEntityByIdOrCode(String idOrCode) Major
    }

    class DeadlineCheckService {
        <<service>>
        +checkThanhLapHoiDong(Semester semester) void
    }

    class AccountQueryService {
        <<service>>
        +findAllTeachersWithDetails() List~Teacher~
        +findTeacherById(Long teacherId) Optional~Teacher~
    }

    class AccountRoleService {
        <<service>>
        +activateAccount(Long accountId) void
    }

    %% ===================== BE REPOSITORY =====================
    class DefenseCouncilRepository {
        <<repository>>
        +findByPublicId(UUID publicId) Optional~DefenseCouncil~
        +save(DefenseCouncil entity) DefenseCouncil
    }

    class DefenseCouncilMemberRepository {
        <<repository>>
        +findAllByCouncilSemesterId(Long semesterId) List~DefenseCouncilMember~
        +findAllByCouncilIdWithTeacherDetails(Long councilId) List~DefenseCouncilMember~
        +existsCouncilSheetByTeacherInCouncil(Long councilId, Long teacherId) boolean
        +deleteAll(Iterable~DefenseCouncilMember~ entities) void
        +flush() void
        +save(DefenseCouncilMember entity) DefenseCouncilMember
    }

    class ExaminerAssignmentRepository {
        <<repository>>
        +existsByCouncilMemberId(Long councilMemberId) boolean
    }

    class DefenseAssignmentRepository {
        <<repository>>
        +countByCouncilId(Long councilId) int
    }

    %% ===================== BE ENTITY =====================
    class DefenseCouncil {
        <<entity>>
    }

    class DefenseCouncilMember {
        <<entity>>
    }

    class ExaminerAssignment {
        <<entity>>
    }

    class DefenseAssignment {
        <<entity>>
    }

    %% ===== FE -> BE =====
    DefenseCouncilPage ..> defenseCouncilApi : calls
    defenseCouncilApi ..> DefenseCouncilController : HTTP GET / PUT

    %% ===== CONTROLLER -> SERVICE & DTO =====
    DefenseCouncilController --> DefenseCouncilService : calls
    DefenseCouncilController ..> TeacherCandidateResponse : returns
    DefenseCouncilController ..> AssignCouncilMembersRequest : receives
    DefenseCouncilController ..> DefenseCouncilResponse : returns

    %% ===== SERVICE IMPLEMENTATION & DTO =====
    DefenseCouncilService <|.. DefenseCouncilServiceImpl
    DefenseCouncilServiceImpl ..> TeacherCandidateResponse : returns
    DefenseCouncilServiceImpl ..> AssignCouncilMembersRequest : uses
    DefenseCouncilServiceImpl ..> DefenseCouncilResponse : returns

    %% ===== SERVICE -> LINKED SERVICES (X-FLOW) =====
    DefenseCouncilServiceImpl --> SemesterService : resolveSemesterEntity
    DefenseCouncilServiceImpl --> MajorService : getMajorEntityByIdOrCode
    DefenseCouncilServiceImpl --> DeadlineCheckService : checkThanhLapHoiDong
    DefenseCouncilServiceImpl --> AccountQueryService : queries teachers
    DefenseCouncilServiceImpl --> AccountRoleService : activateAccount

    %% ===== SERVICE -> REPOSITORY =====
    DefenseCouncilServiceImpl --> DefenseCouncilRepository : queries / saves
    DefenseCouncilServiceImpl --> DefenseCouncilMemberRepository : queries / saves / deletes
    DefenseCouncilServiceImpl --> ExaminerAssignmentRepository : existsByCouncilMemberId
    DefenseCouncilServiceImpl --> DefenseAssignmentRepository : countByCouncilId

    %% ===== REPOSITORY -> ENTITY =====
    DefenseCouncilRepository ..> DefenseCouncil : manages
    DefenseCouncilMemberRepository ..> DefenseCouncilMember : manages
    ExaminerAssignmentRepository ..> ExaminerAssignment : manages
    DefenseAssignmentRepository ..> DefenseAssignment : manages

    %% ===== DOMAIN ENTITY RELATIONSHIPS =====
    DefenseCouncil "1" *-- "0..*" DefenseCouncilMember : members
    DefenseCouncil "1" *-- "0..*" DefenseAssignment : assignments
    DefenseAssignment "1" *-- "0..2" ExaminerAssignment : examiners
    DefenseCouncilMember "1" <-- "0..*" ExaminerAssignment : councilMember
```

---

## Phần 4: Kiểm tra tính chính xác

- [x] **FE chỉ có 1 Page chính duy nhất và không viết hàm/thuộc tính**: Chỉ giữ `DefenseCouncilPage` (`<<boundary>>`, không có attributes/methods); đã lược bỏ component con (`AssignTeachersWorkspace`, `ReplaceMemberDrawer`, `ReplaceWhenFullDialog`), hook (`useCandidateTeachers`, `useUpdateCouncilMembers`) và utility (`councilFormatters`, `teacherScope`).
- [x] **FE Service đúng method được gọi**: Chỉ giữ `defenseCouncilApi` (`<<service>>`) với 2 method phục vụ tính năng là `getTeachers` và `updateMembers`.
- [x] **Controller đúng endpoint của tính năng**: Chỉ giữ `DefenseCouncilController` với 2 endpoint thực tế `getCandidateTeachers` (`GET /defense-council/teacher`) và `assignMembers` (`PUT /defense-council/{councilPublicId}/member`).
- [x] **Service và ServiceImpl đúng public method, không có hàm private**: `DefenseCouncilService` và `DefenseCouncilServiceImpl` chỉ liệt kê `getCandidateTeachers` và `assignCouncilMembers`; các hàm `private` trong `DefenseCouncilServiceImpl` (`isInternalTeacher`, `resolveMajor`, `extractYear`, `cleanMajorCode`) đã bị loại bỏ.
- [x] **Service liên kết chính xác theo code thực tế**: Chỉ liệt kê 5 Service liên kết được gọi trực tiếp trong 2 luồng (`SemesterService`, `MajorService`, `DeadlineCheckService`, `AccountQueryService`, `AccountRoleService`) cùng đúng các method được gọi; đã loại bỏ `MajorScopeResolver` (bảo mật/phân quyền), `DefenseCouncilMapping` (mapper) và `UuidCreator` (thư viện ngoài).
- [x] **Repository chỉ liệt kê repo và method được dùng trực tiếp**: Chỉ giữ 4 Repository (`DefenseCouncilRepository`, `DefenseCouncilMemberRepository`, `ExaminerAssignmentRepository`, `DefenseAssignmentRepository`) với đúng các method được gọi trong `getCandidateTeachers` và `assignCouncilMembers`.
- [x] **DTO chỉ giữ class xuất hiện trực tiếp trong chữ ký Controller/Service**: Chỉ giữ `TeacherCandidateResponse`, `AssignCouncilMembersRequest` và `DefenseCouncilResponse`; không liệt kê DTO con (`MemberSlotDto`, `MemberDetailDto`) hay `APIResponse`, không có attributes/methods.
- [x] **Entity chỉ vẽ thực thể được Repository trong sơ đồ quản lý trực tiếp**: Chỉ giữ 4 Entity tương ứng 4 Repository có mặt (`DefenseCouncil`, `DefenseCouncilMember`, `ExaminerAssignment`, `DefenseAssignment`) cùng đúng các quan hệ thực tế trong source code; không vẽ thêm `Semester`, `Major`, `Teacher` hay `Account`.
- [x] **Cú pháp Mermaid chuẩn**: Sử dụng `classDiagram`, không có `namespace`/`package`, không hiển thị attributes, dùng `~...~` cho generic và đầy đủ stereotype bắt buộc.
