# Thiết kế Sơ đồ lớp (Class Diagram) — Trưởng bộ môn thành lập Hội đồng bảo vệ

> **Quy ước sơ đồ (chuẩn báo cáo đồ án):**
> - Áp dụng kiến trúc **Frontend UI – Controller – Service – Repository – Entity** (các UI gọi HTTP REST API xuống Backend thông qua `useDefenseCouncils` và `defenseCouncilApi`).
> - **Không viết thuộc tính** trong UI, Entity, Controller và Service.
> - **Không viết DTO** (lược bỏ hoàn toàn các lớp/kiểu `*Request`, `*Response`, `APIResponse`, cũng như mapper và enum rời).
> - **Chỉ giữ các hàm quan trọng** trực tiếp phục vụ từng bước nghiệp vụ thành lập Hội đồng của Trưởng bộ môn (`HEAD_OF_MAJOR`), tách thành **3 sơ đồ Class Diagram** độc lập.
>
> **Tài liệu tham chiếu:** [GD5_TLap_HoiDong_TBM.md](../sequence_diagram/GD5_TLap_HoiDong_TBM.md)

---

## 1. Class Diagram 1: Trưởng bộ môn tạo và cập nhật các Hội đồng

**Luồng UI → HTTP → Backend:**
- `CreateCouncilDialog` → `HTTP POST /defense-council/batch` → `DefenseCouncilController.batchCreate()`
- `CouncilTable` → `HTTP PATCH /defense-council/{councilPublicId}` → `DefenseCouncilController.updateCouncil(UUID councilPublicId)`

```mermaid
classDiagram
    direction TB

    %% ===================== 0. FRONTEND UI =====================
    class CreateCouncilDialog {
        <<ui>>
        +submit()
    }

    class CouncilTable {
        <<ui>>
        +handleSaveLocation()
    }

    %% ===================== 1. CONTROLLER & SERVICE =====================
    class DefenseCouncilController {
        <<controller>>
        +batchCreate()
        +updateCouncil(UUID councilPublicId)
    }

    class DefenseCouncilService {
        <<interface>>
        +batchCreateCouncils()
        +updateCouncil(UUID councilPublicId)
    }

    class DefenseCouncilServiceImpl {
        <<service>>
        +batchCreateCouncils()
        +updateCouncil(UUID councilPublicId)
    }

    %% ===================== 2. SERVICE / COMPONENT LIÊN KẾT =====================
    class SemesterService {
        <<interface>>
        +resolveSemesterEntity(String semesterId) Semester
    }

    class MajorService {
        <<interface>>
        +getMajorEntityByIdOrCode(String majorId) Major
    }

    class MajorScopeResolver {
        <<component>>
        +requireAllows(Major major) void
    }

    class DeadlineCheckService {
        <<interface>>
        +checkThanhLapHoiDong(Semester semester) void
    }

    class AuthenticationService {
        <<interface>>
        +getAccountInfo() Account
    }

    %% ===================== 3. REPOSITORY =====================
    class DefenseCouncilRepository {
        <<repository>>
        +findByPublicId(UUID publicId) Optional~DefenseCouncil~
        +countBySemesterIdAndMajorId(Long semesterId, Long majorId) int
        +existsBySemesterIdAndCode(Long semesterId, String code) boolean
        +save(DefenseCouncil entity) DefenseCouncil
    }

    %% ===================== 4. DOMAIN ENTITIES =====================
    class DefenseCouncil {
        <<entity>>
    }

    class Semester {
        <<entity>>
    }

    class Major {
        <<entity>>
    }

    class Account {
        <<entity>>
    }

    %% ===================== QUAN HỆ KIẾN TRÚC =====================
    CreateCouncilDialog ..> DefenseCouncilController : HTTP POST /defense-council/batch
    CouncilTable ..> DefenseCouncilController : HTTP PATCH /defense-council/{councilPublicId}

    DefenseCouncilController --> DefenseCouncilService : calls
    DefenseCouncilService <|.. DefenseCouncilServiceImpl : implements

    DefenseCouncilServiceImpl --> SemesterService
    DefenseCouncilServiceImpl --> MajorService
    DefenseCouncilServiceImpl --> MajorScopeResolver
    DefenseCouncilServiceImpl --> DeadlineCheckService
    DefenseCouncilServiceImpl --> AuthenticationService
    DefenseCouncilServiceImpl --> DefenseCouncilRepository

    DefenseCouncilRepository ..> DefenseCouncil : manages
    SemesterService ..> Semester : resolves
    MajorService ..> Major : resolves
    AuthenticationService ..> Account : gets creator

    %% ===================== QUAN HỆ NGHIỆP VỤ GIỮA CÁC ENTITY =====================
    Semester "1" <-- "0..*" DefenseCouncil : belongs to
    Major "1" <-- "0..*" DefenseCouncil : belongs to
    Account "1" <-- "0..*" DefenseCouncil : createdBy
```

