# Thiết kế Sơ đồ tuần tự (Sequence Diagram) - Giai đoạn 5 (Bước 11): Thành lập Hội đồng bảo vệ (Trưởng bộ môn)

> **Tài liệu tham chiếu:**
> - Tài liệu luồng nghiệp vụ: [doc/work_flow/GD3_BVe_DoAn.md](../work_flow/GD3_BVe_DoAn.md) (Bước 11) và [doc/work_flow/inter_3.md](../work_flow/inter_3.md)
> - Sơ đồ lớp: [TLap_HoiDong_TBM_ClassDiagram.md](../class_diagram/TLap_HoiDong_TBM_ClassDiagram.md)
> - Mã nguồn triển khai:
>   - Controller: [DefenseCouncilController.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/DefenseCouncilController.java)
>   - Service: [DefenseCouncilServiceImpl.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/DefenseCouncilServiceImpl.java)
>   - Frontend: `Frontend/Lecturer/src/features/department/council_management` (`CreateCouncilDialog`, `AssignTeachersWorkspace`, `AssignStudentsWorkspace`)

> [!NOTE]
> Tài liệu chỉ tập trung vào **3 luồng nghiệp vụ trọng tâm** (tạo Hội đồng, gán thành viên, gán sinh viên); các API tra cứu chỉ đọc (`GET /defense-council`, `GET /teacher`, `GET /student`) và các luồng cập nhật/sửa/gỡ (`PATCH` phòng/lịch, sửa/thay thế thành viên, `DELETE` gỡ sinh viên) được lược bỏ khỏi sơ đồ để giữ luồng gọn, rõ ràng. Tất cả API đều yêu cầu vai trò `ADMIN` hoặc `HEAD_OF_MAJOR` và kiểm tra phạm vi ngành qua `MajorScopeResolver`.

---

## 1. Sequence 1: Tạo hội đồng (`POST /defense-council/batch`)

### 1.1. Mô tả luồng quan trọng
1. Trưởng bộ môn (TBM) mở `CreateCouncilDialog`, nhập tổng số Hội đồng mong muốn (`quantity`), thời gian bắt đầu (`defenseStartTime`) và kết thúc (`defenseEndTime`) cho học kỳ & ngành đang chọn, rồi gửi `POST /defense-council/batch`.
2. `DefenseCouncilServiceImpl.batchCreateCouncils`:
   - Kiểm tra `defenseEndTime` phải sau `defenseStartTime` (vi phạm → `COUNCIL_DATES_INVALID` – 400).
   - Phân giải `Semester`, `Major` và kiểm tra quyền thao tác theo ngành (`MajorScopeResolver.requireAllows(major)` → 403 nếu ngoài phạm vi).
   - Đếm số Hội đồng hiện có (`existingCount`); nếu `quantity <= existingCount` → ném `COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING` (409). Tính số cần tạo thêm `toCreate = quantity - existingCount`.
   - Lấy tài khoản người tạo (`AuthenticationService.getAccountInfo()`).
   - Sinh mã tự động (`<CLEAN_MAJOR_CODE><YEAR><NN>`, VD: `KTPM202601`) đảm bảo không trùng trong học kỳ (`existsBySemesterIdAndCode`), tên (`HD <CLEAN_MAJOR_CODE> <NN>`), và lưu từng `DefenseCouncil` với trạng thái ban đầu `DRAFT`.
3. Trả về danh sách Hội đồng vừa khởi tạo (`200 OK`).

