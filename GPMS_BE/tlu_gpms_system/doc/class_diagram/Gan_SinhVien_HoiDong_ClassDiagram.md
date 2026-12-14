# Class Diagram — Tính năng Gán sinh viên vào hội đồng

Tài liệu này mô tả kiến trúc và luồng xử lý cốt lõi từ **Frontend (FE)** đến **Backend (BE)** cho tính năng **Gán sinh viên vào hội đồng bảo vệ** (`GET /defense-council/student`, `POST /defense-council/{councilPublicId}/assignment` và `DELETE /defense-council/{councilPublicId}/assignment/{assignmentPublicId}`), dựa trên mã nguồn thực tế trong dự án.

---

## Phần 1: Danh sách class được xác định

### 1.1. Frontend (FE) — `Frontend/Lecturer`

| Layer | Class Name | Stereotype | Methods liên quan | Vai trò trong tính năng |
|:---|:---|:---|:---|:---|
| FE Page | `DefenseCouncilPage` | `<<boundary>>` | *(Không liệt kê hàm)* | Page chính Quản lý Hội đồng bảo vệ (`/department/councils`), nơi người dùng (`ADMIN` / `HEAD_OF_MAJOR`) thao tác tại tab **Gán sinh viên vào hội đồng** để xem danh sách sinh viên chưa gán / đã gán, gán sinh viên vào hội đồng hoặc đổi hội đồng cho sinh viên đã gán |
| FE Service | `defenseCouncilApi` | `<<service>>` | `getStudents(params)`<br>`assignStudents(councilPublicId, data)`<br>`removeStudentAssignment(councilPublicId, assignmentPublicId)` | Gọi REST API `GET /defense-council/student` để tải danh sách sinh viên đủ điều kiện (chưa gán / đã gán), `POST /defense-council/{councilPublicId}/assignment` để gán sinh viên vào hội đồng và `DELETE /defense-council/{councilPublicId}/assignment/{assignmentPublicId}` để gỡ khỏi hội đồng cũ khi đổi hội đồng |

---

### 1.2. Backend (BE) — `GPMS_BE/tlu_gpms_system`

