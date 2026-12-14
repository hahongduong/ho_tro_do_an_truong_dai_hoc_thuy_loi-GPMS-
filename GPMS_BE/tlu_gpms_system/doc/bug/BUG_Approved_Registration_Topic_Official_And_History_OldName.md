# Báo Cáo Lỗi (Bug Report): Tên đề tài trong đơn đăng ký GVHD đã được TBM duyệt chưa được lưu thành tên chính thức (`thesis_topic.name`) và không lưu được tên cũ (`old_name`) khi cập nhật tên đề tài

## 1. Thông tin chung
- **Phân hệ**:
  - Đăng ký Giảng viên hướng dẫn (`Frontend/Student/src/features/registration_management`)
  - Quản lý Đề tài & Đề cương (`Frontend/Student/src/features/outline_management`)
- **Màn hình / File liên quan (FE - `Frontend/Student`)**:
  - `src/features/registration_management/pages/StudentRegistrationPage.tsx`
  - `src/features/outline_management/pages/StudentOutlinePage.tsx`
- **Thành phần / Bảng / API liên quan (BE - `tlu_gpms_system`)**:
  - Bảng DB: `thesis_topic` (`name`, `current_stage`, `advisor_registration_id`), `topic_title_history` (`old_name`, `new_name`), `advisor_registration` (`topic_name`, `status`)
  - `features/registration/service/impl/AdvisorAssignmentServiceImpl.java`:
    - `approveRegistrations(...)` (`TEACHER_APPROVED` → `HOD_APPROVED`)
    - `toggleLockAssignment(...)` (chốt/khóa danh sách phân công GVHD)
    - `rejectRegistrations(...)`, `assignAdvisor(...)`, `changeSupervisor(...)`
  - `features/outline/service/impl/TopicTitleServiceImpl.java`:
    - `confirmInitialTitle(...)` (`POST /topic/confirm-title`)
    - `requestChangeTitle(...)` (`POST /topic/change-title`)
    - `reviewTopicTitle(...)` (`PUT /topic/title-request/{historyPublicId}/review`)
    - `getMyTopicAndHistory(...)` (`GET /topic/my-title-history`)
  - `features/outline/mapper/TopicTitleMapping.java` (`toOverviewResponse`)
  - `features/registration/service/impl/AdvisorRegistrationServiceImpl.java` (`getRegistrationOverview`, `resolveOverviewTopicName`)
- **Mức độ ưu tiên**: Cao (Sai lệch dữ liệu tên đề tài chính thức trong `thesis_topic` và mất dấu vết `old_name` trong `topic_title_history` khi sinh viên cập nhật tên đề tài)

---

## 2. Mô tả lỗi (Summary)
Theo đúng nghiệp vụ giữa phân hệ **Đăng ký GVHD** (`registration_management`) và **Đề cương** (`outline_management`):
1. Khi sinh viên gửi đơn đăng ký giảng viên hướng dẫn **có kèm tên đề tài đăng ký** (`AdvisorRegistration.topicName`), được **GVHD duyệt cấp 1** (`TEACHER_APPROVED`), rồi tiếp tục được **Trưởng bộ môn (TBM) duyệt đơn đăng ký đó** (`HOD_APPROVED`):
   - **Tên đề tài trong đơn đăng ký (nếu có) phải trở thành tên đề tài chính thức** và **được lưu trực tiếp vào bảng `thesis_topic`** (`thesis_topic.name`).
2. Sau đó, khi sinh viên vào màn hình **Đề cương** (`outline_management`) để **cập nhật/đổi tên đề tài**, hệ thống phải ghi nhận tên đề tài từ đơn đăng ký đã duyệt làm **tên cũ (`old_name`)** trong bảng `topic_title_history` (nếu đơn đăng ký được TBM duyệt có kèm theo tên đề tài).

**Thực tế hiện tại**:
- Sau khi TBM duyệt đơn đăng ký (`HOD_APPROVED`) — và kể cả sau khi TBM chốt danh sách phân công GVHD — cột `thesis_topic.name` trong CSDL **vẫn bị để `NULL`**, `current_stage` không chuyển sang `STAGE_2_TOPIC_CONFIRMED`.
- Tên đề tài từ đơn đăng ký chỉ được trả về dưới dạng tên dự kiến (`provisionalName`) trong `GET /topic/my-title-history`, còn `officialName` vẫn là `null`.
- Khi sinh viên sửa/cập nhật tên đề tài trên `outline_management`, luồng bị coi là *"chốt tên lần đầu"* (`POST /topic/confirm-title`), dẫn đến bản ghi lịch sử trong bảng **`topic_title_history` bị lưu `old_name = NULL`**, không giữ lại được tên đề tài cũ từ đơn đăng ký đã được TBM duyệt.

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. **Sinh viên** mở màn hình **Đăng ký GVHD** (`registration_management` — `/student/registration`), chọn giảng viên và nhập **Tên đề tài** (ví dụ: `"Hệ thống quản lý đồ án TLU"`), bấm gửi đơn (`POST /api/student/advisor-registrations`) → trạng thái `PENDING`.
2. **Giảng viên hướng dẫn** thực hiện duyệt cấp 1 → đơn chuyển trạng thái `TEACHER_APPROVED`.
3. **Trưởng bộ môn** thực hiện duyệt đơn đăng ký này (`approveRegistrations` → `HOD_APPROVED`) và khóa/chốt danh sách phân công GVHD (`toggleLockAssignment`).
4. Kiểm tra bảng `thesis_topic` trong database:
   - Quan sát cột `name` và cột `current_stage`.
