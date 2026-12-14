# Thiết kế Sơ đồ tuần tự (Sequence Diagram) - Giai đoạn 1: Đăng ký & Phân công Giảng viên hướng dẫn (GVHD)

> **Tài liệu tham chiếu:**
> - Tài liệu luồng nghiệp vụ: [doc/work_flow/GD1_DKy_PCong_GVHD.md](file:///D:/%C4%90%E1%BB%93%20%C3%A1n/code/BE/GPMS_BE/tlu_gpms_system/doc/work_flow/GD1_DKy_PCong_GVHD.md)
> - Mã nguồn triển khai: [features/registration](file:///D:/%C4%90%E1%BB%93%20%C3%A1n/code/BE/GPMS_BE/tlu_gpms_system/src/main/java/com/example/tlu_gpms_system/features/registration)

---

## 1. Danh sách đối tượng (Participants / Lifelines)

| Định danh trong sơ đồ | Loại đối tượng | Class / Interface trong Source Code | Mô tả chức năng |
|:---|:---|:---|:---|
| **Student** | Actor | Sinh viên | Người đăng nhập nộp/sửa đơn và xem lịch sử kết quả |
| **Teacher** | Actor | Giảng viên hướng dẫn (GVHD) | Người xem danh sách đơn, duyệt tiếp nhận sơ bộ hoặc từ chối |
| **HOD** | Actor | Trưởng bộ môn (`HEAD_OF_MAJOR`) | Người thẩm định, cân bằng tải, chỉ định GV và chốt danh sách |
| **Schedule** | Actor / Timer | `StageDeadlineSchedule` | Cron Job chạy định kỳ mỗi 5 phút quét hạn chót |
| **RegCtrl** | Boundary | `AdvisorRegistrationController` | Endpoint API cho phân hệ Sinh viên (`/api/student/advisor-registrations`) |
| **TeacherCtrl** | Boundary | `TeacherAdvisorRegistrationController` | Endpoint API cho phân hệ Giảng viên (`/api/teacher/advisor-registrations`) |
| **AssignCtrl** | Boundary | `AdvisorAssignmentController` | Endpoint API cho phân hệ Trưởng bộ môn (`/semesters/{id}/advisor-assignments`) |
| **RegService** | Control / Service | `AdvisorRegistrationServiceImpl` | Service xử lý nghiệp vụ đăng ký của Sinh viên |
| **TeacherService** | Control / Service | `TeacherAdvisorRegistrationServiceImpl` | Service xử lý nghiệp vụ duyệt/từ chối của Giảng viên |
| **AssignService** | Control / Service | `AdvisorAssignmentServiceImpl` | Service xử lý phân công, cân bằng tải & chốt danh sách của TBM |
| **TopicService** | Service ngoài | `ThesisTopicService` | Quản lý vòng đời đề tài sinh viên (`thesis_topic`) |
| **DeadlineService** | Service ngoài | `DeadlineCheckService` | Kiểm tra thời hạn mở/đóng cổng đăng ký (`SemesterDeadline`) |
| **AdvisorService** | Service ngoài | `AdvisorService` | Quản lý hạn ngạch `max_students` trong kỳ (`semester_advisor`) |
| **NotifyService** | Service ngoài | `NotificationService` | Đẩy thông báo hệ thống thời gian thực (SSE + DB) |
| **RegRepo** | Repository / DB | `AdvisorRegistrationRepository` | Bảng dữ liệu đơn đăng ký (`advisor_registration`) |
| **SemService** | Service ngoài | `SemesterService` | Quản lý trạng thái và cờ khóa của học kỳ (`semester`) |

---

## 2. Sơ đồ 1: Sinh viên nộp đơn đăng ký GVHD mới (`POST /api/student/advisor-registrations`)

### 2.1. Mô tả luồng hoạt động
1. Sinh viên gửi request nộp đơn kèm `teacherPublicId` và `topicName` (dự kiến/sơ bộ, tùy chọn).
2. `RegService` kiểm tra điều kiện sinh viên:
   - Tài khoản sinh viên đang hoạt động (`status = true`).
   - Học kỳ hiện tại đang diễn ra và chưa bị TBM khóa phân công (`isAdvisorAssignmentLocked == false`).
   - Sinh viên có đề tài đồ án trong kỳ ở mốc `STAGE_1_REGISTERING_ADVISOR` và trạng thái `IN_PROGRESS`.
   - Hạn chót `DANG_KY_GVHD` đang trong thời gian mở (`OPEN`).
   - Kiểm tra quy tắc **1 đơn duy nhất**: Sinh viên chưa từng nộp đơn hoặc đơn gần nhất đã bị `REJECTED`.
3. Kiểm tra chỉ tiêu của Giảng viên (Quota Check):
   - Đếm số suất đã nhận: `occupied = (TEACHER_APPROVED + HOD_APPROVED + ASSIGNED_BY_HOD) + co_lecturer`.
   - Nếu `occupied >= maxStudents` $\rightarrow$ ném lỗi `ADVISOR_QUOTA_EXCEEDED` (chặn nộp).
4. Chuẩn hóa tên đề tài `normalizeTopicName` (loại bỏ khoảng trắng thừa, tối đa 500 ký tự).
5. Tạo bản ghi `AdvisorRegistration` với trạng thái `PENDING`, `submittedAt = now()`.

### 2.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor SV as "Student"
    participant RegCtrl as "AdvisorRegistrationController"
    participant RegService as "AdvisorRegistrationServiceImpl"
    participant TopicService as "ThesisTopicService"
    participant DeadlineService as "DeadlineCheckService"
    participant AdvisorService as "AdvisorService"
    participant RegRepo as "AdvisorRegistrationRepository"

    SV->>RegCtrl: POST /api/student/advisor-registrations<br/>(teacherPublicId, topicName)
    activate RegCtrl
    RegCtrl->>RegService: submit(request)
    activate RegService

    Note over RegService: 1. Kiểm tra tài khoản & cờ khóa học kỳ
    opt Học kỳ đã bị TBM chốt danh sách
        RegService-->>RegCtrl: throw AppException(ASSIGNMENT_ALREADY_LOCKED)
        RegCtrl-->>SV: 400 Bad Request
    end

    Note over RegService: 2. Kiểm tra tư cách làm đồ án
    RegService->>TopicService: getTopicByStudentIdAndSemesterId(studentId, semesterId)
    TopicService-->>RegService: Optional<ThesisTopic>
    opt Không có đề tài hoặc sai mốc/trạng thái
        RegService-->>RegCtrl: throw AppException(FORBIDDEN)
        RegCtrl-->>SV: 403 Forbidden
    end

    Note over RegService: 3. Kiểm tra thời hạn đăng ký
    RegService->>DeadlineService: getDangKyGvhdDeadline(semesterId)
    DeadlineService-->>RegService: SemesterDeadline (start, end)
    opt Deadline chưa mở hoặc đã quá hạn
        RegService-->>RegCtrl: throw AppException(FORBIDDEN)
        RegCtrl-->>SV: 403 Hết hạn đăng ký
    end

    Note over RegService: 4. Kiểm tra lịch sử đơn (Chống trùng lặp)
    RegService->>RegRepo: findHistoryForStudentAndSemester(studentId, semesterId)
    RegRepo-->>RegService: List<AdvisorRegistration>
    opt Đã có đơn chưa bị từ chối
        RegService-->>RegCtrl: throw AppException(RESOURCE_ALREADY_EXISTS)
        RegCtrl-->>SV: 409 Xung đột dữ liệu
    end

    Note over RegService: 5. Kiểm tra chỉ tiêu Giảng viên (Quota Check)
    RegService->>AdvisorService: findSemesterAdvisorByTeacherPublicId(...)
    AdvisorService-->>RegService: SemesterAdvisor (maxStudents)
    RegService->>RegRepo: countOccupiedSlots(semesterId, teacherId, OCCUPYING_STATUSES)
    RegRepo-->>RegService: occupiedSlots
    opt Đã đủ chỉ tiêu (occupied >= maxStudents)
        RegService-->>RegCtrl: throw AppException(ADVISOR_QUOTA_EXCEEDED)
        RegCtrl-->>SV: 400 Giảng viên đã đủ chỉ tiêu
    end

    Note over RegService: 6. Khởi tạo & Lưu đơn đăng ký mới
    RegService->>RegRepo: save(AdvisorRegistration: PENDING, submittedAt = now)
    RegRepo-->>RegService: Saved Entity
    RegService-->>RegCtrl: AdvisorRegistrationResponse
    deactivate RegService
    RegCtrl-->>SV: 200 OK (Đăng ký thành công)
    deactivate RegCtrl
```

---

## 3. Sơ đồ 2: Sinh viên cập nhật đơn khi đang chờ duyệt (`PUT /api/student/advisor-registrations`)

### 3.1. Mô tả luồng hoạt động
1. Sinh viên gửi request cập nhật tên đề tài sơ bộ hoặc thay đổi sang Giảng viên khác khi đơn đang `PENDING`.
2. `RegService` kiểm tra đơn hiện tại phải tồn tại và đang ở trạng thái `PENDING`. Nếu đơn đã được duyệt hoặc từ chối $\rightarrow$ ném `REGISTRATION_STATUS_INVALID`.
3. Kiểm tra hạn chót đăng ký GVHD vẫn còn mở.
4. Kiểm tra chỉ tiêu của Giảng viên mới (loại trừ chính đơn hiện tại để không tự đếm trùng).
5. Cập nhật `lecturer` và `topicName`, lưu DB và trả về kết quả.

### 3.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor SV as "Student"
    participant RegCtrl as "AdvisorRegistrationController"
    participant RegService as "AdvisorRegistrationServiceImpl"
    participant DeadlineService as "DeadlineCheckService"
    participant AdvisorService as "AdvisorService"
    participant RegRepo as "AdvisorRegistrationRepository"

    SV->>RegCtrl: PUT /api/student/advisor-registrations<br/>(semesterPublicId, teacherPublicId, topicName)
    activate RegCtrl
    RegCtrl->>RegService: update(request)
    activate RegService

    RegService->>RegRepo: findHistoryForStudentAndSemester(...)
    RegRepo-->>RegService: latestRegistration

    opt Đơn không ở trạng thái PENDING
        RegService-->>RegCtrl: throw AppException(REGISTRATION_STATUS_INVALID)
        RegCtrl-->>SV: 400 Đơn đã được xử lý, không thể sửa
    end

    RegService->>DeadlineService: getDangKyGvhdDeadline(...)
    opt Đã hết hạn đăng ký
        RegService-->>RegCtrl: throw AppException(FORBIDDEN)
        RegCtrl-->>SV: 403 Hết thời hạn chỉnh sửa
    end

    Note over RegService: Kiểm tra chỉ tiêu GV mới (loại trừ đơn hiện tại)
    RegService->>AdvisorService: findSemesterAdvisorByTeacherPublicId(...)
    AdvisorService-->>RegService: SemesterAdvisor (maxStudents)
    RegService->>RegRepo: countOccupiedSlotsExcludingRegistration(..., currentRegId)
    RegRepo-->>RegService: occupiedSlots

    opt GV mới đã đủ chỉ tiêu
        RegService-->>RegCtrl: throw AppException(ADVISOR_QUOTA_EXCEEDED)
        RegCtrl-->>SV: 400 GV mới đã hết chỉ tiêu
    end

    RegService->>RegRepo: save(registration: setLecturer, setTopicName)
    RegRepo-->>RegService: Saved Entity
    RegService-->>RegCtrl: AdvisorRegistrationResponse
    deactivate RegService
    RegCtrl-->>SV: 200 OK (Cập nhật đơn thành công)
    deactivate RegCtrl
```

---

## 4. Sơ đồ 3: Sinh viên tra cứu lịch sử & bảo vệ dữ liệu dự thảo trước khi chốt danh sách

### 4.1. Mô tả luồng hoạt động
1. Sinh viên gọi API lấy lịch sử đăng ký (`GET /api/student/advisor-registrations`) hoặc đơn hiện tại (`GET /.../current`).
2. `RegService` kiểm tra cờ khóa danh sách của học kỳ: `isLocked = semester.getIsAdvisorAssignmentLocked()`.
3. **Cơ chế lọc & Masking bảo mật dữ liệu dự thảo:**
   - Nếu `isLocked == false` (TBM đang thẩm định nội bộ, chưa chốt):
     - **Ẩn đơn do TBM gán:** Lọc bỏ hoàn toàn các đơn có trạng thái `ASSIGNED_BY_HOD` khỏi kết quả trả về.
     - **Mask trạng thái duyệt Cấp 2:** Đơn có trạng thái `HOD_APPROVED` được mask tạm thời về `TEACHER_APPROVED` (*"GV đã chấp thuận"*).
   - Nếu `isLocked == true` (TBM đã khóa sổ & công bố): Trả về đầy đủ tất cả các đơn đúng với trạng thái thực tế.

### 4.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor SV as "Student"
    participant RegCtrl as "AdvisorRegistrationController"
    participant RegService as "AdvisorRegistrationServiceImpl"
    participant SemService as "SemesterService"
    participant RegRepo as "AdvisorRegistrationRepository"

    SV->>RegCtrl: GET /api/student/advisor-registrations?semesterPublicId={uuid}
    activate RegCtrl
    RegCtrl->>RegService: getRegistrationHistory(semesterPublicId)
    activate RegService

    RegService->>SemService: getSemesterEntity(semesterPublicId)
    SemService-->>RegService: Semester (isAdvisorAssignmentLocked)
    RegService->>RegRepo: findHistoryForStudentAndSemester(studentId, semesterId)
    RegRepo-->>RegService: List<AdvisorRegistration>

    alt TBM CHƯA chốt danh sách (isLocked == false)
        Note over RegService: 1. Lọc bỏ đơn do TBM gán (ASSIGNED_BY_HOD)<br/>2. Mask đơn HOD_APPROVED -> TEACHER_APPROVED
        RegService-->>RegCtrl: List<AdvisorRegistrationResponse> (Đã lọc & Mask)
    else TBM ĐÃ chốt danh sách (isLocked == true)
        Note over RegService: Trả về đầy đủ đúng trạng thái thực tế trong DB
        RegService-->>RegCtrl: List<AdvisorRegistrationResponse> (Nguyên bản)
    end

    deactivate RegService
    RegCtrl-->>SV: 200 OK (Dữ liệu an toàn không rò rỉ dự thảo)
    deactivate RegCtrl
```

---

## 5. Sơ đồ 4: Giảng viên tiếp nhận & Phê duyệt / Từ chối (Cấp 1)

### 5.1. Mô tả luồng hoạt động
1. Giảng viên gửi request duyệt (`approveRegistration`) hoặc từ chối (`rejectRegistration`) đơn của sinh viên.
2. `TeacherService` kiểm tra đơn tồn tại, đúng GV phụ trách, đang `PENDING` và còn trong thời hạn xử lý.
3. **Nếu Chấp thuận (`approveRegistration`):**
   - Kiểm tra Quota: số suất hiện tại + 1 $\le$ `maxStudents`.
   - Cập nhật trạng thái đơn: `TEACHER_APPROVED`, ghi nhận `processedAt = now()`.
   - Gửi thông báo SSE cho sinh viên: *"Đơn đăng ký GVHD của bạn đã được GV chấp thuận sơ bộ..."*.
   - **Tự động từ chối đơn còn lại khi chạm trần chỉ tiêu (`isFullAfterApprove`):**
     - Nếu sau lần duyệt này GV vừa đủ chỉ tiêu (`occupied + 1 >= maxStudents`):
     - Quét tất cả các đơn `PENDING` còn lại gửi đến GV này.
     - Chuyển toàn bộ sang `REJECTED`, ghi `processedAt = now()`.
     - Gửi thông báo SSE cho từng sinh viên: *"Đơn gửi tới GV đã bị từ chối tự động do GV đã đủ chỉ tiêu..."*.
4. **Nếu Từ chối (`rejectRegistration`):**
   - Chuyển trạng thái đơn sang `REJECTED`, ghi `processedAt = now()`.
   - Gửi thông báo SSE cho sinh viên để sinh viên biết nộp đơn cho GV khác.

### 5.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor GV as "Teacher"
    participant TeacherCtrl as "TeacherAdvisorRegistrationController"
    participant TeacherService as "TeacherAdvisorRegistrationServiceImpl"
    participant RegRepo as "AdvisorRegistrationRepository"
    participant NotifyService as "NotificationService"

    alt Giảng viên DUYỆT đơn (Approve)
        GV->>TeacherCtrl: PATCH /api/teacher/advisor-registrations/{id}/approve
        activate TeacherCtrl
        TeacherCtrl->>TeacherService: approveRegistration(publicId)
        activate TeacherService

        Note over TeacherService: Kiểm tra Quota & Deadline
        TeacherService->>RegRepo: countOccupiedSlotsExcludingRegistration(...)
        RegRepo-->>TeacherService: occupiedSlots

        opt Quota đã đầy (occupied >= maxStudents)
            TeacherService-->>TeacherCtrl: throw AppException(ADVISOR_QUOTA_EXCEEDED)
            TeacherCtrl-->>GV: 400 Lỗi đủ chỉ tiêu
        end

        TeacherService->>RegRepo: save(status = TEACHER_APPROVED, processedAt = now)
        TeacherService->>NotifyService: pushNotification("Đơn đã được GV chấp thuận sơ bộ...", studentAccount)

        opt Duyệt xong làm GV vừa chạm trần chỉ tiêu (occupied + 1 >= maxStudents)
            Note over TeacherService: Tự động từ chối các đơn PENDING còn lại của GV này
            TeacherService->>RegRepo: findAllWithDetailsBySemesterIdAndLecturerIdAndStatus(PENDING)
            RegRepo-->>TeacherService: remainingPendingList
            TeacherService->>RegRepo: saveAll(remainingPendingList -> REJECTED)
            loop Gửi thông báo cho từng sinh viên bị từ chối tự động
                TeacherService->>NotifyService: pushNotification("Đơn bị từ chối tự động do GV đủ chỉ tiêu...", studentAccount)
            end
        end

        TeacherService-->>TeacherCtrl: AdvisorRegistrationResponse
        deactivate TeacherService
        TeacherCtrl-->>GV: 200 OK (Duyệt thành công)
        deactivate TeacherCtrl

    else Giảng viên TỪ CHỐI đơn (Reject)
        GV->>TeacherCtrl: PATCH /api/teacher/advisor-registrations/{id}/reject
        activate TeacherCtrl
        TeacherCtrl->>TeacherService: rejectRegistration(publicId)
        activate TeacherService
        TeacherService->>RegRepo: save(status = REJECTED, processedAt = now)
        TeacherService->>NotifyService: pushNotification("Đơn đăng ký của bạn đã bị từ chối...", studentAccount)
        TeacherService-->>TeacherCtrl: AdvisorRegistrationResponse
        deactivate TeacherService
        TeacherCtrl-->>GV: 200 OK (Từ chối thành công)
        deactivate TeacherCtrl
    end
```

---

## 6. Sơ đồ 5: Hệ thống quét và tự động từ chối đơn khi hết hạn đăng ký (Cron Job)

### 6.1. Mô tả luồng hoạt động
1. `StageDeadlineSchedule` chạy nền theo chu kỳ định kỳ (5 phút/lần).
2. Tìm kiếm các học kỳ đang diễn ra (`ONGOING`) có mốc `DANG_KY_GVHD` đã quá hạn (`now > endDate`).
3. Truy vấn tất cả các đơn đăng ký còn ở trạng thái `PENDING` trong học kỳ.
4. Cập nhật hàng loạt sang `REJECTED`, ghi `processedAt = now()`.
5. Đẩy thông báo hệ thống (SSE) cho từng sinh viên: thông báo đơn đã hết hạn mà GV chưa duyệt, sinh viên sẽ được TBM phân công ở Bước 4 (không áp dụng kỷ luật `DISQUALIFIED`).

### 6.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor Cron as "StageDeadlineSchedule (Cron 5m)"
    participant TeacherService as "TeacherAdvisorRegistrationServiceImpl"
    participant SemService as "SemesterService"
    participant DeadlineService as "DeadlineCheckService"
    participant RegRepo as "AdvisorRegistrationRepository"
    participant NotifyService as "NotificationService"

    Cron->>TeacherService: processExpiredAdvisorRegistrationDeadlines()
    activate TeacherService
    TeacherService->>SemService: findOngoingSemesterEntities()
    SemService-->>TeacherService: List<Semester>

    loop Từng học kỳ ONGOING
        TeacherService->>DeadlineService: getDangKyGvhdDeadline(semesterId)
        DeadlineService-->>TeacherService: Optional<SemesterDeadline>

        opt Hạn đăng ký GVHD đã kết thúc (now > endDate)
            TeacherService->>RegRepo: findAllWithDetailsBySemesterIdAndStatus(PENDING)
            RegRepo-->>TeacherService: List<AdvisorRegistration> (pendingList)

            opt Có đơn PENDING bị quá hạn
                Note over TeacherService: Chuyển toàn bộ PENDING -> REJECTED
                TeacherService->>RegRepo: saveAll(pendingList -> REJECTED, processedAt = now)
                
                loop Gửi thông báo cho từng sinh viên
                    TeacherService->>NotifyService: pushNotification("Hạn đăng ký đã kết thúc. Đơn đã tự động chuyển sang từ chối...", studentAccount)
                end
            end
        end
    end
    deactivate TeacherService
```

---

## 7. Sơ đồ 6: Trưởng bộ môn thẩm định, Điều phối cân bằng tải (Cấp 2)

### 7.1. Mô tả luồng hoạt động
1. **TBM Phê duyệt đơn (`approveRegistrations`):**
   - Chỉ áp dụng cho các đơn `TEACHER_APPROVED`.
   - Kiểm tra chỉ tiêu Giảng viên không vượt quá `max_students`.
   - Cập nhật trạng thái `HOD_APPROVED`. Cập nhật liên kết tạm `topic.setLecturer()` và `topic.setAdvisorRegistration()`.
   - Tự động chuyển các đơn `PENDING` khác của cùng sinh viên sang `REJECTED`.
2. **TBM Từ chối đơn (`rejectRegistrations`):**
   - Chuyển đơn `TEACHER_APPROVED` thành `HOD_REJECTED` (không lý do, không gửi thông báo).
   - GV cũ được trả lại 1 suất chỉ tiêu. Hủy liên kết tạm trong `thesis_topic`.
3. **TBM Phân công trực tiếp (`assignAdvisor`):**
   - Áp dụng cho SV chưa có GV nhận (bị từ chối hết hoặc bị TBM từ chối ở bước 2).
   - Kiểm tra Quota GV mới.
   - Tạo bản ghi mới `AdvisorRegistration` với `status = ASSIGNED_BY_HOD` (chép `topicName` từ đơn cũ nếu có, để trống nếu chưa từng có).

### 7.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor TBM as "Head of Major (TBM)"
    participant AssignCtrl as "AdvisorAssignmentController"
    participant AssignService as "AdvisorAssignmentServiceImpl"
    participant TopicService as "ThesisTopicService"
    participant RegRepo as "AdvisorRegistrationRepository"

    alt TBM Duyệt đơn Cấp 2 (Approve)
        TBM->>AssignCtrl: PUT /semesters/{id}/advisor-assignments/approve (registrationPublicIds)
        activate AssignCtrl
        AssignCtrl->>AssignService: approveRegistrations(semesterId, request)
        activate AssignService
        Note over AssignService: Kiểm tra đơn phải là TEACHER_APPROVED & Quota GV
        AssignService->>RegRepo: saveAll(regs -> HOD_APPROVED)
        AssignService->>TopicService: saveAll(topics: lecturer, advisorRegistration)
        AssignService-->>AssignCtrl: void
        deactivate AssignService
        AssignCtrl-->>TBM: 200 OK (Phê duyệt thành công)
        deactivate AssignCtrl

    else TBM Từ chối đơn Cấp 2 (Reject để đổi GV)
        TBM->>AssignCtrl: PUT /semesters/{id}/advisor-assignments/reject (registrationPublicIds)
        activate AssignCtrl
        AssignCtrl->>AssignService: rejectRegistrations(semesterId, request)
        activate AssignService
        Note over AssignService: Chuyển TEACHER_APPROVED -> HOD_REJECTED<br/>(Không gửi thông báo, trả lại chỉ tiêu cho GV)
        AssignService->>RegRepo: saveAll(regs -> HOD_REJECTED)
        AssignService->>TopicService: save(topic: lecturer = null)
        AssignService-->>AssignCtrl: void
        deactivate AssignService
        AssignCtrl-->>TBM: 200 OK (Từ chối thành công)
        deactivate AssignCtrl

    else TBM Phân công GV mới (Assign)
        TBM->>AssignCtrl: POST /semesters/{id}/advisor-assignments/assign (studentPublicIds, teacherPublicId)
        activate AssignCtrl
        AssignCtrl->>AssignService: assignAdvisor(semesterId, request)
        activate AssignService
        Note over AssignService: Tạo đơn mới ASSIGNED_BY_HOD, chép topic_name cũ
        AssignService->>RegRepo: saveAll(newRegs: ASSIGNED_BY_HOD)
        AssignService-->>AssignCtrl: void
        deactivate AssignService
        AssignCtrl-->>TBM: 200 OK (Phân công thành công)
        deactivate AssignCtrl
    end
```

---

## 8. Sơ đồ 7: Trưởng bộ môn Khóa / Chốt danh sách phân công chính thức toàn khóa (`PUT /lock-status`)

### 8.1. Mô tả luồng hoạt động
1. TBM gửi yêu cầu khóa/chốt danh sách (`isLocked = true`).
2. **Kiểm tra điều kiện tiên quyết (Chặn lỗi):**
   - Không còn bất kỳ đơn nào ở trạng thái `PENDING` trong ngành phụ trách $\rightarrow$ nếu còn ném `PENDING_REGISTRATIONS_REMAIN`.
   - 100% sinh viên làm đồ án trong ngành phải có đơn hiệu lực (`TEACHER_APPROVED`, `HOD_APPROVED`, `ASSIGNED_BY_HOD`) $\rightarrow$ nếu còn sinh viên `UNASSIGNED` ném `UNASSIGNED_STUDENTS_REMAIN`.
3. **Thực thi chốt chính thức:**
   - Chuyển tất cả đơn `TEACHER_APPROVED` thành `HOD_APPROVED`.
   - Giữ nguyên trạng thái các đơn `ASSIGNED_BY_HOD`.
   - Cập nhật chính thức vào `thesis_topic` cho từng sinh viên: gán `lecturer`, `advisorRegistration`, `coLecturer`, đồng bộ tên đề tài dự kiến sang `name`.
   - **Chuyển mốc tiến trình đồ án:** `current_stage = ThesisStage.STAGE_2_TOPIC_CONFIRMED` (chính thức hoàn thành Giai đoạn 1 và mở quyền vào Giai đoạn 2).
   - Đặt cờ khóa: `semester.isAdvisorAssignmentLocked = true`, ghi nhận thời gian và người khóa.
4. **Phát thông báo sự kiện đồng loạt:**
   - Đẩy thông báo cá nhân cho từng sinh viên: thông báo danh sách đã chốt và tên GVHD được phân công.
   - Gom danh sách sinh viên theo từng Giảng viên hướng dẫn chính và gửi thông báo tổng hợp.
   - Gom danh sách sinh viên theo từng Giảng viên đồng hướng dẫn và gửi thông báo tổng hợp.

### 8.2. Biểu đồ Sequence Diagram

```mermaid
sequenceDiagram
    autonumber
    actor TBM as "Head of Major (TBM)"
    participant AssignCtrl as "AdvisorAssignmentController"
    participant AssignService as "AdvisorAssignmentServiceImpl"
    participant RegRepo as "AdvisorRegistrationRepository"
    participant TopicService as "ThesisTopicService"
    participant SemService as "SemesterService"
    participant NotifyService as "NotificationService"

    TBM->>AssignCtrl: PUT /semesters/{id}/advisor-assignments/lock-status<br/>(isLocked = true)
    activate AssignCtrl
    AssignCtrl->>AssignService: toggleLockAssignment(semesterId, request)
    activate AssignService

    Note over AssignService: 1. Kiểm tra sạch đơn PENDING
    AssignService->>RegRepo: findAllWithDetailsBySemesterId(semesterId)
    RegRepo-->>AssignService: allRegistrations
    opt Còn đơn PENDING
        AssignService-->>AssignCtrl: throw AppException(PENDING_REGISTRATIONS_REMAIN)
        AssignCtrl-->>TBM: 400 Còn đơn chưa được xử lý
    end

    Note over AssignService: 2. Kiểm tra 100% sinh viên có GVHD
    AssignService->>TopicService: getTopicsInSemesterWithDetails(semesterId)
    TopicService-->>AssignService: allTopics
    opt Có sinh viên chưa được gán GV
        AssignService-->>AssignCtrl: throw AppException(UNASSIGNED_STUDENTS_REMAIN)
        AssignCtrl-->>TBM: 400 Còn sinh viên chưa có GVHD
    end

    Note over AssignService: 3. Chốt đơn & Đồng bộ sang thesis_topic
    AssignService->>RegRepo: saveAll(TEACHER_APPROVED -> HOD_APPROVED)
    AssignService->>TopicService: saveAll(topics: lecturer, coLecturer, stage = STAGE_2_TOPIC_CONFIRMED)

    Note over AssignService: 4. Cập nhật cờ khóa học kỳ
    AssignService->>SemService: saveSemesterEntity(isAdvisorAssignmentLocked = true, lockedAt = now)

    Note over AssignService: 5. Gửi thông báo SSE đồng loạt
    loop Từng sinh viên
        AssignService->>NotifyService: pushNotification("Danh sách phân công GVHD đã được chốt. Bạn đã được phân công GVHD...", studentAccount)
    end
    loop Từng GVHD chính (Gom nhóm sinh viên)
        AssignService->>NotifyService: pushNotification("Bạn được phân công hướng dẫn N sinh viên: ...", teacherMainAccount)
    end
    loop Từng GV đồng hướng dẫn (Gom nhóm sinh viên)
        AssignService->>NotifyService: pushNotification("Bạn được phân công đồng hướng dẫn N sinh viên: ...", teacherCoAccount)
    end

    AssignService-->>AssignCtrl: void
    deactivate AssignService
    AssignCtrl-->>TBM: 200 OK (Khóa & công bố danh sách phân công GVHD thành công)
    deactivate AssignCtrl
```