| Layer | Class Name | Stereotype | Methods liên quan | Vai trò trong tính năng |
|:---|:---|:---|:---|:---|
| BE Controller | `DefenseCouncilController` | `<<controller>>` | `getEligibleStudents(semesterId, majorId, assigned, pageable)`<br>`assignStudents(councilPublicId, request)`<br>`removeStudentAssignment(councilPublicId, assignmentPublicId)` | Tiếp nhận HTTP `GET /defense-council/student`, `POST /defense-council/{councilPublicId}/assignment`, `DELETE /defense-council/{councilPublicId}/assignment/{assignmentPublicId}`, validate request và ủy quyền xử lý cho `DefenseCouncilService` |
| BE Service (Interface) | `DefenseCouncilService` | `<<service>>` | `getEligibleStudents(semesterId, majorId, assigned, pageable)`<br>`assignStudentsToCouncil(councilPublicId, request)`<br>`removeStudentAssignment(councilPublicId, assignmentPublicId)` | Interface khai báo nghiệp vụ lấy danh sách sinh viên đủ điều kiện, gán sinh viên vào hội đồng và gỡ sinh viên khỏi hội đồng |
| BE Service (Impl) | `DefenseCouncilServiceImpl` | `<<service>>` | `getEligibleStudents(semesterId, majorId, assigned, pageable)`<br>`assignStudentsToCouncil(councilPublicId, req)`<br>`removeStudentAssignment(councilPublicId, assignmentPublicId)` | Thực thi truy vấn danh sách đề tài đủ điều kiện bảo vệ (theo trạng thái đã/chưa gán), kiểm tra trạng thái hội đồng (`DRAFT`/`PUBLISHED`), kiểm tra đề tài đúng ngành/học kỳ, đạt `STAGE_4_REPORT_APPROVED`, không bị đình chỉ/hủy và chưa có phân công hội đồng, tạo `DefenseAssignment`; đồng thời kiểm tra điều kiện gỡ sinh viên (chưa phân công GVPB và chưa có phiếu chấm `EXAMINER`) |
| BE Service (Liên kết) | `SemesterService` | `<<service>>` | `resolveSemesterEntity(semesterIdStr)` | Phân giải thực thể học kỳ (`Semester`) từ `semesterId` |
| BE Service (Liên kết) | `MajorService` | `<<service>>` | `getMajorEntityByIdOrCode(idOrCode)` | Phân giải thực thể ngành/bộ môn (`Major`) từ `majorId` hoặc mã ngành |
| BE Service (Liên kết) | `ThesisTopicService` | `<<service>>` | `getEligibleTopicsForDefense(semesterId, majorId, assigned, pageable)`<br>`getTopicByPublicId(publicId)` | Truy vấn phân trang các đề tài đủ điều kiện ra hội đồng và tra cứu từng `ThesisTopic` theo `publicId` khi gán vào hội đồng |
| BE Service (Liên kết) | `AuthenticationService` | `<<service>>` | `getAccountInfo()` | Lấy thông tin tài khoản người thực hiện (`Account`) để lưu `assignedBy` cho mỗi `DefenseAssignment` |
| BE Repository | `DefenseCouncilRepository` | `<<repository>>` | `findByPublicId(publicId)` | Truy vấn `DefenseCouncil` theo `publicId` khi gán sinh viên |
| BE Repository | `DefenseAssignmentRepository` | `<<repository>>` | `findByThesisTopicId(thesisTopicId)`<br>`existsByThesisTopicId(thesisTopicId)`<br>`save(entity)`<br>`countByCouncilId(councilId)`<br>`findByPublicIdAndCouncilPublicId(assignmentPublicId, councilPublicId)`<br>`existsExaminerSheetByTopicId(topicId)`<br>`delete(entity)` | Truy vấn phân công hiện có của đề tài, kiểm tra trùng phân công (`1-1`), lưu `DefenseAssignment` mới, đếm số sinh viên trong hội đồng, kiểm tra đã phát sinh phiếu chấm `EXAMINER` chưa và xóa `DefenseAssignment` khi gỡ |
| BE Repository | `DefenseCouncilMemberRepository` | `<<repository>>` | `findAllByCouncilIdWithTeacherDetails(councilId)` | Lấy danh sách thành viên của hội đồng để dựng `DefenseCouncilResponse` sau khi gán sinh viên |
| BE Repository | `ExaminerAssignmentRepository` | `<<repository>>` | `existsByDefenseAssignmentId(defenseAssignmentId)` | Kiểm tra sinh viên trong hội đồng đã được phân công giảng viên phản biện (`ExaminerAssignment`) hay chưa để chặn gỡ |
| DTO | `EligibleStudentTopicResponse` | `<<dto>>` | — | DTO response được `DefenseCouncilController` và `DefenseCouncilService` trả về trong `Page` danh sách sinh viên đủ điều kiện |
| DTO | `AssignStudentsRequest` | `<<dto>>` | — | DTO request được `DefenseCouncilController` và `DefenseCouncilService` tiếp nhận chứa danh sách `thesisTopicPublicIds` |
| DTO | `DefenseCouncilResponse` | `<<dto>>` | — | DTO response được `DefenseCouncilController` và `DefenseCouncilService` trả về sau khi gán sinh viên vào hội đồng |
| Entity | `DefenseCouncil` | `<<entity>>` | — | Thực thể Hội đồng bảo vệ (quản lý bởi `DefenseCouncilRepository`) |
| Entity | `DefenseAssignment` | `<<entity>>` | — | Thực thể Gán sinh viên/đề tài vào Hội đồng (quản lý bởi `DefenseAssignmentRepository`) |
| Entity | `DefenseCouncilMember` | `<<entity>>` | — | Thực thể Thành viên thuộc Hội đồng (quản lý bởi `DefenseCouncilMemberRepository`) |
| Entity | `ExaminerAssignment` | `<<entity>>` | — | Thực thể Phân công Giảng viên phản biện (truy vấn bởi `ExaminerAssignmentRepository`) |

---

## Phần 2: Giải thích luồng xử lý

