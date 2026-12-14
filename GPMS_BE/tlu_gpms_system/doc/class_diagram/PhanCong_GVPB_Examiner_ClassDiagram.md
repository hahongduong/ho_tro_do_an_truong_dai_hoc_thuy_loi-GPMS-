# Class Diagram — Tính năng Phân công làm Giảng viên phản biện (Examiner)

Tài liệu này mô tả kiến trúc và luồng xử lý cốt lõi từ **Frontend (FE)** đến **Backend (BE)** cho tính năng **Chủ tịch / Thư ký Hội đồng xem bảng phân công và phân công 2 Giảng viên phản biện (GVPB) cho sinh viên**, dựa trên mã nguồn thực tế trong dự án.

---

## Phần 1: Danh sách class được xác định

### 1.1. Frontend (FE) — `Frontend/Lecturer`

| Layer | Class Name | Stereotype | Methods liên quan | Vai trò trong tính năng |
|:---|:---|:---|:---|:---|
| FE Page | `CouncilExaminerPage` | `<<boundary>>` | *(Không liệt kê hàm)* | Page chính chi tiết Hội đồng, nơi Chủ tịch/Thư ký xem bảng phân công và thực hiện phân công 2 GVPB cho sinh viên |
| FE Service | `examinerReviewService` | `<<service>>` | `getCouncilBoard(councilPublicId)`<br>`assignExaminers(defenseAssignmentPublicId, data)` | Gọi REST API `GET /defense-council/{councilPublicId}/examiner` và `PUT /defense-assignment/{defenseAssignmentPublicId}/examiner` |

---

### 1.2. Backend (BE) — `GPMS_BE/tlu_gpms_system`

| Layer | Class Name | Stereotype | Methods liên quan | Vai trò trong tính năng |
|:---|:---|:---|:---|:---|
| BE Controller | `ExaminerReviewController` | `<<controller>>` | `getCouncilExaminerBoard(councilPublicId)`<br>`assignExaminers(defenseAssignmentPublicId, request)` | Tiếp nhận HTTP request xem bảng phân công GVPB và phân công/thay đổi 2 GVPB cho sinh viên |
| BE Service (Interface) | `ExaminerReviewService` | `<<service>>` | `getCouncilExaminerBoard(councilPublicId)`<br>`assignExaminers(defenseAssignmentPublicId, request)` | Interface khai báo nghiệp vụ phân công GVPB |
| BE Service (Impl) | `ExaminerReviewServiceImpl` | `<<service>>` | `getCouncilExaminerBoard(councilPublicId)`<br>`assignExaminers(defenseAssignmentPublicId, req)` | Kiểm tra quyền Chủ tịch/Thư ký, trạng thái Hội đồng/đề tài, chặn trùng GVPB và trùng GVHD, xử lý thay thế GVPB, lưu phân công, cấp/thu hồi role và gửi thông báo |
| BE Service (Liên kết) | `EvaluationSheetManageService` | `<<service>>` | `findSheetsByTopicIds(topicIds, type)`<br>`findThesisScores(topicIds)`<br>`hasSubmittedSheet(topicId, evaluatorId, type)`<br>`deleteDraftSheet(topicId, evaluatorId, type)` | Đọc phiếu/điểm `EXAMINER` lên bảng phân công; kiểm tra GVPB cũ đã nộp phiếu chưa (`SUBMITTED`) và xóa phiếu nháp (`DRAFT`) khi đổi GVPB |
| BE Service (Liên kết) | `AccountRoleService` | `<<service>>` | `grantRole(accountId, role)`<br>`revokeRole(accountId, role)` | Cấp role `EXAMINER` cho GVPB mới được phân công và thu hồi khi GVPB bị thay không còn suất hoạt động |
| BE Service (Liên kết) | `NotificationService` | `<<service>>` | `pushNotification(message, recipient)` | Lưu thông báo vào DB và đẩy SSE tới GVPB mới và sinh viên |
| BE Repository | `DefenseCouncilRepository` | `<<repository>>` | `findWithDetailsByPublicId(publicId)` | Truy vấn thông tin chi tiết `DefenseCouncil` |
| BE Repository | `DefenseCouncilMemberRepository` | `<<repository>>` | `findByCouncilIdAndTeacherId(councilId, teacherId)`<br>`findAllByCouncilIdWithTeacherDetails(councilId)`<br>`findByPublicId(publicId)` | Kiểm tra vai trò Chủ tịch/Thư ký và truy vấn thành viên thuộc Hội đồng |
| BE Repository | `DefenseAssignmentRepository` | `<<repository>>` | `findAllByCouncilIdWithTopicDetails(councilId)`<br>`findByPublicId(publicId)` | Truy vấn danh sách sinh viên/đề tài trong Hội đồng và bản ghi gán sinh viên vào Hội đồng |
| BE Repository | `ExaminerAssignmentRepository` | `<<repository>>` | `findAllByDefenseAssignmentIdInWithTeacher(defenseAssignmentIds)`<br>`findAllByDefenseAssignmentIdWithTeacher(defenseAssignmentId)`<br>`existsActiveByTeacherId(teacherId, today)`<br>`save(entity)`<br>`deleteAll(entities)`<br>`flush()` | Truy vấn, thêm mới, xóa suất phân công GVPB (`ExaminerAssignment`) và kiểm tra suất phản biện còn hiệu lực |
| DTO | `CouncilExaminerBoardResponse` | `<<dto>>` | — | DTO response được `ExaminerReviewController` và `ExaminerReviewService` trả về cho bảng phân công GVPB |
| DTO | `AssignExaminersRequest` | `<<dto>>` | — | DTO request được `ExaminerReviewController` và `ExaminerReviewService` tiếp nhận khi phân công 2 GVPB |
| Entity | `DefenseCouncil` | `<<entity>>` | — | Thực thể Hội đồng bảo vệ (quản lý bởi `DefenseCouncilRepository`) |
| Entity | `DefenseCouncilMember` | `<<entity>>` | — | Thực thể Thành viên thuộc Hội đồng (quản lý bởi `DefenseCouncilMemberRepository`) |
| Entity | `DefenseAssignment` | `<<entity>>` | — | Thực thể gán sinh viên / đề tài vào Hội đồng (quản lý bởi `DefenseAssignmentRepository`) |
| Entity | `ExaminerAssignment` | `<<entity>>` | — | Thực thể phân công 1 suất Giảng viên phản biện (quản lý bởi `ExaminerAssignmentRepository`) |

