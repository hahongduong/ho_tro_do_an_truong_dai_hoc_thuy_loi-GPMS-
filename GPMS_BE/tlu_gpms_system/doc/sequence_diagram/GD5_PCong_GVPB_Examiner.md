# Thiết kế Sơ đồ tuần tự (Sequence Diagram) - Giai đoạn 5 (Bước 12): Phân công & Phản biện của Giảng viên phản biện (Examiner)

> **Tài liệu tham chiếu:**
> - Tài liệu luồng nghiệp vụ: [doc/work_flow/GD3_BVe_DoAn.md](../work_flow/GD3_BVe_DoAn.md) và [doc/work_flow/inter_3.md](../work_flow/inter_3.md)
> - Mã nguồn triển khai:
>   - Controller: [ExaminerReviewController.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/ExaminerReviewController.java)
>   - Service: [ExaminerReviewServiceImpl.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/ExaminerReviewServiceImpl.java)
>   - Repository: [ExaminerAssignmentRepository.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/repository/ExaminerAssignmentRepository.java)
>   - Entity: [ExaminerAssignment.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/entity/ExaminerAssignment.java)
>   - Scheduler: [AssignmentRoleSchedule.java](../../src/main/java/com/example/tlu_gpms_system/configuration/schedule/AssignmentRoleSchedule.java)

---

## 1. Danh sách đối tượng (Participants / Lifelines)

| Định danh trong sơ đồ | Loại đối tượng | Class / Interface trong Source Code | Mô tả chức năng |
|:---|:---|:---|:---|
| **ChairSec** | Actor | Chủ tịch / Thư ký Hội đồng (`CHAIRPERSON` / `SECRETARY`) | Thành viên có quyền phân công / thay đổi 2 GVPB trong đúng Hội đồng mình tham gia |
| **Examiner** | Actor | Giảng viên phản biện (GVPB) | Giảng viên được phân công vào 1 suất trong `examiner_assignment`: lập lịch, quyết định, chấm điểm, tải file nhận xét |
| **Cron** | Actor / Timer | `AssignmentRoleSchedule` | Job chạy lúc `00:10` hằng ngày và khi khởi động server để thu hồi role `EXAMINER` hết hạn |
| **ExaminerCtrl** | Boundary | `ExaminerReviewController` | REST API cho toàn bộ Bước 12 (`/defense-council/...`, `/defense-assignment/...`, `/examiner-assignment/...`) |
| **ExaminerSvc** | Control / Service | `ExaminerReviewServiceImpl` | Xử lý toàn bộ nghiệp vụ phân công GVPB, lập lịch, chấm điểm, xét đạt/không đạt và thu hồi role |
| **CouncilRepo** | Repository / DB | `DefenseCouncilRepository` | Truy vấn thông tin Hội đồng (`defense_council`) |
| **MemberRepo** | Repository / DB | `DefenseCouncilMemberRepository` | Kiểm tra tư cách & vai trò thành viên trong Hội đồng (`defense_council_member`) |
| **DefenseRepo** | Repository / DB | `DefenseAssignmentRepository` | Quản lý phân công sinh viên vào Hội đồng & `defense_status` (`defense_assignment`) |
| **ExaminerRepo** | Repository / DB | `ExaminerAssignmentRepository` | Lưu trữ 2 suất GVPB, lịch, quyết định, câu hỏi và file nhận xét (`examiner_assignment`) |
| **SheetSvc** | Service ngoài | `EvaluationSheetManageService` | Kiểm tra phiếu `SUBMITTED`, xóa phiếu `DRAFT`, lưu phiếu `EXAMINER`, cập nhật `thesis_score` |
| **RoleSvc** | Service ngoài | `AccountRoleService` | Cấp (`grantRole`) / thu hồi (`revokeRole`) role `EXAMINER` cho tài khoản giảng viên |
| **DeadlineSvc** | Service ngoài | `DeadlineCheckService` | Kiểm tra mốc `GVPB_NOP_BAN_MEM_NHAN_XET` và `TO_CHUC_HOI_DONG_BAO_VE` |
| **TopicSvc** | Service ngoài | `ThesisTopicService` | Cập nhật `currentStage` (`STAGE_4_REPORT_APPROVED` / `STAGE_5_REVIEW_PASSED`) trên `thesis_topic` |
| **SnapshotSvc** | Service ngoài | `DefenseScoreSnapshotService` | Tính lại bảng điểm bảo vệ khi GVPB sửa điểm trong buổi bảo vệ |
| **Cloudinary** | External Service | `CloudinaryFunction` | Upload và xóa file bản mềm nhận xét phản biện |
| **NotifySvc** | Service ngoài | `NotificationService` | Gửi thông báo realtime (SSE + DB) cho GVPB, sinh viên, Chủ tịch và Thư ký |

---

## 2. Sơ đồ 1: Thành viên Hội đồng xem bảng phân công GVPB (`GET /defense-council/{councilPublicId}/examiner`)