---

## 2. Class Diagram 2: Trưởng bộ môn phân công giảng viên làm thành viên Hội đồng

**Luồng UI → HTTP → Backend:**
- `AssignTeachersWorkspace` → `HTTP GET /defense-council/teacher` → `DefenseCouncilController.getCandidateTeachers(...)`
- `AssignTeachersWorkspace` → `HTTP PUT /defense-council/{councilPublicId}/member` → `DefenseCouncilController.assignMembers(UUID councilPublicId)`

```mermaid
classDiagram
    direction TB

    %% ===================== 0. FRONTEND UI =====================
    class AssignTeachersWorkspace {
        <<ui>>
        +handleConfirmAssign()
        +saveSlots()
    }

    %% ===================== 1. CONTROLLER & SERVICE =====================
    class DefenseCouncilController {
        <<controller>>
        +getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword)
        +assignMembers(UUID councilPublicId)
    }

    class DefenseCouncilService {
        <<interface>>
        +getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword)
        +assignCouncilMembers(UUID councilPublicId)
    }

    class DefenseCouncilServiceImpl {
        <<service>>
        +getCandidateTeachers(String semesterId, String majorId, String scope, boolean assignedOnly, String keyword)
        +assignCouncilMembers(UUID councilPublicId)
    }

    %% ===================== 2. SERVICE / COMPONENT LIÊN KẾT =====================
    class SemesterService {
        <<interface>>
        +resolveSemesterEntity(String semesterId) Semester
    }

    class MajorService {
        <<interface>>
        +getMajorEntityByIdOrCode(String majorId) Major
    }

    class MajorScopeResolver {
        <<component>>
        +requireAllows(Major major) void
    }

    class DeadlineCheckService {
        <<interface>>
        +checkThanhLapHoiDong(Semester semester) void
    }

    class AccountQueryService {
        <<interface>>
        +findAllTeachersWithDetails() List~Teacher~
        +findTeacherById(Long teacherId) Optional~Teacher~
    }

    class AccountRoleService {
        <<interface>>
        +activateAccount(Long accountId) void
    }

    %% ===================== 3. REPOSITORY =====================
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
        +save(DefenseCouncilMember entity) DefenseCouncilMember
        +deleteAll(Iterable~DefenseCouncilMember~ entities) void
    }

    class ExaminerAssignmentRepository {
        <<repository>>
        +existsByCouncilMemberId(Long councilMemberId) boolean
    }

    %% ===================== 4. DOMAIN ENTITIES =====================
    class DefenseCouncil {
        <<entity>>
    }

    class DefenseCouncilMember {
        <<entity>>
    }

    class Teacher {
        <<entity>>
    }

    class Account {
        <<entity>>
    }

    %% ===================== QUAN HỆ KIẾN TRÚC =====================
    AssignTeachersWorkspace ..> DefenseCouncilController : HTTP GET /defense-council/teacher
    AssignTeachersWorkspace ..> DefenseCouncilController : HTTP PUT /defense-council/{councilPublicId}/member

    DefenseCouncilController --> DefenseCouncilService : calls
    DefenseCouncilService <|.. DefenseCouncilServiceImpl : implements

    DefenseCouncilServiceImpl --> SemesterService
    DefenseCouncilServiceImpl --> MajorService
    DefenseCouncilServiceImpl --> MajorScopeResolver
    DefenseCouncilServiceImpl --> DeadlineCheckService
    DefenseCouncilServiceImpl --> AccountQueryService
    DefenseCouncilServiceImpl --> AccountRoleService
    DefenseCouncilServiceImpl --> DefenseCouncilRepository
    DefenseCouncilServiceImpl --> DefenseCouncilMemberRepository
    DefenseCouncilServiceImpl --> ExaminerAssignmentRepository

    DefenseCouncilRepository ..> DefenseCouncil : manages
    DefenseCouncilMemberRepository ..> DefenseCouncilMember : manages
    AccountQueryService ..> Teacher : queries
    AccountRoleService ..> Account : activates

    %% ===================== QUAN HỆ NGHIỆP VỤ GIỮA CÁC ENTITY =====================
    DefenseCouncil "1" *-- "0..5" DefenseCouncilMember : has members
    DefenseCouncilMember "0..*" --> "1" Teacher : teacher
    Teacher "1" --> "1" Account : account
```

---

## 3. Class Diagram 3: Trưởng bộ môn gán sinh viên vào Hội đồng

