# Báo Cáo Lỗi (Bug Report): Bảng lịch sử đăng ký GVHD của sinh viên lộ trạng thái `HOD_APPROVED` và đơn gán `ASSIGNED_BY_HOD` trước khi Trưởng bộ môn chốt danh sách

## 1. Thông tin chung
- **Phân hệ**: Quản lý đăng ký Giảng viên hướng dẫn (Giai đoạn 1) — Phân hệ Sinh viên & Phân hệ Trưởng bộ môn
- **Màn hình bị ảnh hưởng (FE)**:
  - `Frontend/Student/src/features/registration_management/pages/StudentRegistrationPage.tsx`
  - `Frontend/Student/src/features/registration_management/components/RegistrationHistoryTable.tsx` (Bảng Lịch sử đăng ký)
- **API & File liên quan (BE)**:
  - `GET /api/student/advisor-registrations?semesterPublicId={uuid}` (API lấy lịch sử đăng ký của sinh viên)
  - `GET /api/student/advisor-registrations/current` (API lấy đơn đăng ký mới nhất)
  - `AdvisorRegistrationController.java` (`getHistory`, dòng 31–39; `getCurrent`, dòng 42–49)
  - `AdvisorRegistrationServiceImpl.java` (`getRegistrationHistory`, dòng 105–118; `getCurrentRegistration`, dòng 83–96; `findLatestRegistration`, dòng 441–454)
  - `AdvisorAssignmentServiceImpl.java` (`approveRegistrations`, dòng 368–485; `assignAdvisor`, dòng 542–635; `assignStudent`, dòng 1115–1215; `toggleLockAssignment`, dòng 822–1005)
  - `Semester.java` (Cờ `isAdvisorAssignmentLocked`, dòng 57)
- **Mức độ ưu tiên**: **Cao** (Vi phạm nghiêm trọng nguyên tắc bảo mật và luồng thẩm định phân công: làm rò rỉ kết quả phân công dự thảo của Trưởng bộ môn cho sinh viên trước khi công bố chính thức).

---

## 2. Mô tả lỗi (Summary)
Theo quy trình nghiệp vụ Giai đoạn 1 (Đăng ký GVHD):
Trong quá trình Trưởng bộ môn (TBM) thẩm định và phân công GVHD, toàn bộ thao tác của TBM (duyệt đơn của sinh viên hoặc trực tiếp gán GV cho sinh viên) mang tính chất **dự thảo nội bộ**. TBM hoàn toàn có thể thay đổi giảng viên, hoán đổi sinh viên hoặc từ chối trước khi chốt.

Chỉ khi TBM thực hiện **Chốt danh sách phân công GVHD** (`toggleLockAssignment` với `isLocked = true` -> `semester.isAdvisorAssignmentLocked = true`), danh sách mới có hiệu lực chính thức và được công bố cho sinh viên.

Hiện tại, bảng **Lịch sử đăng ký** bên màn hình sinh viên đang gặp 2 lỗi rò rỉ dữ liệu khi TBM **chưa chốt danh sách** (`semester.isAdvisorAssignmentLocked == false`):

1. **Trường hợp 1 (TH1 - Đơn được GV duyệt cấp 1 rồi TBM duyệt)**:
   - Khi TBM duyệt đơn (`approveRegistrations`), trạng thái đơn trong DB bị chuyển ngay thành `HOD_APPROVED`.
   - Sinh viên mở màn hình lịch sử thấy ngay trạng thái là **"Đã duyệt"** (`HOD_APPROVED`).
   - **Yêu cầu đúng**: Khi TBM chưa chốt danh sách, trạng thái đơn hiển thị với sinh viên vẫn phải là **"Chờ duyệt"** (GVHD đã duyệt - `TEACHER_APPROVED`). Chỉ khi TBM bấm chốt danh sách thì trạng thái mới được cập nhật từ `TEACHER_APPROVED` sang `HOD_APPROVED`.

