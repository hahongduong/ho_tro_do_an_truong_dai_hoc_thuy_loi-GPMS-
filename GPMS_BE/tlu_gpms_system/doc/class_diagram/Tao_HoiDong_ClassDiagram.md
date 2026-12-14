# Class Diagram — Tính năng Tạo hội đồng bảo vệ

Tài liệu này mô tả kiến trúc và luồng xử lý cốt lõi từ **Frontend (FE)** đến **Backend (BE)** cho tính năng **Tạo hội đồng bảo vệ hàng loạt** (`POST /defense-council/batch`), dựa trên mã nguồn thực tế trong dự án.

---

## Phần 1: Danh sách class được xác định

### 1.1. Frontend (FE) — `Frontend/Lecturer`

| Layer | Class Name | Stereotype | Methods liên quan | Vai trò trong tính năng |
|:---|:---|:---|:---|:---|
| FE Page | `DefenseCouncilPage` | `<<boundary>>` | *(Không liệt kê hàm)* | Page chính Quản lý Hội đồng bảo vệ (dành cho `ADMIN` / `HEAD_OF_MAJOR`), nơi người dùng nhấn nút "Tạo hội đồng" để khởi tạo hội đồng mới |
| FE Service | `defenseCouncilApi` | `<<service>>` | `createBatch(data)` | Gọi REST API `POST /defense-council/batch` gửi yêu cầu tạo hàng loạt hội đồng |

---

### 1.2. Backend (BE) — `GPMS_BE/tlu_gpms_system`

| Layer | Class Name | Stereotype | Methods liên quan | Vai trò trong tính năng |
|:---|:---|:---|:---|:---|
| BE Controller | `DefenseCouncilController` | `<<controller>>` | `batchCreate(request)` | Tiếp nhận HTTP `POST /defense-council/batch`, validate DTO đầu vào và ủy quyền cho `DefenseCouncilService` |
| BE Service (Interface) | `DefenseCouncilService` | `<<service>>` | `batchCreateCouncils(request)` | Interface khai báo nghiệp vụ tạo hàng loạt hội đồng bảo vệ |
| BE Service (Impl) | `DefenseCouncilServiceImpl` | `<<service>>` | `batchCreateCouncils(req)` | Kiểm tra tính hợp lệ của khoảng thời gian bảo vệ, kiểm tra quyền/phạm vi ngành và mốc thời hạn, kiểm tra tổng số lượng hội đồng, sinh mã/tên tự động tránh trùng và lưu các hội đồng trạng thái `DRAFT` |
| BE Service (Liên kết) | `SemesterService` | `<<service>>` | `resolveSemesterEntity(semesterIdStr)` | Phân giải thực thể học kỳ (`Semester`) từ `semesterId` truyền lên |
| BE Service (Liên kết) | `MajorService` | `<<service>>` | `getMajorEntityByIdOrCode(idOrCode)` | Phân giải thực thể ngành/bộ môn (`Major`) từ `majorId` hoặc mã ngành |
| BE Service (Liên kết) | `DeadlineCheckService` | `<<service>>` | `checkThanhLapHoiDong(semester)` | Kiểm tra mốc thời hạn `THANH_LAP_HOI_DONG` đã được thiết lập và đang mở trong học kỳ |
| BE Service (Liên kết) | `AuthenticationService` | `<<service>>` | `getAccountInfo()` | Lấy thông tin tài khoản người tạo (`Account`) để gán `createdBy` cho các hội đồng mới |
| BE Repository | `DefenseCouncilRepository` | `<<repository>>` | `countBySemesterIdAndMajorId(semesterId, majorId)`<br>`existsBySemesterIdAndCode(semesterId, code)`<br>`save(entity)` | Đếm số hội đồng hiện có của ngành trong học kỳ, kiểm tra trùng mã hội đồng và lưu thực thể `DefenseCouncil` xuống CSDL |
| DTO | `BatchCreateCouncilRequest` | `<<dto>>` | — | DTO request được `DefenseCouncilController` và `DefenseCouncilService` tiếp nhận khi tạo hàng loạt hội đồng |
| DTO | `DefenseCouncilResponse` | `<<dto>>` | — | DTO response được `DefenseCouncilController` và `DefenseCouncilService` trả về cho danh sách hội đồng vừa tạo |
| Entity | `DefenseCouncil` | `<<entity>>` | — | Thực thể Hội đồng bảo vệ được `DefenseCouncilRepository` trực tiếp quản lý và lưu trữ |

---

## Phần 2: Giải thích luồng xử lý

1. **Người dùng thao tác tại FE Page (`DefenseCouncilPage`)**:
   - Quản trị viên (`ADMIN`) hoặc Trưởng bộ môn (`HEAD_OF_MAJOR`) mở trang `DefenseCouncilPage` (`/department/councils`), chọn năm học, học kỳ, bộ môn và nhấn nút **Tạo hội đồng** để nhập số lượng hội đồng mong muốn cùng khoảng ngày bảo vệ chung (`startDate`, `endDate`) trên modal `CreateCouncilDialog`.