### 2.1. Mô tả luồng hoạt động
1. Trước khi mở bảng chi tiết, giảng viên gọi `GET /defense-council/my` để lấy danh sách Hội đồng mình tham gia (lọc bỏ Hội đồng `CANCELLED`, trả kèm vai trò `myRole`).
2. Giảng viên chọn 1 Hội đồng và gọi `GET /defense-council/{councilPublicId}/examiner`.
3. `ExaminerSvc` xác thực giảng viên hiện tại (`AuthenticationService` + `AccountQueryService`) và kiểm tra quyền thành viên trong đúng Hội đồng:
   - Không tìm thấy Hội đồng -> ném `COUNCIL_NOT_FOUND` (404).
   - Không phải thành viên của Hội đồng -> ném `NOT_COUNCIL_MEMBER` (403).
4. Tải đồng loạt dữ liệu tránh N+1: danh sách 5 thành viên Hội đồng, danh sách sinh viên trong Hội đồng (`DefenseAssignment`), các suất `ExaminerAssignment`, phiếu chấm `EXAMINER` và bảng điểm `ThesisScore`.
5. Với mỗi sinh viên, tự động xác định danh sách `ineligibleMemberPublicIds` (các thành viên Hội đồng trùng với GVHD chính hoặc đồng GVHD của đề tài theo **BR-06**) để FE vô hiệu hóa khi chọn GVPB.
6. Gán cờ quyền `canAssignExaminers`: chỉ `true` khi người xem là `CHAIRPERSON` hoặc `SECRETARY`, Hội đồng đang `PUBLISHED`, sinh viên ở `ASSIGNED_TO_COUNCIL`, đề tài ở `STAGE_4_REPORT_APPROVED` và chưa bị đình chỉ/hủy/hoàn thành.

### 2.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor ChairSec as "Chair / Secretary / Member"
    participant ExaminerCtrl as "ExaminerReviewController"
    participant ExaminerSvc as "ExaminerReviewServiceImpl"
    participant CouncilRepo as "DefenseCouncilRepository"
    participant MemberRepo as "DefenseCouncilMemberRepository"
    participant DefenseRepo as "DefenseAssignmentRepository"
    participant ExaminerRepo as "ExaminerAssignmentRepository"
    participant SheetSvc as "EvaluationSheetManageService"

    ChairSec->>ExaminerCtrl: GET /defense-council/{councilPublicId}/examiner
    activate ExaminerCtrl
    ExaminerCtrl->>ExaminerSvc: getCouncilExaminerBoard(councilPublicId)
    activate ExaminerSvc

    ExaminerSvc->>CouncilRepo: findWithDetailsByPublicId(councilPublicId)
    CouncilRepo-->>ExaminerSvc: Optional of DefenseCouncil
    opt Council not found
        ExaminerSvc-->>ExaminerCtrl: throw AppException(COUNCIL_NOT_FOUND)
        ExaminerCtrl-->>ChairSec: 404 Not Found
    end

    Note over ExaminerSvc: Xác định giảng viên đăng nhập & vai trò trong Hội đồng
    ExaminerSvc->>MemberRepo: findByCouncilIdAndTeacherId(councilId, teacherId)
    MemberRepo-->>ExaminerSvc: Optional of DefenseCouncilMember
    opt Not a member of this council
        ExaminerSvc-->>ExaminerCtrl: throw AppException(NOT_COUNCIL_MEMBER)
        ExaminerCtrl-->>ChairSec: 403 Forbidden
    end

    ExaminerSvc->>MemberRepo: findAllByCouncilIdWithTeacherDetails(councilId)
    MemberRepo-->>ExaminerSvc: List of DefenseCouncilMember (5 members)

    ExaminerSvc->>DefenseRepo: findAllByCouncilIdWithTopicDetails(councilId)
    DefenseRepo-->>ExaminerSvc: List of DefenseAssignment

    ExaminerSvc->>ExaminerRepo: findAllByDefenseAssignmentIdInWithTeacher(assignmentIds)
    ExaminerRepo-->>ExaminerSvc: List of ExaminerAssignment

    ExaminerSvc->>SheetSvc: findSheetsByTopicIds(topicIds, EXAMINER)
    SheetSvc-->>ExaminerSvc: List of EvaluationSheet

    ExaminerSvc->>SheetSvc: findThesisScores(topicIds)
    SheetSvc-->>ExaminerSvc: List of ThesisScore

    Note over ExaminerSvc: Tính ineligibleMemberPublicIds (loại GVHD chính & phụ theo BR-06) và cờ canAssignExaminers
    ExaminerSvc-->>ExaminerCtrl: CouncilExaminerBoardResponse
    deactivate ExaminerSvc
    ExaminerCtrl-->>ChairSec: 200 OK (Board members, students, examiner slots)
    deactivate ExaminerCtrl