2. **Trường hợp 2 (TH2 - Sinh viên được TBM trực tiếp gán GVHD)**:
   - Khi TBM gán giảng viên cho sinh viên (`assignAdvisor` / `assignStudent`), Backend tạo ngay bản ghi mới có `status = ASSIGNED_BY_HOD` và chuyển các đơn `PENDING` cũ sang `REJECTED`.
   - Sinh viên mở màn hình lịch sử thấy ngay đơn phân công với tên giảng viên được gán và trạng thái **"Được phân công"** (`ASSIGNED_BY_HOD`).
   - **Yêu cầu đúng**: Bên sinh viên **KHÔNG ĐƯỢC HIỂN THỊ** đơn do TBM gán khi chưa chốt danh sách. Sau khi TBM chốt danh sách (`isAdvisorAssignmentLocked == true`), đơn gán đó mới được hiển thị.

---

## 3. Các bước tái hiện (Steps to Reproduce)

### 3.1. Tái hiện TH1 (Duyệt đơn nhưng chưa chốt)
1. Sinh viên A gửi đơn đăng ký cho Giảng viên B (`status = PENDING`).
2. Giảng viên B duyệt đơn của Sinh viên A (`status = TEACHER_APPROVED`).
3. TBM vào màn hình Phân công GVHD, chọn đơn của Sinh viên A và bấm **Phê duyệt** (`PUT /semesters/{semesterId}/advisor-assignments/approve`).
4. **TBM CHƯA bấm khóa/chốt danh sách** (`semester.isAdvisorAssignmentLocked == false`).
5. Sinh viên A đăng nhập, vào màn hình **Đăng ký GVHD** và xem bảng **Lịch sử đăng ký**.
6. **Thực tế**: Đơn hiển thị trạng thái `HOD_APPROVED` ("Đã duyệt") và thời gian xử lý của TBM.

### 3.2. Tái hiện TH2 (Gán GVHD nhưng chưa chốt)
1. Sinh viên C chưa có GV nhận hoặc đơn đăng ký cũ bị từ chối.
2. TBM vào màn hình Phân công GVHD, chọn Sinh viên C và bấm **Phân công** cho Giảng viên D (`POST /semesters/{semesterId}/advisor-assignments/assign`).
3. **TBM CHƯA bấm khóa/chốt danh sách** (`semester.isAdvisorAssignmentLocked == false`).
4. Sinh viên C đăng nhập, vào màn hình **Đăng ký GVHD** và xem bảng **Lịch sử đăng ký**.
5. **Thực tế**: Bảng lịch sử của Sinh viên C xuất hiện ngay 1 dòng đơn mới với Giảng viên D, trạng thái `ASSIGNED_BY_HOD` ("Được phân công").

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **TH1: Đơn GV đã duyệt và TBM vừa duyệt sơ bộ (Chưa chốt)** | API trả về `status: "HOD_APPROVED"`, bảng lịch sử hiển thị **"Đã duyệt"**. | Khi chưa chốt danh sách, API phía sinh viên phải trả về `status: "TEACHER_APPROVED"`, bảng hiển thị **"GVHD đã duyệt"** / **"Chờ duyệt"**. Khi TBM chốt danh sách mới chuyển thành **"Đã duyệt"** (`HOD_APPROVED`). |
| **TH2: Đơn do TBM trực tiếp chỉ định gán (Chưa chốt)** | API trả về bản ghi `ASSIGNED_BY_HOD` với tên GV được gán; bảng lịch sử hiển thị ngay dòng đơn được phân công. | Khi chưa chốt danh sách, API phía sinh viên **KHÔNG ĐƯỢC TRẢ VỀ** đơn do TBM gán; sinh viên hoàn toàn không thấy đơn này. Sau khi TBM chốt danh sách mới hiển thị. |
| **Tính bảo mật thông tin phân công** | Sinh viên biết trước việc TBM đã duyệt hoặc đã gán cho ai. Nếu TBM thay đổi ý định hoặc gán lại trước khi chốt, sinh viên sẽ thấy thông tin bị thay đổi bất thường gây thắc mắc/khiếu nại. | Toàn bộ quyết định phân công của TBM được giữ bí mật nội bộ cho đến khi Trưởng bộ môn hoàn tất thẩm định và bấm **Chốt danh sách**. |