### 1.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor TBM as "Trưởng bộ môn"
    participant FE as "CreateCouncilDialog"
    participant Ctrl as "DefenseCouncilController"
    participant Svc as "DefenseCouncilServiceImpl"
    participant SemSvc as "SemesterService"
    participant MajorSvc as "MajorService"
    participant Scope as "MajorScopeResolver"
    participant AuthSvc as "AuthenticationService"
    participant CouncilRepo as "DefenseCouncilRepository"

    TBM->>FE: Nhập quantity, defenseStartTime, defenseEndTime và xác nhận
    FE->>Ctrl: POST /defense-council/batch
    activate Ctrl
    Ctrl->>Svc: batchCreateCouncils(request)
    activate Svc

    alt defenseEndTime không sau defenseStartTime
        Svc-->>Ctrl: throw COUNCIL_DATES_INVALID
        Ctrl-->>FE: 400 Bad Request
    end

    Svc->>SemSvc: resolveSemesterEntity(semesterId)
    SemSvc-->>Svc: Semester
    Svc->>MajorSvc: getMajorEntityByIdOrCode(majorId)
    MajorSvc-->>Svc: Major
    Svc->>Scope: requireAllows(major)
    opt Ngoài phạm vi ngành quản lý
        Scope-->>Svc: throw MAJOR_NOT_IN_SCOPE
        Svc-->>Ctrl: 403 Forbidden
        Ctrl-->>FE: 403 Forbidden
    end

    Svc->>CouncilRepo: countBySemesterIdAndMajorId(semesterId, majorId)
    CouncilRepo-->>Svc: existingCount
    alt quantity <= existingCount
        Svc-->>Ctrl: throw COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING
        Ctrl-->>FE: 409 Conflict
    end

    Svc->>AuthSvc: getAccountInfo()
    AuthSvc-->>Svc: Account (creator)

    loop i = 1 .. (quantity - existingCount)
        Note over Svc: Sinh code & name tự động (VD: KTPM202601 / HD KTPM 01)
        loop Kiểm tra trùng mã trong học kỳ
            Svc->>CouncilRepo: existsBySemesterIdAndCode(semesterId, code)
            CouncilRepo-->>Svc: boolean
        end
        Svc->>CouncilRepo: save(DefenseCouncil: status = DRAFT, createdBy)
        CouncilRepo-->>Svc: DefenseCouncil
    end

    Svc-->>Ctrl: List of DefenseCouncilResponse
    deactivate Svc
    Ctrl-->>FE: 200 OK
    deactivate Ctrl
    FE-->>TBM: Hiển thị các Hội đồng mới (Bản nháp)
