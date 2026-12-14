# Thiết kế Sơ đồ tuần tự (Sequence Diagram) — Tính năng Gán sinh viên vào hội đồng

> **Tài liệu tham chiếu:**
> - Sơ đồ lớp: [Gan_SinhVien_HoiDong_ClassDiagram.md](../class_diagram/Gan_SinhVien_HoiDong_ClassDiagram.md)
> - Mã nguồn FE:
>   - [DefenseCouncilPage.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/pages/DefenseCouncilPage.tsx)
>   - [AssignStudentsWorkspace.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/components/AssignStudentsWorkspace.tsx)
>   - [useDefenseCouncils.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/hooks/useDefenseCouncils.ts)
>   - [defenseCouncilApi.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/services/defenseCouncilApi.ts)
> - Mã nguồn BE:
>   - [DefenseCouncilController.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/DefenseCouncilController.java)
>   - [DefenseCouncilServiceImpl.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/DefenseCouncilServiceImpl.java)
>   - [DefenseCouncilRepository.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/repository/DefenseCouncilRepository.java)
>   - [DefenseAssignmentRepository.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/repository/DefenseAssignmentRepository.java)
>   - [DefenseCouncilMemberRepository.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/repository/DefenseCouncilMemberRepository.java)

> [!NOTE]
> Sơ đồ tập trung **chỉ vào luồng gán sinh viên vào hội đồng** (`POST /defense-council/{councilPublicId}/assignment`); API tải danh sách sinh viên đủ điều kiện (`GET /defense-council/student`, `SemesterService`, `MajorService`, `getEligibleTopicsForDefense`, `findByThesisTopicId`) cùng luồng gỡ / đổi hội đồng cho sinh viên đã gán (`DELETE /defense-council/{councilPublicId}/assignment/{assignmentPublicId}`, `ExaminerAssignmentRepository`, `existsExaminerSheetByTopicId`, `delete`) được lược bỏ để giữ sơ đồ gọn và đúng trọng tâm.

---

## 1. Đối tượng tham gia (Participants)

| Đối tượng | Stereotype / Vai trò | Nguồn trong Class Diagram & Source Code |
|:---|:---|:---|
| **User** | Actor | Quản trị viên (`ADMIN`) hoặc Trưởng bộ môn (`HEAD_OF_MAJOR`) |
| **DefenseCouncilPage** | `<<boundary>>` (FE) | Page chính Quản lý Hội đồng bảo vệ (tab `Gán sinh viên vào hội đồng` / `AssignStudentsWorkspace`) |
| **defenseCouncilApi** | `<<service>>` (FE) | Service gọi API phía Frontend (`assignStudents`) |
| **DefenseCouncilController** | `<<controller>>` (BE) | Controller tiếp nhận `POST /defense-council/{councilPublicId}/assignment` (`assignStudents`) |
| **DefenseCouncilServiceImpl** | `<<service>>` (BE) | Lớp triển khai `DefenseCouncilService` xử lý nghiệp vụ gán sinh viên vào hội đồng (`assignStudentsToCouncil`) |
| **DefenseCouncilRepository** | `<<repository>>` (BE) | Repository truy vấn `DefenseCouncil` theo `publicId` (`findByPublicId`) |
| **AuthenticationService** | `<<service>>` (BE) | Service liên kết lấy thông tin tài khoản người gán (`getAccountInfo`) |
| **ThesisTopicService** | `<<service>>` (BE) | Service liên kết truy vấn đề tài theo `publicId` (`getTopicByPublicId`) |
| **DefenseAssignmentRepository** | `<<repository>>` (BE) | Repository kiểm tra trùng phân công, lưu `DefenseAssignment` và đếm số sinh viên (`existsByThesisTopicId`, `save`, `countByCouncilId`) |
| **DefenseCouncilMemberRepository** | `<<repository>>` (BE) | Repository lấy danh sách thành viên hội đồng để dựng `DefenseCouncilResponse` (`findAllByCouncilIdWithTeacherDetails`) |

---

## 2. Sequence Diagram: Gán sinh viên vào hội đồng (`POST /defense-council/{councilPublicId}/assignment`)