---

## 5. Phân tích nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Kết luận: Đây là lỗi tại Backend (BE)
- **Frontend (`Frontend/Student`)** chỉ là tầng hiển thị dữ liệu (Presentation Layer). Frontend gọi `GET /api/student/advisor-registrations` và map trực tiếp danh sách trả về ra các dòng trong `RegistrationHistoryTable.tsx`.
- Frontend không tự chuyển trạng thái đơn sang `HOD_APPROVED` hay tự tạo ra bản ghi `ASSIGNED_BY_HOD`.
- Nếu Frontend tự lọc giấu ở client, toàn bộ payload JSON từ API vẫn chứa đầy đủ thông tin giảng viên và trạng thái phân công dự thảo, sinh viên chỉ cần mở DevTools (Network tab) là xem được toàn bộ.
- Do đó, việc kiểm soát quyền truy cập và che giấu dữ liệu chưa công bố bắt buộc phải được xử lý tại **tầng API Backend**.

### 5.2. Chi tiết lỗi tại Backend (`tlu_gpms_system`)

1. **Tại `AdvisorAssignmentServiceImpl.java`**:
   - Khi TBM duyệt đơn lẻ (`approveRegistrations`, dòng 463):
     ```java
     for (AdvisorRegistration reg : regs) {
         reg.setStatus(RegistrationStatus.HOD_APPROVED); // Gán ngay trong DB khi chưa chốt
         reg.setProcessedAt(LocalDateTime.now());
         ...
     ```
   - Khi TBM gán giảng viên (`assignAdvisor`, dòng 617 và `assignStudent`, dòng 1205):
     ```java
     AdvisorRegistration reg = AdvisorRegistration.builder()
             .student(topic.getStudent())
             .lecturer(teacher)
             .semester(semester)
             .topicName(initialTopicName)
             .status(RegistrationStatus.ASSIGNED_BY_HOD) // Tạo ngay trong DB khi chưa chốt
             .submittedAt(LocalDateTime.now())
             .processedAt(LocalDateTime.now())
             .build();
     advisorRegistrationRepository.saveAll(newRegs);
     ```
   - Đáng chú ý, tại hàm chốt danh sách `toggleLockAssignment` (dòng 895–905), Backend vốn dĩ **đã có logic chuyển trạng thái**:
     ```java
     if (approvedReg.getStatus() == RegistrationStatus.TEACHER_APPROVED) {
         approvedReg.setStatus(RegistrationStatus.HOD_APPROVED);
         approvedReg.setProcessedAt(LocalDateTime.now());
         regsToSave.add(approvedReg);
     }
     ```
     Điều này chứng minh thiết kế ban đầu là chuyển sang `HOD_APPROVED` khi chốt, nhưng ở hàm `approveRegistrations` lại bị gán trước.

2. **Tại `AdvisorRegistrationServiceImpl.java`**:
   - Trong `getRegistrationHistory(UUID semesterPublicId)` (dòng 105–117):
     ```java
     return registrationRepository
             .findHistoryForStudentAndSemester(student.getId(), semester.getId())
             .stream()
             .map(mapper::toResponse)
             .toList();
     ```
   - Trong `getCurrentRegistration()` (dòng 83–96):
     ```java
     AdvisorRegistration registration = findLatestRegistration(student, semester);
     if (registration == null) return null;
     return mapper.toResponse(registration);
     ```
   - **Điểm khiếm khuyết**: Cả 2 hàm API dành cho sinh viên này **hoàn toàn không kiểm tra cờ `semester.getIsAdvisorAssignmentLocked()`**:
     - Không lọc bỏ đơn `ASSIGNED_BY_HOD` khi `isAdvisorAssignmentLocked == false`.
     - Không mask trạng thái `HOD_APPROVED` về `TEACHER_APPROVED` khi `isAdvisorAssignmentLocked == false`.

---

## 6. Đề xuất hướng xử lý (Proposed Solution)