### Bước 1: Tải danh sách sinh viên đủ điều kiện (Chưa gán HĐ / Đã gán HĐ)
1. **Người dùng thao tác tại FE Page (`DefenseCouncilPage`)**:
   - Quản trị viên (`ADMIN`) hoặc Trưởng bộ môn (`HEAD_OF_MAJOR`) mở `DefenseCouncilPage` (`/department/councils`), chọn học kỳ, bộ môn, chuyển sang tab **Gán sinh viên vào hội đồng** (`AssignStudentsWorkspace`) và chọn sub-tab **Chưa gán HĐ** (`assigned: false`) hoặc **Đã gán HĐ** (`assigned: true`).
2. **FE Page gọi FE Service (`defenseCouncilApi`)**:
   - Giao diện tab gán sinh viên (qua hook `useEligibleStudents`) gọi `defenseCouncilApi.getStudents(params)` với `semesterId`, `majorId`, `assigned`, `page`, `size: 20`.
3. **FE Service gửi HTTP Request đến BE Controller (`DefenseCouncilController`)**:
   - `defenseCouncilApi.getStudents` gửi `HTTP GET /defense-council/student` tới `DefenseCouncilController.getEligibleStudents(semesterId, majorId, assigned, pageable)`.
4. **Controller gọi BE Service (`DefenseCouncilService` / `DefenseCouncilServiceImpl`)**:
   - `DefenseCouncilController.getEligibleStudents` gọi `DefenseCouncilService.getEligibleStudents(...)`, thực thi tại `DefenseCouncilServiceImpl.getEligibleStudents(...)`.
5. **Service xử lý nghiệp vụ, gọi Service liên kết & Repository**:
   - Gọi `SemesterService.resolveSemesterEntity(semesterId)` để lấy `Semester` và `MajorService.getMajorEntityByIdOrCode(majorId)` (qua hàm nội bộ `resolveMajor`) để lấy `Major`.
   - Gọi `ThesisTopicService.getEligibleTopicsForDefense(semester.getId(), major.getId(), assigned, pageable)` để lấy trang `Page<ThesisTopic>` đủ điều kiện.
   - Với mỗi `ThesisTopic`, gọi `DefenseAssignmentRepository.findByThesisTopicId(topic.getId())` để lấy thông tin hội đồng đã gán (nếu có) và ánh xạ sang `Page<EligibleStudentTopicResponse>`.

### Bước 2: Gán sinh viên vào hội đồng (từ sub-tab "Chưa gán HĐ")
1. **Người dùng thao tác tại FE Page (`DefenseCouncilPage`)**:
   - Người dùng tích chọn một hoặc nhiều sinh viên ở danh sách bên trái, chọn hội đồng đích ở danh sách bên phải và nhấn nút **Gán (X SV)**.
2. **FE Page gọi FE Service (`defenseCouncilApi`)**:
   - Luồng FE (qua hook `useAssignStudentsToCouncil`) gọi `defenseCouncilApi.assignStudents(councilPublicId, { thesisTopicPublicIds })`.
3. **FE Service gửi HTTP Request đến BE Controller (`DefenseCouncilController`)**:
   - `defenseCouncilApi.assignStudents` gửi `HTTP POST /defense-council/{councilPublicId}/assignment` tới `DefenseCouncilController.assignStudents(councilPublicId, request)`.
4. **Controller gọi BE Service (`DefenseCouncilService` / `DefenseCouncilServiceImpl`)**:
   - `DefenseCouncilController.assignStudents` gọi `DefenseCouncilService.assignStudentsToCouncil(councilPublicId, request)`, thực thi tại `DefenseCouncilServiceImpl.assignStudentsToCouncil(councilPublicId, req)`.
5. **Service xử lý nghiệp vụ, gọi Service liên kết & Repository**:
   - Gọi `DefenseCouncilRepository.findByPublicId(councilPublicId)` để lấy `DefenseCouncil`.
   - Kiểm tra trạng thái hội đồng phải là `CouncilStatus.DRAFT` hoặc `CouncilStatus.PUBLISHED`.
   - Gọi `AuthenticationService.getAccountInfo()` để lấy tài khoản người gán (`currentAccount`).
   - Duyệt từng `topicPublicId` trong `req.thesisTopicPublicIds()`:
     - Gọi `ThesisTopicService.getTopicByPublicId(topicPublicId)` để lấy `ThesisTopic`.
     - Kiểm tra đề tài thuộc đúng ngành và học kỳ của hội đồng, đang ở giai đoạn `ThesisStage.STAGE_4_REPORT_APPROVED`, không bị `TopicStatus.DISQUALIFIED` / `TopicStatus.CANCELLED`.
     - Gọi `DefenseAssignmentRepository.existsByThesisTopicId(topic.getId())` để đảm bảo đề tài chưa được gán vào hội đồng nào (quan hệ 1-1).
     - Khởi tạo `DefenseAssignment` (`defenseStatus = DefenseStatus.ASSIGNED_TO_COUNCIL`, `room = council.getLocation()`, `assignedBy = currentAccount`) và lưu qua `DefenseAssignmentRepository.save(assignment)`.
   - Gọi `DefenseCouncilMemberRepository.findAllByCouncilIdWithTeacherDetails(council.getId())` và `DefenseAssignmentRepository.countByCouncilId(council.getId())` để dựng và trả về `APIResponse<DefenseCouncilResponse>`.