5. **Sinh viên** mở màn hình **Đề cương** (`outline_management` — `/student/outline`), nhập tên đề tài mới (ví dụ: `"Nền tảng quản lý đồ án tốt nghiệp TLU"`) và bấm gửi cập nhật.
6. Kiểm tra bảng `topic_title_history` và `thesis_topic` trong database (cũng như response `GET /topic/my-title-history`).

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Bước / Đối tượng kiểm tra | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **Sau khi TBM duyệt đơn ĐK (`HOD_APPROVED`) có kèm `topicName`** | - Bảng `thesis_topic`: cột `name` vẫn là `NULL`, mới chỉ gán `lecturer_id` và `advisor_registration_id`.<br>- Bảng `thesis_topic.current_stage` chưa chuyển sang trạng thái đã có tên đề tài chính thức (`STAGE_2_TOPIC_CONFIRMED`).<br>- Ở `GET /topic/my-title-history`: `officialName = null`, tên trong đơn chỉ nằm ở `provisionalName`. | - Nếu đơn đăng ký có `topicName` (khác rỗng), tên đề tài đó phải trở thành **tên đề tài chính thức** và **được lưu vào `thesis_topic.name`**.<br>- Đồng bộ `current_stage = STAGE_2_TOPIC_CONFIRMED` và `GET /topic/my-title-history` trả `officialName` đúng bằng tên đã lưu trong `thesis_topic.name`. |
| **Khi sinh viên cập nhật/đổi tên đề tài ở `outline_management`** | - Do `officialName == null` và `currentStage == STAGE_1_ADVISOR_ASSIGNED`, giao diện hiển thị **"Chốt tên đề tài chính thức"** và gọi `POST /topic/confirm-title`.<br>- Bản ghi mới trong bảng `topic_title_history` có **`old_name = NULL`**. | - Giao diện nhận diện đã có `officialName` → hiển thị **"Yêu cầu đổi tên đề tài"** và gọi `POST /topic/change-title`.<br>- Bản ghi trong `topic_title_history` lưu đúng **`old_name` = tên đề tài đã được TBM duyệt từ đơn ĐK** và `new_name` = tên mới sinh viên cập nhật. |
| **Trường hợp đơn ĐK không kèm `topicName`** | `thesis_topic.name` là `NULL`, `STAGE_1_ADVISOR_ASSIGNED`, SV chốt tên lần đầu (`old_name = NULL`). | Giữ nguyên như hiện tại: `thesis_topic.name = NULL`, SV chốt tên lần đầu (`confirm-title`, `old_name = NULL`). |

---

## 5. Phân tích nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Tại `AdvisorAssignmentServiceImpl.java` (Backend - `features/registration`)
1. **Trong `approveRegistrations(...)` (dòng 465–472)**:
   ```java
   thesisTopicService.getTopicBySemesterAndStudent(semester.getId(), studentId)
           .ifPresent(topic -> {
               topic.setLecturer(reg.getLecturer());
               topic.setAdvisorRegistration(reg);
               // Giữ nguyên đề tài tạm thời ở giai đoạn hiện tại (chưa chuyển current_stage)
               topicsToUpdate.add(topic);
           });
   ```
   - Khi TBM duyệt đơn từ `TEACHER_APPROVED` sang `HOD_APPROVED`, hệ thống chỉ gán `lecturer` và `advisorRegistration` vào `ThesisTopic`, **hoàn toàn không lấy `reg.getTopicName()` để lưu vào `topic.setName(...)`**.