### Phương án tối ưu và an toàn nhất (Xử lý tại Service truy vấn của Sinh viên)
Giữ nguyên luồng lưu trữ trong DB của TBM (để TBM tiếp tục quản lý các đơn đã duyệt/gán trên Workspace của TBM), đồng thời bảo vệ dữ liệu trả về cho Sinh viên trong `AdvisorRegistrationServiceImpl.java`:

#### 1. Cập nhật `getRegistrationHistory` trong `AdvisorRegistrationServiceImpl.java`:
```java
@Override
@PreAuthorize("hasRole('STUDENT')")
@Transactional(readOnly = true)
public List<AdvisorRegistrationResponse> getRegistrationHistory(UUID semesterPublicId) {
    Student student = getCurrentStudent();
    Semester semester = findSemester(semesterPublicId);
    boolean isLocked = Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked());

    List<AdvisorRegistration> history = registrationRepository
            .findHistoryForStudentAndSemester(student.getId(), semester.getId());

    return history.stream()
            // TH2: Khi chưa chốt danh sách, KHÔNG hiển thị đơn do TBM gán (ASSIGNED_BY_HOD)
            .filter(reg -> isLocked || reg.getStatus() != RegistrationStatus.ASSIGNED_BY_HOD)
            .map(reg -> {
                AdvisorRegistrationResponse resp = mapper.toResponse(reg);
                // TH1: Khi chưa chốt danh sách, đơn HOD_APPROVED vẫn hiển thị với trạng thái TEACHER_APPROVED
                if (!isLocked && reg.getStatus() == RegistrationStatus.HOD_APPROVED) {
                    resp.setStatus(RegistrationStatus.TEACHER_APPROVED.name());
                    resp.setStatusDescription(RegistrationStatus.TEACHER_APPROVED.getDescription());
                }
                return resp;
            })
            .toList();
}
```

#### 2. Cập nhật `getCurrentRegistration` trong `AdvisorRegistrationServiceImpl.java`:
```java
@Override
@PreAuthorize("hasRole('STUDENT')")
@Transactional(readOnly = true)
public AdvisorRegistrationResponse getCurrentRegistration() {
    Student student = getCurrentStudent();
    Semester semester = findOngoingSemester();
    boolean isLocked = Boolean.TRUE.equals(semester.getIsAdvisorAssignmentLocked());

    List<AdvisorRegistration> history = registrationRepository
            .findHistoryForStudentAndSemester(student.getId(), semester.getId());

    // Khi chưa chốt, bỏ qua các đơn ASSIGNED_BY_HOD để lấy đúng đơn hợp lệ gần nhất của sinh viên
    AdvisorRegistration latest = history.stream()
            .filter(reg -> isLocked || reg.getStatus() != RegistrationStatus.ASSIGNED_BY_HOD)
            .findFirst()
            .orElse(null);

    if (latest == null) {
        return null;
    }

    AdvisorRegistrationResponse resp = mapper.toResponse(latest);
    if (!isLocked && latest.getStatus() == RegistrationStatus.HOD_APPROVED) {
        resp.setStatus(RegistrationStatus.TEACHER_APPROVED.name());
        resp.setStatusDescription(RegistrationStatus.TEACHER_APPROVED.getDescription());
    }
    return resp;
}
```

#### 3. Bổ sung Unit Test (`AdvisorRegistrationServiceImplTest.java`):
- Test case 1: Khi `isAdvisorAssignmentLocked == false` và sinh viên có đơn `HOD_APPROVED`:
  - `getRegistrationHistory()` trả về đơn đó với `status = "TEACHER_APPROVED"`, `statusDescription = "GVHD đã duyệt"`.
- Test case 2: Khi `isAdvisorAssignmentLocked == false` và sinh viên có đơn `ASSIGNED_BY_HOD`:
  - `getRegistrationHistory()` không chứa đơn `ASSIGNED_BY_HOD`.
- Test case 3: Khi `isAdvisorAssignmentLocked == true`:
  - `getRegistrationHistory()` trả về đầy đủ đơn `HOD_APPROVED` và `ASSIGNED_BY_HOD` đúng với trạng thái thực tế.

