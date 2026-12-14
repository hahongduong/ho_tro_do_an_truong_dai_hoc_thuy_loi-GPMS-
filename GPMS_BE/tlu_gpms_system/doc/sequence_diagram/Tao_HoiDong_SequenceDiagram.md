# Thiết kế Sơ đồ tuần tự (Sequence Diagram) — Tính năng Tạo hội đồng bảo vệ

> **Tài liệu tham chiếu:**
> - Sơ đồ lớp: [Tao_HoiDong_ClassDiagram.md](../class_diagram/Tao_HoiDong_ClassDiagram.md)
> - Mã nguồn FE:
>   - [DefenseCouncilPage.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/pages/DefenseCouncilPage.tsx)
>   - [CreateCouncilDialog.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/components/CreateCouncilDialog.tsx)
>   - [useDefenseCouncils.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/hooks/useDefenseCouncils.ts)
>   - [defenseCouncilApi.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/services/defenseCouncilApi.ts)
> - Mã nguồn BE:
>   - [DefenseCouncilController.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/DefenseCouncilController.java)
>   - [DefenseCouncilServiceImpl.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/DefenseCouncilServiceImpl.java)
>   - [DefenseCouncilRepository.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/repository/DefenseCouncilRepository.java)

---

## 1. Đối tượng tham gia (Participants) — Khớp với Class Diagram

| Đối tượng | Stereotype / Vai trò | Nguồn trong Class Diagram & Source Code |
|:---|:---|:---|
| **User** | Actor | Quản trị viên (`ADMIN`) hoặc Trưởng bộ môn (`HEAD_OF_MAJOR`) |
| **DefenseCouncilPage** | `<<boundary>>` (FE) | Page chính Quản lý Hội đồng bảo vệ (mở modal `CreateCouncilDialog` để nhập và gửi form tạo hội đồng) |
| **defenseCouncilApi** | `<<service>>` (FE) | Service gọi API phía Frontend (`createBatch`) |
| **DefenseCouncilController** | `<<controller>>` (BE) | Controller tiếp nhận `POST /defense-council/batch` (`batchCreate`) |
| **DefenseCouncilServiceImpl** | `<<service>>` (BE) | Lớp triển khai `DefenseCouncilService` xử lý nghiệp vụ tạo hàng loạt hội đồng (`batchCreateCouncils`) |
| **SemesterService** | `<<service>>` (BE) | Service liên kết phân giải thực thể `Semester` (`resolveSemesterEntity`) |
| **MajorService** | `<<service>>` (BE) | Service liên kết phân giải thực thể `Major` (`getMajorEntityByIdOrCode`) |
| **DeadlineCheckService** | `<<service>>` (BE) | Service liên kết kiểm tra mốc thời hạn `THANH_LAP_HOI_DONG` (`checkThanhLapHoiDong`) |
| **AuthenticationService** | `<<service>>` (BE) | Service liên kết lấy thông tin tài khoản người tạo (`getAccountInfo`) |
| **DefenseCouncilRepository** | `<<repository>>` (BE) | Repository đếm số hội đồng hiện có, kiểm tra trùng mã và lưu `DefenseCouncil` |

---

## 2. Sequence Diagram: Tạo hàng loạt hội đồng bảo vệ (`POST /defense-council/batch`)

- **Luồng API:** `DefenseCouncilPage` *(qua `CreateCouncilDialog` & `useCreateCouncilBatch`)* $\rightarrow$ `defenseCouncilApi.createBatch(data)` $\rightarrow$ `POST /defense-council/batch` $\rightarrow$ `DefenseCouncilController.batchCreate(request)` $\rightarrow$ `DefenseCouncilServiceImpl.batchCreateCouncils(req)`.

