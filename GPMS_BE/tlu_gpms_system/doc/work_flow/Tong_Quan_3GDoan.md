# Chi tiết từng bước & Các bước chuyển trạng thái đồ án tốt nghiệp
---

## PHẦN 1: KHỞI TẠO ĐỢT ĐỒ ÁN (TIỀN ĐỀ)

### Bước 1: Khởi tạo học kỳ và hạn chót đăng ký GVHD
* **Actor:** Quản trị viên / Trưởng bộ môn (TBM).
* **Thao tác:** Tạo học kỳ mới trong bảng `semester` và kích hoạt mốc hạn chót đăng ký GVHD (`ADVISOR_REGISTRATION`) trong bảng `deadline`. *(Lưu ý: Hệ thống không tạo sẵn tất cả các hạn chót từ đầu. Bước 1 chỉ tạo hạn đăng ký GVHD; các mốc hạn chót tiếp theo như chốt tên đề tài, nộp đề cương, nộp báo cáo... sẽ do TBM thiết lập linh hoạt ở đầu từng giai đoạn tương ứng).*
* **Biến động trạng thái:**
  * `semester.status` = `ONGOING` (Học kỳ đang diễn ra).
  * `deadline.type` = `ADVISOR_REGISTRATION`, `is_active` = `true`.

---

### Bước 2: TBM thiết lập danh sách GVHD trong kỳ
* **Actor:** Trưởng bộ môn.
* **Thao tác:** TBM chọn các giảng viên tham gia hướng dẫn trong kỳ và cấu hình chỉ tiêu số sinh viên tối đa (`max_students`) theo học vị (TS, ThS...) và đơn vị (trong/ngoài trường).
* **Bảng tác động:** `semester_advisor`
* **Biến động trạng thái:**
  * Chèn mới các dòng: `(semester_id, teacher_id, max_students, status = 'ACTIVE')`.

---

### Bước 3: TBM Import file Excel sinh viên đủ điều kiện làm đồ án
* **Actor:** Trưởng bộ môn.
* **Thao tác:** TBM tải file Excel danh sách sinh viên đủ điều kiện do Phòng Đào tạo cấp lên hệ thống.
* **Hệ thống xử lý:**
  1. Đồng bộ tài khoản `account` và `student` (nếu chưa có).
  2. Tự động khởi tạo bản ghi gốc trong bảng `thesis_topic` cho từng sinh viên trong kỳ.
* **Bảng tác động:** `thesis_topic`
* **Biến động trạng thái:**
  * `thesis_topic.student_id` = ID sinh viên.
  * `thesis_topic.semester_id` = ID học kỳ.
  * `thesis_topic.lecturer_id` = `NULL` (chưa có GV).
  * `thesis_topic.name` = `NULL` (chưa có tên đề tài).
  * 👉 `thesis_topic.current_stage` = `STAGE_1_REGISTERING_ADVISOR` (Mốc khởi đầu).
  * 👉 `thesis_topic.status` = `IN_PROGRESS` (Đang thực hiện đồ án bình thường).

---

## PHẦN 2: GIAI ĐOẠN 1 - ĐĂNG KÝ GIÁO VIÊN HƯỚNG DẪN

### Bước 4: Sinh viên nộp đơn đăng ký nguyện vọng GVHD
* **Actor:** Sinh viên.
* **Điều kiện:** `thesis_topic.current_stage == STAGE_1_REGISTERING_ADVISOR` và `deadline` đang mở.
* **Thao tác:** Sinh viên chọn 1 GVHD từ danh sách `semester_advisor` (bắt buộc), điền tên đề tài dự kiến (`topic_name`, **tùy chọn**, có thể để trống) và bấm gửi.
* **Bảng tác động:** `advisor_registration`
* **Quota Check (lần 1):** Trước khi lưu đơn, hệ thống kiểm tra chỉ tiêu `max_students` của GV được chọn. Nếu GV đã đủ chỉ tiêu thì báo lỗi, chặn nộp đơn. Kiểm tra lại khi SV đổi sang GV khác.
* **Biến động trạng thái:**
  * Chèn mới bản ghi: 👉 `advisor_registration.status` = `PENDING`, `submitted_at` = `now()`.
  * *(Trong lúc PENDING, sinh viên được phép sửa đề tài sơ bộ hoặc đổi sang GV khác; không được tự hủy đơn).*

---

### Bước 5: Giảng viên tiếp nhận & Phê duyệt cấp 1
* **Actor:** Giảng viên hướng dẫn.
* **Thao tác & Biến động:**
  * **Nếu GV duyệt:** Hệ thống kiểm tra lại chỉ tiêu `max_students` (Quota Check lần 2, vì từ lúc SV nộp đến lúc GV duyệt có thể GV đã nhận đủ):
    * Nếu còn chỉ tiêu: 👉 `advisor_registration.status` chuyển thành `TEACHER_APPROVED` (GV chấp thuận sơ bộ, chờ TBM chốt); gửi thông báo cho sinh viên.
    * Nếu sau lần duyệt này GV vừa đủ `max_students`: hệ thống tự động chuyển toàn bộ đơn `PENDING` còn lại gửi đến GV đó thành 👉 `REJECTED` và gửi thông báo cho các sinh viên đó. Sinh viên có đơn bị từ chối được nộp đơn mới cho GV khác nếu còn hạn.
    * Quy tắc tự từ chối trên cũng áp dụng khi TBM giảm `max_students` của GV trong `semester_advisor` xuống bằng hoặc thấp hơn số suất GV đã dùng.
    * Nếu hết chỉ tiêu: Hệ thống báo lỗi chặn lại.
  * **Nếu GV từ chối:**
    * 👉 `advisor_registration.status` chuyển thành `REJECTED`; gửi thông báo cho sinh viên.
    * Sinh viên được quyền nộp đơn mới cho GV khác nếu còn hạn deadline.
