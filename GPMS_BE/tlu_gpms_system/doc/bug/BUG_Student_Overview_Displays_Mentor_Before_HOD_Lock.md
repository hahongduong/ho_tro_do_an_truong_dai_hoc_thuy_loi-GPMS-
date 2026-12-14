# Báo Cáo Lỗi (Bug Report): Màn hình sinh viên hiển thị GVHD và Đề tài chính thức khi TBM mới duyệt sơ bộ mà chưa chốt danh sách hướng dẫn

## 1. Thông tin chung
- **Phân hệ**: Quản lý đăng ký Giảng viên hướng dẫn (Giai đoạn 1) — Phân hệ Sinh viên & Trưởng bộ môn
- **Màn hình bị ảnh hưởng (FE)**:
  - `Frontend/Student/src/features/registration_management/pages/StudentRegistrationPage.tsx`
  - `Frontend/Student/src/features/registration_management/components/RegistrationOverviewCard.tsx` (Card tổng quan: ô "Giảng viên hướng dẫn" và ô "Đề tài đăng ký")
- **API & File liên quan (BE)**:
  - `GET /api/student/advisor-registrations/overview?semesterPublicId={uuid}`
  - `AdvisorRegistrationController.java` (`getRegistrationOverview`, dòng 85–94)
  - `AdvisorRegistrationServiceImpl.java` (`getRegistrationOverview`, dòng 627–705; `resolveOverviewTopicName`, dòng 712–740)
  - `AdvisorAssignmentServiceImpl.java` (`approveRegistrations`, dòng 368–485; `toggleLockAssignment`, dòng 822–1005)
  - `RegistrationOverviewResponse.java` (DTO trả về của API overview)
  - `Semester.java` (Trường `isAdvisorAssignmentLocked`, dòng 57, 99–101)
- **Mức độ ưu tiên**: **Cao** (Vi phạm nghiệp vụ luồng bảo mật thông tin phân công đồ án: sinh viên thấy thông tin phân công dự thảo trước khi Trưởng bộ môn chốt danh sách chính thức).

---

## 2. Mô tả lỗi (Summary)
Theo quy trình nghiệp vụ Giai đoạn 1 (Đăng ký GVHD):
1. Sinh viên gửi đơn đăng ký GVHD (`status = PENDING`).
2. Giảng viên hướng dẫn duyệt sơ bộ cấp 1 (`status = TEACHER_APPROVED`).
3. Trưởng bộ môn (TBM) thẩm định phân công, có thể duyệt từng đơn (`status = HOD_APPROVED`). Trong quá trình này, TBM có thể thay đổi GVHD, từ chối hoặc hoán đổi giảng viên bất kỳ lúc nào. Danh sách phân công ở bước này vẫn là **dự thảo (chưa chính thức)**.
4. Chỉ khi Trưởng bộ môn bấm **"Chốt danh sách phân công GVHD"** (`toggleLockAssignment` với `isLocked = true` -> `semester.isAdvisorAssignmentLocked = true`), toàn bộ phân công mới chính thức có hiệu lực, đề tài chuyển sang Giai đoạn 2 (`STAGE_2_TOPIC_CONFIRMED`), thông báo được gửi tới sinh viên và sinh viên mới được nhìn thấy thông tin Giảng viên hướng dẫn chính thức và Đề tài đăng ký trên màn hình.