### Bước 3: Đổi hội đồng cho sinh viên đã gán (từ sub-tab "Đã gán HĐ")
1. **Người dùng thao tác tại FE Page (`DefenseCouncilPage`)**:
   - Ở sub-tab **Đã gán HĐ**, người dùng tích chọn các sinh viên cần chuyển, chọn hội đồng đích khác ở cột phải và nhấn nút **Đổi HĐ (X SV)**.
2. **FE Page gọi FE Service (`defenseCouncilApi`)**:
   - Luồng FE (qua hook `useReassignStudents`) lần lượt gọi `defenseCouncilApi.removeStudentAssignment(sourceCouncilPublicId, assignmentPublicId)` cho từng sinh viên cần chuyển, sau đó gọi `defenseCouncilApi.assignStudents(targetCouncilPublicId, { thesisTopicPublicIds })`.
3. **FE Service gửi HTTP Request đến BE Controller (`DefenseCouncilController`)**:
   - `defenseCouncilApi.removeStudentAssignment` gửi `HTTP DELETE /defense-council/{councilPublicId}/assignment/{assignmentPublicId}` tới `DefenseCouncilController.removeStudentAssignment(councilPublicId, assignmentPublicId)`.
4. **Controller gọi BE Service (`DefenseCouncilService` / `DefenseCouncilServiceImpl`)**:
   - `DefenseCouncilController.removeStudentAssignment` gọi `DefenseCouncilService.removeStudentAssignment(councilPublicId, assignmentPublicId)`, thực thi tại `DefenseCouncilServiceImpl.removeStudentAssignment(councilPublicId, assignmentPublicId)`.
