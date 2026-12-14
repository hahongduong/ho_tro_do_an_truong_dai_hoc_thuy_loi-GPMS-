# Thiết kế Sơ đồ tuần tự (Sequence Diagram) — Tính năng Phân công làm Giảng viên phản biện (Examiner)

> **Tài liệu tham chiếu:**
> - Sơ đồ lớp: [PhanCong_GVPB_Examiner_ClassDiagram.md](../class_diagram/PhanCong_GVPB_Examiner_ClassDiagram.md)
> - Mã nguồn FE:
>   - [CouncilExaminerPage.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/lecturer/defense_management/pages/CouncilExaminerPage.tsx)
>   - [CouncilAssignPanel.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/lecturer/defense_management/components/CouncilAssignPanel.tsx)
>   - [examinerReview.service.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/lecturer/defense_management/services/examinerReview.service.ts)
> - Mã nguồn BE:
>   - [ExaminerReviewController.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/ExaminerReviewController.java)
>   - [ExaminerReviewServiceImpl.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/ExaminerReviewServiceImpl.java)

---

## 1. Đối tượng tham gia (Participants) — Khớp với Class Diagram

| Đối tượng | Stereotype / Vai trò | Nguồn trong Class Diagram & Source Code |
|:---|:---|:---|
| **User** | Actor | Chủ tịch / Thư ký Hội đồng (`CHAIRPERSON` / `SECRETARY`) |
| **CouncilExaminerPage** | `<<boundary>>` (FE) | Page chính chi tiết Hội đồng (hiển thị tab Phân công `CouncilAssignPanel`) |
| **examinerReviewService** | `<<service>>` (FE) | Service gọi API phía Frontend (`getCouncilBoard`, `assignExaminers`) |
| **ExaminerReviewController** | `<<controller>>` (BE) | Controller tiếp nhận `GET /defense-council/{councilPublicId}/examiner` và `PUT /defense-assignment/{defenseAssignmentPublicId}/examiner` |
| **ExaminerReviewServiceImpl** | `<<service>>` (BE) | Lớp triển khai `ExaminerReviewService` xử lý nghiệp vụ phân công GVPB |
| **EvaluationSheetManageService** | `<<service>>` (BE) | Service liên kết đọc phiếu/điểm `EXAMINER`, kiểm tra phiếu đã nộp và xóa phiếu nháp |
| **AccountRoleService** | `<<service>>` (BE) | Service liên kết cấp / thu hồi `Role.EXAMINER` cho tài khoản giảng viên |
| **NotificationService** | `<<service>>` (BE) | Service liên kết lưu và đẩy thông báo SSE cho GVPB mới và sinh viên |
| **DefenseCouncilRepository** | `<<repository>>` (BE) | Repository truy vấn `DefenseCouncil` |
| **DefenseCouncilMemberRepository** | `<<repository>>` (BE) | Repository truy vấn `DefenseCouncilMember` và kiểm tra vai trò thành viên |
| **DefenseAssignmentRepository** | `<<repository>>` (BE) | Repository truy vấn `DefenseAssignment` |
| **ExaminerAssignmentRepository** | `<<repository>>` (BE) | Repository truy vấn, lưu, xóa `ExaminerAssignment` |

---

## 2. Sequence 1: Mở trang chi tiết Hội đồng và tải bảng phân công GVPB

- **Luồng API:** `CouncilExaminerPage` $\rightarrow$ `examinerReviewService.getCouncilBoard(councilPublicId)` $\rightarrow$ `GET /defense-council/{councilPublicId}/examiner` $\rightarrow$ `ExaminerReviewController.getCouncilExaminerBoard(councilPublicId)` $\rightarrow$ `ExaminerReviewServiceImpl.getCouncilExaminerBoard(councilPublicId)`.