**Hiện trạng lỗi:**
Khi Trưởng bộ môn chỉ mới duyệt đơn của sinh viên (`HOD_APPROVED`) nhưng **CHƯA chốt danh sách phân công GVHD** (`semester.isAdvisorAssignmentLocked == false`), màn hình Đăng ký GVHD của sinh viên đã lập tức hiển thị tên Giảng viên hướng dẫn (`mentorName`) và Đề tài đăng ký (`topicName`) trên Card tổng quan.

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. Sinh viên A gửi đơn đăng ký GVHD cho Giảng viên B trong học kỳ đang mở đợt đăng ký (`status = PENDING`).
2. Giảng viên B phê duyệt đơn của Sinh viên A (`status = TEACHER_APPROVED`).
3. Trưởng bộ môn (TBM) vào màn hình phân công GVHD (`/semesters/{semesterId}/advisor-assignments`), bấm phê duyệt đơn của Sinh viên A (`PUT /semesters/{semesterId}/advisor-assignments/approve` -> đơn chuyển sang `HOD_APPROVED`).
4. **TBM CHƯA bấm nút khóa / chốt danh sách phân công** (`semester.isAdvisorAssignmentLocked` vẫn mang giá trị `false`).
5. Sinh viên A đăng nhập vào cổng Sinh viên, truy cập màn hình **Đăng ký GVHD** (`StudentRegistrationPage.tsx`).
6. Quan sát Card thông tin tổng quan (`RegistrationOverviewCard.tsx`) ở đầu trang:
   - Ô **Giảng viên hướng dẫn**
   - Ô **Đề tài đăng ký**

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **API `GET /api/student/advisor-registrations/overview` khi TBM chưa chốt danh sách** | Trả về `mentorName = "Tên GVHD"` và `topicName = "Tên đề tài"` ngay khi đơn đạt trạng thái `HOD_APPROVED`. | Phải trả về `mentorName = null` và `topicName = null` (chỉ trả tên GVHD và đề tài khi `semester.isAdvisorAssignmentLocked == true`). |
| **Giao diện Sinh viên - Ô "Giảng viên hướng dẫn"** | Hiển thị tên Giảng viên hướng dẫn. | Hiển thị **"Chưa có"**. |
| **Giao diện Sinh viên - Ô "Đề tài đăng ký"** | Hiển thị tên Đề tài đã đăng ký. | Hiển thị **"Chưa có"**. |
| **Tính toàn vẹn nghiệp vụ phân công** | Sinh viên biết trước GVHD dự kiến; nếu sau đó TBM điều chuyển GVHD khác hoặc từ chối, sinh viên sẽ thấy thông tin bị thay đổi đột ngột gây hoang mang. | Đảm bảo tính bảo mật và đúng quy trình: chỉ công bố GVHD chính thức khi TBM đã chốt danh sách toàn kỳ. |

---

## 5. Phân tích nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Kết luận: Đây là lỗi tại Backend (BE)
Frontend (`Frontend/Student`) hoàn toàn thụ động hiển thị dữ liệu nhận về từ API `GET /api/student/advisor-registrations/overview`:
- Tại `StudentRegistrationPage.tsx` (dòng 348–350):
  ```typescript
  const mentor = registrationOverview?.mentorName ?? ''
  const topic = registrationOverview?.topicName ?? ''
  ```
- Sau đó truyền vào `RegistrationOverviewCard.tsx` (dòng 188 và 204):
  ```tsx
  <span title={mentor || 'Chưa có'}>{mentor || 'Chưa có'}</span>
  <span title={topic || 'Chưa có'}>{topic || 'Chưa có'}</span>
  ```
Frontend không tự tính toán hay gán cứng tên GVHD/đề tài. Backend trả về trường `mentorName` và `topicName` có giá trị thì Frontend sẽ hiển thị. Ngoài ra, DTO `RegistrationOverviewResponse` hiện tại của Backend cũng không có trường `isAdvisorAssignmentLocked` để Frontend tự kiểm tra.

### 5.2. Chi tiết lỗi tại Backend (`tlu_gpms_system`)
1. **Tại `AdvisorAssignmentServiceImpl.java` (dòng 467–474)** trong hàm `approveRegistrations`:
   ```java
   // Khi TBM duyệt sơ bộ đơn lẻ:
   thesisTopicService.getTopicBySemesterAndStudent(semester.getId(), studentId)
           .ifPresent(topic -> {
               topic.setLecturer(reg.getLecturer());
               topic.setAdvisorRegistration(reg);
               // Giữ nguyên đề tài tạm thời ở giai đoạn hiện tại (chưa chuyển current_stage)
               topicsToUpdate.add(topic);
           });
   ```
   Backend đã gán ngay `lecturer` vào bản ghi `ThesisTopic` để phục vụ quản lý nội bộ của TBM, dù chưa chốt danh sách (`isAdvisorAssignmentLocked` vẫn là `false`).