5. **Service xử lý nghiệp vụ & Repository**:
   - Gọi `DefenseAssignmentRepository.findByPublicIdAndCouncilPublicId(assignmentPublicId, councilPublicId)` để tìm `DefenseAssignment`.
   - Kiểm tra `assignment.getDefenseStatus() == DefenseStatus.ASSIGNED_TO_COUNCIL`.
   - Kiểm tra điều kiện chặn gỡ bằng `ExaminerAssignmentRepository.existsByDefenseAssignmentId(assignment.getId())` và `DefenseAssignmentRepository.existsExaminerSheetByTopicId(assignment.getThesisTopic().getId())`.
   - Nếu hợp lệ, xóa phân công cũ qua `DefenseAssignmentRepository.delete(assignment)` (sau đó FE gọi tiếp luồng gán ở Bước 2 vào hội đồng đích).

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
        +getStudents(EligibleStudentParams params) Promise~SpringPage~EligibleStudent~~
        +assignStudents(string councilPublicId, AssignStudentsToCouncilRequest data) Promise~void~
        +removeStudentAssignment(string councilPublicId, string assignmentPublicId) Promise~void~
    }

    %% ===================== BE CONTROLLER =====================
    class DefenseCouncilController {
        <<controller>>
        +getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable) APIResponse~Page~EligibleStudentTopicResponse~~
        +assignStudents(UUID councilPublicId, AssignStudentsRequest request) APIResponse~DefenseCouncilResponse~
        +removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId) APIResponse~Void~
    }

    %% ===================== BE DTO =====================
    class EligibleStudentTopicResponse {
        <<dto>>
    }

    class AssignStudentsRequest {
        <<dto>>
    }

    class DefenseCouncilResponse {
        <<dto>>
    }

    %% ===================== BE SERVICE =====================
    class DefenseCouncilService {
        <<service>>
        +getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable) Page~EligibleStudentTopicResponse~
        +assignStudentsToCouncil(UUID councilPublicId, AssignStudentsRequest request) DefenseCouncilResponse
        +removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId) void
    }

    class DefenseCouncilServiceImpl {
        <<service>>
        +getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable) Page~EligibleStudentTopicResponse~
        +assignStudentsToCouncil(UUID councilPublicId, AssignStudentsRequest req) DefenseCouncilResponse
        +removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId) void
    }

    class SemesterService {
        <<service>>
        +resolveSemesterEntity(String semesterIdStr) Semester
    }

    class MajorService {
        <<service>>
        +getMajorEntityByIdOrCode(String idOrCode) Major
    }

    class ThesisTopicService {
        <<service>>
        +getEligibleTopicsForDefense(Long semesterId, Long majorId, boolean assigned, Pageable pageable) Page~ThesisTopic~
        +getTopicByPublicId(UUID publicId) Optional~ThesisTopic~
    }

    class AuthenticationService {
        <<service>>
        +getAccountInfo() Account
    }

    %% ===================== BE REPOSITORY =====================
    class DefenseCouncilRepository {
        <<repository>>
        +findByPublicId(UUID publicId) Optional~DefenseCouncil~
    }

    class DefenseAssignmentRepository {
        <<repository>>
        +findByThesisTopicId(Long thesisTopicId) Optional~DefenseAssignment~
        +existsByThesisTopicId(Long thesisTopicId) boolean
        +save(DefenseAssignment entity) DefenseAssignment
        +countByCouncilId(Long councilId) int
        +findByPublicIdAndCouncilPublicId(UUID assignmentPublicId, UUID councilPublicId) Optional~DefenseAssignment~
        +existsExaminerSheetByTopicId(Long topicId) boolean
        +delete(DefenseAssignment entity) void
    }

    class DefenseCouncilMemberRepository {
        <<repository>>
        +findAllByCouncilIdWithTeacherDetails(Long councilId) List~DefenseCouncilMember~
    }

    class ExaminerAssignmentRepository {
        <<repository>>
        +existsByDefenseAssignmentId(Long defenseAssignmentId) boolean
    }

    %% ===================== BE ENTITY =====================
    class DefenseCouncil {
        <<entity>>
    }

    class DefenseAssignment {
        <<entity>>
    }

    class DefenseCouncilMember {
        <<entity>>
    }

    class ExaminerAssignment {
        <<entity>>
    }

    %% ===== FE -> BE =====
    DefenseCouncilPage ..> defenseCouncilApi : calls
    defenseCouncilApi ..> DefenseCouncilController : HTTP GET / POST / DELETE

    %% ===== CONTROLLER -> SERVICE & DTO =====
    DefenseCouncilController --> DefenseCouncilService : calls
    DefenseCouncilController ..> EligibleStudentTopicResponse : returns
    DefenseCouncilController ..> AssignStudentsRequest : receives
    DefenseCouncilController ..> DefenseCouncilResponse : returns

    %% ===== SERVICE IMPLEMENTATION & DTO =====
    DefenseCouncilService <|.. DefenseCouncilServiceImpl
    DefenseCouncilServiceImpl ..> EligibleStudentTopicResponse : returns
    DefenseCouncilServiceImpl ..> AssignStudentsRequest : uses
    DefenseCouncilServiceImpl ..> DefenseCouncilResponse : returns

    %% ===== SERVICE -> LINKED SERVICES (X-FLOW) =====
    DefenseCouncilServiceImpl --> SemesterService : resolveSemesterEntity
    DefenseCouncilServiceImpl --> MajorService : getMajorEntityByIdOrCode
    DefenseCouncilServiceImpl --> ThesisTopicService : queries thesis topics
    DefenseCouncilServiceImpl --> AuthenticationService : getAccountInfo

    %% ===== SERVICE -> REPOSITORY =====
    DefenseCouncilServiceImpl --> DefenseCouncilRepository : findByPublicId
    DefenseCouncilServiceImpl --> DefenseAssignmentRepository : queries / saves / deletes
    DefenseCouncilServiceImpl --> DefenseCouncilMemberRepository : queries members
    DefenseCouncilServiceImpl --> ExaminerAssignmentRepository : existsByDefenseAssignmentId

    %% ===== REPOSITORY -> ENTITY =====
    DefenseCouncilRepository ..> DefenseCouncil : manages
    DefenseAssignmentRepository ..> DefenseAssignment : manages
    DefenseCouncilMemberRepository ..> DefenseCouncilMember : manages
    ExaminerAssignmentRepository ..> ExaminerAssignment : manages

    %% ===== DOMAIN ENTITY RELATIONSHIPS =====
    DefenseCouncil "1" *-- "0..*" DefenseCouncilMember : members
    DefenseCouncil "1" *-- "0..*" DefenseAssignment : assignments
    DefenseAssignment "1" *-- "0..2" ExaminerAssignment : examiners
    DefenseCouncilMember "1" <-- "0..*" ExaminerAssignment : councilMember