2. **Trong `toggleLockAssignment(...)` (dòng 890–906)**:
   ```java
   if (approvedReg != null) {
       ...
       lecturer = approvedReg.getLecturer();
       topic.setLecturer(lecturer);
       topic.setAdvisorRegistration(approvedReg);
   } else if (topic.getLecturer() != null) {
       lecturer = topic.getLecturer();
   }

   topic.setCurrentStage(ThesisStage.STAGE_1_ADVISOR_ASSIGNED);
   ```
   - Kể cả khi TBM chốt danh sách phân công GVHD, hệ thống vẫn không copy `approvedReg.getTopicName()` vào `topic.setName(...)` và luôn đặt cứng `currentStage = STAGE_1_ADVISOR_ASSIGNED` cho mọi đề tài.

### 5.2. Hệ quả dây chuyền tại `TopicTitleServiceImpl.java` & `topic_title_history` (Backend - `features/outline`)
- Hiện tại trong Backend:
  - `TopicTitleServiceImpl.confirmInitialTitle(...)` (dòng 76 & 96–102): chỉ cho chạy khi `currentStage == STAGE_1_ADVISOR_ASSIGNED && topic.getName() == null`, và luôn ghi **`.oldName(null)`** vào `topic_title_history`.
  - `TopicTitleServiceImpl.requestChangeTitle(...)` (dòng 135 & 161–167): chỉ lưu **`.oldName(topic.getName())`** khi `topic.getName() != null` **VÀ** `currentStage.getOrder() >= STAGE_2_TOPIC_CONFIRMED.getOrder()`.
  - `TopicTitleServiceImpl.applyNoConfirmedTitleConsequence(...)` (dòng 415–421): hiện chỉ tự động gán `advisorRegistration.getTopicName()` vào `thesis_topic.name` và chuyển `STAGE_2_TOPIC_CONFIRMED` **khi chạy job quét quá hạn**, chứ không gán lúc TBM duyệt đơn ĐK.
- Vì `thesis_topic.name` bị bỏ `NULL` lúc TBM duyệt đơn, toàn bộ đề tài dù đã có tên trong đơn ĐK được TBM duyệt vẫn rơi vào nhánh `confirmInitialTitle` (`old_name = null`) thay vì nhánh `requestChangeTitle` (`old_name = topic.getName()`).
- Ở API `GET /api/student/advisor-registrations/overview`, `AdvisorRegistrationServiceImpl.resolveOverviewTopicName(...)` (dòng 834–863) đang phải tự fallback đọc sang `linkedReg.getTopicName()` để hiển thị lên UI `registration_management` trong khi dữ liệu cột `thesis_topic.name` trong DB vẫn đang bị trống.

### 5.3. Tại Frontend (`Frontend/Student`)
- Ở `src/features/registration_management/pages/StudentRegistrationPage.tsx` (dòng 348–349): đọc `topic = registrationOverview?.topicName ?? ''`.
- Ở `src/features/outline_management/pages/StudentOutlinePage.tsx` (dòng 101–105):
  ```tsx
  const isInitial =
    hasTopic &&
    topicOverview?.currentStage === 'STAGE_1_ADVISOR_ASSIGNED' &&
    !topicOverview?.officialName
  const isChange = hasTopic && topicOverview?.officialName != null && !hasPendingRequest
  ```
  - Do BE trả `officialName: null` và `currentStage: 'STAGE_1_ADVISOR_ASSIGNED'`, FE buộc phải xử lý như chưa có tên chính thức (`isInitial = true`) và gọi `POST /topic/confirm-title` thay vì `POST /topic/change-title`.

---

## 6. Đề xuất hướng xử lý (Proposed Solution)

### 6.1. Cập nhật Backend (`tlu_gpms_system`)
1. **Lưu tên đề tài trong đơn đăng ký (nếu có) thành tên chính thức trong `thesis_topic` khi TBM duyệt / chốt phân công**:
   - Trong `AdvisorAssignmentServiceImpl.approveRegistrations(...)` (và kiểm tra đồng bộ tại `toggleLockAssignment(..., isLocked = true)`):
     - Nếu đơn đăng ký (`reg` / `approvedReg`) có `topicName != null && !topicName.isBlank()`:
       - Gán `topic.setName(reg.getTopicName().trim())` vào bảng `thesis_topic`.
       - Chuyển `topic.setCurrentStage(ThesisStage.STAGE_2_TOPIC_CONFIRMED)` (lưu ý kiểm tra kỹ thời điểm chuyển stage giữa `approveRegistrations` và `toggleLockAssignment`: **bắt buộc** khi bước vào Giai đoạn 2 hoặc khi sinh viên gọi `POST /topic/change-title`, cả `thesis_topic.name != null` và `current_stage >= STAGE_2_TOPIC_CONFIRMED` đều phải đồng bộ, nếu không `TopicTitleServiceImpl` dòng 76 và 135 sẽ đều ném lỗi `TOPIC_STAGE_INVALID_FOR_TITLE` mã `3056` vì `topic.getName() != null` làm chặn `confirm-title` còn `currentStage < STAGE_2` làm chặn `change-title`!).
     - Nếu đơn đăng ký **không** kèm tên đề tài (`topicName == null` hoặc rỗng): giữ `topic.setName(null)` và đặt/chuyển `STAGE_1_ADVISOR_ASSIGNED` khi chốt để sinh viên chốt tên đề tài lần đầu ở Giai đoạn 2 (`POST /topic/confirm-title`, khi đó `old_name = null`).
