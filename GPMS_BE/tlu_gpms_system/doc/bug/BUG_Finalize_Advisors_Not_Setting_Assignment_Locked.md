# Tài liệu sửa lỗi (Bug & Fix Guide): `POST /api/advisors/finalize` chưa đồng bộ `isAssignmentLocked = true` khiến màn hình Sinh viên không hiển thị GVHD 1 & GVHD 2

## 1. Thông tin chung
- **Phân hệ**: Phân công & Đăng ký Giảng viên hướng dẫn (Giai đoạn 1) — Phía Trưởng bộ môn (TBM) & Sinh viên
- **Màn hình bị ảnh hưởng (FE)**:
  - `Frontend/Student/src/features/registration_management/pages/StudentRegistrationPage.tsx`
  - `Frontend/Student/src/features/registration_management/components/RegistrationOverviewCard.tsx`
- **API & File liên quan (BE - `tlu_gpms_system`)**:
  - `POST /api/advisors/finalize` (`/semesters/{semesterId}/advisors/finalize`) — `AdvisorController.java` (dòng 127–142)
  - `PUT /semesters/{semesterId}/advisor-assignments/lock-status` — `AdvisorAssignmentController.java` (dòng 149–152)
  - `GET /api/student/advisor-registrations/overview?semesterPublicId={uuid}` — `AdvisorRegistrationServiceImpl.java` (`getRegistrationOverview`, dòng 677–753; `isAssignmentLocked`, dòng 402–405)
  - `AdvisorAssignmentServiceImpl.java` (`toggleLockAssignment`, dòng 879–1085; `finalizeSupervisors`, dòng 1176–1249)
  - `AdvisorAssignmentLockServiceImpl.java` (`isLocked`, dòng 23–28)
  - `Semester.java` (cột `is_advisor_assignment_locked`, dòng 56–64)
- **Mức độ ưu tiên**: **Cao** (Sinh viên đã được TBM chốt danh sách phân công và đã có đủ 2 GVHD trên `thesis_topic`, nhưng màn hình Đăng ký GVHD vẫn hiển thị `"Chưa có"`).

---

## 2. Hiện tượng thực tế & Bằng chứng Network

Sau khi TBM bấm **Chốt danh sách phân công GVHD** (`POST /api/advisors/finalize`):
- Ở màn hình **Đề cương** của sinh viên (`GET /topic/my-title-history`, `GET /outline/my-outline`), thông tin **2 giảng viên hướng dẫn** (`lecturerName`, `coLecturerName`) đã hiển thị bình thường (chứng tỏ `thesis_topic` đã được gán `lecturer_id`, `co_lecturer_id` và đẩy lên `STAGE_2_TOPIC_CONFIRMED`).
- Tuy nhiên, ở màn hình **Đăng ký GVHD**, API `GET /api/student/advisor-registrations/overview` vẫn trả về:
  ```json
  {
    "code": 1000,
    "data": {
      "semesterPublicId": "01a225e9-1758-7218-a3f1-43ba2d3fa76c",
      "mentorName": null,
      "coMentorName": null,
      "topicName": null,
      "deadlineName": "Đăng kí giáo viên hướng dẫn",
      "deadlineStartDate": "2026-11-29T00:00:00",
      "deadlineEndDate": "2026-11-29T13:16:00",
      "deadlineActive": true,
      "deadlineStatus": "CLOSED",
      "isAssignmentLocked": false,
      "assignmentLocked": false
    }
  }
  ```
- Vì `isAssignmentLocked` là `false` và `mentorName`, `coMentorName` đều là `null`, giao diện FE hiển thị `"Chưa có"` ở **Giảng viên hướng dẫn 1** và `"-"` ở **Giảng viên hướng dẫn 2**.

---

## 3. Phân tích nguyên nhân gốc rễ (Root Cause Analysis)