```

---

## 3. Sơ đồ 2: Chủ tịch / Thư ký phân công hoặc thay đổi 2 GVPB — Pha 1 (`PUT /defense-assignment/{defenseAssignmentPublicId}/examiner`)

### 3.1. Mô tả luồng hoạt động
1. Chủ tịch hoặc Thư ký chọn 2 thành viên Hội đồng (`councilMemberPublicId1`, `councilMemberPublicId2`) cho 1 sinh viên (`defenseAssignmentPublicId`) và gửi `PUT /defense-assignment/{defenseAssignmentPublicId}/examiner`.
2. **Kiểm tra phân quyền & điều kiện tiên quyết:**
   - Tìm `DefenseAssignment` -> không thấy ném `DEFENSE_ASSIGNMENT_NOT_FOUND` (404).
   - Kiểm tra người gọi phải giữ vai trò `CHAIRPERSON` hoặc `SECRETARY` của **đúng Hội đồng** chứa sinh viên (`requireChairOrSecretary`) -> sai ném `COUNCIL_ROLE_FORBIDDEN` (403).
   - Hội đồng phải đang ở trạng thái `PUBLISHED` -> sai ném `COUNCIL_NOT_PUBLISHED` (409).
   - Sinh viên phải ở trạng thái `ASSIGNED_TO_COUNCIL` -> sai ném `EXAMINER_ASSIGNMENT_STATUS_INVALID` (409).
   - Đề tài phải ở `STAGE_4_REPORT_APPROVED` và đang hoạt động (không `DISQUALIFIED`/`CANCELLED`/`COMPLETED`) -> sai ném `TOPIC_NOT_ELIGIBLE_FOR_DEFENSE` (409).
3. **Kiểm tra hợp lệ 2 thành viên được chọn (BR-06):**
   - Cả 2 thành viên phải tồn tại (`COUNCIL_MEMBER_NOT_FOUND`) và cùng thuộc đúng Hội đồng đó (`EXAMINER_NOT_IN_COUNCIL`).
   - 2 GVPB phải là 2 giảng viên khác nhau (so theo `teacherId`) -> trùng ném `EXAMINER_DUPLICATE` (400).
   - Không ai trong 2 GVPB được là GVHD chính (`topic.lecturer`) hoặc đồng GVHD (`topic.coLecturer`) của sinh viên -> vi phạm ném `EXAMINER_IS_SUPERVISOR` (400).
4. **Xử lý trường hợp thay đổi GVPB cũ (`removed`):**
   - Lấy danh sách suất phân công cũ (`existing`). Xác định các GVPB bị thay (`removed`) và các GVPB giữ nguyên (`kept`).
   - Với từng GVPB bị thay: nếu đã đưa ra quyết định (`reviewDecision != PENDING`) hoặc đã nộp phiếu chấm `EXAMINER` (`hasSubmittedSheet == true`) -> **chặn thay thế** và ném `EXAMINER_CANNOT_BE_REPLACED` (409).
   - Nếu hợp lệ: xóa phiếu chấm nháp `DRAFT` (nếu có) qua `EvaluationSheetManageService.deleteDraftSheet(...)`, xóa bản ghi `ExaminerAssignment` cũ và gọi `flush()` (tránh xung đột unique constraint khi tạo suất mới cùng `examinerOrder`).
   - Kiểm tra từng GVPB vừa bị thay: nếu không còn bất kỳ suất phản biện nào ở học kỳ chưa kết thúc (`!existsActiveByTeacherId(teacherId, today)`) -> gọi `AccountRoleService.revokeRole(accountId, Role.EXAMINER)`.
5. **Lưu suất GVPB mới & cấp role `EXAMINER`:**
   - GVPB giữ nguyên được bảo toàn thứ tự (`examinerOrder`), lịch phản biện và quyết định hiện có.
   - Tạo mới `ExaminerAssignment` cho từng GVPB mới với `examinerOrder` trống (`1` hoặc `2`), `reviewDecision = PENDING`, `assignedBy = currentTeacher`, `assignedAt = now()`.
   - Cấp role `Role.EXAMINER` cho tài khoản của cả 2 GVPB qua `AccountRoleService.grantRole(...)` (bỏ qua nếu đã có).
6. **Gửi thông báo (BR-08):**
   - Nếu có ít nhất 1 GVPB mới (`newlyAssigned` không rỗng): đẩy thông báo SSE cho từng GVPB mới được phân công và đẩy thông báo tên 2 GVPB cho sinh viên.

### 3.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor ChairSec as "Chair / Secretary"
    participant ExaminerCtrl as "ExaminerReviewController"
    participant ExaminerSvc as "ExaminerReviewServiceImpl"
    participant DefenseRepo as "DefenseAssignmentRepository"
    participant MemberRepo as "DefenseCouncilMemberRepository"
    participant ExaminerRepo as "ExaminerAssignmentRepository"
    participant SheetSvc as "EvaluationSheetManageService"
    participant RoleSvc as "AccountRoleService"
    participant NotifySvc as "NotificationService"

    ChairSec->>ExaminerCtrl: PUT /defense-assignment/{id}/examiner (member1, member2)
    activate ExaminerCtrl
    ExaminerCtrl->>ExaminerSvc: assignExaminers(defenseAssignmentPublicId, req)
    activate ExaminerSvc

    Note over ExaminerSvc: 1. Tìm DefenseAssignment & kiểm tra quyền Chủ tịch / Thư ký
    ExaminerSvc->>DefenseRepo: findByPublicId(defenseAssignmentPublicId)
    DefenseRepo-->>ExaminerSvc: Optional of DefenseAssignment
    opt Assignment not found
        ExaminerSvc-->>ExaminerCtrl: throw AppException(DEFENSE_ASSIGNMENT_NOT_FOUND)
        ExaminerCtrl-->>ChairSec: 404 Not Found
    end

    ExaminerSvc->>MemberRepo: findByCouncilIdAndTeacherId(councilId, currentTeacherId)
    MemberRepo-->>ExaminerSvc: Optional of DefenseCouncilMember
    opt Not CHAIRPERSON or SECRETARY of this council
        ExaminerSvc-->>ExaminerCtrl: throw AppException(COUNCIL_ROLE_FORBIDDEN)
        ExaminerCtrl-->>ChairSec: 403 Forbidden
    end

    Note over ExaminerSvc: 2. Kiểm tra trạng thái Hội đồng, sinh viên và đề tài
    opt Council != PUBLISHED or status != ASSIGNED_TO_COUNCIL or stage != STAGE_4
        ExaminerSvc-->>ExaminerCtrl: throw AppException(409 Conflict)
        ExaminerCtrl-->>ChairSec: 409 Conflict
    end

    Note over ExaminerSvc: 3. Kiểm tra 2 GVPB thuộc Hội đồng, khác nhau & khác GVHD (BR-06)
    ExaminerSvc->>MemberRepo: findByPublicId(councilMemberPublicId1)
    MemberRepo-->>ExaminerSvc: member1
    ExaminerSvc->>MemberRepo: findByPublicId(councilMemberPublicId2)
    MemberRepo-->>ExaminerSvc: member2

    opt Member not in council / Duplicate teacher / Is main or co-supervisor
        ExaminerSvc-->>ExaminerCtrl: throw AppException(400 Bad Request)
        ExaminerCtrl-->>ChairSec: 400 Bad Request
    end

    Note over ExaminerSvc: 4. Kiểm tra và xử lý GVPB bị thay thế (nếu đổi GVPB)
    ExaminerSvc->>ExaminerRepo: findAllByDefenseAssignmentIdWithTeacher(assignmentId)
    ExaminerRepo-->>ExaminerSvc: existingAssignments

    opt Có GVPB bị thay (removed không rỗng)
        loop Từng GVPB bị thay trong removed
            ExaminerSvc->>SheetSvc: hasSubmittedSheet(topicId, teacherId, EXAMINER)
            SheetSvc-->>ExaminerSvc: boolean
            opt Đã quyết định != PENDING hoặc đã nộp phiếu EXAMINER
                ExaminerSvc-->>ExaminerCtrl: throw AppException(EXAMINER_CANNOT_BE_REPLACED)
                ExaminerCtrl-->>ChairSec: 409 Không thể thay GVPB
            end
        end

        loop Xóa phiếu nháp cũ (nếu có)
            ExaminerSvc->>SheetSvc: deleteDraftSheet(topicId, teacherId, EXAMINER)
        end

        ExaminerSvc->>ExaminerRepo: deleteAll(removed) & flush()

        loop Thu hồi role EXAMINER nếu không còn suất phản biện đang hoạt động
            ExaminerSvc->>ExaminerRepo: existsActiveByTeacherId(removedTeacherId, today)
            ExaminerRepo-->>ExaminerSvc: stillActive
            opt stillActive == false
                ExaminerSvc->>RoleSvc: revokeRole(removedAccountId, Role.EXAMINER)
            end
        end
    end

    Note over ExaminerSvc: 5. Tạo mới suất GVPB cho người mới & cấp role EXAMINER
    loop Từng GVPB mới trong newlyAssigned
        ExaminerSvc->>ExaminerRepo: save(ExaminerAssignment: order 1/2, PENDING)
        ExaminerRepo-->>ExaminerSvc: Saved ExaminerAssignment
    end

    loop Cả 2 GVPB được phân công (member1, member2)
        ExaminerSvc->>RoleSvc: grantRole(examinerAccountId, Role.EXAMINER)
    end

    Note over ExaminerSvc: 6. Gửi thông báo realtime nếu có GVPB mới
    opt newlyAssigned không rỗng
        loop Từng GVPB mới
            ExaminerSvc->>NotifySvc: pushNotification("Bạn được phân công phản biện đồ án...", examinerAccount)
        end
        ExaminerSvc->>NotifySvc: pushNotification("Đồ án của bạn đã được phân công GVPB...", studentAccount)
    end

    ExaminerSvc-->>ExaminerCtrl: void
    deactivate ExaminerSvc
    ExaminerCtrl-->>ChairSec: 200 OK ("Phân công Giảng viên phản biện thành công")
    deactivate ExaminerCtrl
```