---

## Phần 2: Giải thích luồng xử lý

### Bước 1: Mở trang chi tiết Hội đồng và tải bảng phân công GVPB
1. **Người dùng thao tác tại Page**: Chủ tịch hoặc Thư ký Hội đồng mở trang chính `CouncilExaminerPage` (`/lecturer/defense/councils/:councilPublicId`) và chọn tab Phân công.
2. **Page gọi FE Service**: `CouncilExaminerPage` gọi `examinerReviewService.getCouncilBoard(councilPublicId)` (thông qua hook `useCouncilBoard`).
3. **FE Service gửi request đến Controller**: `examinerReviewService.getCouncilBoard` gửi `GET /defense-council/{councilPublicId}/examiner` đến `ExaminerReviewController.getCouncilExaminerBoard(councilPublicId)`.
4. **Controller gọi Service**: `ExaminerReviewController.getCouncilExaminerBoard` gọi `ExaminerReviewService.getCouncilExaminerBoard(councilPublicId)` (`ExaminerReviewServiceImpl`).
5. **Service xử lý & truy cập Repository**:
   - Truy vấn `DefenseCouncil` qua `DefenseCouncilRepository.findWithDetailsByPublicId(councilPublicId)`.
   - Kiểm tra vai trò thành viên qua `DefenseCouncilMemberRepository.findByCouncilIdAndTeacherId(...)` và lấy danh sách `DefenseCouncilMember` qua `findAllByCouncilIdWithTeacherDetails(...)`.
   - Lấy danh sách `DefenseAssignment` trong Hội đồng qua `DefenseAssignmentRepository.findAllByCouncilIdWithTopicDetails(...)`.
   - Lấy các suất `ExaminerAssignment` hiện có qua `ExaminerAssignmentRepository.findAllByDefenseAssignmentIdInWithTeacher(...)`.
   - Gọi `EvaluationSheetManageService.findSheetsByTopicIds(...)` và `findThesisScores(...)` để đính kèm trạng thái phiếu chấm và điểm phản biện.
   - Trả về DTO `CouncilExaminerBoardResponse`.