* **Khi hết hạn đăng ký GVHD (hết hạn `ADVISOR_REGISTRATION`):**
  * Hệ thống tự động chuyển toàn bộ đơn còn `PENDING` (GV chưa duyệt) thành 👉 `REJECTED` và gửi thông báo cho các sinh viên đó.
  * Sinh viên không còn nộp đơn mới hay sửa đơn được; GV cũng không còn đơn `PENDING` để duyệt. Sinh viên có đơn bị chuyển `REJECTED` sẽ được TBM gán GV ở Bước 6.
  * Không ai bị `DISQUALIFIED` (`thesis_topic.status` giữ nguyên `IN_PROGRESS`).

---

### Bước 6: Trưởng bộ môn cân bằng tải & Chốt danh sách chính thức (Cấp 2)
* **Actor:** Trưởng bộ môn.
* **Thao tác:**
  * Rà soát ma trận sinh viên trên từng giảng viên để chia đều tải (tránh người thừa, người thiếu).
  * **Nguyên tắc:** TBM không sửa đơn do sinh viên nộp (chỉ đổi trạng thái); đổi GV thì tạo đơn mới, để GV cũ vẫn xem được đơn mình đã duyệt. Mỗi sinh viên có tối đa 1 đơn hiệu lực (`TEACHER_APPROVED`, `HOD_APPROVED`, `ASSIGNED_BY_HOD`).
  * **Case 1 - TBM đồng ý:** Giữ nguyên đơn `TEACHER_APPROVED`; khi chốt danh sách, cập nhật trạng thái trực tiếp trên đơn thành `HOD_APPROVED`.
  * **Case 2 - TBM từ chối đơn GV đã duyệt** (2 thao tác riêng):
    1. TBM từ chối $\rightarrow$ 👉 đơn chuyển `TEACHER_APPROVED` → `HOD_REJECTED` (cập nhật trực tiếp trên đơn, không nhập lý do, không gửi thông báo, không chiếm chỉ tiêu).
    2. TBM phân công GV mới $\rightarrow$ Tạo bản ghi mới với 👉 `status = ASSIGNED_BY_HOD`, **chép `topic_name`** từ đơn `HOD_REJECTED`; gửi thông báo cho sinh viên và GV mới.
  * **Case 3 - Sinh viên không có đơn nào được duyệt** (quên nộp đơn, bị GV từ chối hết, hoặc đơn `PENDING` tự chuyển `REJECTED` khi hết hạn): TBM phân công GV $\rightarrow$ Tạo bản ghi mới với 👉 `status = ASSIGNED_BY_HOD`, **để trống `topic_name`**; gửi thông báo cho sinh viên và GV. Sinh viên này bắt buộc phải có tên được GVHD xác nhận ở GĐ 2, nếu không sẽ bị `DISQUALIFIED`.
  * **Đổi GV trên đơn `ASSIGNED_BY_HOD`:** TBM sửa trực tiếp `lecturer_id` trên đơn đó (giữ nguyên trạng thái, không tạo đơn mới); kiểm tra chỉ tiêu GV mới và gửi thông báo.
  * *(Trường hợp đặc biệt, BR-04)* TBM phân công thêm GV hướng dẫn phụ cho đề tài khi chốt danh sách (lưu ở `thesis_topic.co_lecturer_id`). GV phụ **bắt buộc nằm trong danh sách `semester_advisor` của học kỳ** và cũng được tính vào chỉ tiêu `max_students` của GV đó.
  * TBM không được phân công vượt chỉ tiêu `max_students` của giảng viên (tính cả số đề tài làm GV phụ).
  * Sau khi cân đối xong, TBM bấm "Chốt danh sách & Công bố chính thức".
* **Điều kiện chốt danh sách:** Không còn đơn nào ở `PENDING`, và 100% sinh viên đều có 1 đơn hiệu lực (`TEACHER_APPROVED` hoặc `ASSIGNED_BY_HOD`). Sinh viên bị TBM từ chối (`HOD_REJECTED`) mà chưa được phân công sẽ chặn thao tác chốt.
* **Ngoại lệ GĐ1:** Sinh viên quên nộp đơn hoặc bị từ chối hết (kể cả đơn `PENDING` bị tự động chuyển `REJECTED` khi hết hạn) được TBM gán GV; hết hạn đăng ký không ai bị `DISQUALIFIED`.
* **Biến động trạng thái chuyển đổi:**
  * Toàn bộ đơn ở `TEACHER_APPROVED` $\rightarrow$ 👉 chuyển thành `HOD_APPROVED`.
  * Các đơn ở `ASSIGNED_BY_HOD` giữ nguyên trạng thái (đã được TBM xác nhận).
  * Cập nhật trực tiếp vào bản ghi `thesis_topic` có sẵn của sinh viên:
    * `thesis_topic.lecturer_id` = ID giảng viên trên đơn.
    * `thesis_topic.advisor_registration_id` = ID của đơn đó.
    * `thesis_topic.co_lecturer_id` = ID GV hướng dẫn phụ (chỉ khi TBM phân công, mặc định `NULL`).
    * 👉 `thesis_topic.current_stage` chuyển từ `STAGE_1_REGISTERING_ADVISOR` $\rightarrow$ `STAGE_1_ADVISOR_ASSIGNED` (Đánh dấu hoàn thành Giai đoạn 1).