---

## 4. Sơ đồ 3: GVPB tạo / sửa lịch phản biện độc lập — Pha 2 (`PUT /examiner-assignment/{examinerAssignmentPublicId}/schedule`)

### 4.1. Mô tả luồng hoạt động
1. GVPB gọi `GET /examiner-assignment/my` để xem danh sách sinh viên mình được phân công phản biện (kèm thông tin GVPB còn lại `coExaminer` và khung thời gian mở lịch / mở chấm `scheduleOpen`, `gradingOpen`).
2. GVPB chọn 1 suất phản biện và gửi `PUT /examiner-assignment/{examinerAssignmentPublicId}/schedule` gồm: `reviewDate`, `reviewStartTime`, `reviewEndTime`, `reviewLocation`, `reviewNote`.
3. `ExaminerSvc` kiểm tra:
   - Suất phản biện tồn tại (`EXAMINER_ASSIGNMENT_NOT_FOUND`) và thuộc đúng giảng viên đang đăng nhập (`NOT_ASSIGNED_EXAMINER`).
   - Trạng thái sinh viên còn cho phép sửa phản biện (`defenseStatus` thuộc `{ASSIGNED_TO_COUNCIL, FAILED_REVIEW, READY_FOR_DEFENSE}` và đề tài đang hoạt động) -> nếu đã `SCHEDULED` hoặc `COMPLETED` thì ném `EXAMINER_REVIEW_LOCKED` (409).
   - Thời điểm thao tác nằm trong mốc `GVPB_NOP_BAN_MEM_NHAN_XET` qua `DeadlineCheckService.checkGvpbNopNhanXet(semesterId)`.
   - `reviewStartTime < reviewEndTime` (`EXAMINER_REVIEW_TIME_INVALID`).
   - `reviewDate` nằm trong khoảng `[gvpbDeadline.startDate, gvpbDeadline.endDate]` (`EXAMINER_REVIEW_DATE_OUT_OF_RANGE`).