### Bước 2: Phân công / thay đổi 2 Giảng viên phản biện
1. **Người dùng thao tác tại Page**: Tại tab Phân công của `CouncilExaminerPage`, Chủ tịch/Thư ký chọn 2 GVPB cho sinh viên và xác nhận lưu phân công.
2. **Page gọi FE Service**: `CouncilExaminerPage` (qua panel phân công bên trong) gọi `examinerReviewService.assignExaminers(defenseAssignmentPublicId, data)` với DTO `AssignExaminersRequest`.
3. **FE Service gửi request đến Controller**: `examinerReviewService.assignExaminers` gửi `PUT /defense-assignment/{defenseAssignmentPublicId}/examiner` đến `ExaminerReviewController.assignExaminers(defenseAssignmentPublicId, request)`.
4. **Controller gọi Service**: `ExaminerReviewController.assignExaminers` gọi `ExaminerReviewService.assignExaminers(defenseAssignmentPublicId, request)`.
5. **Service xử lý nghiệp vụ, gọi Service liên kết & Repository**:
   - Tìm `DefenseAssignment` qua `DefenseAssignmentRepository.findByPublicId(defenseAssignmentPublicId)`.
   - Kiểm tra quyền Chủ tịch/Thư ký (`DefenseCouncilMemberRepository.findByCouncilIdAndTeacherId(...)`), trạng thái `DefenseCouncil` (`PUBLISHED`), trạng thái `DefenseAssignment` và điều kiện hợp lệ của 2 thành viên được chọn (`DefenseCouncilMemberRepository.findByPublicId(...)`, khác nhau, không trùng GVHD).
   - Lấy danh sách `ExaminerAssignment` hiện có qua `ExaminerAssignmentRepository.findAllByDefenseAssignmentIdWithTeacher(...)`:
     - Với GVPB bị thay: kiểm tra `EvaluationSheetManageService.hasSubmittedSheet(...)` để chặn thay thế nếu đã nộp phiếu; gọi `EvaluationSheetManageService.deleteDraftSheet(...)` xóa phiếu nháp; xóa bản ghi cũ qua `ExaminerAssignmentRepository.deleteAll(...)` và `flush()`; kiểm tra `ExaminerAssignmentRepository.existsActiveByTeacherId(...)` và gọi `AccountRoleService.revokeRole(..., Role.EXAMINER)` nếu không còn suất hoạt động.
     - Với GVPB mới: tạo và lưu `ExaminerAssignment` qua `ExaminerAssignmentRepository.save(...)`.
     - Cấp role `EXAMINER` cho 2 GVPB qua `AccountRoleService.grantRole(..., Role.EXAMINER)`.
   - Gọi `NotificationService.pushNotification(...)` gửi thông báo cho GVPB mới và sinh viên.

---

## Phần 3: Vẽ Class Diagram (Mermaid)