```

---

## Phần 4: Kiểm tra tính chính xác

- [x] **FE chỉ có 1 Page chính duy nhất và không viết hàm/thuộc tính**: Chỉ giữ `DefenseCouncilPage` (`<<boundary>>`, không có attributes/methods); đã lược bỏ component con (`AssignStudentsWorkspace`, `CouncilDetailDialog`), hook (`useEligibleStudents`, `useAssignStudentsToCouncil`, `useReassignStudents`, `useRemoveStudentAssignment`) và utility.
- [x] **FE Service đúng method được gọi**: Chỉ giữ `defenseCouncilApi` (`<<service>>`) với 3 method thực tế phục vụ tính năng là `getStudents`, `assignStudents` và `removeStudentAssignment`.
- [x] **Controller đúng endpoint của tính năng**: Chỉ giữ `DefenseCouncilController` với 3 endpoint thực tế `getEligibleStudents` (`GET /defense-council/student`), `assignStudents` (`POST /defense-council/{councilPublicId}/assignment`) và `removeStudentAssignment` (`DELETE /defense-council/{councilPublicId}/assignment/{assignmentPublicId}`).
- [x] **Service và ServiceImpl đúng public method, không có hàm private**: `DefenseCouncilService` và `DefenseCouncilServiceImpl` chỉ liệt kê `getEligibleStudents`, `assignStudentsToCouncil` và `removeStudentAssignment`; hàm `private` trong `DefenseCouncilServiceImpl` (`resolveMajor`) đã bị loại bỏ.
- [x] **Service liên kết chính xác theo code thực tế**: Chỉ liệt kê 4 Service liên kết được gọi trực tiếp trong 3 luồng (`SemesterService`, `MajorService`, `ThesisTopicService`, `AuthenticationService`) cùng đúng các method được gọi; đã loại bỏ `MajorScopeResolver` (bảo mật/phân quyền), `DefenseCouncilMapping` (mapper) và `UuidCreator` (thư viện ngoài).
- [x] **Repository chỉ liệt kê repo và method được dùng trực tiếp**: Chỉ giữ 4 Repository (`DefenseCouncilRepository`, `DefenseAssignmentRepository`, `DefenseCouncilMemberRepository`, `ExaminerAssignmentRepository`) với đúng các method được gọi trong `getEligibleStudents`, `assignStudentsToCouncil` và `removeStudentAssignment`.
- [x] **DTO chỉ giữ class xuất hiện trực tiếp trong chữ ký Controller/Service**: Chỉ giữ `EligibleStudentTopicResponse`, `AssignStudentsRequest` và `DefenseCouncilResponse`; không liệt kê DTO con (`MemberDetailDto`) hay wrapper `APIResponse`, không có attributes/methods.
- [x] **Entity chỉ vẽ thực thể được Repository trong sơ đồ quản lý trực tiếp**: Chỉ giữ 4 Entity tương ứng 4 Repository có mặt (`DefenseCouncil`, `DefenseAssignment`, `DefenseCouncilMember`, `ExaminerAssignment`) cùng đúng các quan hệ thực tế trong source code; không vẽ thêm `ThesisTopic`, `Semester`, `Major` hay `Account` do không có Repository tương ứng trong sơ đồ.
- [x] **Cú pháp Mermaid chuẩn**: Sử dụng `classDiagram`, không có `namespace`/`package`, không hiển thị attributes, dùng `~...~` cho generic và đầy đủ stereotype bắt buộc.