> **Thông báo GĐ 1:** Mọi thông báo ở GĐ 1 là **thông báo trên hệ thống** (real-time qua SSE), **không gửi email**. Các sự kiện gửi thông báo: GV duyệt đơn (`TEACHER_APPROVED`); GV từ chối đơn (`REJECTED`); hệ thống tự từ chối đơn khi GV đủ chỉ tiêu, kể cả khi TBM giảm chỉ tiêu; hệ thống tự từ chối đơn khi hết hạn đăng ký; TBM phân công hoặc đổi GV; TBM chốt danh sách. Riêng TBM từ chối (`HOD_REJECTED`) không gửi thông báo. Chi tiết người nhận xem `GD1_DKy_PCong_GVHD.md` mục 3.6.

---

## QUY TẮC CHUNG: HẠN NỘP VÀ HẠN CHẤM (GĐ 2, GĐ 3, GĐ 4)

* Mỗi hạn `TOPIC_CONFIRMATION`, `OUTLINE_SUBMISSION`, `REPORT_SUBMISSION` có 2 mốc: `end_date` (hạn sinh viên gửi tên / nộp bài) và `grading_end_date` (hạn GV xác nhận / chấm, `grading_end_date >= end_date`).
* **Thời gian nộp (`now <= end_date`):** sinh viên được nộp lại; GV chọn `APPROVED` hoặc `REQUEST_CHANGES` (GĐ 2: xác nhận hoặc từ chối tên).
* **Thời gian chấm (`end_date < now <= grading_end_date`):** sinh viên không được nộp lại; GV chỉ xử lý bản `PENDING` và chỉ chọn ĐẠT (`APPROVED`) hoặc KHÔNG ĐẠT (`REJECTED`). KHÔNG ĐẠT thì áp dụng hậu quả ngay (GĐ 3, GĐ 4: `DISQUALIFIED`; GĐ 2: dùng tên dự kiến ở đơn đăng ký, không có thì `DISQUALIFIED`).
* **Sau `grading_end_date`:** GV không chấm được nữa. Còn bản `PENDING` thì TBM **bắt buộc** lùi `grading_end_date` (không lùi `end_date`).
* Job quét khi hết `end_date` chỉ xử lý đề tài vi phạm (không nộp hoặc đang `REQUEST_CHANGES`), bỏ qua bản `PENDING`.
* Ở GĐ 2, quy tắc này chỉ áp dụng cho lần chốt tên đầu tiên; đổi tên không gắn Deadline.

### TBM tạo và gia hạn Deadline (GĐ 2, GĐ 3, GĐ 4)
* **Tạo:** Mỗi học kỳ chỉ có 1 Deadline cho mỗi loại `TOPIC_CONFIRMATION`, `OUTLINE_SUBMISSION`, `REPORT_SUBMISSION`, với `start_date < end_date <= grading_end_date`.
  * `TOPIC_CONFIRMATION`: khuyến nghị tạo sau hạn đăng ký GVHD và khi đã gán đủ GVHD, hệ thống không chặn tạo sớm.
  * `OUTLINE_SUBMISSION`: chỉ tạo khi GĐ 2 đã khép lại và đã phân công đủ GV nhận xét (Bước 8).
  * `REPORT_SUBMISSION`: chỉ tạo khi GĐ 3 đã khép lại (hết `grading_end_date` của `OUTLINE_SUBMISSION` và không còn đề cương `PENDING`).
* **Gia hạn:** chỉ được lùi mốc, không rút ngắn; bị khóa khi Deadline của giai đoạn kế tiếp đã được tạo.
  * Lùi `end_date` (kéo dài thời gian nộp): chỉ khi chưa hết `end_date`; `grading_end_date` tự lùi theo nếu nhỏ hơn.
  * Lùi `grading_end_date` (gia hạn chấm): được cả khi đã quá hạn chấm cũ; `end_date` giữ nguyên, sinh viên không được nộp lại.
*(Chi tiết xem tại `GD2_LamDoAn.md`, mục "Nghiệp vụ TBM tạo và gia hạn Deadline").*

---

## PHẦN 3: GIAI ĐOẠN 2 - CHỐT TÊN ĐỀ TÀI CHÍNH THỨC

### Bước 7: Sinh viên và GVHD chốt tên đề tài & Nghiệp vụ đổi tên
* **Actor:** Sinh viên & Giảng viên hướng dẫn (GVHD).
* **Bảng tác động:** `thesis_topic`, `topic_title_history`.