4. Cập nhật thông tin lịch **độc lập** chỉ trên suất `ExaminerAssignment` của chính GVPB đang thao tác (không ảnh hưởng lịch của GVPB thứ 2), ghi `scheduledAt = now()`.
5. Đẩy thông báo lịch phản biện chi tiết (suất 1/2, tên GVPB, ngày, giờ, địa điểm) cho sinh viên.

### 4.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor Examiner as "Examiner (GVPB)"
    participant ExaminerCtrl as "ExaminerReviewController"
    participant ExaminerSvc as "ExaminerReviewServiceImpl"
    participant ExaminerRepo as "ExaminerAssignmentRepository"
    participant DeadlineSvc as "DeadlineCheckService"
    participant NotifySvc as "NotificationService"

    Examiner->>ExaminerCtrl: PUT /examiner-assignment/{id}/schedule (date, start, end, location, note)
    activate ExaminerCtrl
    ExaminerCtrl->>ExaminerSvc: scheduleExaminerReview(examinerAssignmentPublicId, req)
    activate ExaminerSvc

    ExaminerSvc->>ExaminerRepo: findByPublicIdWithDetails(examinerAssignmentPublicId)
    ExaminerRepo-->>ExaminerSvc: Optional of ExaminerAssignment
    opt Not found or not assigned to current teacher
        ExaminerSvc-->>ExaminerCtrl: throw AppException(404 / 403)
        ExaminerCtrl-->>Examiner: 404 Not Found / 403 Forbidden
    end

    Note over ExaminerSvc: Kiểm tra chưa bị khóa (chưa SCHEDULED / COMPLETED)
    opt Review locked
        ExaminerSvc-->>ExaminerCtrl: throw AppException(EXAMINER_REVIEW_LOCKED)
        ExaminerCtrl-->>Examiner: 409 Conflict
    end

    ExaminerSvc->>DeadlineSvc: checkGvpbNopNhanXet(semesterId)
    ExaminerSvc->>DeadlineSvc: getGvpbNopNhanXetDeadline(semesterId)
    DeadlineSvc-->>ExaminerSvc: SemesterDeadline (fromDate, toDate)

    opt Start time >= End time OR reviewDate outside deadline range
        ExaminerSvc-->>ExaminerCtrl: throw AppException(EXAMINER_REVIEW_TIME_INVALID / DATE_OUT_OF_RANGE)
        ExaminerCtrl-->>Examiner: 400 Bad Request
    end

    Note over ExaminerSvc: Cập nhật lịch độc lập cho suất của GVPB hiện tại
    ExaminerSvc->>ExaminerRepo: save(ea: reviewDate, time, location, note, scheduledAt = now)
    ExaminerRepo-->>ExaminerSvc: Saved ExaminerAssignment

    ExaminerSvc->>NotifySvc: pushNotification("Lịch phản biện với GVPB...", studentAccount)

    ExaminerSvc-->>ExaminerCtrl: void
    deactivate ExaminerSvc
    ExaminerCtrl-->>Examiner: 200 OK ("Cập nhật lịch phản biện thành công")
    deactivate ExaminerCtrl