```mermaid
sequenceDiagram
    autonumber
    actor User as "ADMIN / HEAD_OF_MAJOR"
    participant Page as "DefenseCouncilPage"
    participant FeSvc as "defenseCouncilApi"
    participant Ctrl as "DefenseCouncilController"
    participant Svc as "DefenseCouncilServiceImpl"
    participant SemSvc as "SemesterService"
    participant MajorSvc as "MajorService"
    participant DeadlineSvc as "DeadlineCheckService"
    participant AuthSvc as "AuthenticationService"
    participant CouncilRepo as "DefenseCouncilRepository"

    User->>Page: Nhấn "Tạo hội đồng", nhập quantity, startDate, endDate & bấm Lưu
    Note over Page: Validate form (quantity 1..20, endDate >= startDate) & ghép giờ 08:00 / 17:00
    Page->>FeSvc: createBatch(CreateCouncilBatchRequest)
    FeSvc->>Ctrl: POST /defense-council/batch
    activate Ctrl
    Ctrl->>Svc: batchCreateCouncils(request)
    activate Svc

    opt !req.defenseEndTime().isAfter(req.defenseStartTime())
        Svc-->>Ctrl: throw AppException(COUNCIL_DATES_INVALID)
        Ctrl-->>FeSvc: 400 Bad Request
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo lỗi thời gian bảo vệ
    end

    Svc->>SemSvc: resolveSemesterEntity(req.getSemesterIdStr())
    SemSvc-->>Svc: Semester

    Svc->>MajorSvc: getMajorEntityByIdOrCode(req.getMajorIdStr())
    MajorSvc-->>Svc: Major

    Note over Svc: Kiểm tra quyền phạm vi ngành qua MajorScopeResolver.requireAllows(major) (403 nếu ngoài phạm vi)

    Svc->>DeadlineSvc: checkThanhLapHoiDong(semester)
    opt Mốc THANH_LAP_HOI_DONG chưa cấu hình / chưa mở / đã hết hạn
        DeadlineSvc-->>Svc: throw AppException(DEADLINE_NOT_CONFIGURED / NOT_OPEN / EXPIRED)
        Svc-->>Ctrl: propagate AppException
        Ctrl-->>FeSvc: 400 Bad Request / 403 Forbidden
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo ngoài thời hạn thành lập hội đồng
    end
    DeadlineSvc-->>Svc: void

    Svc->>CouncilRepo: countBySemesterIdAndMajorId(semester.getId(), major.getId())
    CouncilRepo-->>Svc: existingCount

    opt req.quantity() <= existingCount
        Svc-->>Ctrl: throw AppException(COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING)
        Ctrl-->>FeSvc: 409 Conflict
        FeSvc-->>Page: error
        Page-->>User: Hiển thị thông báo số lượng phải lớn hơn số hội đồng hiện có
    end

    Svc->>AuthSvc: getAccountInfo()
    AuthSvc-->>Svc: Account (creator)

    Note over Svc: Tính toCreate = req.quantity() - existingCount, cleanMajorCode(major) & extractYear(semester)
    loop i = 1 .. toCreate
        Note over Svc: Sinh code = cleanCode + year + suffix (VD: KTPM202601)
        loop Kiểm tra trùng mã trong học kỳ
            Svc->>CouncilRepo: existsBySemesterIdAndCode(semester.getId(), code)
            CouncilRepo-->>Svc: boolean
        end
        Note over Svc: Sinh name = "HD " + cleanCode + " " + suffix & build DefenseCouncil (status = DRAFT)
        Svc->>CouncilRepo: save(council)
        CouncilRepo-->>Svc: DefenseCouncil
    end

    Note over Svc: Chuyển danh sách DefenseCouncil sang List of DefenseCouncilResponse
    Svc-->>Ctrl: List of DefenseCouncilResponse
    deactivate Svc
    Ctrl-->>FeSvc: 200 OK (APIResponse of List of DefenseCouncilResponse)
    deactivate Ctrl
    FeSvc-->>Page: DefenseCouncil[]
    Note over Page: Toast thành công, invalidate query danh sách hội đồng & đóng modal (chuyển tab Gán GV nếu chọn "Lưu & Gán giảng viên")
    Page-->>User: Hiển thị các hội đồng mới khởi tạo (trạng thái Bản nháp)
```

---

## 3. Đối chiếu tính nhất quán với Class Diagram & Source Code

- **Khớp 100% Participants với [Tao_HoiDong_ClassDiagram.md](../class_diagram/Tao_HoiDong_ClassDiagram.md)**: Toàn bộ 9 lớp/đối tượng hệ thống (`DefenseCouncilPage`, `defenseCouncilApi`, `DefenseCouncilController`, `DefenseCouncilServiceImpl`, `SemesterService`, `MajorService`, `DeadlineCheckService`, `AuthenticationService`, `DefenseCouncilRepository`) đều khớp tên và phương thức với Class Diagram.
- **Khớp luồng gọi thực tế trong code**:
  - FE: [CreateCouncilDialog.tsx](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/components/CreateCouncilDialog.tsx#L76-L95) ghép giờ mặc định `08:00` / `17:00`, gọi `useCreateCouncilBatch()` $\rightarrow$ [defenseCouncilApi.ts](../../../../FE/Graduation-Project-Management-System/Frontend/Lecturer/src/features/department/council_management/services/defenseCouncilApi.ts#L36-L42) (`POST /defense-council/batch`).
  - BE: [DefenseCouncilController.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/controller/DefenseCouncilController.java#L46-L54) gọi `batchCreateCouncils` tại [DefenseCouncilServiceImpl.java](../../src/main/java/com/example/tlu_gpms_system/features/defense/service/impl/DefenseCouncilServiceImpl.java#L132-L193) đúng thứ tự: kiểm tra `defenseEndTime.isAfter(defenseStartTime)`, `resolveSemesterEntity`, `getMajorEntityByIdOrCode`, `MajorScopeResolver.requireAllows`, `checkThanhLapHoiDong`, `countBySemesterIdAndMajorId`, `getAccountInfo`, vòng lặp kiểm tra `existsBySemesterIdAndCode` và `save(council)`.
- **Mã lỗi HTTP khớp `ErrorCode.java`**: `COUNCIL_DATES_INVALID` (400), `DEADLINE_NOT_CONFIGURED` (400), `DEADLINE_NOT_OPEN` / `DEADLINE_EXPIRED` (403), `COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING` (409).