### 3.1. Điều kiện trả `mentorName` / `coMentorName` ở `AdvisorRegistrationServiceImpl.java`
Tại `AdvisorRegistrationServiceImpl.java` (dòng 688–701):
```java
boolean isAssignmentLocked = isAssignmentLocked(semester, student);
String mentorName = null;
String coMentorName = null;
String topicName = null;
if (isAssignmentLocked && topicOptional.isPresent()) {
    ThesisTopic thesisTopic = topicOptional.get();
    mentorName = formatTeacherName(thesisTopic.getLecturer());
    coMentorName = formatTeacherName(thesisTopic.getCoLecturer());
    topicName = resolveOverviewTopicName(thesisTopic, student, semester);
}
```
Và tại dòng 402–405:
```java
private boolean isAssignmentLocked(Semester semester, Student student) {
    Long majorId = student != null && student.getMajor() != null ? student.getMajor().getId() : null;
    return advisorAssignmentLockService.isLocked(semester.getId(), majorId);
}
```
Trong `AdvisorAssignmentLockServiceImpl.java` (dòng 23–28):
```java
public boolean isLocked(Long semesterId, Long majorId) {
    if (semesterId == null || majorId == null) {
        return false;
    }
    return lockRepository.existsBySemesterIdAndMajorId(semesterId, majorId);
}
```
Như vậy, `getRegistrationOverview` phụ thuộc hoàn toàn vào bảng `advisor_assignment_lock` (theo cặp `semester_id` + `major_id` của sinh viên) để quyết định `isAssignmentLocked` là `true` hay `false`.

### 3.2. Các điểm hở khiến `isAssignmentLocked` vẫn trả về `false` sau khi TBM gọi `POST /api/advisors/finalize`

1. **`POST /api/advisors/finalize` (`finalizeSupervisors`) không đồng bộ cột `Semester.isAdvisorAssignmentLocked` và có thể bỏ sót `AdvisorAssignmentLock` theo ngành**:
   - Phía FE TBM (`SupervisorAssignmentPage.tsx`), khi bấm chốt danh sách, FE chỉ gọi **`POST /api/advisors/finalize`** (chứ không gọi `PUT /semesters/{semesterId}/advisor-assignments/lock-status` với `{ isLocked: true }`).
   - Tại `AdvisorAssignmentServiceImpl.java`:
     - Trong `finalizeSupervisors` (dòng 1180–1188):
       ```java
       List<ThesisTopic> scopeTopics = thesisTopicService.getTopicsInSemesterWithDetails(semester.getId()).stream()
               .filter(t -> isStudentInScope(t.getStudent(), scope))
               .toList();
       Set<Long> targetMajorIds = resolveTargetMajorIds(scope, scopeTopics);
       if (targetMajorIds.isEmpty()
               || !findLocksByMajorId(semester.getId(), targetMajorIds).keySet().containsAll(targetMajorIds)) {
           toggleLockAssignment(semesterIdStr, ToggleLockAssignmentRequest.builder().isLocked(true).build());
       }
       ```
     - Trong `toggleLockAssignment` (dòng 1060–1076):
       ```java
       Map<Long, Major> majorById = myTopics.stream()
               .map(t -> t.getStudent().getMajor())
               .collect(Collectors.toMap(Major::getId, Function.identity(), (a, b) -> a));
       ...
       List<AdvisorAssignmentLock> newLocks = toLockMajorIds.stream()
               .map(majorById::get)
               .filter(Objects::nonNull)
               .map(major -> AdvisorAssignmentLock.builder()...)
               .toList();
       advisorAssignmentLockRepository.saveAll(newLocks);
       ```
     - **Các lỗi tiềm ẩn tại đây:**
       1. Nếu môi trường BE đang chạy chưa có đoạn gọi `toggleLockAssignment(isLocked = true)` bên trong `finalizeSupervisors` (bản cũ chỉ tạo/cập nhật `ThesisTopic`), thì khi gọi `POST /api/advisors/finalize`, bảng `advisor_assignment_lock` và `semester.is_advisor_assignment_locked` đều chưa được bật.
       2. Trong `toggleLockAssignment`, nếu một ngành thuộc `scope.majorIds()` chưa có sinh viên trong `myTopics` lúc khóa, `majorById.get(majorId)` trả `null` và bị `.filter(Objects::nonNull)` bỏ qua — dẫn đến thiếu bản ghi `AdvisorAssignmentLock` cho ngành đó.
       3. Nếu sinh viên có `student.getMajor() == null`, `isStudentInScope` bỏ qua sinh viên đó khi tạo `AdvisorAssignmentLock`, và `AdvisorAssignmentLockServiceImpl.isLocked(semesterId, null)` luôn trả về `false`.
       4. Cột `semester.is_advisor_assignment_locked` (cùng `advisor_assignment_locked_at`, `advisor_assignment_locked_by`) trong bảng `semester` không được cập nhật khi `toggleLockAssignment` / `finalizeSupervisors` thực thi.
       5. Nếu TBM từng khóa (tạo `ThesisTopic` lên `STAGE_2_TOPIC_CONFIRMED`), rồi mở khóa (`toggleLockAssignment(false)` xóa `AdvisorAssignmentLock`), hoặc có sinh viên mới / lệch phạm vi ngành (`scope` của TBM khác với ngành của sinh viên), thì `advisor_assignment_lock` không khớp ngành của sinh viên dù `finalizeSupervisors` đã chạy.