- **Luồng API:** `DefenseCouncilPage` *(qua `AssignStudentsWorkspace.handleAssign` & `useAssignStudentsToCouncil`)* $\rightarrow$ `defenseCouncilApi.assignStudents(councilPublicId, data)` $\rightarrow$ `POST /defense-council/{councilPublicId}/assignment` $\rightarrow$ `DefenseCouncilController.assignStudents(councilPublicId, request)` $\rightarrow$ `DefenseCouncilServiceImpl.assignStudentsToCouncil(councilPublicId, req)`.

```mermaid
sequenceDiagram
    autonumber
    actor User as "ADMIN / HEAD_OF_MAJOR"
    participant Page as "DefenseCouncilPage"
    participant FeSvc as "defenseCouncilApi"
    participant Ctrl as "DefenseCouncilController"
    participant Svc as "DefenseCouncilServiceImpl"
    participant CouncilRepo as "DefenseCouncilRepository"
    participant AuthSvc as "AuthenticationService"
    participant TopicSvc as "ThesisTopicService"
    participant AssignRepo as "DefenseAssignmentRepository"
    participant MemberRepo as "DefenseCouncilMemberRepository"

    User->>Page: Tích chọn sinh viên (tab Chưa gán HĐ), chọn hội đồng đích và bấm Gán
    Note over Page: Kiểm tra đã chọn hội đồng & ít nhất 1 sinh viên (selected.size > 0)
    Page->>FeSvc: assignStudents(councilPublicId, AssignStudentsToCouncilRequest)
    FeSvc->>Ctrl: POST /defense-council/{councilPublicId}/assignment
    activate Ctrl
    Ctrl->>Svc: assignStudentsToCouncil(councilPublicId, request)
    activate Svc

    Svc->>CouncilRepo: findByPublicId(councilPublicId)
    CouncilRepo-->>Svc: Optional of DefenseCouncil
    opt Không tìm thấy hội đồng
        Svc-->>Ctrl: throw AppException(COUNCIL_NOT_FOUND)
        Ctrl-->>FeSvc: 404 Not Found
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo không tìm thấy hội đồng
    end

    Note over Svc: Kiểm tra phạm vi ngành qua MajorScopeResolver.requireAllows(council.getMajor()) (403 nếu MAJOR_NOT_IN_SCOPE)

    opt council.status != DRAFT && council.status != PUBLISHED
        Svc-->>Ctrl: throw AppException(COUNCIL_NOT_ACCEPTING_STUDENTS)
        Ctrl-->>FeSvc: 409 Conflict
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo hội đồng không ở trạng thái cho phép gán sinh viên
    end

    Svc->>AuthSvc: getAccountInfo()
    AuthSvc-->>Svc: currentAccount (Account)

    loop Từng topicPublicId trong req.thesisTopicPublicIds()
        Svc->>TopicSvc: getTopicByPublicId(topicPublicId)
        TopicSvc-->>Svc: Optional of ThesisTopic
        opt Không tìm thấy đề tài
            Svc-->>Ctrl: throw AppException(THESIS_TOPIC_NOT_FOUND)
            Ctrl-->>FeSvc: 404 Not Found
            FeSvc-->>Page: error
            Page-->>User: Hiển thị thông báo không tìm thấy đề tài đồ án
        end

        Note over Svc: Check 1: Đúng ngành (student.major) & học kỳ (semester) của Hội đồng
        opt Sai ngành hoặc sai học kỳ với Hội đồng
            Svc-->>Ctrl: throw AppException(TOPIC_MAJOR_SEMESTER_MISMATCH)
            Ctrl-->>FeSvc: 400 Bad Request
            FeSvc-->>Page: error
            Page-->>User: Hiển thị thông báo đề tài không thuộc ngành/học kỳ của hội đồng
        end

        Note over Svc: Check 2: currentStage == STAGE_4_REPORT_APPROVED
        opt Chưa đạt STAGE_4_REPORT_APPROVED
            Svc-->>Ctrl: throw AppException(TOPIC_NOT_ELIGIBLE_FOR_DEFENSE)
            Ctrl-->>FeSvc: 409 Conflict
            FeSvc-->>Page: error
            Page-->>User: Hiển thị thông báo đề tài chưa đủ điều kiện ra bảo vệ
        end

        Note over Svc: Check 3: status != DISQUALIFIED && status != CANCELLED
        opt Sinh viên bị đình chỉ hoặc hủy đồ án
            Svc-->>Ctrl: throw AppException(TOPIC_STUDENT_SUSPENDED)
            Ctrl-->>FeSvc: 409 Conflict
            FeSvc-->>Page: error
            Page-->>User: Hiển thị thông báo sinh viên đang bị đình chỉ trong học kỳ
        end

        Svc->>AssignRepo: existsByThesisTopicId(topic.getId())
        AssignRepo-->>Svc: boolean exists
        opt Đề tài đã được gán vào hội đồng (exists == true)
            Svc-->>Ctrl: throw AppException(TOPIC_ALREADY_ASSIGNED_TO_COUNCIL)
            Ctrl-->>FeSvc: 409 Conflict
            FeSvc-->>Page: error
            Page-->>User: Hiển thị thông báo đề tài đã được gán vào hội đồng khác
        end

        Note over Svc: Khởi tạo DefenseAssignment (ASSIGNED_TO_COUNCIL, room = council.location, assignedBy = currentAccount)
        Svc->>AssignRepo: save(assignment)
        AssignRepo-->>Svc: DefenseAssignment
    end

    Svc->>MemberRepo: findAllByCouncilIdWithTeacherDetails(council.getId())
    MemberRepo-->>Svc: List of DefenseCouncilMember

    Svc->>AssignRepo: countByCouncilId(council.getId())
    AssignRepo-->>Svc: studentCount

    Note over Svc: Chuyển đổi sang DefenseCouncilResponse (qua DefenseCouncilMapping)
    Svc-->>Ctrl: DefenseCouncilResponse
    deactivate Svc
    Ctrl-->>FeSvc: 200 OK (APIResponse of DefenseCouncilResponse)
    deactivate Ctrl
    FeSvc-->>Page: void (onSuccess)
    Note over Page: Toast thành công, xóa danh sách đã tích (selected) & invalidate query ['defense-council']
    Page-->>User: Cập nhật danh sách sinh viên chờ gán và số lượng SV của hội đồng
```