```mermaid
sequenceDiagram
    autonumber
    actor User as "Chủ tịch / Thư ký"
    participant Page as "CouncilExaminerPage"
    participant FeSvc as "examinerReviewService"
    participant Ctrl as "ExaminerReviewController"
    participant Svc as "ExaminerReviewServiceImpl"
    participant CouncilRepo as "DefenseCouncilRepository"
    participant MemberRepo as "DefenseCouncilMemberRepository"
    participant DefenseRepo as "DefenseAssignmentRepository"
    participant ExaminerRepo as "ExaminerAssignmentRepository"
    participant SheetSvc as "EvaluationSheetManageService"

    User->>Page: Mở chi tiết Hội đồng & chọn tab Phân công
    Page->>FeSvc: getCouncilBoard(councilPublicId)
    FeSvc->>Ctrl: GET /defense-council/{councilPublicId}/examiner
    activate Ctrl
    Ctrl->>Svc: getCouncilExaminerBoard(councilPublicId)
    activate Svc

    Svc->>CouncilRepo: findWithDetailsByPublicId(councilPublicId)
    CouncilRepo-->>Svc: Optional of DefenseCouncil
    opt Không tìm thấy Hội đồng
        Svc-->>Ctrl: throw AppException(COUNCIL_NOT_FOUND)
        Ctrl-->>FeSvc: 404 Not Found
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo không tìm thấy / không có quyền
    end

    Note over Svc: Xác định giảng viên đăng nhập (currentTeacher) & kiểm tra tư cách thành viên
    Svc->>MemberRepo: findByCouncilIdAndTeacherId(councilId, teacherId)
    MemberRepo-->>Svc: Optional of DefenseCouncilMember
    opt Không phải thành viên của Hội đồng
        Svc-->>Ctrl: throw AppException(NOT_COUNCIL_MEMBER)
        Ctrl-->>FeSvc: 403 Forbidden
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo không có quyền
    end

    Svc->>MemberRepo: findAllByCouncilIdWithTeacherDetails(councilId)
    MemberRepo-->>Svc: List of DefenseCouncilMember

    Svc->>DefenseRepo: findAllByCouncilIdWithTopicDetails(councilId)
    DefenseRepo-->>Svc: List of DefenseAssignment

    opt Danh sách assignmentIds không rỗng
        Svc->>ExaminerRepo: findAllByDefenseAssignmentIdInWithTeacher(assignmentIds)
        ExaminerRepo-->>Svc: List of ExaminerAssignment
    end

    Svc->>SheetSvc: findSheetsByTopicIds(topicIds, EvaluationType.EXAMINER)
    SheetSvc-->>Svc: List of EvaluationSheet

    Svc->>SheetSvc: findThesisScores(topicIds)
    SheetSvc-->>Svc: List of ThesisScore

    Note over Svc: Tính ineligibleMemberPublicIds (loại GVHD chính/phụ) & cờ canAssignExaminers
    Svc-->>Ctrl: CouncilExaminerBoardResponse
    deactivate Svc
    Ctrl-->>FeSvc: 200 OK (CouncilExaminerBoardResponse)
    deactivate Ctrl
    FeSvc-->>Page: CouncilExaminerBoard
    Page-->>User: Hiển thị bảng phân công GVPB của Hội đồng
```

---

## 3. Sequence 2: Phân công hoặc thay đổi 2 Giảng viên phản biện cho sinh viên

- **Luồng API:** `CouncilExaminerPage` *(qua `CouncilAssignPanel.handleConfirmAndSave` lặp tuần tự từng sinh viên có thay đổi)* $\rightarrow$ `examinerReviewService.assignExaminers(defenseAssignmentPublicId, data)` $\rightarrow$ `PUT /defense-assignment/{defenseAssignmentPublicId}/examiner` $\rightarrow$ `ExaminerReviewController.assignExaminers(defenseAssignmentPublicId, request)` $\rightarrow$ `ExaminerReviewServiceImpl.assignExaminers(defenseAssignmentPublicId, req)`.