2. **FE Page gọi FE Service (`defenseCouncilApi`)**:
   - Khi người dùng xác nhận lưu, luồng FE (thông qua hook `useCreateCouncilBatch`) gọi `defenseCouncilApi.createBatch(data)` với payload `CreateCouncilBatchRequest` gồm `semesterId`, `majorId`, `quantity`, `defenseStartTime`, `defenseEndTime`.
3. **FE Service gửi HTTP Request đến BE Controller (`DefenseCouncilController`)**:
   - `defenseCouncilApi.createBatch` gửi `HTTP POST /defense-council/batch` đến `DefenseCouncilController.batchCreate(@Valid @RequestBody BatchCreateCouncilRequest request)`.
4. **Controller gọi BE Service (`DefenseCouncilService` / `DefenseCouncilServiceImpl`)**:
   - `DefenseCouncilController.batchCreate` gọi `DefenseCouncilService.batchCreateCouncils(request)`, thực thi tại `DefenseCouncilServiceImpl.batchCreateCouncils(req)`.
5. **Service xử lý nghiệp vụ và gọi các Service liên kết**:
   - Kiểm tra `req.defenseEndTime().isAfter(req.defenseStartTime())`; nếu không hợp lệ thì ném `AppException(ErrorCode.COUNCIL_DATES_INVALID)`.
   - Gọi `SemesterService.resolveSemesterEntity(req.getSemesterIdStr())` để lấy `Semester`.
   - Gọi `MajorService.getMajorEntityByIdOrCode(req.getMajorIdStr())` (qua hàm nội bộ `resolveMajor`) để lấy `Major`.
   - Kiểm tra phạm vi ngành của người dùng hiện tại qua `MajorScopeResolver.requireAllows(major)` *(lớp kiểm tra phân quyền/bảo mật nên không đưa vào sơ đồ)*.
   - Gọi `DeadlineCheckService.checkThanhLapHoiDong(semester)` để đảm bảo mốc thành lập hội đồng đang mở.
   - Truy vấn số hội đồng hiện có qua `DefenseCouncilRepository.countBySemesterIdAndMajorId(semester.getId(), major.getId())`; nếu `req.quantity() <= existingCount` thì ném `AppException(ErrorCode.COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING)`, ngược lại tính số lượng cần tạo thêm `toCreate = req.quantity() - existingCount`.
   - Gọi `AuthenticationService.getAccountInfo()` để lấy tài khoản người tạo (`creator`).
6. **Service tương tác Repository (`DefenseCouncilRepository`) và Entity (`DefenseCouncil`)**:
   - Trong vòng lặp `toCreate` lần: sinh mã hội đồng dạng `<cleanCode><year><suffix>` (ví dụ `KTPM202601`) và tên `"HD " + cleanCode + " " + suffix`, kiểm tra trùng mã bằng `DefenseCouncilRepository.existsBySemesterIdAndCode(semester.getId(), code)`.
   - Khởi tạo entity `DefenseCouncil` với trạng thái mặc định `CouncilStatus.DRAFT` và lưu từng bản ghi qua `DefenseCouncilRepository.save(council)`.