```

---

## 5. Sơ đồ 4: GVPB chấm điểm, ra quyết định, tải file nhận xét & Tự động xét kết quả phản biện — Pha 3

### 5.1. Mô tả luồng hoạt động
GVPB thực hiện 3 thao tác độc lập trong khung chấm phản biện `[GVPB_NOP_BAN_MEM_NHAN_XET.startDate, 00:00 ngày (TO_CHUC_HOI_DONG_BAO_VE.startDate - 2 ngày))`:

1. **Chấm điểm & lưu/nộp phiếu (`PUT /examiner-assignment/{id}/evaluation`):**
   - **Nhánh đặc biệt trong buổi bảo vệ (`isDefenseEditable == true`):** Khi sinh viên đã `SCHEDULED` và đang trong mốc `TO_CHUC_HOI_DONG_BAO_VE`, GVPB chỉ được nộp lại phiếu (`submit = true`) để điều chỉnh điểm lệch, không được đổi quyết định phản biện (`EXAMINER_DEFENSE_EDIT_INVALID`); sau khi lưu phiếu sẽ cập nhật `thesis_score` và gọi `DefenseScoreSnapshotService.recalculate(assignment)`.
   - **Nhánh chấm thường trong khung phản biện:**
     - Kiểm tra `requireReviewEditable` và `requireGradingOpen`.
     - Nếu `submit = true`: bắt buộc có `generalComment` (`EVALUATION_GENERAL_COMMENT_REQUIRED`) và đủ cả 2 câu hỏi `question1`, `question2` (`EXAMINER_QUESTIONS_REQUIRED`).
     - Lưu phiếu qua `EvaluationSheetManageService.saveSheet(...)` (lưu `DRAFT` nếu `submit = false`, tính tổng điểm và chuyển `SUBMITTED` nếu `submit = true`).
     - Cập nhật `question1`, `question2`, và `reviewDecision` (nếu gửi kèm `APPROVED`/`REJECTED`) trên `ExaminerAssignment`.
     - Kích hoạt tự động xét kết quả `evaluateExaminerResult(assignment)`.
2. **Quyết định độc lập (`PATCH /examiner-assignment/{id}/decision`):**
   - Cho phép GVPB chọn `APPROVED` hoặc `REJECTED` độc lập (kể cả trước khi chấm điểm), sau đó gọi `evaluateExaminerResult(assignment)`.
3. **Tải file bản mềm nhận xét tùy chọn (`POST /examiner-assignment/{id}/review-file`):**
   - Validate file không rỗng (`REVIEW_FILE_EMPTY`) và đúng đuôi `.pdf`, `.doc`, `.docx` (`REVIEW_FILE_INVALID_FORMAT`).
   - Upload lên Cloudinary (`gpms/examiner-review`), cập nhật URL + `publicId` + tên file bằng `saveAndFlush`. Nếu lưu DB lỗi -> xóa ngay file vừa upload để tránh rác; nếu lưu DB thành công -> xóa file cũ (nếu có).
4. **Quy tắc tự động xét kết quả phản biện (`evaluateExaminerResult`):**
   - Tính `examinerScore = round1((score1 + score2) / 2)` khi đã đủ 2 phiếu `EXAMINER` trạng thái `SUBMITTED` (chưa đủ 2 phiếu -> `null`).
   - **KHÔNG ĐẠT** (có ít nhất 1 GVPB `REJECTED`, hoặc đã đủ 2 phiếu mà `examinerScore < 5.5`):
     - `examinerPassed = false`, `defenseStatus = FAILED_REVIEW`, giữ `STAGE_4_REPORT_APPROVED` (cho phép đảo lại trong khung chấm, không tự `DISQUALIFIED`).
     - Thông báo cho sinh viên nếu trạng thái vừa đổi.
   - **ĐẠT** (cả 2 GVPB đều `APPROVED` và đã đủ 2 phiếu `SUBMITTED` với `examinerScore >= 5.5`):
     - `examinerPassed = true`, `defenseStatus = READY_FOR_DEFENSE`, nâng `thesisTopic.currentStage = STAGE_5_REVIEW_PASSED`.
     - Thông báo chúc mừng sinh viên và nhắc Chủ tịch/Thư ký xếp ca bảo vệ.
   - **Chưa đủ dữ liệu:** `examinerPassed = null`, giữ `ASSIGNED_TO_COUNCIL` và `STAGE_4_REPORT_APPROVED`.

### 5.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor Examiner as "Examiner (GVPB)"
    participant ExaminerCtrl as "ExaminerReviewController"
    participant ExaminerSvc as "ExaminerReviewServiceImpl"
    participant ExaminerRepo as "ExaminerAssignmentRepository"
    participant DeadlineSvc as "DeadlineCheckService"
    participant SheetSvc as "EvaluationSheetManageService"
    participant DefenseRepo as "DefenseAssignmentRepository"
    participant TopicSvc as "ThesisTopicService"
    participant MemberRepo as "DefenseCouncilMemberRepository"
    participant SnapshotSvc as "DefenseScoreSnapshotService"
    participant Cloudinary as "CloudinaryFunction"
    participant NotifySvc as "NotificationService"

    alt Chấm điểm / Nộp phiếu EXAMINER
        Examiner->>ExaminerCtrl: PUT /examiner-assignment/{id}/evaluation (scores, comment, q1, q2, decision, submit)
        activate ExaminerCtrl
        ExaminerCtrl->>ExaminerSvc: saveEvaluation(id, req)
        activate ExaminerSvc

        ExaminerSvc->>ExaminerRepo: findByPublicIdWithDetails(id)
        ExaminerRepo-->>ExaminerSvc: ExaminerAssignment

        ExaminerSvc->>DeadlineSvc: isToChucHoiDongBaoVeOpen(semesterId)
        DeadlineSvc-->>ExaminerSvc: defenseOpen

        alt Đang trong buổi bảo vệ (SCHEDULED & defenseOpen)
            Note over ExaminerSvc: Chỉ cho sửa điểm & submit=true, cấm đổi decision
            ExaminerSvc->>SheetSvc: saveSheet(topic, teacher, template, scores, comment, true)
            ExaminerSvc->>ExaminerRepo: findAllByDefenseAssignmentIdWithTeacher(assignmentId)
            ExaminerSvc->>SheetSvc: findSubmittedSheets(topicId, EXAMINER)
            ExaminerSvc->>SheetSvc: updateExaminerResult(topic, examinerScore, passed)
            ExaminerSvc->>SnapshotSvc: recalculate(assignment)
        else Trong khung chấm phản biện trước bảo vệ 2 ngày
            ExaminerSvc->>DeadlineSvc: getGvpbNopNhanXetDeadline & getToChucHoiDongBaoVeDeadline
            opt Ngoài khung chấm hoặc thiếu comment / 2 câu hỏi khi submit=true
                ExaminerSvc-->>ExaminerCtrl: throw AppException(400 / 409)
                ExaminerCtrl-->>Examiner: Error Response
            end

            ExaminerSvc->>SheetSvc: saveSheet(topic, teacher, template, scores, comment, submit)
            ExaminerSvc->>ExaminerRepo: save(ea: question1, question2, reviewDecision, decidedAt)

            Note over ExaminerSvc: Tự động xét kết quả phản biện (evaluateExaminerResult)
            ExaminerSvc->>ExaminerRepo: findAllByDefenseAssignmentIdWithTeacher(assignmentId)
            ExaminerSvc->>SheetSvc: findSubmittedSheets(topicId, EXAMINER)
            Note over ExaminerSvc: Tính TB 2 phiếu (PASS_SCORE = 5.5) và kiểm tra 2 decision
            ExaminerSvc->>SheetSvc: updateExaminerResult(topic, examinerScore, passed)
            ExaminerSvc->>DefenseRepo: save(assignment: READY_FOR_DEFENSE / FAILED_REVIEW / ASSIGNED_TO_COUNCIL)

            opt Đổi mốc giai đoạn đề tài (STAGE_4 <-> STAGE_5_REVIEW_PASSED)
                ExaminerSvc->>TopicSvc: save(topic)
            end

            alt Chuyển sang READY_FOR_DEFENSE (Đạt)
                ExaminerSvc->>NotifySvc: pushNotification("Chúc mừng! Bạn đã đạt phản biện...", studentAccount)
                ExaminerSvc->>MemberRepo: findAllByCouncilIdWithTeacherDetails(councilId)
                loop Chủ tịch & Thư ký Hội đồng
                    ExaminerSvc->>NotifySvc: pushNotification("Sinh viên đã đạt phản biện, cần xếp ca bảo vệ", chairOrSecAccount)
                end
            else Chuyển sang FAILED_REVIEW (Không đạt)
                ExaminerSvc->>NotifySvc: pushNotification("Đồ án của bạn hiện chưa đạt yêu cầu phản biện...", studentAccount)
            end
        end

        ExaminerSvc-->>ExaminerCtrl: void
        deactivate ExaminerSvc
        ExaminerCtrl-->>Examiner: 200 OK
        deactivate ExaminerCtrl

    else Cập nhật quyết định độc lập (Approve / Reject)
        Examiner->>ExaminerCtrl: PATCH /examiner-assignment/{id}/decision (decision)
        activate ExaminerCtrl
        ExaminerCtrl->>ExaminerSvc: decide(id, req)
        activate ExaminerSvc
        ExaminerSvc->>ExaminerRepo: save(ea: reviewDecision, decidedAt = now)
        Note over ExaminerSvc: Chạy lại evaluateExaminerResult(assignment) như nhánh trên
        ExaminerSvc-->>ExaminerCtrl: void
        deactivate ExaminerSvc
        ExaminerCtrl-->>Examiner: 200 OK ("Cập nhật quyết định phản biện thành công")
        deactivate ExaminerCtrl

    else Tải lên file bản mềm nhận xét phản biện (tùy chọn)
        Examiner->>ExaminerCtrl: POST /examiner-assignment/{id}/review-file (multipart file)
        activate ExaminerCtrl
        ExaminerCtrl->>ExaminerSvc: uploadReviewFile(id, file)
        activate ExaminerSvc
        Note over ExaminerSvc: Validate file (pdf/doc/docx), quyền GVPB & khung chấm
        ExaminerSvc->>Cloudinary: uploadFile(file, "gpms/examiner-review")
        Cloudinary-->>ExaminerSvc: CloudinaryUploadResult (url, publicId)
        ExaminerSvc->>ExaminerRepo: saveAndFlush(ea: reviewFileUrl, publicId, fileName)
        opt Lưu DB thất bại
            ExaminerSvc->>Cloudinary: deleteFile(newPublicId)
        end
        opt Đã có file nhận xét cũ trước đó
            ExaminerSvc->>Cloudinary: deleteFile(oldPublicId)
        end
        ExaminerSvc-->>ExaminerCtrl: void
        deactivate ExaminerSvc
        ExaminerCtrl-->>Examiner: 200 OK ("Tải lên file nhận xét phản biện thành công")
        deactivate ExaminerCtrl
    end
```