```mermaid
sequenceDiagram
    autonumber
    actor User as "Chủ tịch / Thư ký"
    participant Page as "CouncilExaminerPage"
    participant FeSvc as "examinerReviewService"
    participant Ctrl as "ExaminerReviewController"
    participant Svc as "ExaminerReviewServiceImpl"
    participant DefenseRepo as "DefenseAssignmentRepository"
    participant MemberRepo as "DefenseCouncilMemberRepository"
    participant ExaminerRepo as "ExaminerAssignmentRepository"
    participant SheetSvc as "EvaluationSheetManageService"
    participant RoleSvc as "AccountRoleService"
    participant NotifySvc as "NotificationService"

    User->>Page: Chọn GVPB 1, GVPB 2 cho sinh viên & bấm Xác nhận & Gửi
    loop Từng sinh viên có thay đổi trong bảng phân công
        Page->>FeSvc: assignExaminers(defenseAssignmentPublicId, AssignExaminersRequest)
        FeSvc->>Ctrl: PUT /defense-assignment/{defenseAssignmentPublicId}/examiner
        activate Ctrl
        Ctrl->>Svc: assignExaminers(defenseAssignmentPublicId, req)
        activate Svc

        Svc->>DefenseRepo: findByPublicId(defenseAssignmentPublicId)
        DefenseRepo-->>Svc: Optional of DefenseAssignment
        opt Không tìm thấy DefenseAssignment
            Svc-->>Ctrl: throw AppException(DEFENSE_ASSIGNMENT_NOT_FOUND)
            Ctrl-->>FeSvc: 404 Not Found
            FeSvc-->>Page: error
            Page-->>User: Hiển thị thông báo lỗi
        end

        Note over Svc: Kiểm tra quyền Chủ tịch / Thư ký của đúng Hội đồng & trạng thái PUBLISHED
        Svc->>MemberRepo: findByCouncilIdAndTeacherId(councilId, teacherId)
        MemberRepo-->>Svc: Optional of DefenseCouncilMember
        opt Không phải CHAIRPERSON / SECRETARY
            Svc-->>Ctrl: throw AppException(COUNCIL_ROLE_FORBIDDEN)
            Ctrl-->>FeSvc: 403 Forbidden
        end
        opt Council != PUBLISHED hoặc status != ASSIGNED_TO_COUNCIL hoặc stage != STAGE_4_REPORT_APPROVED
            Svc-->>Ctrl: throw AppException(409 Conflict)
            Ctrl-->>FeSvc: 409 Conflict
        end

        Note over Svc: Kiểm tra 2 thành viên thuộc cùng Hội đồng, khác nhau & không trùng GVHD chính/phụ
        Svc->>MemberRepo: findByPublicId(councilMemberPublicId1)
        MemberRepo-->>Svc: member1
        Svc->>MemberRepo: findByPublicId(councilMemberPublicId2)
        MemberRepo-->>Svc: member2
        opt Không thuộc Hội đồng / trùng giảng viên / trùng GVHD
            Svc-->>Ctrl: throw AppException(400 Bad Request)
            Ctrl-->>FeSvc: 400 Bad Request
        end

        Svc->>ExaminerRepo: findAllByDefenseAssignmentIdWithTeacher(assignmentId)
        ExaminerRepo-->>Svc: existingAssignments

        opt Có GVPB cũ bị thay thế (removed không rỗng)
            loop Từng GVPB bị thay trong removed
                Svc->>SheetSvc: hasSubmittedSheet(topicId, teacherId, EvaluationType.EXAMINER)
                SheetSvc-->>Svc: boolean
                opt Đã quyết định != PENDING hoặc đã nộp phiếu chấm
                    Svc-->>Ctrl: throw AppException(EXAMINER_CANNOT_BE_REPLACED)
                    Ctrl-->>FeSvc: 409 Conflict
                end
            end

            loop Từng GVPB bị thay trong removed
                Svc->>SheetSvc: deleteDraftSheet(topicId, teacherId, EvaluationType.EXAMINER)
                SheetSvc-->>Svc: void
            end

            Svc->>ExaminerRepo: deleteAll(removed)
            Svc->>ExaminerRepo: flush()

            loop Kiểm tra thu hồi role EXAMINER cho GVPB bị thay
                Svc->>ExaminerRepo: existsActiveByTeacherId(removedTeacherId, today)
                ExaminerRepo-->>Svc: stillActive
                opt stillActive == false
                    Svc->>RoleSvc: revokeRole(removedAccountId, Role.EXAMINER)
                    RoleSvc-->>Svc: void
                end
            end
        end

        loop Từng GVPB mới trong newlyAssigned
            Svc->>ExaminerRepo: save(ExaminerAssignment)
            ExaminerRepo-->>Svc: Saved ExaminerAssignment
        end

        loop Cả 2 GVPB được phân công (member1, member2)
            Svc->>RoleSvc: grantRole(examinerAccountId, Role.EXAMINER)
            RoleSvc-->>Svc: void
        end

        opt newlyAssigned không rỗng
            loop Từng GVPB mới
                Svc->>NotifySvc: pushNotification(message, examinerAccount)
                NotifySvc-->>Svc: void
            end
            Svc->>NotifySvc: pushNotification(message, studentAccount)
            NotifySvc-->>Svc: void
        end

        Svc-->>Ctrl: void
        deactivate Svc
        Ctrl-->>FeSvc: 200 OK (APIResponse)
        deactivate Ctrl
        FeSvc-->>Page: success
    end
    Note over Page: Invalidate query board & allAssignments để tải lại dữ liệu mới
    Page-->>User: Hiển thị thông báo phân công thành công & cập nhật bảng
```
