# Thiết kế Sơ đồ lớp (Class Diagram) — Tính năng Chủ tịch / Thư ký phân công Giảng viên phản biện (Examiner)

> **Phạm vi:** Sơ đồ được tinh gọn theo chuẩn báo cáo đồ án (**Controller – Service – Repository – Entity**), chỉ giữ lại các lớp cốt lõi trực tiếp thực hiện nghiệp vụ **Chủ tịch hoặc Thư ký Hội đồng xem bảng phân công và phân công / thay đổi 2 Giảng viên phản biện (GVPB) cho sinh viên**. Các hộp DTO, lớp tiện ích, mapper phụ và hộp Enum rời rạc đã được lược bỏ (tên DTO vẫn thể hiện đầy đủ trong chữ ký hàm của Controller và Service).
>
> **2 API trọng tâm của tính năng:**
> - `GET /defense-council/{councilPublicId}/examiner` — Xem bảng phân công GVPB của Hội đồng.
> - `PUT /defense-assignment/{defenseAssignmentPublicId}/examiner` — Phân công hoặc thay đổi 2 GVPB cho sinh viên.

---

## 1. Danh sách các lớp cốt lõi trong sơ đồ (15 lớp)

| Nhóm | Tên Class / Interface | Vai trò chính |
|:---|:---|:---|
| **Controller & Service** | `ExaminerReviewController` | Tiếp nhận request xem bảng phân công và lưu phân công 2 GVPB |
| | `ExaminerReviewService` | Interface khai báo nghiệp vụ phân công GVPB |
| | `ExaminerReviewServiceImpl` | Kiểm tra quyền Chủ tịch/Thư ký, kiểm tra BR-06 (khác GVHD), xử lý thay thế GVPB, cấp/thu hồi role và gửi thông báo |
| **Service liên kết** | `EvaluationSheetManageService` | Kiểm tra GVPB cũ đã nộp phiếu chấm chưa (`hasSubmittedSheet`) và xóa phiếu nháp (`deleteDraftSheet`) khi đổi GVPB |
| | `AccountRoleService` | Cấp (`grantRole`) hoặc thu hồi (`revokeRole`) role `EXAMINER` khi phân công / thay thế GVPB |
| | `NotificationService` | Gửi thông báo realtime (SSE) cho GVPB mới và sinh viên |
| **Repository** | `DefenseAssignmentRepository` | Truy vấn sinh viên được phân công trong Hội đồng |
| | `DefenseCouncilMemberRepository` | Kiểm tra vai trò Chủ tịch/Thư ký và thành viên thuộc Hội đồng |
| | `ExaminerAssignmentRepository` | Lưu / xóa 2 suất GVPB của sinh viên |
| **Entity nghiệp vụ** | `DefenseCouncil` | Hội đồng bảo vệ |
| | `DefenseCouncilMember` | Thành viên thuộc Hội đồng (Chủ tịch, Thư ký, Ủy viên) |
| | `DefenseAssignment` | Bản ghi gán 1 đề tài sinh viên vào Hội đồng |
| | `ExaminerAssignment` | Bản ghi phân công 1 suất GVPB (suất 1 hoặc 2) cho sinh viên |
| | `ThesisTopic` | Đề tài đồ án (dùng kiểm tra `STAGE_4_REPORT_APPROVED` và đối chiếu GVHD chính/phụ) |
| | `Teacher` | Hồ sơ giảng viên (đóng vai trò Thành viên HĐ, GVPB, hoặc GVHD của đề tài) |

---

## 2. Sơ đồ Class Diagram (Controller — Service — Repository — Entity)

