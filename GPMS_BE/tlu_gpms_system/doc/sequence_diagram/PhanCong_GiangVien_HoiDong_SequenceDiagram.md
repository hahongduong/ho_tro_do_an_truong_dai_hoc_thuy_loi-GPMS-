# Thiết kế Sơ đồ tuần tự (Sequence Diagram) — Tính năng Gán giảng viên vào hội đồng

> **Tài liệu tham chiếu:**
> - Sơ đồ lớp: [PhanCong_GiangVien_HoiDong_ClassDiagram.md](../class_diagram/PhanCong_GiangVien_HoiDong_ClassDiagram.md)
> - Mã nguồn FE:
>   - [DefenseCouncilPage.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/pages/DefenseCouncilPage.tsx)
>   - [AssignTeachersWorkspace.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/components/AssignTeachersWorkspace.tsx)
>   - [useDefenseCouncils.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/hooks/useDefenseCouncils.ts)
>   - [defenseCouncilApi.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/services/defenseCouncilApi.ts)
> - Mã nguồn BE:
>   - [DefenseCouncilController.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/DefenseCouncilController.java)
>   - [DefenseCouncilServiceImpl.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/DefenseCouncilServiceImpl.java)
>   - [DefenseCouncilRepository.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/repository/DefenseCouncilRepository.java)
>   - [DefenseCouncilMemberRepository.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/repository/DefenseCouncilMemberRepository.java)
>   - [DefenseAssignmentRepository.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/repository/DefenseAssignmentRepository.java)

> [!NOTE]
> Sơ đồ tập trung **chỉ vào luồng gán giảng viên vào hội đồng** (`PUT /defense-council/{councilPublicId}/member`); API tải danh sách giảng viên ứng viên (`GET /defense-council/teacher`) cùng các nhánh cập nhật đổi vai trò thành viên đã gán, gỡ bỏ hoặc thay thế thành viên (`ExaminerAssignmentRepository`, `deleteAll`, `flush`) được lược bỏ để giữ sơ đồ gọn và đúng trọng tâm.

---

## 1. Đối tượng tham gia (Participants)

| Đối tượng | Stereotype / Vai trò | Nguồn trong Class Diagram & Source Code |
|:---|:---|:---|
| **User** | Actor | Quản trị viên (`ADMIN`) hoặc Trưởng bộ môn (`HEAD_OF_MAJOR`) |
| **DefenseCouncilPage** | `<<boundary>>` (FE) | Page chính Quản lý Hội đồng bảo vệ (tab `Gán giảng viên vào hội đồng` / `AssignTeachersWorkspace`) |
| **defenseCouncilApi** | `<<service>>` (FE) | Service gọi API phía Frontend (`updateMembers`) |
| **DefenseCouncilController** | `<<controller>>` (BE) | Controller tiếp nhận `PUT /defense-council/{councilPublicId}/member` (`assignMembers`) |
| **DefenseCouncilServiceImpl** | `<<service>>` (BE) | Lớp triển khai `DefenseCouncilService` xử lý nghiệp vụ gán giảng viên vào hội đồng (`assignCouncilMembers`) |
| **DefenseCouncilRepository** | `<<repository>>` (BE) | Repository truy vấn và lưu `DefenseCouncil` (`findByPublicId`, `save`) |
| **DeadlineCheckService** | `<<service>>` (BE) | Service liên kết kiểm tra mốc thời hạn `THANH_LAP_HOI_DONG` (`checkThanhLapHoiDong`) |
| **AccountQueryService** | `<<service>>` (BE) | Service liên kết truy vấn hồ sơ giảng viên (`findTeacherById`) |
| **DefenseCouncilMemberRepository** | `<<repository>>` (BE) | Repository truy vấn thành viên hiện có và lưu `DefenseCouncilMember` (`findAllByCouncilIdWithTeacherDetails`, `save`) |
| **AccountRoleService** | `<<service>>` (BE) | Service liên kết kích hoạt tài khoản giảng viên chưa kích hoạt (`activateAccount`) |
| **DefenseAssignmentRepository** | `<<repository>>` (BE) | Repository đếm số sinh viên trong hội đồng (`countByCouncilId`) |

---

## 2. Sequence Diagram: Gán giảng viên vào hội đồng (`PUT /defense-council/{councilPublicId}/member`)