#### 1. Chốt tên đề tài chính thức (Lần đầu)
* **Điều kiện tiên quyết:** `thesis_topic.status == IN_PROGRESS`, `current_stage == STAGE_1_ADVISOR_ASSIGNED`, đề tài chưa có tên chính thức (`thesis_topic.name == null`), và **không có yêu cầu nào khác của đề tài đang ở trạng thái `PENDING`** trong `topic_title_history` (chống gửi trùng lặp).
* **Thao tác:** Sinh viên nhập tên đề tài trước hạn chốt tên (hạn `TOPIC_CONFIRMATION`), tên chờ xác nhận lưu ở `topic_title_history` (`status = PENDING`), GVHD xác nhận hoặc từ chối trước `grading_end_date`. Từ chối trong thời gian nộp thì sinh viên gửi tên khác; từ chối trong thời gian chấm thì áp dụng ngay quy tắc "không có tên được xác nhận" bên dưới.
* **Biến động dữ liệu:**
  * Khi GVHD xác nhận: `topic_title_history.status = APPROVED`, cập nhật `thesis_topic.name` = "Tên đề tài chính thức".
  * 👉 **Chuyển mốc tiến trình:** `thesis_topic.current_stage` chuyển từ `STAGE_1_ADVISOR_ASSIGNED` $\rightarrow$ **`STAGE_2_TOPIC_CONFIRMED`** (Hoàn thành Giai đoạn 2, mở quyền nộp đề cương ở GĐ 3).
* **Khi hết hạn chốt tên (hết `end_date` của `TOPIC_CONFIRMATION`):**
  * 👉 **Bỏ qua bản `PENDING` (Ưu tiên cao nhất):** Sinh viên đã gửi tên mới đúng hạn nhưng GVHD chưa xác nhận (`topic_title_history.status = PENDING`) thì Job **bỏ qua hoàn toàn, sinh viên KHÔNG bị loại** (đồng nhất với quy tắc ở GĐ 3 và GĐ 4). GVHD xử lý trong thời gian chấm; hết `grading_end_date` mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date`.
  * 👉 **Xử lý các trường hợp không có tên được xác nhận** (không gửi tên, hoặc tên bị từ chối mà không gửi lại, và không còn bản `PENDING`):
    * Nếu đã có tên đề tài dự kiến ở đơn đăng ký đã được chốt (`topic_name` khác `null` và không rỗng): hệ thống dùng tên cũ này làm `thesis_topic.name` và chuyển sang `STAGE_2_TOPIC_CONFIRMED`.
    * Nếu không có tên đề tài dự kiến ở đơn đăng ký: `current_stage` đứng yên ở `STAGE_1_ADVISOR_ASSIGNED`, hệ thống chuyển `thesis_topic.status = DISQUALIFIED`, `disqualificationReason = "Không chốt tên đề tài đúng hạn"`. Sinh viên dừng đồ án trong kỳ này.

#### 2. Nghiệp vụ xin đổi tên đề tài
* **Điều kiện tiên quyết:** `thesis_topic.status == IN_PROGRESS`, `current_stage >= STAGE_2_TOPIC_CONFIRMED` (phải đã có tên chính thức trước đó), và **không có yêu cầu đổi tên nào khác của đề tài đang ở trạng thái `PENDING`** (chống spam/gửi trùng lặp).
* **Quy trình:**
  * Sinh viên gửi yêu cầu xin đổi tên tạo bản ghi `topic_title_history` (`status = PENDING`). Tên đề tài chính thức trong `thesis_topic` vẫn giữ nguyên tên cũ trong thời gian chờ duyệt.
  * GVHD xem xét yêu cầu:
    * **Đồng ý (`APPROVED`):** `topic_title_history.status = APPROVED`, hệ thống tự động cập nhật tên mới vào `thesis_topic.name`.
    * **Từ chối (`REJECTED`):** `topic_title_history.status = REJECTED`, `thesis_topic.name` giữ nguyên.
*(Chi tiết các bước code Service xem tại `GD2_LamDoAn.md`).*

---

## PHẦN 4: GIAI ĐOẠN 3 - NỘP & THẨM ĐỊNH ĐỀ CƯƠNG

### Bước 8: TBM phân công Giáo viên nhận xét đề cương
* **Actor:** Trưởng bộ môn.
* **Thao tác:** Phân công Giảng viên nhận xét (Reviewer) cho từng đề tài.
* **Quy tắc:**
  * Giảng viên nhận xét không được trùng với GVHD (`reviewer_id != lecturer_id` theo BR-05).
  * Hạn nộp đề cương (`OUTLINE_SUBMISSION`) bắt đầu **sau khi Giai đoạn 2 kết thúc hoàn toàn (tức sau `grading_end_date` của `TOPIC_CONFIRMATION`)**. GĐ 2 khép lại khi đã hết `grading_end_date` **và** không còn tên `PENDING` (còn thì TBM bắt buộc lùi `grading_end_date`). Khi đó, 100% sinh viên đi tiếp đều đã có tên chính thức và đạt `current_stage == STAGE_2_TOPIC_CONFIRMED`. TBM phân công xong GV nhận xét cho 100% sinh viên này trước khi tạo hạn nộp đề cương.
* **Bảng tác động:** `thesis_outline` (gán `reviewer_id`, `status` chưa có giá trị).

---

### Bước 9: Sinh viên nộp đề cương & GV nhận xét đánh giá
* **Actor:** Sinh viên & Giảng viên nhận xét.
* **Điều kiện:** `thesis_topic.status == IN_PROGRESS` và `current_stage >= STAGE_2_TOPIC_CONFIRMED` (sinh viên đã bị `DISQUALIFIED` bị chặn mọi thao tác nộp).
* **Thao tác:**
  1. Sinh viên upload file đề cương lên hệ thống trước hạn deadline:
     * `thesis_outline.status` chuyển từ 👉 chưa có trạng thái $\rightarrow$ `PENDING`.
  2. Giảng viên nhận xét tải file về đánh giá, nhập ý kiến nhận xét và cho kết quả:
     * **Nếu ĐẠT:** 👉 `thesis_outline.status` chuyển thành `APPROVED`.
       * Hệ thống tự động nâng mốc: 👉 `thesis_topic.current_stage` chuyển thành `STAGE_3_OUTLINE_APPROVED` (Hoàn thành GĐ3, mở quyền đi tiếp GĐ4).
     * **Nếu CHƯA ĐẠT (chỉ trong thời gian nộp):** `thesis_outline.status` chuyển thành `REQUEST_CHANGES`, `current_stage` giữ nguyên. Sinh viên được nộp lại nhiều lần miễn là còn hạn.
     * **Nếu KHÔNG ĐẠT (chỉ trong thời gian chấm):** `thesis_outline.status = REJECTED`, `thesis_topic.status = DISQUALIFIED`.
     * GV chỉ chấm được khi `now <= grading_end_date`.
* ⚠️ **Trường hợp vi phạm:** Nếu hết hạn deadline mà sinh viên không nộp đề cương hoặc đề cương đang ở `REQUEST_CHANGES`:
  * 👉 Đề cương đang ở `REQUEST_CHANGES` mà sinh viên không nộp lại: `thesis_outline.status` tự động chuyển thành `REJECTED`.
  * 👉 Hệ thống gán: `thesis_topic.status = DISQUALIFIED`, lý do: `disqualificationReason = "Không hoàn thành phê duyệt đề cương đúng hạn"`.
  * Sinh viên bị khóa toàn bộ các giai đoạn sau, rớt đồ án kỳ này!
* **Đề cương đã nộp nhưng GV chưa chấm (`PENDING`) khi hết hạn:** Job bỏ qua, sinh viên không bị loại. GV chấm ĐẠT / KHÔNG ĐẠT trong thời gian chấm; hết `grading_end_date` mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date` (không lùi `end_date`).