---

## 6. Sơ đồ 5: Hệ thống tự động thu hồi role `EXAMINER` khi học kỳ kết thúc (Cron Job)

### 6.1. Mô tả luồng hoạt động
1. `AssignmentRoleSchedule` kích hoạt tự động vào `00:10` mỗi ngày (sau job đồng bộ trạng thái học kỳ `SemesterSchedule` lúc `00:00`) và 1 lần khi ứng dụng khởi động (`ApplicationReadyEvent`).
2. Gọi `ExaminerReviewService.revokeExpiredExaminerRoles()` (không gắn `@PreAuthorize` vì chạy từ scheduler).
3. Truy vấn danh sách `accountId` đang giữ role `EXAMINER` nhưng **không còn bất kỳ suất phản biện nào** thuộc học kỳ chưa kết thúc (`semester.endDate == null || semester.endDate >= today`).
4. Với từng tài khoản tìm được, gọi `AccountRoleService.revokeRole(accountId, Role.EXAMINER)` và ghi log số lượng tài khoản đã thu hồi.

### 6.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor Cron as "AssignmentRoleSchedule (00:10 / Startup)"
    participant ExaminerSvc as "ExaminerReviewServiceImpl"
    participant ExaminerRepo as "ExaminerAssignmentRepository"
    participant RoleSvc as "AccountRoleService"

    Cron->>ExaminerSvc: revokeExpiredExaminerRoles()
    activate ExaminerSvc
    ExaminerSvc->>ExaminerRepo: findAccountIdsToRevokeExaminerRole(LocalDate.now())
    ExaminerRepo-->>ExaminerSvc: List of accountIds

    loop Từng accountId hết suất phản biện đang hoạt động
        ExaminerSvc->>RoleSvc: revokeRole(accountId, Role.EXAMINER)
        RoleSvc-->>ExaminerSvc: void
    end

    ExaminerSvc-->>Cron: revokedCount
    deactivate ExaminerSvc