```

---

## 2. Sequence 2: Gán thành viên vào hội đồng (`PUT /defense-council/{councilPublicId}/member`)

### 2.1. Mô tả luồng quan trọng
1. Tại `AssignTeachersWorkspace`, TBM chọn tối đa 5 giảng viên kèm vai trò (`CHAIRPERSON`, `SECRETARY`, `COUNCIL_MEMBER`) cho Hội đồng và bấm Lưu (`PUT /defense-council/{councilPublicId}/member`).
2. `DefenseCouncilServiceImpl.assignCouncilMembers`:
   - Tìm `DefenseCouncil` theo `councilPublicId` (`COUNCIL_NOT_FOUND` – 404), kiểm tra quyền ngành (`MajorScopeResolver.requireAllows` → 403), kiểm tra Hội đồng chưa `COMPLETED`/`CANCELLED` (`COUNCIL_CANNOT_BE_MODIFIED` – 409).
   - **Kiểm tra ràng buộc BR-09:** tối đa 1 Chủ tịch (`CHAIRPERSON`), 1 Thư ký (`SECRETARY`), 3 Ủy viên (`COUNCIL_MEMBER`) và không trùng giảng viên trong cùng Hội đồng (`COUNCIL_DUPLICATE_TEACHER` – 400).
   - Duyệt từng `(teacherId, role)` được phân công:
     - Tìm `Teacher` (`AccountQueryService.findTeacherById` → `TEACHER_NOT_FOUND` – 404 nếu không tồn tại).
     - Nếu tài khoản giảng viên đang khóa (`status = false`), tự động kích hoạt qua `AccountRoleService.activateAccount`.
     - Lưu bản ghi `DefenseCouncilMember` (`council`, `teacher`, `role`, `assignedAt`).
   - **Tự động chuyển trạng thái Hội đồng:** đủ 5 thành viên (1 CT + 1 TK + 3 UV) → chuyển `PUBLISHED` (ghi `publishedAt`); chưa đủ → giữ `DRAFT`.
3. Lưu `DefenseCouncil` và trả về `200 OK`.

### 2.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor TBM as "Trưởng bộ môn"
    participant FE as "AssignTeachersWorkspace"
    participant Ctrl as "DefenseCouncilController"
    participant Svc as "DefenseCouncilServiceImpl"
    participant Scope as "MajorScopeResolver"
    participant CouncilRepo as "DefenseCouncilRepository"
    participant AccountSvc as "AccountQueryService"
    participant RoleSvc as "AccountRoleService"
    participant MemberRepo as "DefenseCouncilMemberRepository"

    TBM->>FE: Chọn danh sách giảng viên + vai trò (CT, TK, UV) và bấm Lưu
    FE->>Ctrl: PUT /defense-council/{councilPublicId}/member
    activate Ctrl
    Ctrl->>Svc: assignCouncilMembers(councilPublicId, request)
    activate Svc

    Svc->>CouncilRepo: findByPublicId(councilPublicId)
    CouncilRepo-->>Svc: Optional of DefenseCouncil
    opt Không tìm thấy Hội đồng
        Svc-->>Ctrl: throw COUNCIL_NOT_FOUND
        Ctrl-->>FE: 404 Not Found
    end

    Svc->>Scope: requireAllows(council.major)
    opt Ngoài phạm vi ngành hoặc đã kết thúc/hủy
        Svc-->>Ctrl: throw MAJOR_NOT_IN_SCOPE / COUNCIL_CANNOT_BE_MODIFIED
        Ctrl-->>FE: 403 Forbidden / 409 Conflict
    end

    Note over Svc: Validate BR-09: <= 1 CT, <= 1 TK, <= 3 UV, không trùng giảng viên

    loop Từng slot (teacherId, role) được gán
        Svc->>AccountSvc: findTeacherById(teacherId)
        AccountSvc-->>Svc: Optional of Teacher
        opt Không tìm thấy giảng viên
            Svc-->>Ctrl: throw TEACHER_NOT_FOUND
            Ctrl-->>FE: 404 Not Found
        end

        opt Tài khoản đang khóa (status = false)
            Svc->>RoleSvc: activateAccount(accountId)
            RoleSvc-->>Svc: void
        end

        Svc->>MemberRepo: save(DefenseCouncilMember: council, teacher, role, assignedAt)
        MemberRepo-->>Svc: DefenseCouncilMember
    end

    alt Đủ 5 thành viên (1 CT + 1 TK + 3 UV)
        Note over Svc: council.status = PUBLISHED, set publishedAt
    else Chưa đủ 5 thành viên
        Note over Svc: council.status = DRAFT
    end
    Svc->>CouncilRepo: save(council)
    CouncilRepo-->>Svc: DefenseCouncil

    Svc-->>Ctrl: DefenseCouncilResponse
    deactivate Svc
    Ctrl-->>FE: 200 OK
    deactivate Ctrl
    FE-->>TBM: Cập nhật danh sách thành viên & trạng thái Hội đồng
```

---

## 3. Sequence 3: Gán sinh viên vào hội đồng (`POST /defense-council/{councilPublicId}/assignment`)

### 3.1. Mô tả luồng quan trọng
1. Tại `AssignStudentsWorkspace`, TBM chọn các đề tài sinh viên đủ điều kiện (`STAGE_4_REPORT_APPROVED`, chưa bị đình chỉ/hủy) và chọn Hội đồng đích, rồi bấm Gán (`POST /defense-council/{councilPublicId}/assignment`).
2. `DefenseCouncilServiceImpl.assignStudentsToCouncil`:
   - Tìm `DefenseCouncil` (`COUNCIL_NOT_FOUND` – 404), kiểm tra phạm vi ngành (`MajorScopeResolver.requireAllows`), kiểm tra Hội đồng đang ở trạng thái `DRAFT` hoặc `PUBLISHED` (`COUNCIL_NOT_ACCEPTING_STUDENTS` – 409).
   - Lấy tài khoản người gán (`AuthenticationService.getAccountInfo()`).
   - Duyệt từng `thesisTopicPublicId` trong danh sách (chạy chung 1 transaction – lỗi một đề tài sẽ rollback cả lô):
     - Tìm `ThesisTopic` (`ThesisTopicService.getTopicByPublicId` → 404 nếu không thấy).
     - Kiểm tra sinh viên cùng ngành và đề tài cùng học kỳ với Hội đồng (`TOPIC_MAJOR_SEMESTER_MISMATCH` – 400).
     - Kiểm tra đề tài đang ở mốc `STAGE_4_REPORT_APPROVED` (`TOPIC_NOT_ELIGIBLE_FOR_DEFENSE` – 409) và không bị `DISQUALIFIED`/`CANCELLED` (`TOPIC_STUDENT_SUSPENDED` – 409).
     - Kiểm tra đề tài chưa được gán vào Hội đồng nào (`DefenseAssignmentRepository.existsByThesisTopicId` → `TOPIC_ALREADY_ASSIGNED_TO_COUNCIL` – 409).
     - Tạo và lưu `DefenseAssignment` với `defenseStatus = ASSIGNED_TO_COUNCIL`, `room = council.location`, `assignedBy`, `assignedAt`.