7. **Trả kết quả về FE**:
   - `DefenseCouncilServiceImpl` chuyển các `DefenseCouncil` đã lưu sang `List<DefenseCouncilResponse>` (qua `DefenseCouncilMapping.toResponse`, không đưa mapper vào sơ đồ) và trả về qua `APIResponse<List<DefenseCouncilResponse>>` từ `DefenseCouncilController.batchCreate`.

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
        +createBatch(CreateCouncilBatchRequest data) Promise~DefenseCouncil[]~
    }

    %% ===================== BE CONTROLLER =====================
    class DefenseCouncilController {
        <<controller>>
        +batchCreate(BatchCreateCouncilRequest request) APIResponse~List~DefenseCouncilResponse~~
    }

    %% ===================== BE DTO =====================
    class BatchCreateCouncilRequest {
        <<dto>>
    }

    class DefenseCouncilResponse {
        <<dto>>
    }

    %% ===================== BE SERVICE =====================
    class DefenseCouncilService {
        <<service>>
        +batchCreateCouncils(BatchCreateCouncilRequest request) List~DefenseCouncilResponse~
    }

    class DefenseCouncilServiceImpl {
        <<service>>
        +batchCreateCouncils(BatchCreateCouncilRequest req) List~DefenseCouncilResponse~
    }

    class SemesterService {
        <<service>>
        +resolveSemesterEntity(String semesterIdStr) Semester
    }

    class MajorService {
        <<service>>
        +getMajorEntityByIdOrCode(String idOrCode) Major
    }

    class DeadlineCheckService {
        <<service>>
        +checkThanhLapHoiDong(Semester semester) void
    }

    class AuthenticationService {
        <<service>>
        +getAccountInfo() Account
    }

    %% ===================== BE REPOSITORY =====================
    class DefenseCouncilRepository {
        <<repository>>
        +countBySemesterIdAndMajorId(Long semesterId, Long majorId) int
        +existsBySemesterIdAndCode(Long semesterId, String code) boolean
        +save(DefenseCouncil entity) DefenseCouncil
    }

    %% ===================== BE ENTITY =====================
    class DefenseCouncil {
        <<entity>>
    }

    %% ===== FE -> BE =====
    DefenseCouncilPage ..> defenseCouncilApi : calls
    defenseCouncilApi ..> DefenseCouncilController : HTTP POST /defense-council/batch

    %% ===== CONTROLLER -> SERVICE & DTO =====
    DefenseCouncilController --> DefenseCouncilService : calls
    DefenseCouncilController ..> BatchCreateCouncilRequest : receives
    DefenseCouncilController ..> DefenseCouncilResponse : returns

    %% ===== SERVICE IMPLEMENTATION & DTO =====
    DefenseCouncilService <|.. DefenseCouncilServiceImpl
    DefenseCouncilServiceImpl ..> BatchCreateCouncilRequest : uses
    DefenseCouncilServiceImpl ..> DefenseCouncilResponse : returns

    %% ===== SERVICE -> LINKED SERVICES (X-FLOW) =====
    DefenseCouncilServiceImpl --> SemesterService : resolveSemesterEntity
    DefenseCouncilServiceImpl --> MajorService : getMajorEntityByIdOrCode
    DefenseCouncilServiceImpl --> DeadlineCheckService : checkThanhLapHoiDong
    DefenseCouncilServiceImpl --> AuthenticationService : getAccountInfo

    %% ===== SERVICE -> REPOSITORY =====
    DefenseCouncilServiceImpl --> DefenseCouncilRepository : queries / saves

    %% ===== REPOSITORY -> ENTITY =====
    DefenseCouncilRepository ..> DefenseCouncil : manages
```

---

## Phần 4: Kiểm tra tính chính xác

- [x] **FE chỉ có 1 Page chính duy nhất và không có hàm/thuộc tính**: Chỉ đưa `DefenseCouncilPage` (`<<boundary>>`, không chứa attributes hay methods); đã lược bỏ dialog con `CreateCouncilDialog`, hook `useCreateCouncilBatch` và utility `councilFormatters`.
- [x] **FE Service đúng method được gọi**: Chỉ đưa `defenseCouncilApi` (`<<service>>`) với method `createBatch(data)` gọi endpoint `POST /defense-council/batch`.
- [x] **Controller đúng endpoint của tính năng**: Chỉ đưa `DefenseCouncilController` với method `batchCreate(request)` (`@PostMapping("/defense-council/batch")`).
- [x] **Service và ServiceImpl đúng public method, không có hàm private**: `DefenseCouncilService` và `DefenseCouncilServiceImpl` chỉ liệt kê `batchCreateCouncils`; các hàm `private` trong `DefenseCouncilServiceImpl` (`isInternalTeacher`, `resolveMajor`, `extractYear`, `cleanMajorCode`) đã bị loại bỏ.
- [x] **Service liên kết chính xác theo code thực tế**: Chỉ liệt kê 4 Service liên kết được `batchCreateCouncils` gọi trực tiếp (`SemesterService`, `MajorService`, `DeadlineCheckService`, `AuthenticationService`) cùng đúng các public method được gọi. Đã loại bỏ `MajorScopeResolver` (kiểm tra phạm vi quyền/bảo mật), `DefenseCouncilMapping` (mapper) và `UuidCreator` (thư viện ngoài).
- [x] **Repository chỉ liệt kê repo và method được dùng trực tiếp**: Chỉ giữ `DefenseCouncilRepository` với 3 method thực sự được gọi trong `batchCreateCouncils` (`countBySemesterIdAndMajorId`, `existsBySemesterIdAndCode`, `save`).
- [x] **DTO chỉ giữ class xuất hiện trực tiếp trong chữ ký Controller/Service**: Chỉ giữ `BatchCreateCouncilRequest` và `DefenseCouncilResponse`, không liệt kê `MemberDetailDto` hay `APIResponse`, không có attributes/methods.
- [x] **Entity chỉ vẽ thực thể được Repository trong sơ đồ quản lý trực tiếp**: Chỉ giữ `DefenseCouncil` (do `DefenseCouncilRepository` quản lý trực tiếp), không vẽ thêm `Semester`, `Major` hay `Account` vì Repository của các thực thể này không có mặt trong sơ đồ.
- [x] **Cú pháp Mermaid chuẩn**: Dùng `classDiagram`, không dùng `namespace`/`package`, không có attributes, sử dụng `~...~` cho generic và đầy đủ stereotype bắt buộc.