---

## PHẦN 5: GIAI ĐOẠN 4 - THỰC HIỆN ĐỒ ÁN & NỘP BÁO CÁO FINAL

### Bước 10: Nộp phiếu theo dõi tiến độ & Báo cáo hoàn thiện (Final Report)
* **Actor:** Sinh viên & GVHD.
* **Điều kiện:** `thesis_topic.status == IN_PROGRESS` và `current_stage >= STAGE_3_OUTLINE_APPROVED`.
* **Thao tác:**
  1. **Nộp phiếu theo dõi tiến độ:** GVHD nộp Phiếu theo dõi tiến độ (`ThesisProgressReport`) gắn với đề tài (mỗi đề tài có 1 phiếu duy nhất theo quan hệ 1-1; đây là điều kiện tiên quyết bắt buộc để được duyệt báo cáo Final).
  2. **Sinh viên nộp Báo cáo hoàn thiện:** Sinh viên upload file báo cáo toàn văn trước hạn `REPORT_SUBMISSION` $\rightarrow$ `thesis_final_report.status` chuyển thành `PENDING`.
  3. **GVHD thẩm định báo cáo & kiểm tra đạo văn:**
     * **Nếu duyệt ĐẠT (`APPROVED`):** `thesis_final_report.status` chuyển thành `APPROVED`. 👉 Hệ thống nâng mốc: `thesis_topic.current_stage` chuyển thành **`STAGE_4_REPORT_APPROVED`** (Hoàn thành GĐ4, đủ điều kiện chuyển sang GĐ 5 để phân công phản biện).
     * **Nếu yêu cầu chỉnh sửa (`REQUEST_CHANGES`, chỉ trong thời gian nộp):** `thesis_final_report.status` chuyển thành `REQUEST_CHANGES`, `current_stage` giữ nguyên. Sinh viên được nộp lại nhiều lần miễn là còn hạn Deadline.
     * **Nếu KHÔNG ĐẠT (`REJECTED`, chỉ trong thời gian chấm):** `thesis_topic.status = DISQUALIFIED`.
     * GVHD chỉ nộp phiếu tiến độ và chấm được khi `now <= grading_end_date`.
  4. **Thứ tự kiểm tra khi hết hạn Deadline (Job quét tự động):**
     * 👉 **Bỏ qua bản `PENDING` (Ưu tiên cao nhất):** Báo cáo sinh viên đã nộp đúng hạn nhưng GVHD chưa chấm (`PENDING`) thì Job **bỏ qua hoàn toàn, sinh viên KHÔNG bị loại** (kể cả khi GVHD chưa nộp Phiếu theo dõi tiến độ). GVHD nộp phiếu và chấm trong thời gian chấm; hết `grading_end_date` mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date`.
     * 👉 **Xử lý vi phạm kỷ luật (`DISQUALIFIED`):** Chỉ áp dụng với trường hợp:
       - Sinh viên không nộp báo cáo Final trước hạn, HOẶC
       - Báo cáo đang ở `REQUEST_CHANGES` mà sinh viên không nộp lại bản sửa trước hạn (hệ thống tự động chuyển `thesis_final_report.status = REJECTED`).
       - 👉 Hệ thống gán: `thesis_topic.status = DISQUALIFIED`, lý do: `disqualificationReason = "Không hoàn thành phê duyệt báo cáo đúng hạn"` (Dừng đồ án).

---

## PHẦN 6: GIAI ĐOẠN 5 - THÀNH LẬP HỘI ĐỒNG & PHẢN BIỆN ĐỒ ÁN

### Bước 11: Thành lập Hội đồng & Lập lịch bảo vệ
* **Actor:** Trưởng bộ môn.
* **Điều kiện:** `thesis_topic.current_stage >= STAGE_4_REPORT_APPROVED`.
* **Thao tác:**
  * TBM tạo Hội đồng (tối đa 5 người: 1 Chủ tịch, 1 Thư ký, 3 Ủy viên theo BR-09) và lịch bảo vệ.
  * TBM gán danh sách sinh viên đủ điều kiện vào Hội đồng.
* **Biến động trạng thái:** Không đổi mốc, `thesis_topic.current_stage` giữ nguyên `STAGE_4_REPORT_APPROVED`.

---

### Bước 12: Phân công Giảng viên phản biện & Chấm điểm
* **Actor:** Chủ tịch hoặc Thư ký Hội đồng & Giảng viên phản biện (Examiner).
* **Điều kiện:** `thesis_topic.current_stage >= STAGE_4_REPORT_APPROVED` và sinh viên đã được gán vào Hội đồng.
* **Quy tắc (BR-06):**
  * Chỉ Chủ tịch hoặc Thư ký của Hội đồng mới có quyền phân công GV phản biện.
  * GV phản biện phải là thành viên của Hội đồng mà sinh viên được gán vào.
  * GV phản biện không được trùng với GVHD (`Examiner != Supervisor`).
* **Thao tác:**
  1. Chủ tịch hoặc Thư ký tạo lịch phản biện và phân công 2 Giảng viên phản biện đọc và chấm điểm độc lập.
  2. GVPB nhập điểm và đưa ra kết luận:
     * **Nếu ĐẠT (Điểm trung bình của 2 GV phản biện $\ge$ 5.0):** Cho phép sinh viên ra bảo vệ trước Hội đồng.
       * 👉 Hệ thống nâng mốc: `thesis_topic.current_stage` chuyển thành `STAGE_5_REVIEW_PASSED` (Hoàn thành GĐ5).
     * **Nếu KHÔNG ĐẠT:** Sinh viên trượt phản biện $\rightarrow$ `thesis_topic.status = DISQUALIFIED`, lý do: `disqualificationReason = "Không đạt yêu cầu phản biện (điểm trung bình < 5.0)"`.

---

## PHẦN 7: GIAI ĐOẠN 6 - BẢO VỆ TRƯỚC HỘI ĐỒNG & TỔNG KẾT

### Bước 13: Xếp ca bảo vệ
* **Actor:** Chủ tịch/Thư ký Hội đồng.
* **Điều kiện:** `thesis_topic.current_stage >= STAGE_5_REVIEW_PASSED`.
* **Thao tác:** Chủ tịch/Thư ký có quyền đổi lịch hoặc chia ca bảo vệ cho sinh viên (BR-10).

---

### Bước 14: Bảo vệ, Chấm điểm & Kết thúc đồ án
* **Actor:** Hội đồng, Thư ký, Trưởng bộ môn.
* **Thao tác:**
  1. Sinh viên thuyết trình bảo vệ trước Hội đồng.
  2. Thư ký ghi biên bản bảo vệ.
  3. Cả 5 thành viên Hội đồng chấm điểm độc lập (BR-07: điểm Hội đồng là trung bình cộng của 5 thành viên).
  4. Hệ thống tổng hợp điểm cuối cùng theo `[QĐ1305 – Điều 9.1]`: Điểm tổng kết = trung bình cộng **tất cả điểm cá nhân** của GVHD (có GV đồng hướng dẫn thì lấy TB 2 phiếu, tính là 1 điểm), 2 GVPB và các thành viên Hội đồng đã chấm (người vắng không tính, tối thiểu 3); điểm lệch ≥ 1.5 chỉ cảnh báo, vẫn được tính; Đạt khi Điểm Hội đồng và Điểm tổng kết đều ≥ 5.5; làm tròn 1 chữ số `[QĐ1305 – Điều 9.1]`.

* **Biến động trạng thái CUỐI CÙNG:**
  * 👉 `thesis_topic.current_stage` = `STAGE_6_DEFENSE_COMPLETED` (Hoàn thành toàn bộ quy trình bảo vệ).
  * 👉 `thesis_topic.status` = `COMPLETED` (Đồ án đã kết thúc thành công).
  * `semester.status` = `COMPLETED` (khi hết kỳ).

---

## BẢNG TỔNG KẾT CÁC BƯỚC CHUYỂN TRẠNG THÁI (STATE TRANSITION MATRIX)

| Giai đoạn | Thao tác chính | Bảng tác động | Trạng thái bắt đầu | Trạng thái sau khi hoàn thành | Mốc tiến trình đồ án (`current_stage`) |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **Đầu kỳ** | TBM import file Excel sinh viên | `thesis_topic` | *Chưa có* | `status = IN_PROGRESS` | `STAGE_1_REGISTERING_ADVISOR` (Khởi tạo) |
| **GĐ 1** | Sinh viên nộp đơn đăng ký GV | `advisor_registration` | *Chưa có* | `status = PENDING` | `STAGE_1_REGISTERING_ADVISOR` |
| **GĐ 1** | GV duyệt tiếp nhận sơ bộ | `advisor_registration` | `PENDING` | `status = TEACHER_APPROVED` | `STAGE_1_REGISTERING_ADVISOR` |
| **GĐ 1** | GV đủ chỉ tiêu, các đơn khác gửi đến GV đó còn chờ duyệt | `advisor_registration` | `PENDING` | `status = REJECTED` (hệ thống tự động) | `STAGE_1_REGISTERING_ADVISOR` |
| **GĐ 1** | Hết hạn đăng ký GVHD, đơn GV chưa duyệt | `advisor_registration` | `PENDING` | `status = REJECTED` (hệ thống tự động) | `STAGE_1_REGISTERING_ADVISOR` |
| **GĐ 1** | TBM từ chối đơn GV đã duyệt (UPDATE trạng thái đơn của SV) | `advisor_registration` | `TEACHER_APPROVED` | `status = HOD_REJECTED`<br>Không gửi thông báo | `STAGE_1_REGISTERING_ADVISOR` |
| **GĐ 1** | TBM phân công GV cho SV bị TBM từ chối (INSERT đơn mới, case 2) | `advisor_registration` | *Chưa có* | `status = ASSIGNED_BY_HOD`<br>`topic_name` chép từ đơn `HOD_REJECTED` | `STAGE_1_REGISTERING_ADVISOR` |
| **GĐ 1** | TBM phân công GV cho SV không có đơn nào được duyệt (INSERT đơn mới, case 3) | `advisor_registration` | *Chưa có* | `status = ASSIGNED_BY_HOD`<br>`topic_name = NULL` | `STAGE_1_REGISTERING_ADVISOR` |
| **GĐ 1** | TBM đổi GV trên đơn do TBM tạo | `advisor_registration` | `ASSIGNED_BY_HOD` | Giữ nguyên `ASSIGNED_BY_HOD`<br>Đổi `lecturer_id` | `STAGE_1_REGISTERING_ADVISOR` |
| **GĐ 1** | TBM chốt & khóa danh sách GVHD | `advisor_registration`<br>`thesis_topic` | `TEACHER_APPROVED`<br>`ASSIGNED_BY_HOD` | `TEACHER_APPROVED` → `HOD_APPROVED`<br>`ASSIGNED_BY_HOD` giữ nguyên<br>Gán `lecturer_id` (và `co_lecturer_id` nếu có GV phụ)<br>Đồng bộ `name` nếu có từ đơn | 👉 100% sinh viên chuyển thẳng: **`STAGE_2_TOPIC_CONFIRMED`** |
| **GĐ 2** | SV chưa có tên gửi tên, GVHD xác nhận | `topic_title_history`<br>`thesis_topic` | `name = NULL` | History `PENDING` → `APPROVED`<br>`name = "Tên chính thức"` | Giữ/chốt **`STAGE_2_TOPIC_CONFIRMED`** |
| **GĐ 2** | Hết hạn chốt tên, SV không gửi tên và không có PENDING | `thesis_topic` | `name = NULL` | `status = DISQUALIFIED` | Dừng ở `STAGE_2_TOPIC_CONFIRMED` |
| **GĐ 2** | Hết hạn chốt tên, tên đang chờ GVHD xác nhận | `topic_title_history` | `PENDING` | Giữ nguyên `PENDING` (Job bỏ qua, GVHD xử lý trong thời gian chấm) | Giữ nguyên `STAGE_2_TOPIC_CONFIRMED` |
| **GĐ 2+** | SV xin đổi tên & GV duyệt | `topic_title_history`<br>`thesis_topic` | `status = PENDING` | `status = APPROVED` (cập nhật `name` mới)<br>hoặc `REJECTED` (giữ `name` cũ) | Giữ nguyên mốc hiện tại |
| **GĐ 3** | SV nộp / nộp lại đề cương | `thesis_outline` | Chưa có trạng thái<br>`PENDING`<br>`REQUEST_CHANGES` | `status = PENDING` | `STAGE_2_TOPIC_CONFIRMED` |
| **GĐ 3** | GV nhận xét yêu cầu chỉnh sửa (thời gian nộp) | `thesis_outline` | `PENDING` | `status = REQUEST_CHANGES` | Giữ nguyên `STAGE_2_TOPIC_CONFIRMED` |
| **GĐ 3** | GV nhận xét chấm KHÔNG ĐẠT (thời gian chấm) | `thesis_outline`<br>`thesis_topic` | `PENDING` | `thesis_outline.status = REJECTED`<br>`thesis_topic.status = DISQUALIFIED` | Dừng ở `STAGE_2_TOPIC_CONFIRMED` |
| **GĐ 3** | GV nhận xét duyệt ĐẠT | `thesis_outline`<br>`thesis_topic` | `PENDING` | `status = APPROVED` | 👉 Nhảy mốc: **`STAGE_3_OUTLINE_APPROVED`** |
| **GĐ 3** | Hết hạn, đề cương đang chờ sửa | `thesis_outline`<br>`thesis_topic` | `REQUEST_CHANGES` | `thesis_outline.status = REJECTED`<br>`thesis_topic.status = DISQUALIFIED` | Dừng ở `STAGE_2_TOPIC_CONFIRMED` |
| **GĐ 4** | GVHD nộp phiếu theo dõi tiến độ | `thesis_progress_report` | *Chưa có* | Có 1 phiếu cho đề tài | `STAGE_3_OUTLINE_APPROVED` |
| **GĐ 4** | SV nộp / nộp lại báo cáo Final | `thesis_final_report` | Chưa nộp<br>`PENDING`<br>`REQUEST_CHANGES` | `status = PENDING` | `STAGE_3_OUTLINE_APPROVED` |
| **GĐ 4** | GVHD yêu cầu chỉnh sửa báo cáo (thời gian nộp) | `thesis_final_report` | `PENDING` | `status = REQUEST_CHANGES` | Giữ nguyên `STAGE_3_OUTLINE_APPROVED` |
| **GĐ 4** | GVHD chấm KHÔNG ĐẠT (thời gian chấm) | `thesis_final_report`<br>`thesis_topic` | `PENDING` | `thesis_final_report.status = REJECTED`<br>`thesis_topic.status = DISQUALIFIED` | Dừng ở `STAGE_3_OUTLINE_APPROVED` |
| **GĐ 4** | GVHD duyệt báo cáo Final | `thesis_final_report`<br>`thesis_topic` | `PENDING` | `status = APPROVED` | 👉 Nhảy mốc: **`STAGE_4_REPORT_APPROVED`** |
| **GĐ 4** | Hết hạn, báo cáo đang chờ sửa | `thesis_final_report`<br>`thesis_topic` | `REQUEST_CHANGES` | `thesis_final_report.status = REJECTED`<br>`thesis_topic.status = DISQUALIFIED` | Dừng ở `STAGE_3_OUTLINE_APPROVED` |
| **GĐ 5** | TBM lập Hội đồng & gán sinh viên | Hội đồng | *Chưa có* | Sinh viên thuộc 1 Hội đồng | Giữ nguyên `STAGE_4_REPORT_APPROVED` |
| **GĐ 5** | Chủ tịch/Thư ký phân công 2 GV phản biện | Hội đồng | Chưa có GVPB | GVPB thuộc Hội đồng, khác GVHD | Giữ nguyên `STAGE_4_REPORT_APPROVED` |
| **GĐ 5** | GV phản biện chấm ĐẠT | `thesis_topic` | Đang chấm | Điểm trung bình 2 GVPB $\ge$ 5.0 | 👉 Nhảy mốc: **`STAGE_5_REVIEW_PASSED`** |
| **GĐ 6** | Bảo vệ xong trước Hội đồng | `thesis_topic` | Đang bảo vệ | `status = COMPLETED` | 👉 Nhảy mốc: **`STAGE_6_DEFENSE_COMPLETED`** |
| **Bất kỳ (trừ GĐ 1)** | Vi phạm hạn nộp / Rớt | `thesis_topic` | `IN_PROGRESS` | 👉 **`status = DISQUALIFIED`** | **Dừng toàn bộ quy trình, rớt đồ án kỳ này** |

> **Bài nộp đang `PENDING` khi hết hạn:** Tên đề tài, đề cương hoặc báo cáo sinh viên đã nộp đúng hạn nhưng GV chưa xác nhận/chấm thì Job bỏ qua, sinh viên không bị `DISQUALIFIED`. GV xử lý trong thời gian chấm (`end_date < now <= grading_end_date`), chỉ được chọn ĐẠT hoặc KHÔNG ĐẠT (KHÔNG ĐẠT → `DISQUALIFIED` ngay). Hết `grading_end_date` mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date`; sinh viên không được nộp lại.

> **Ngoại lệ GĐ 1:** Quy tắc `DISQUALIFIED` không áp dụng cho GĐ 1. Hết hạn đăng ký không ai bị loại, TBM gán GV cho sinh viên quên nộp đơn hoặc bị từ chối hết. Job xử lý vi phạm (`DISQUALIFIED`) không được áp dụng cho GĐ 1; khi hết hạn đăng ký, hệ thống chỉ tự động chuyển các đơn còn `PENDING` thành `REJECTED`.