**Luồng UI → HTTP → Backend:**
- `AssignStudentsWorkspace` → `HTTP GET /defense-council/student` → `DefenseCouncilController.getEligibleStudents(...)`
- `AssignStudentsWorkspace` → `HTTP POST /defense-council/{councilPublicId}/assignment` → `DefenseCouncilController.assignStudents(UUID councilPublicId)`
- `AssignStudentsWorkspace` → `HTTP DELETE /defense-council/{councilPublicId}/assignment/{assignmentPublicId}` (khi đổi Hội đồng) → `DefenseCouncilController.removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId)`

```mermaid
classDiagram
    direction TB

    %% ===================== 0. FRONTEND UI =====================
    class AssignStudentsWorkspace {
        <<ui>>
        +handleAssign()
        +handleReassign()
    }

    %% ===================== 1. CONTROLLER & SERVICE =====================
    class DefenseCouncilController {
        <<controller>>
        +getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable)
        +assignStudents(UUID councilPublicId)
        +removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId)
    }

    class DefenseCouncilService {
        <<interface>>
        +getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable)
        +assignStudentsToCouncil(UUID councilPublicId)
        +removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId)
    }

    class DefenseCouncilServiceImpl {
        <<service>>
        +getEligibleStudents(String semesterId, String majorId, boolean assigned, Pageable pageable)
        +assignStudentsToCouncil(UUID councilPublicId)
        +removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId)
    }

    %% ===================== 2. SERVICE / COMPONENT LIÊN KẾT =====================
    class SemesterService {
        <<interface>>
        +resolveSemesterEntity(String semesterId) Semester
    }

    class MajorService {
        <<interface>>
        +getMajorEntityByIdOrCode(String majorId) Major
    }

    class MajorScopeResolver {
        <<component>>
        +requireAllows(Major major) void
    }

    class AuthenticationService {
        <<interface>>
        +getAccountInfo() Account
    }

    class ThesisTopicService {
        <<interface>>
        +getEligibleTopicsForDefense(Long semesterId, Long majorId, boolean assigned, Pageable pageable) Page~ThesisTopic~
        +getTopicByPublicId(UUID publicId) Optional~ThesisTopic~
    }

    %% ===================== 3. REPOSITORY =====================
    class DefenseCouncilRepository {
        <<repository>>
        +findByPublicId(UUID publicId) Optional~DefenseCouncil~
    }

    class DefenseAssignmentRepository {
        <<repository>>
        +findByThesisTopicId(Long topicId) Optional~DefenseAssignment~
        +findByPublicIdAndCouncilPublicId(UUID assignmentPublicId, UUID councilPublicId) Optional~DefenseAssignment~
        +existsByThesisTopicId(Long thesisTopicId) boolean
        +existsExaminerSheetByTopicId(Long topicId) boolean
        +save(DefenseAssignment entity) DefenseAssignment
        +delete(DefenseAssignment entity) void
    }

    class ExaminerAssignmentRepository {
        <<repository>>
        +existsByDefenseAssignmentId(Long defenseAssignmentId) boolean
    }

    %% ===================== 4. DOMAIN ENTITIES =====================
    class DefenseCouncil {
        <<entity>>
    }

    class DefenseAssignment {
        <<entity>>
    }

    class ThesisTopic {
        <<entity>>
    }

    class Student {
        <<entity>>
    }

    %% ===================== QUAN HỆ KIẾN TRÚC =====================
    AssignStudentsWorkspace ..> DefenseCouncilController : HTTP GET /defense-council/student
    AssignStudentsWorkspace ..> DefenseCouncilController : HTTP POST /defense-council/{councilPublicId}/assignment
    AssignStudentsWorkspace ..> DefenseCouncilController : HTTP DELETE /defense-council/{councilPublicId}/assignment/{assignmentPublicId}

    DefenseCouncilController --> DefenseCouncilService : calls
    DefenseCouncilService <|.. DefenseCouncilServiceImpl : implements

    DefenseCouncilServiceImpl --> SemesterService
    DefenseCouncilServiceImpl --> MajorService
    DefenseCouncilServiceImpl --> MajorScopeResolver
    DefenseCouncilServiceImpl --> AuthenticationService
    DefenseCouncilServiceImpl --> ThesisTopicService
    DefenseCouncilServiceImpl --> DefenseCouncilRepository
    DefenseCouncilServiceImpl --> DefenseAssignmentRepository
    DefenseCouncilServiceImpl --> ExaminerAssignmentRepository

    DefenseCouncilRepository ..> DefenseCouncil : queries
    DefenseAssignmentRepository ..> DefenseAssignment : manages
    ThesisTopicService ..> ThesisTopic : queries

    %% ===================== QUAN HỆ NGHIỆP VỤ GIỮA CÁC ENTITY =====================
    DefenseCouncil "1" *-- "0..*" DefenseAssignment : assigns students
    DefenseAssignment "0..1" --> "1" ThesisTopic : thesisTopic
    ThesisTopic "0..*" --> "1" Student : student
```