2. **Xử lý trường hợp TBM từ chối đơn / đổi GVHD trước khi khóa danh sách (nếu áp dụng)**:
   - Tại `AdvisorAssignmentServiceImpl.rejectRegistrations(...)` (dòng 522–530): nếu TBM từ chối một đơn đã từng `HOD_APPROVED` trước đó khiến `lecturer` và `advisorRegistration` bị gỡ (`null`), cần đặt lại `topic.setName(null)` (nếu tên đó lấy từ đơn vừa bị hủy) và khôi phục `currentStage` về `STAGE_1_REGISTERING_ADVISOR`.
   - Tại `AdvisorAssignmentServiceImpl.changeSupervisor(...)` (dòng 685–725): giữ nguyên logic bảo toàn `topicName` trên đơn hoặc đồng bộ lại với `thesis_topic.name`.
3. **Kiểm tra luồng cập nhật tên đề tài (`TopicTitleServiceImpl`)**:
   - Khi `thesis_topic.name` đã lưu tên từ đơn đăng ký đã duyệt và `current_stage == STAGE_2_TOPIC_CONFIRMED`:
     - Sinh viên cập nhật tên đề tài qua `POST /topic/change-title` → `requestChangeTitle(...)` (dòng 161–167) sẽ tự động lưu **`old_name = topic.getName()`** (tức tên đề tài trong đơn ĐK đã duyệt) và **`new_name = tên mới`** vào bảng `topic_title_history`.
     - Khi GVHD duyệt (`reviewTopicTitle`), `thesis_topic.name` được cập nhật thành `history.getNewName()`.
   - Cân nhắc thêm: nếu `topic_title_history` chưa có bản ghi nào trước khi đổi tên lần đầu, khi đổi tên sẽ có bản ghi `(old_name = "Tên từ đơn ĐK", new_name = "Tên mới")` đúng với yêu cầu lưu được tên cũ vào DB. (Hoặc tùy chọn có ghi thêm 1 bản ghi khởi tạo `APPROVED` lúc TBM duyệt đơn hay chỉ ghi `old_name` lúc đổi tên — cần thống nhất theo thiết kế lịch sử hiển thị).
4. **Rà soát các điều kiện liên quan trong `AdvisorRegistrationServiceImpl` & Unit Tests BE**:
   - Kiểm tra `AdvisorRegistrationServiceImpl.getRegistrationOverview` (vẫn hoạt động bình thường vì `resolveOverviewTopicName` ưu tiên `thesisTopic.getName()`).
   - Kiểm tra `ThesisOutlineServiceImpl` (chấp nhận `STAGE_2_TOPIC_CONFIRMED` để nộp đề cương sau khi đã phân công GVNX).
   - Cập nhật unit tests liên quan tại `AdvisorAssignmentServiceImplTest.java` (ví dụ assertion `currentStage` sau khi phê duyệt/khóa danh sách với đơn có `topicName`).

### 6.2. Kiểm tra đồng bộ tại Frontend (`Frontend/Student`)
- **`registration_management` (`StudentRegistrationPage.tsx`)**: không cần sửa logic gọi API vì `registrationOverview.topicName` sẽ nhận thẳng giá trị từ `thesis_topic.name`.
- **`outline_management` (`StudentOutlinePage.tsx`)**:
  - Khi BE trả `officialName` = tên từ đơn ĐK đã duyệt và `currentStage = 'STAGE_2_TOPIC_CONFIRMED'`, FE sẽ tự động:
    - Hiển thị tên đề tài chính thức hiện tại từ đơn ĐK.
    - Chuyển nhãn thành **"Yêu cầu đổi tên đề tài"** (`isChange = true`) và gọi `POST /topic/change-title` khi sinh viên cập nhật tên mới → BE lưu đúng `old_name` vào `topic_title_history`.
  - *(Kiểm tra thêm nếu BE vẫn để `STAGE_1_ADVISOR_ASSIGNED` trước khi chốt hoặc có trường hợp đặc biệt: đảm bảo BE và FE đồng nhất rằng khi `thesis_topic.name != null` thì `currentStage` phải ở `STAGE_2_TOPIC_CONFIRMED` để `POST /topic/change-title` hoạt động hợp lệ.)*