```

---

## 7. Bảng tổng hợp chuyển trạng thái & lưu ý đối chiếu tài liệu

### 7.1. Chuyển trạng thái theo từng pha

| Pha | Hành động | Bảng tác động | `defense_assignment.defense_status` | `thesis_topic.current_stage` | Role `EXAMINER` |
|:---|:---|:---|:---|:---|:---|
| **Pha 1** | Chủ tịch/Thư ký phân công 2 GVPB | `examiner_assignment`, `user_role` | Giữ `ASSIGNED_TO_COUNCIL` | Giữ `STAGE_4_REPORT_APPROVED` | Cấp cho 2 GVPB; thu hồi GVPB bị thay nếu hết suất active |
| **Pha 2** | GVPB tạo / sửa lịch phản biện độc lập | `examiner_assignment` | Giữ nguyên (`ASSIGNED_TO_COUNCIL` / `FAILED_REVIEW` / `READY_FOR_DEFENSE`) | Giữ nguyên | Giữ nguyên |
| **Pha 3a** | GVPB chấm điểm / quyết định — Chưa đủ dữ liệu | `evaluation_sheet`, `thesis_score`, `examiner_assignment` | `ASSIGNED_TO_COUNCIL` | `STAGE_4_REPORT_APPROVED` | Giữ nguyên |
| **Pha 3b** | Cả 2 `APPROVED` + đủ 2 phiếu `SUBMITTED` + TB $\ge 5.5$ | `evaluation_sheet`, `thesis_score`, `defense_assignment`, `thesis_topic` | **`READY_FOR_DEFENSE`** | **`STAGE_5_REVIEW_PASSED`** | Giữ nguyên |
| **Pha 3c** | Có GVPB `REJECTED` hoặc đủ 2 phiếu mà TB $< 5.5$ | `evaluation_sheet`, `thesis_score`, `defense_assignment` | **`FAILED_REVIEW`** | Giữ `STAGE_4_REPORT_APPROVED` (không tự `DISQUALIFIED`) | Giữ nguyên |
| **Trong buổi BV** | GVPB sửa điểm phiếu khi SV đã `SCHEDULED` | `evaluation_sheet`, `thesis_score` | Giữ `SCHEDULED` | Giữ `STAGE_5_REVIEW_PASSED` | Giữ nguyên |
| **Hết học kỳ** | `AssignmentRoleSchedule` chạy hằng ngày | `user_role` | Không đổi | Không đổi | Thu hồi nếu không còn suất ở học kỳ chưa kết thúc |

### 7.2. Ghi chú quan trọng khi vẽ sơ đồ (khác biệt giữa code thực tế và bản đặc tả cũ)
- **Không ràng buộc mốc `PHAN_CONG_GVPB` ở Pha 1:** Trong code thực tế (`ExaminerReviewServiceImpl.assignExaminers`), chỉ kiểm tra `council.status == PUBLISHED`, `defenseStatus == ASSIGNED_TO_COUNCIL`, `currentStage == STAGE_4_REPORT_APPROVED`, không kiểm tra deadline `PHAN_CONG_GVPB`.
- **Ngưỡng đạt phản biện:** Dùng `ScoreConstants.PASS_SCORE = 5.5` (theo QĐ1305 – Điều 2.3), không phải `5.0`, và hiện chưa kiểm tra điều kiện `advisorScore >= 5.5` trong `evaluateExaminerResult`.
- **Trạng thái Không đạt phản biện:** Chỉ đặt `DefenseStatus.FAILED_REVIEW` (cho phép đảo lại trong khung chấm), không tự động đặt `thesisTopic.status = DISQUALIFIED`.
- **Lịch phản biện độc lập:** 2 GVPB tự lập lịch riêng trên từng suất `ExaminerAssignment` của mình trong mốc `GVPB_NOP_BAN_MEM_NHAN_XET`.
- **File nhận xét phản biện bản mềm:** Tách thành API riêng (`POST /examiner-assignment/{id}/review-file`) và là **tùy chọn**; khi nộp phiếu (`submit = true`) bắt buộc nhập nhận xét chung (`generalComment`) và đủ 2 câu hỏi phản biện (`question1`, `question2`).
- **Phân quyền động kết hợp role menu:** Role `EXAMINER` chỉ phục vụ hiển thị menu FE (cấp khi phân công, thu hồi khi bị thay hoặc hết học kỳ), còn quyền thao tác thực tế được service kiểm tra trực tiếp trên `defense_council_member` và `examiner_assignment`.