---

## 4. Hướng dẫn chi tiết cách cập nhật phía Backend (`tlu_gpms_system`)

### Bước 1: Đảm bảo `finalizeSupervisors` luôn bật khóa đầy đủ (`AdvisorAssignmentLock` + `Semester.isAdvisorAssignmentLocked`)

Tại **`AdvisorAssignmentServiceImpl.java`**:

1. **Trong `toggleLockAssignment(String semesterIdStr, ToggleLockAssignmentRequest request)`**:
   - Khi `isLocked == true`:
     - Lấy `Major` trực tiếp từ repository/service quản lý ngành (ví dụ inject thêm `MajorRepository` hoặc dùng `MajorService` hiện có để lấy danh sách `Major` theo `toLockMajorIds`) thay vì phụ thuộc `majorById` trích từ `myTopics`, để không bị sót ngành nào trong `toLockMajorIds`.
     - Đồng bộ cập nhật trên `Semester` (inject thêm `SemesterRepository` hoặc gọi `semesterService` lưu lại):
       ```java
       semester.setIsAdvisorAssignmentLocked(true);
       semester.setAdvisorAssignmentLockedAt(now);
       semester.setAdvisorAssignmentLockedBy(currentAccount);
       semesterRepository.save(semester); // hoặc lưu qua semesterService
       ```
   - Khi `isLocked == false`:
     - Sau khi xóa `toUnlock` khỏi `advisorAssignmentLockRepository`, kiểm tra nếu học kỳ không còn bản ghi `AdvisorAssignmentLock` nào thì reset:
       ```java
       if (advisorAssignmentLockRepository.findAllWithDetailsBySemesterId(semester.getId()).isEmpty()) {
           semester.setIsAdvisorAssignmentLocked(false);
           semester.setAdvisorAssignmentLockedAt(null);
           semester.setAdvisorAssignmentLockedBy(null);
           semesterRepository.save(semester);
       }
       ```

2. **Trong `finalizeSupervisors(String semesterIdStr)`**:
   - Không bỏ qua bước khóa nếu còn bất kỳ ngành nào trong `targetMajorIds` chưa có `AdvisorAssignmentLock` (và đảm bảo chạy `toggleLockAssignment(..., isLocked = true)` hoặc tự ghi `AdvisorAssignmentLock` cho các ngành chưa khóa).
   - Nếu `semester.getIsAdvisorAssignmentLocked()` vẫn là `false` sau khi tất cả ngành trong `scope` đã có `AdvisorAssignmentLock`, cập nhật `semester.setIsAdvisorAssignmentLocked(true)` (cùng `lockedAt`, `lockedBy`).
   - Ngoài ra, kiểm tra trường hợp `approvedRegs` tạo `ThesisTopic` mới ở dòng 1216: hiện tại dòng 1216 đang đặt `.currentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED)`, nên đồng bộ thành `ThesisStage.STAGE_2_TOPIC_CONFIRMED` giống nhánh `else` (dòng 1239) và nhánh `toggleLockAssignment` (dòng 990), đồng thời gán cả `coLecturer` nếu có.

**Đoạn code tham khảo cập nhật cho `finalizeSupervisors` & `toggleLockAssignment`:**

```java
// Trong toggleLockAssignment (nhánh isLocked == true), thay cách lấy Major từ myTopics bằng MajorRepository:
List<Major> majorsToLock = majorRepository.findAllById(toLockMajorIds);
LocalDateTime now = LocalDateTime.now();
List<AdvisorAssignmentLock> newLocks = majorsToLock.stream()
        .map(major -> AdvisorAssignmentLock.builder()
                .semester(semester)
                .major(major)
                .lockedAt(now)
                .lockedBy(currentAccount)
                .build())
        .toList();
advisorAssignmentLockRepository.saveAll(newLocks);

// Đồng bộ cột trên Semester để các nơi đọc semester.getIsAdvisorAssignmentLocked() luôn nhất quán:
semester.setIsAdvisorAssignmentLocked(true);
semester.setAdvisorAssignmentLockedAt(now);
semester.setAdvisorAssignmentLockedBy(currentAccount);
```