---

## 3. Đối chiếu tính nhất quán với Class Diagram & Source Code

- **Khớp Participants với [Gan_SinhVien_HoiDong_ClassDiagram.md](../class_diagram/Gan_SinhVien_HoiDong_ClassDiagram.md)**: Sử dụng đúng các lớp thuộc luồng gán sinh viên vào hội đồng (`DefenseCouncilPage`, `defenseCouncilApi`, `DefenseCouncilController`, `DefenseCouncilServiceImpl`, `DefenseCouncilRepository`, `AuthenticationService`, `ThesisTopicService`, `DefenseAssignmentRepository`, `DefenseCouncilMemberRepository`).
- **Khớp luồng gọi thực tế trong code**:
  - **FE**: [AssignStudentsWorkspace.tsx#L100-L109](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/components/AssignStudentsWorkspace.tsx#L100-L109) gọi `handleAssign` $\rightarrow$ `useAssignStudentsToCouncil()` ([useDefenseCouncils.ts#L118-L138](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/hooks/useDefenseCouncils.ts#L118-L138)) $\rightarrow$ `defenseCouncilApi.assignStudents` ([defenseCouncilApi.ts#L98-L107](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/services/defenseCouncilApi.ts#L98-L107)).
  - **BE**: [DefenseCouncilController.java#L120-L129](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/DefenseCouncilController.java#L120-L129) gọi `DefenseCouncilServiceImpl.assignStudentsToCouncil` ([DefenseCouncilServiceImpl.java#L483-L543](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/DefenseCouncilServiceImpl.java#L483-L543)), kiểm tra trạng thái hội đồng, lấy `currentAccount`, duyệt từng `thesisTopicPublicIds` để kiểm tra 4 điều kiện hợp lệ, lưu `DefenseAssignment` và trả về `DefenseCouncilResponse`.
- **Mã lỗi HTTP khớp `ErrorCode.java`**: `COUNCIL_NOT_FOUND` (404), `THESIS_TOPIC_NOT_FOUND` (404), `MAJOR_NOT_IN_SCOPE` (403), `TOPIC_MAJOR_SEMESTER_MISMATCH` (400), `COUNCIL_NOT_ACCEPTING_STUDENTS` (409), `TOPIC_NOT_ELIGIBLE_FOR_DEFENSE` (409), `TOPIC_STUDENT_SUSPENDED` (409), `TOPIC_ALREADY_ASSIGNED_TO_COUNCIL` (409).