- **Luồng API:** `DefenseCouncilPage` *(qua `AssignTeachersWorkspace.handleConfirmAssign` & `useUpdateCouncilMembers`)* $\rightarrow$ `defenseCouncilApi.updateMembers(councilPublicId, data)` $\rightarrow$ `PUT /defense-council/{councilPublicId}/member` $\rightarrow$ `DefenseCouncilController.assignMembers(councilPublicId, request)` $\rightarrow$ `DefenseCouncilServiceImpl.assignCouncilMembers(councilPublicId, req)`.

```mermaid
sequenceDiagram
    autonumber
    actor User as "ADMIN / HEAD_OF_MAJOR"
    participant Page as "DefenseCouncilPage"
    participant FeSvc as "defenseCouncilApi"
    participant Ctrl as "DefenseCouncilController"
    participant Svc as "DefenseCouncilServiceImpl"
    participant CouncilRepo as "DefenseCouncilRepository"
    participant DeadlineSvc as "DeadlineCheckService"
    participant AccountQuery as "AccountQueryService"
    participant MemberRepo as "DefenseCouncilMemberRepository"
    participant AccountRole as "AccountRoleService"
    participant AssignRepo as "DefenseAssignmentRepository"

    User->>Page: Chọn hội đồng, chọn giảng viên & vai trò (Chủ tịch / Thư ký / Ủy viên), bấm Gán
    Note over Page: Kiểm tra draft FE (không còn giảng viên đã tích nhưng chưa chọn vai trò)
    Page->>FeSvc: updateMembers(councilPublicId, UpdateCouncilMembersRequest)
    FeSvc->>Ctrl: PUT /defense-council/{councilPublicId}/member
    activate Ctrl
    Ctrl->>Svc: assignCouncilMembers(councilPublicId, request)
    activate Svc

    Svc->>CouncilRepo: findByPublicId(councilPublicId)
    CouncilRepo-->>Svc: Optional of DefenseCouncil
    opt Không tìm thấy hội đồng
        Svc-->>Ctrl: throw AppException(COUNCIL_NOT_FOUND)
        Ctrl-->>FeSvc: 404 Not Found
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo lỗi không tìm thấy hội đồng
    end

    Note over Svc: Kiểm tra phạm vi ngành qua MajorScopeResolver.requireAllows(council.getMajor()) (403 nếu MAJOR_NOT_IN_SCOPE)

    opt council.status == COMPLETED hoặc CANCELLED
        Svc-->>Ctrl: throw AppException(COUNCIL_CANNOT_BE_MODIFIED)
        Ctrl-->>FeSvc: 409 Conflict
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo hội đồng đã kết thúc hoặc đã hủy
    end

    Svc->>DeadlineSvc: checkThanhLapHoiDong(council.getSemester())
    opt Mốc THANH_LAP_HOI_DONG chưa cấu hình / chưa mở / đã hết hạn
        DeadlineSvc-->>Svc: throw AppException(DEADLINE_NOT_CONFIGURED / NOT_OPEN / EXPIRED)
        Svc-->>Ctrl: propagate AppException
        Ctrl-->>FeSvc: 400 Bad Request / 403 Forbidden
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo ngoài thời hạn thành lập hội đồng
    end
    DeadlineSvc-->>Svc: void

    Note over Svc: Validate vai trò (<= 1 CHAIRPERSON, <= 1 SECRETARY, <= 3 COUNCIL_MEMBER) & không trùng teacherId
    opt Vượt giới hạn vai trò hoặc trùng giảng viên trong hội đồng
        Svc-->>Ctrl: throw AppException(COUNCIL_*_LIMIT_EXCEEDED / COUNCIL_DUPLICATE_TEACHER)
        Ctrl-->>FeSvc: 400 Bad Request
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo lỗi ràng buộc thành viên hội đồng
    end

    loop Từng slot trong req.members()
        Svc->>AccountQuery: findTeacherById(slot.teacherId())
        AccountQuery-->>Svc: Optional of Teacher
        opt Không tìm thấy giảng viên
            Svc-->>Ctrl: throw AppException(TEACHER_NOT_FOUND)
            Ctrl-->>FeSvc: 404 Not Found
            FeSvc-->>Page: error
            Page-->>User: Hiển thị thông báo không tìm thấy giảng viên
        end
    end

    opt externalCount * 2 >= 5 (GV ngoài trường >= 1/2 quy mô 5 thành viên)
        Svc-->>Ctrl: throw AppException(COUNCIL_EXTERNAL_MEMBER_LIMIT_EXCEEDED)
        Ctrl-->>FeSvc: 400 Bad Request
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo vượt quá số GV ngoài trường (tối đa 2/5)
    end

    Svc->>MemberRepo: findAllByCouncilIdWithTeacherDetails(council.getId())
    MemberRepo-->>Svc: existingMembers

    loop Từng slot giảng viên mới được gán (chưa có trong existingMembers)
        Svc->>AccountQuery: findTeacherById(slot.teacherId())
        AccountQuery-->>Svc: Optional of Teacher
        opt Tài khoản giảng viên chưa kích hoạt (status != true)
            Svc->>AccountRole: activateAccount(teacherAccount.getId())
            AccountRole-->>Svc: void
        end
        Note over Svc: Khởi tạo DefenseCouncilMember (council, teacher, role, assignedAt)
        Svc->>MemberRepo: save(member)
        MemberRepo-->>Svc: DefenseCouncilMember
    end

    alt Đủ 5 thành viên (1 Chủ tịch + 1 Thư ký + 3 Ủy viên)
        Note over Svc: council.setStatus(CouncilStatus.PUBLISHED) & setPublishedAt nếu null
    else Chưa đủ 5 thành viên
        Note over Svc: council.setStatus(CouncilStatus.DRAFT)
    end

    Svc->>CouncilRepo: save(council)
    CouncilRepo-->>Svc: DefenseCouncil

    Svc->>AssignRepo: countByCouncilId(council.getId())
    AssignRepo-->>Svc: studentCount

    Note over Svc: Chuyển đổi sang DefenseCouncilResponse (qua DefenseCouncilMapping)
    Svc-->>Ctrl: DefenseCouncilResponse
    deactivate Svc
    Ctrl-->>FeSvc: 200 OK (APIResponse of DefenseCouncilResponse)
    deactivate Ctrl
    FeSvc-->>Page: DefenseCouncil
    Note over Page: Toast thành công & invalidate query ['defense-council'] để đồng bộ dữ liệu mới
    Page-->>User: Hiển thị danh sách thành viên đã gán & trạng thái hội đồng
```