2. **Tại `AdvisorRegistrationServiceImpl.java` (dòng 627–660)** trong hàm `getRegistrationOverview`:
   ```java
   @Transactional(readOnly = true)
   public RegistrationOverviewResponse getRegistrationOverview(UUID semesterPublicId) {
       Student student = getCurrentStudent();
       Semester semester = findSemester(semesterPublicId);

       // Bước 3: Lấy đề tài chính thức của sinh viên trong học kỳ.
       Optional<ThesisTopic> topicOptional =
               thesisTopicService.getTopicByStudentIdAndSemesterId(
                       student.getId(),
                       semester.getId()
               );
       String mentorName = null;
       String topicName = null;
       if (topicOptional.isPresent()) {
           ThesisTopic thesisTopic = topicOptional.get();
           if (thesisTopic.getLecturer() != null
                   && thesisTopic.getLecturer().getAccount() != null) {
               Account account = thesisTopic.getLecturer().getAccount();
               String firstName = account.getFirstName() == null ? "" : account.getFirstName();
               String lastName = account.getLastName() == null ? "" : account.getLastName();
               mentorName = (firstName + " " + lastName).trim();
           }
           topicName = resolveOverviewTopicName(thesisTopic, student, semester);
       }
       ...
   ```
   **Điểm mấu chốt**: `getRegistrationOverview` **hoàn toàn bỏ qua việc kiểm tra** `Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked())`. Vì `thesisTopic.getLecturer()` đã được gán ở bước duyệt đơn, Backend lập tức lấy họ tên giảng viên gán vào `mentorName`, đồng thời gọi `resolveOverviewTopicName` (hàm này cũng tìm đơn `HOD_APPROVED` để lấy tên đề tài) gán vào `topicName`. Do đó, `mentorName` và `topicName` bị lộ ra cho sinh viên trước thời điểm được phép.

---

## 6. Đề xuất hướng xử lý (Proposed Solution)

### 6.1. Sửa code tại Backend (`AdvisorRegistrationServiceImpl.java`)
Trong phương thức `getRegistrationOverview(UUID semesterPublicId)`:
- Kiểm tra điều kiện `Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked())`.
- Chỉ khi TBM đã chốt danh sách phân công GVHD (`isAdvisorAssignmentLocked == true`), mới cho phép bóc tách `mentorName` và `topicName` từ `ThesisTopic` (hoặc từ đơn đăng ký).
- Nếu học kỳ chưa chốt danh sách (`isAdvisorAssignmentLocked == false`), giữ nguyên `mentorName = null` và `topicName = null`.

**Đoạn code sửa đổi tham khảo:**
```java
// Bước 3: Lấy đề tài chính thức của sinh viên trong học kỳ nếu TBM đã chốt danh sách.
boolean isAssignmentLocked = Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked());
String mentorName = null;
String topicName = null;

if (isAssignmentLocked && topicOptional.isPresent()) {
    ThesisTopic thesisTopic = topicOptional.get();
    // GVHD chính thức lấy từ ThesisTopic.lecturer.
    if (thesisTopic.getLecturer() != null
            && thesisTopic.getLecturer().getAccount() != null) {
        Account account = thesisTopic.getLecturer().getAccount();
        String firstName = account.getFirstName() == null
                ? ""
                : account.getFirstName();
        String lastName = account.getLastName() == null
                ? ""
                : account.getLastName();
        mentorName = (firstName + " " + lastName).trim();
    }
    // Tên đề tài ưu tiên lấy từ ThesisTopic.name (đã chốt ở GĐ2);
    // nếu chưa chốt chính thức thì fallback sang tên đề tài của đơn đăng ký đã được duyệt.
    topicName = resolveOverviewTopicName(thesisTopic, student, semester);
}
```

### 6.2. Cải tiến DTO `RegistrationOverviewResponse.java` (Khuyến nghị)
Bổ sung thêm trường `Boolean isAssignmentLocked` vào `RegistrationOverviewResponse`:
```java
public class RegistrationOverviewResponse {
    UUID semesterPublicId;
    String mentorName;
    String topicName;
    String deadlineName;
    LocalDateTime deadlineStartDate;
    LocalDateTime deadlineEndDate;
    Boolean deadlineActive;
    String deadlineStatus;
    Boolean isAssignmentLocked; // Cờ báo hiệu TBM đã chốt danh sách phân công hay chưa
}
```
Lợi ích: Frontend có thể dựa vào cờ này để tinh chỉnh trạng thái nút bấm và nhãn hiển thị (ví dụ: khi đơn đã `HOD_APPROVED` nhưng `isAssignmentLocked == false`, nút bấm có thể ghi rõ *"Đang chờ TBM chốt danh sách"* thay vì *"Đã có GVHD"*).

### 6.3. Bổ sung Unit Test (`AdvisorRegistrationServiceImplTest.java`)
Bổ sung test case kiểm tra:
1. Khi học kỳ có `isAdvisorAssignmentLocked = false` và sinh viên đã có đơn `HOD_APPROVED` / `ThesisTopic` đã gán giảng viên:
   - `overview.mentorName()` trả về `null`.
   - `overview.topicName()` trả về `null`.
2. Khi học kỳ có `isAdvisorAssignmentLocked = true` và sinh viên có `ThesisTopic` đã gán giảng viên:
   - `overview.mentorName()` trả về tên giảng viên.
   - `overview.topicName()` trả về tên đề tài.