```mermaid
classDiagram
    direction TB

    %% ===================== 1. CONTROLLER & SERVICE =====================
    class ExaminerReviewController {
        <<controller>>
        +getCouncilExaminerBoard(UUID councilPublicId) APIResponse~CouncilExaminerBoardResponse~
        +assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request) APIResponse~Void~
    }

    class ExaminerReviewService {
        <<interface>>
        +getCouncilExaminerBoard(UUID councilPublicId) CouncilExaminerBoardResponse
        +assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest request) void
    }

    class ExaminerReviewServiceImpl {
        <<service>>
        +getCouncilExaminerBoard(UUID councilPublicId) CouncilExaminerBoardResponse
        +assignExaminers(UUID defenseAssignmentPublicId, AssignExaminersRequest req) void
    }

    %% ===================== 2. EXTERNAL SERVICES CỐT LÕI =====================
    class EvaluationSheetManageService {
        <<interface>>
        +hasSubmittedSheet(Long topicId, Long evaluatorId, EvaluationType type) boolean
        +deleteDraftSheet(Long topicId, Long evaluatorId, EvaluationType type) void
    }

    class AccountRoleService {
        <<interface>>
        +grantRole(Long accountId, Role role) void
        +revokeRole(Long accountId, Role role) void
    }

    class NotificationService {
        <<interface>>
        +pushNotification(String message, Account recipient) void
    }

    %% ===================== 3. REPOSITORY =====================
    class DefenseAssignmentRepository {
        <<repository>>
        +findByPublicId(UUID publicId) Optional~DefenseAssignment~
        +findAllByCouncilIdWithTopicDetails(Long councilId) List~DefenseAssignment~
    }

    class DefenseCouncilMemberRepository {
        <<repository>>
        +findByPublicId(UUID publicId) Optional~DefenseCouncilMember~
        +findByCouncilIdAndTeacherId(Long councilId, Long teacherId) Optional~DefenseCouncilMember~
        +findAllByCouncilIdWithTeacherDetails(Long councilId) List~DefenseCouncilMember~
    }

    class ExaminerAssignmentRepository {
        <<repository>>
        +findAllByDefenseAssignmentIdWithTeacher(Long defenseAssignmentId) List~ExaminerAssignment~
        +existsActiveByTeacherId(Long teacherId, LocalDate today) boolean
        +save(ExaminerAssignment entity) ExaminerAssignment
        +deleteAll(Iterable~ExaminerAssignment~ entities) void
    }

    %% ===================== 4. DOMAIN ENTITIES =====================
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

    class ThesisTopic {
        <<entity>>
    }

    class Teacher {
        <<entity>>
    }

    %% ===================== QUAN HỆ KIẾN TRÚC =====================
    ExaminerReviewController --> ExaminerReviewService : calls
    ExaminerReviewService <|.. ExaminerReviewServiceImpl : implements

    ExaminerReviewServiceImpl --> DefenseAssignmentRepository
    ExaminerReviewServiceImpl --> DefenseCouncilMemberRepository
    ExaminerReviewServiceImpl --> ExaminerAssignmentRepository

    ExaminerReviewServiceImpl --> EvaluationSheetManageService
    ExaminerReviewServiceImpl --> AccountRoleService
    ExaminerReviewServiceImpl --> NotificationService

    DefenseAssignmentRepository ..> DefenseAssignment : manages
    DefenseCouncilMemberRepository ..> DefenseCouncilMember : manages
    ExaminerAssignmentRepository ..> ExaminerAssignment : manages

    %% ===================== QUAN HỆ NGHIỆP VỤ GIỮA CÁC ENTITY =====================
    DefenseCouncil "1" *-- "1..5" DefenseCouncilMember : has members
    DefenseCouncil "1" *-- "0..*" DefenseAssignment : assigns students
    DefenseAssignment "1" *-- "0..2" ExaminerAssignment : has 2 examiners
    DefenseCouncilMember "1" <-- "0..*" ExaminerAssignment : councilMember
    DefenseAssignment "0..1" --> "1" ThesisTopic : thesisTopic

    DefenseCouncilMember "0..*" --> "1" Teacher : teacher
    ThesisTopic "0..*" --> "0..1" Teacher : lecturer / coLecturer (GVHD)
```

---

## 3. Tóm tắt các mối quan hệ cần thể hiện khi vẽ

| Quan hệ | Bản số / Ký hiệu | Giải thích ngắn gọn |
|:---|:---|:---|
| `ExaminerReviewController` $\rightarrow$ `ExaminerReviewService` $\triangleleft\cdots$ `ExaminerReviewServiceImpl` | Association & Realization | Controller gọi qua interface Service; lớp Impl xử lý toàn bộ nghiệp vụ |
| `ExaminerReviewServiceImpl` $\rightarrow$ 3 Repository & 3 External Services | Association (`-->`) | Inject dependency để truy vấn/lưu DB, kiểm tra phiếu chấm, cấp/thu hồi role `EXAMINER` và gửi thông báo |
| 3 Repository $\cdots\rightarrow$ 3 Entity (`DefenseAssignment`, `DefenseCouncilMember`, `ExaminerAssignment`) | Dependency (`..>`) | Mỗi Repository quản lý truy vấn và thao tác lưu trữ cho Entity tương ứng |
| `DefenseCouncil` $\bullet\!\!-\!\!-$ `DefenseCouncilMember` | `1` — `1..5` | Hội đồng đã công bố có 5 thành viên (1 Chủ tịch, 1 Thư ký, 3 Ủy viên) |
| `DefenseCouncil` $\bullet\!\!-\!\!-$ `DefenseAssignment` | `1` — `0..*` | Hội đồng quản lý danh sách sinh viên được gán vào bảo vệ |
| `DefenseAssignment` $\bullet\!\!-\!\!-$ `ExaminerAssignment` | `1` — `0..2` | Mỗi sinh viên trong Hội đồng được Chủ tịch/Thư ký gán đúng 2 suất GVPB (`order = 1, 2`) |
| `ExaminerAssignment` $\rightarrow$ `DefenseCouncilMember` | `0..*` — `1` | Mỗi suất GVPB phải trỏ tới 1 thành viên thuộc cùng Hội đồng |
| `DefenseAssignment` $\rightarrow$ `ThesisTopic` $\rightarrow$ `Teacher` | `0..1` — `1` — `0..1` | Đối chiếu với `DefenseCouncilMember -> Teacher` để đảm bảo GVPB **không trùng** GVHD chính và đồng GVHD (BR-06) |