```mermaid
classDiagram
    direction TB

    %% ===================== FRONTEND (FE) =====================
    class CouncilExaminerPage {
        <<boundary>>
    }

    class examinerReviewService {
        <<service>>
        +getCouncilBoard(String councilPublicId) Promise~CouncilExaminerBoard~
        +assignExaminers(String defenseAssignmentPublicId, AssignExaminersRequest data) Promise~void~
    }

    %% ===================== BE CONTROLLER =====================
    class ExaminerReviewController {
        <<controller>>
        +getCouncilExaminerBoard(UUID councilPublicId) APIResponse~CouncilExaminerBoardResponse~
        +assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request) APIResponse~Void~
    }

    %% ===================== BE DTO =====================
    class AssignExaminersRequest {
        <<dto>>
    }
    class CouncilExaminerBoardResponse {
        <<dto>>
    }

    %% ===================== BE SERVICE =====================
    class ExaminerReviewService {
        <<service>>
        +getCouncilExaminerBoard(UUID councilPublicId) CouncilExaminerBoardResponse
        +assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request) void
    }

    class ExaminerReviewServiceImpl {
        <<service>>
        +getCouncilExaminerBoard(UUID councilPublicId) CouncilExaminerBoardResponse
        +assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest req) void
    }

    class EvaluationSheetManageService {
        <<service>>
        +findSheetsByTopicIds(Collection~Long~ topicIds, EvaluationType type) List~EvaluationSheet~
        +findThesisScores(Collection~Long~ topicIds) List~ThesisScore~
        +hasSubmittedSheet(Long topicId, Long evaluatorId, EvaluationType type) boolean
        +deleteDraftSheet(Long topicId, Long evaluatorId, EvaluationType type) void
    }

    class AccountRoleService {
        <<service>>
        +grantRole(Long accountId, Role role) void
        +revokeRole(Long accountId, Role role) void
    }

    class NotificationService {
        <<service>>
        +pushNotification(String message, Account recipient) void
    }

    %% ===================== BE REPOSITORY =====================
    class DefenseCouncilRepository {
        <<repository>>
        +findWithDetailsByPublicId(UUID publicId) Optional~DefenseCouncil~
    }

    class DefenseCouncilMemberRepository {
        <<repository>>
        +findByCouncilIdAndTeacherId(Long councilId, Long teacherId) Optional~DefenseCouncilMember~
        +findAllByCouncilIdWithTeacherDetails(Long councilId) List~DefenseCouncilMember~
        +findByPublicId(UUID publicId) Optional~DefenseCouncilMember~
    }

    class DefenseAssignmentRepository {
        <<repository>>
        +findAllByCouncilIdWithTopicDetails(Long councilId) List~DefenseAssignment~
        +findByPublicId(UUID publicId) Optional~DefenseAssignment~
    }

    class ExaminerAssignmentRepository {
        <<repository>>
        +findAllByDefenseAssignmentIdInWithTeacher(Collection~Long~ defenseAssignmentIds) List~ExaminerAssignment~
        +findAllByDefenseAssignmentIdWithTeacher(Long defenseAssignmentId) List~ExaminerAssignment~
        +existsActiveByTeacherId(Long teacherId, LocalDate today) boolean
        +save(ExaminerAssignment entity) ExaminerAssignment
        +deleteAll(Iterable~ExaminerAssignment~ entities) void
        +flush() void
    }

    %% ===================== BE ENTITY =====================
    class DefenseCouncil {
        <<entity>>
    }
    class DefenseCouncilMember {
        <<entity>>
    }
    class DefenseAssignment {
        <<entity>>
    }
    class ExaminerAssignment {
        <<entity>>
    }

    %% ===== FE -> BE =====
    CouncilExaminerPage ..> examinerReviewService : calls
    examinerReviewService ..> ExaminerReviewController : HTTP GET / PUT

    %% ===== CONTROLLER -> SERVICE & DTO =====
    ExaminerReviewController --> ExaminerReviewService : calls
    ExaminerReviewController ..> CouncilExaminerBoardResponse : returns
    ExaminerReviewController ..> AssignExaminersRequest : receives

    %% ===== SERVICE IMPLEMENTATION & DTO =====
    ExaminerReviewService <|.. ExaminerReviewServiceImpl
    ExaminerReviewServiceImpl ..> CouncilExaminerBoardResponse : returns
    ExaminerReviewServiceImpl ..> AssignExaminersRequest : uses

    %% ===== SERVICE -> EXTERNAL SERVICES (X-FLOW) =====
    ExaminerReviewServiceImpl --> EvaluationSheetManageService : sheet & score check
    ExaminerReviewServiceImpl --> AccountRoleService : grantRole / revokeRole
    ExaminerReviewServiceImpl --> NotificationService : pushNotification

    %% ===== SERVICE -> REPOSITORY =====
    ExaminerReviewServiceImpl --> DefenseCouncilRepository : queries
    ExaminerReviewServiceImpl --> DefenseCouncilMemberRepository : queries
    ExaminerReviewServiceImpl --> DefenseAssignmentRepository : queries
    ExaminerReviewServiceImpl --> ExaminerAssignmentRepository : queries / saves / deletes

    %% ===== REPOSITORY -> ENTITY =====
    DefenseCouncilRepository ..> DefenseCouncil : manages
    DefenseCouncilMemberRepository ..> DefenseCouncilMember : manages
    DefenseAssignmentRepository ..> DefenseAssignment : manages
    ExaminerAssignmentRepository ..> ExaminerAssignment : manages

    %% ===== DOMAIN ENTITY RELATIONSHIPS =====
    DefenseCouncil "1" *-- "0..*" DefenseCouncilMember : members
    DefenseCouncil "1" *-- "0..*" DefenseAssignment : assignments
    DefenseAssignment "1" *-- "0..2" ExaminerAssignment : examiners
    DefenseCouncilMember "1" <-- "0..*" ExaminerAssignment : councilMember
```

---

## Phần 4: Kiểm tra tính chính xác

- [x] **FE chỉ có 1 page chính duy nhất và không viết hàm**: Chỉ giữ `CouncilExaminerPage` (`<<boundary>>`, không liệt kê hàm) nối tới `examinerReviewService` (`<<service>>`).
- [x] **Controller đúng API gán GVPB**: Chỉ giữ `getCouncilExaminerBoard` (`GET /defense-council/{councilPublicId}/examiner`) và `assignExaminers` (`PUT /defense-assignment/{defenseAssignmentPublicId}/examiner`).
- [x] **Impl không viết hàm private**: `ExaminerReviewServiceImpl` chỉ liệt kê `getCouncilExaminerBoard` và `assignExaminers`.
- [x] **Chỉ giữ DTO được Controller và Service trực tiếp gọi**: Chỉ giữ `CouncilExaminerBoardResponse` và `AssignExaminersRequest`.
- [x] **Chỉ vẽ Entity được Repository quản lý trực tiếp**: Chỉ giữ 4 entity tương ứng 4 repository là `DefenseCouncil`, `DefenseCouncilMember`, `DefenseAssignment`, `ExaminerAssignment`.
- [x] **Không có attributes, giữ nguyên tên class/method theo source code**: Toàn bộ class không có attributes và tên lớp/phương thức khớp 100% mã nguồn.