3. Trả về `200 OK` kèm thông tin Hội đồng đã cập nhật sĩ số sinh viên.

### 3.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor TBM as "Trưởng bộ môn"
    participant FE as "AssignStudentsWorkspace"
    participant Ctrl as "DefenseCouncilController"
    participant Svc as "DefenseCouncilServiceImpl"
    participant Scope as "MajorScopeResolver"
    participant AuthSvc as "AuthenticationService"
    participant CouncilRepo as "DefenseCouncilRepository"
    participant TopicSvc as "ThesisTopicService"
    participant AssignRepo as "DefenseAssignmentRepository"

    TBM->>FE: Chọn danh sách sinh viên + Hội đồng và bấm Gán
    FE->>Ctrl: POST /defense-council/{councilPublicId}/assignment
    activate Ctrl
    Ctrl->>Svc: assignStudentsToCouncil(councilPublicId, request)
    activate Svc

    Svc->>CouncilRepo: findByPublicId(councilPublicId)
    CouncilRepo-->>Svc: Optional of DefenseCouncil
    opt Không tìm thấy Hội đồng
        Svc-->>Ctrl: throw COUNCIL_NOT_FOUND
        Ctrl-->>FE: 404 Not Found
    end

    Svc->>Scope: requireAllows(council.major)
    opt Ngoài phạm vi ngành quản lý
        Scope-->>Svc: throw MAJOR_NOT_IN_SCOPE
        Svc-->>Ctrl: 403 Forbidden
        Ctrl-->>FE: 403 Forbidden
    end

    alt Hội đồng không ở trạng thái DRAFT hoặc PUBLISHED
        Svc-->>Ctrl: throw COUNCIL_NOT_ACCEPTING_STUDENTS
        Ctrl-->>FE: 409 Conflict
    end

    Svc->>AuthSvc: getAccountInfo()
    AuthSvc-->>Svc: Account (assignedBy)

    loop Từng thesisTopicPublicId trong request
        Svc->>TopicSvc: getTopicByPublicId(topicPublicId)
        TopicSvc-->>Svc: Optional of ThesisTopic
        alt Không hợp lệ (không tồn tại / sai ngành-kỳ / chưa STAGE_4_REPORT_APPROVED / bị đình chỉ-hủy)
            Svc-->>Ctrl: throw AppException (404 / 400 / 409)
            Ctrl-->>FE: Rollback transaction & trả lỗi
        end

        Svc->>AssignRepo: existsByThesisTopicId(topicId)
        AssignRepo-->>Svc: boolean
        opt Đề tài đã thuộc Hội đồng khác
            Svc-->>Ctrl: throw TOPIC_ALREADY_ASSIGNED_TO_COUNCIL
            Ctrl-->>FE: 409 Conflict
        end

        Svc->>AssignRepo: save(DefenseAssignment: ASSIGNED_TO_COUNCIL, room, assignedBy)
        AssignRepo-->>Svc: DefenseAssignment
    end

    Svc-->>Ctrl: DefenseCouncilResponse
    deactivate Svc
    Ctrl-->>FE: 200 OK
    deactivate Ctrl
    FE-->>TBM: Cập nhật danh sách sinh viên trong Hội đồng
```