```java
// Trong finalizeSupervisors(String semesterIdStr):
// Sau khi kiểm tra targetMajorIds và gọi toggleLockAssignment(..., true) khi thiếu lock:
if (!Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked())) {
    Account currentAccount = authenticationService.getAccountInfo();
    semester.setIsAdvisorAssignmentLocked(true);
    semester.setAdvisorAssignmentLockedAt(LocalDateTime.now());
    semester.setAdvisorAssignmentLockedBy(currentAccount);
}
```

### Bước 2: Kiểm tra nhất quán tại `AdvisorRegistrationServiceImpl.isAssignmentLocked`

Tại **`AdvisorRegistrationServiceImpl.java`** (dòng 402–405):

```java
private boolean isAssignmentLocked(Semester semester, Student student) {
    Long majorId = student != null && student.getMajor() != null
            ? student.getMajor().getId()
            : null;
    if (majorId != null && advisorAssignmentLockService.isLocked(semester.getId(), majorId)) {
        return true;
    }
    // Fallback an toàn khi student.getMajor() == null hoặc dữ liệu cũ chỉ set cờ trên Semester:
    return majorId == null && Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked());
}
```

> **Lưu ý quan trọng:**
> - Nếu `majorId != null`, vẫn ưu tiên kiểm tra `advisorAssignmentLockService.isLocked(semester.getId(), majorId)` để giữ đúng nghiệp vụ **khóa/mở khóa độc lập theo từng ngành** (tránh trường hợp ngành A đã chốt làm ngành B chưa chốt cũng bị lộ thông tin).
> - Khi `majorId == null`, fallback sang `Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked())` để sinh viên không bị kẹt `isAssignmentLocked = false` mãi mãi.

### Bước 3: Đồng bộ bản build Backend & kiểm tra DB hiện tại

1. **Rebuild và khởi động lại Backend (`tlu_gpms_system`)** sau khi sửa code (lưu ý nếu đang chạy file `.jar` hoặc IDE chưa restart, server có thể đang chạy bản cũ chưa có logic lock trong `POST /api/advisors/finalize`).
2. **Kiểm tra dữ liệu đang test trong DB** (với `semesterId` tương ứng `01a225e9-1758-7218-a3f1-43ba2d3fa76c`):
   - Kiểm tra bảng `advisor_assignment_lock` xem đã có bản ghi ứng với `semester_id` và `major_id` của sinh viên chưa.
   - Kiểm tra bảng `student` xem cột `major_id` của sinh viên đang test có bị `NULL` hoặc khác ngành của TBM vừa chốt hay không.
   - Kiểm tra bảng `semester` xem `is_advisor_assignment_locked` đang là `0`/`false` hay `1`/`true`.
3. Nếu TBM bấm chốt lại ở môi trường test, có thể mở khóa rồi chốt lại (hoặc gọi `POST /api/advisors/finalize`) sau khi restart BE để tạo bản ghi `advisor_assignment_lock`.

---

## 5. Checklist Unit Test cần bổ sung/kiểm tra (Backend)

1. **`AdvisorAssignmentServiceImplTest.java`**:
   - Test `finalizeSupervisors(semesterId)` khi chưa chốt danh sách:
     - Gọi `toggleLockAssignment` với `isLocked = true`.
     - Lưu bản ghi `AdvisorAssignmentLock` vào `advisorAssignmentLockRepository` cho toàn bộ ngành trong `targetMajorIds`.
     - Set `semester.getIsAdvisorAssignmentLocked()` thành `true`.
   - Test `finalizeSupervisors(semesterId)` khi `AdvisorAssignmentLock` đã tồn tại nhưng `semester.isAdvisorAssignmentLocked == false`: vẫn đồng bộ `semester.isAdvisorAssignmentLocked = true`.
2. **`AdvisorRegistrationServiceImplTest.java`**:
   - Test `getRegistrationOverview` sau khi `finalizeSupervisors` đã khóa ngành của sinh viên:
     - `isAssignmentLocked` trả `true`.
     - `mentorName` trả tên GVHD chính (`ThesisTopic.lecturer`), `coMentorName` trả tên GVHD phụ (`ThesisTopic.coLecturer`).
   - Test `getRegistrationOverview` khi `student.getMajor() == null` nhưng `semester.isAdvisorAssignmentLocked == true`:
     - `isAssignmentLocked` vẫn trả `true` và hiển thị đủ `mentorName`, `coMentorName`.