---

## 3. Đối chiếu tính nhất quán với Class Diagram & Source Code

- **Khớp Participants với [PhanCong_GiangVien_HoiDong_ClassDiagram.md](../class_diagram/PhanCong_GiangVien_HoiDong_ClassDiagram.md)**: Sử dụng đúng các lớp thuộc luồng gán giảng viên vào hội đồng (`DefenseCouncilPage`, `defenseCouncilApi`, `DefenseCouncilController`, `DefenseCouncilServiceImpl`, `DefenseCouncilRepository`, `DeadlineCheckService`, `AccountQueryService`, `DefenseCouncilMemberRepository`, `AccountRoleService`, `DefenseAssignmentRepository`).
- **Khớp luồng gọi thực tế trong code**:
  - **FE**: [AssignTeachersWorkspace.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/components/AssignTeachersWorkspace.tsx#L273-L289) gọi `saveSlots` $\rightarrow$ `useUpdateCouncilMembers()` ([useDefenseCouncils.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/hooks/useDefenseCouncils.ts#L86-L104)) $\rightarrow$ `defenseCouncilApi.updateMembers` ([defenseCouncilApi.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/services/defenseCouncilApi.ts#L72-L81)).
  - **BE**: [DefenseCouncilController.java#L90-L99](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/DefenseCouncilController.java#L90-L99) gọi `DefenseCouncilServiceImpl.assignCouncilMembers` ([DefenseCouncilServiceImpl.java#L338-L449](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/DefenseCouncilServiceImpl.java#L338-L449)), thực hiện lần lượt các bước kiểm tra điều kiện, kích hoạt tài khoản chưa kích hoạt, lưu `DefenseCouncilMember`, cập nhật trạng thái `DefenseCouncil` (`DRAFT` / `PUBLISHED`) và trả về `DefenseCouncilResponse`.
- **Mã lỗi HTTP khớp `ErrorCode.java`**: `COUNCIL_NOT_FOUND` (404), `TEACHER_NOT_FOUND` (404), `MAJOR_NOT_IN_SCOPE` (403), `DEADLINE_NOT_CONFIGURED` (400), `DEADLINE_NOT_OPEN` / `DEADLINE_EXPIRED` (403), `COUNCIL_CHAIRPERSON_LIMIT_EXCEEDED` / `COUNCIL_SECRETARY_LIMIT_EXCEEDED` / `COUNCIL_MEMBER_LIMIT_EXCEEDED` / `COUNCIL_DUPLICATE_TEACHER` / `COUNCIL_EXTERNAL_MEMBER_LIMIT_EXCEEDED` (400), `COUNCIL_CANNOT_BE_MODIFIED` (409).
