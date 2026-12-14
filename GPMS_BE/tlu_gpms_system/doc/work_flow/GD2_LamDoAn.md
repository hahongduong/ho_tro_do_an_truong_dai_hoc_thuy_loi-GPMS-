# Giai đoạn 2, 3, 4: Chốt tên đề tài, Nộp đề cương & Nộp báo cáo Final

Tài liệu gồm các phần:
* Quy tắc chung: Hạn nộp và hạn chấm (áp dụng cho GĐ 2, GĐ 3, GĐ 4)
* Quy tắc chung: Validate file tài liệu tải lên (áp dụng cho GĐ 3, GĐ 4)
* Nghiệp vụ TBM tạo và gia hạn Deadline
* Phần 3: Giai đoạn 2 - Chốt tên đề tài chính thức
* Phần 4: Giai đoạn 3 - Nộp & Thẩm định đề cương
* Phần 5: Giai đoạn 4 - Thực hiện đồ án & Nộp báo cáo Final

---

## QUY TẮC CHUNG: HẠN NỘP VÀ HẠN CHẤM (áp dụng cho GĐ 2, GĐ 3, GĐ 4)

* Hạn của GĐ 2–4 là các mốc trong bảng `semester_deadlines`. Mỗi dòng là 1 mốc mẫu (`deadline_templates`) của 1 học kỳ, gồm `start_date`, `end_date` và `status` (`NOT_STARTED` / `IN_PROGRESS` / `COMPLETED` / `EXTENDED`). **Không có** mốc hạn chấm riêng (`grading_end_date`).
* Mốc dùng cho từng giai đoạn (cả 2 mốc đều phạm vi `GLOBAL`: chung cho mọi ngành, tìm theo học kỳ với `major = null`):

| Giai đoạn | Mốc (`deadline_templates.code`) |
| :--- | :--- |
| GĐ 2 - Chốt tên lần đầu | `SV_CHINH_SUA_NOP_LAI_DE_CUONG` |
| GĐ 2 - Đổi tên | `SV_CHINH_SUA_NOP_LAI_DE_CUONG` |
| GĐ 3 - Nộp đề cương | `SV_CHINH_SUA_NOP_LAI_DE_CUONG` |
| GĐ 4 - Nộp báo cáo Final và phiếu theo dõi tiến độ | `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` |

* **GĐ 2 và GĐ 3 dùng chung 1 mốc "Hạn sinh viên chỉnh sửa & nộp lại đề cương" (`SV_CHINH_SUA_NOP_LAI_DE_CUONG`, đã chốt):** trong thời gian nộp của mốc này, sinh viên thực hiện chốt tên / đổi tên đề tài (GĐ 2) và nộp / nộp lại đề cương (GĐ 3). Ràng buộc giữa tên, GV nhận xét và đề cương:
  * Sinh viên **phải đã được phân công GVHD** và **đã có tên đề tài chính thức** (`thesis_topic.name != null`) mới được nộp đề cương (mã lỗi `OUTLINE_TOPIC_TITLE_REQUIRED` - `3101` nếu chưa có tên). Sinh viên **không cần** phải có GV nhận xét trước khi nộp đề cương.
  * Trường hợp đề tài đã có tên chính thức và sinh viên đang xin **đổi tên** (`PENDING` trong `topic_title_history`): sinh viên vẫn được nộp đề cương theo tên hiện hữu, nhưng GV nhận xét **không được duyệt ĐẠT** đề cương cho đến khi yêu cầu đổi tên được GVHD xử lý xong (xem GĐ 3 Pha 3).
  * Sinh viên **không được đổi tên** sau khi đề cương đã `APPROVED` (đề tài đã lên `STAGE_3_OUTLINE_APPROVED`). Xem GĐ 2 mục 2.
  * Hết hạn mà đề tài chưa có tên được xác nhận thì `DISQUALIFIED` (không dùng tên dự kiến ở đơn đăng ký). Xem GĐ 2 mục 1.
  * Không còn mốc riêng `CHOT_TEN_DE_TAI`.

* **Chưa cấu hình mốc** (chưa có dòng `semester_deadlines`, hoặc thiếu `start_date` / `end_date`): chặn mọi thao tác gửi / nộp / xác nhận / chấm của giai đoạn đó.
* **Trước `start_date`:** sinh viên chưa được gửi / nộp, GV chưa được xác nhận / chấm.
* **Thời gian nộp** (`start_date <= now <= end_date` và `status` khác `EXTENDED`, `COMPLETED`):
  * Sinh viên được gửi / nộp lại theo quy tắc của từng giai đoạn.
  * GV được duyệt `APPROVED` hoặc yêu cầu sửa `REQUEST_CHANGES` (GĐ 2: xác nhận hoặc từ chối tên, sinh viên gửi lại tên khác).
* **Thời gian chấm** (TBM chuyển mốc sang `status = EXTENDED`, và `start_date <= now <= end_date`):
  * Không có ngày riêng cho thời gian chấm: TBM chuyển mốc sang `EXTENDED` và dùng `end_date` làm hạn cuối GV xử lý.
  * Sinh viên **không được** gửi / nộp lại.
  * GV chỉ xử lý các bản đang `PENDING` và chỉ được chọn **ĐẠT (`APPROVED`)** hoặc **KHÔNG ĐẠT (`REJECTED`)**, không được chọn `REQUEST_CHANGES` (vì sinh viên không còn quyền nộp lại).
  * Chọn KHÔNG ĐẠT: GĐ 3, GĐ 4 chuyển ngay `thesis_topic.status = DISQUALIFIED`. GĐ 2 chỉ lưu yêu cầu là `REJECTED`: với chốt tên lần đầu, Job ở lần quét kế tiếp (tối đa 5 phút) áp dụng quy tắc "không có tên được xác nhận" (`DISQUALIFIED`); với đổi tên, đề tài giữ tên cũ.
* **Sau `end_date`, hoặc khi `status = COMPLETED`:** sinh viên và GV đều bị chặn. Nếu còn bản `PENDING`, TBM **bắt buộc** lùi `end_date` và giữ `status = EXTENDED` để GV xử lý nốt (sinh viên vẫn không được nộp lại vì mốc đang `EXTENDED`).
* **`status` không tự đổi theo thời gian:** chỉ được đặt khi TBM lưu mốc (xem mục "Nghiệp vụ TBM tạo và gia hạn Deadline" bên dưới). Các kiểm tra hạn so sánh trực tiếp `now` với `start_date` / `end_date`; riêng `EXTENDED` và `COMPLETED` phải do TBM đặt.
* **Job quét hạn** (`StageDeadlineSchedule`, chạy 5 phút/lần): coi mốc đã đóng với sinh viên khi `now >= start_date` **và** (`now > end_date` **hoặc** `status` là `EXTENDED` / `COMPLETED`). Vì vậy Job chạy ngay khi TBM chuyển mốc sang `EXTENDED`, không chờ hết `end_date`, và chạy lại mỗi 5 phút suốt thời gian mốc đóng.
  * Job chỉ xử lý các đề tài vi phạm (không nộp, hoặc đang `REQUEST_CHANGES`). Bản `PENDING` Job bỏ qua, để GV xử lý trong thời gian chấm.
* **Thời gian chấm dành cho bài nộp sát hạn (đã chốt):** sinh viên nộp / gửi đúng hạn nhưng sát giờ nên GV chưa kịp xử lý thì TBM mở thêm thời gian cho GV bằng cách chuyển mốc sang `EXTENDED` và lùi `end_date`. GV được xử lý nốt các bản `PENDING`; sinh viên **không** được nộp / gửi lại. Áp dụng cho cả yêu cầu chốt tên, đổi tên (GVHD xác nhận / từ chối) và đề cương (GV nhận xét chấm).
* Ở GĐ 2, Job không xử lý yêu cầu đổi tên (đề tài đã có tên chính thức). Hết `end_date` mà còn yêu cầu chốt tên / đổi tên `PENDING` thì TBM **bắt buộc** lùi `end_date` và giữ mốc ở `EXTENDED` để GVHD duyệt nốt.
---

## QUY TẮC CHUNG: VALIDATE FILE TÀI LIỆU TẢI LÊN (áp dụng cho GĐ 3, GĐ 4)

* Áp dụng bắt buộc tại Backend (trước khi upload lên Cloudinary) cho **4 loại file tài liệu**:
  1. **Đề cương sinh viên** (`ThesisOutline` – `submitOutline`)
  2. **Phiếu theo dõi tiến độ sinh viên** (`ThesisProgressReport` – `submitProgressReport`)
  3. **Báo cáo Final** (`ThesisFinalReport` – `submitFinalReport`)
  4. **Báo cáo check trùng / đạo văn PDF** (`plagiarismFile` – `reviewFinalReport`, bắt buộc)

| Tiêu chí validate | Quy định bắt buộc |
| :--- | :--- |
| **Tính rỗng / tên file** | File không được rỗng (`file != null && !file.isEmpty()`), có tên file gốc hợp lệ. |
| **Định dạng cho phép** | Chỉ nhận file Word (**`.doc`**, **`.docx`**) và **`.pdf`** *(kiểm tra phần mở rộng hợp lệ, không chấp nhận Excel, ảnh, file nén...)*. |
| **Dung lượng tối đa** | **Nhỏ hơn 10 MB** (`file.getSize() < 10 * 1024 * 1024` bytes, phù hợp giới hạn lưu trữ Cloudinary). |

---

## NGHIỆP VỤ TBM TẠO VÀ GIA HẠN DEADLINE (GĐ 2, GĐ 3, GĐ 4)

* **Actor:** Trưởng bộ môn (`HEAD_OF_MAJOR`), Admin, hoặc tài khoản có quyền `UPDATE_SCHEDULE`.
* **Bảng tác động:** `semester_deadlines` (mốc mẫu lấy từ `deadline_templates`).
* **Nguyên tắc chung:**
  * Danh mục mốc mẫu `deadline_templates` cố định 9 mốc (không có mốc riêng cho chốt tên), được tạo tự động nếu bảng đang trống (`POST /api/v1/deadlines/init-semester`). TBM không tạo loại mốc mới, chỉ đặt ngày cho các mốc có sẵn.
  * Mỗi học kỳ có tối đa **1 dòng** `semester_deadlines` cho mỗi mốc (mọi mốc áp dụng chung cả khoa, không thiết lập riêng theo ngành). Thiết lập lần đầu và gia hạn đều là sửa ngày / trạng thái của chính dòng đó, không tạo dòng mới.
  * Dòng của một mốc chỉ được tạo khi TBM lưu ngày cho mốc đó lần đầu. Chưa có dòng thì các thao tác GĐ 2–4 dùng mốc đó bị chặn (Quy tắc chung).

### Xem mốc (`getDeadlines`)
* `GET /api/v1/deadlines` theo học kỳ (và ngành). Quyền: Admin, TBM, GVHD, sinh viên, hoặc `VIEW_SCHEDULE`.

### Thiết lập / gia hạn mốc (`batchUpdateDeadlines`)
* `PUT /api/v1/deadlines/batch-update`, lưu nhiều mốc của 1 học kỳ trong 1 lần.
* **Input:** `semesterId` (bắt buộc) và danh sách `deadlines` (không rỗng). Mỗi phần tử gồm:
  * `deadlineId` (sửa dòng đã có), hoặc `templateId` (tìm / tạo dòng theo mốc mẫu).
  * `startDate`, `endDate` (bắt buộc).
  * `status` (tùy chọn).
* **Luồng xử lý trong Service:**
  1. Validate `startDate <= endDate` cho từng mốc.
  2. Tìm dòng của mốc trong học kỳ; chưa có thì tạo mới. Chặn nếu dòng tìm được thuộc học kỳ khác.
  3. Ghi đè `startDate`, `endDate`.
  4. `status`: request có thì dùng giá trị đó; không có thì tự tính theo thời điểm lưu (`now < startDate` → `NOT_STARTED`, `now > endDate` → `COMPLETED`, còn lại → `IN_PROGRESS`).
  5. Lưu. **Không gửi thông báo.**
* **Không kiểm tra:** thứ tự giữa các mốc, chỉ được lùi mốc (không rút ngắn), khóa sửa sau khi Job đã chạy. TBM tự đặt ngày hợp lý.
* **Cách TBM điều khiển thời gian nộp / chấm của GĐ 2–4:**
  * **Mở thời gian nộp:** đặt `startDate`, `endDate`, không gửi `status` (hệ thống tính ra `IN_PROGRESS` hoặc `NOT_STARTED`).
  * **Lùi hạn nộp cho sinh viên:** lùi `endDate`, không gửi `status` hoặc gửi `IN_PROGRESS`.
  * **Chuyển sang thời gian chấm:** gửi `status = EXTENDED`, `endDate` = hạn cuối GV xử lý. Job xử lý vi phạm ở lần quét kế tiếp.
  * **Gia hạn chấm khi còn `PENDING`:** lùi `endDate` và **gửi lại `status = EXTENDED`**. Nếu không gửi `status`, hệ thống tính lại thành `IN_PROGRESS` và sinh viên lại được nộp.
  * **Đóng hẳn:** gửi `status = COMPLETED`, hoặc để quá `endDate`.

### Cách các thao tác GĐ 2–4 tìm mốc
* **GĐ 2 (chốt tên, đổi tên):** `topic_title_history` không có khóa ngoại tới mốc. Tìm mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` theo học kỳ của đề tài, dùng cho cả chốt tên lần đầu và đổi tên. Chưa có mốc thì chặn gửi tên và xác nhận tên.
* **GĐ 3 (đề cương):** Dùng `ThesisOutline.deadline` nếu đã có; chưa có thì tìm mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` theo học kỳ. Lần nộp đầu tiên gán mốc này vào `ThesisOutline.deadline`. Job GĐ 3 luôn dùng mốc của học kỳ.
* **GĐ 4 (báo cáo):** Khi tạo bản ghi `ThesisFinalReport` lần đầu (sinh viên nộp lần đầu), gán `ThesisFinalReport.deadline` = mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` của học kỳ. Chưa có mốc thì chặn nộp. Job GĐ 4 quét từ `thesis_topic` (vì đề tài không nộp sẽ không có bản ghi `ThesisFinalReport`).

---

## PHẦN 3: GIAI ĐOẠN 2 - CHỐT TÊN ĐỀ TÀI CHÍNH THỨC

### Bước 7: Sinh viên và GVHD làm việc để chốt tên đề tài
* **Actor:** Sinh viên & GVHD.
* **Bảng tác động:** `thesis_topic`, `topic_title_history`.

#### 0. Cơ chế kích hoạt và chuyển mốc khi TBM khóa danh sách GVHD (Đã chuẩn hóa)
* **Thời điểm kích hoạt:** Khi Trưởng bộ môn bấm **"Khóa / Chốt danh sách giảng viên hướng dẫn"** ở cuối Giai đoạn 1 (`toggleLockAssignment` hoặc `finalizeSupervisors`).
* **Quy tắc chuyển mốc:** **100% sinh viên được chốt danh sách GVHD đều được chuyển thẳng lên `STAGE_2_TOPIC_CONFIRMED`** (kể cả sinh viên đã có tên đề tài hay chưa có tên đề tài / do TBM phân công trực tiếp), chính thức hoàn thành Giai đoạn 1 và mở quyền vào Giai đoạn 2:
  * **Trường hợp A (Đã có tên đề tài từ đơn đăng ký ban đầu):**
    * Hệ thống tự động đồng bộ `thesis_topic.name = advisor_registration.topic_name`.
    * Sinh viên vào thẳng Giai đoạn 2 với tên đề tài chính thức hiện hữu. Nếu cần điều chỉnh tên, sinh viên sử dụng chức năng **"Xin đổi tên đề tài"** (`POST /topic/change-title`) gửi cho GVHD duyệt.
  * **Trường hợp B (Chưa có tên đề tài - sinh viên do TBM phân công trực tiếp):**
    * `thesis_topic.name` ban đầu để `null`, nhưng mốc tiến trình **vẫn được chuyển thẳng lên `STAGE_2_TOPIC_CONFIRMED`**.
    * Khi sinh viên vào màn hình Giai đoạn 2, hệ thống nhận diện chưa có tên chính thức (`name == null`) và mở form **"Chốt tên đề tài chính thức (Lần đầu)"** (`POST /topic/confirm-title`).

#### 1. Thao tác chốt tên đề tài chính thức (Lần đầu)
* **Điều kiện tiên quyết:**
  * `thesis_topic.status == IN_PROGRESS`.
  * `thesis_topic.current_stage == STAGE_2_TOPIC_CONFIRMED` (hoặc `STAGE_1_ADVISOR_ASSIGNED`).
  * Đề tài chưa có tên chính thức (`thesis_topic.name == null`).
  * Kiểm tra không có yêu cầu nào khác của đề tài này đang ở trạng thái `PENDING` trong `topic_title_history` (chống gửi trùng lặp).
* **Quy trình:**
  1. Sinh viên nhập tên đề tài chính thức qua API `POST /topic/confirm-title` (không nhập mô tả, vì `thesis_topic` không còn field `description`) trong thời gian nộp của mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` (Quy tắc chung). Sinh viên phải hoàn tất chốt tên đề tài này với GVHD trước khi được phép nộp đề cương (GĐ 3). Tên chờ xác nhận được lưu vào `topic_title_history`, `thesis_topic.name` chưa đổi:
     * `old_name`: `null` (vì đề tài chưa có tên chính thức).
     * `new_name`: Tên sinh viên nhập.
     * `status`: `PENDING`, `requested_at` = `LocalDateTime.now()`.
  2. GVHD chính của đề tài xác nhận hoặc từ chối qua API `PUT /topic/title-request/{publicId}/review`, trong khoảng `start_date <= now <= end_date` của mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` và mốc chưa `COMPLETED` (được xử lý cả khi mốc đang `EXTENDED`). Chỉ sau khi GVHD xác nhận, tên đề tài mới được chốt.
     * Từ chối trong thời gian nộp (mốc chưa `EXTENDED`): sinh viên nhập lại tên khác.
     * Từ chối trong thời gian chấm (mốc `EXTENDED`): sinh viên không được gửi lại; Job ở lần quét kế tiếp (tối đa 5 phút) áp dụng quy tắc "không có tên được xác nhận" ở mục hết hạn bên dưới.
* **Biến động trạng thái (khi GVHD xác nhận `APPROVED`):**
  * `topic_title_history.status` = `APPROVED`.
  * `thesis_topic.name` = `history.getNewName()`.
  * 👉 `thesis_topic.current_stage` = `STAGE_2_TOPIC_CONFIRMED`. Sau khi có tên đề tài chính thức (`thesis_topic.name != null`) và đã có GVHD, sinh viên đủ điều kiện nộp đề cương ở GĐ 3 (kể cả khi TBM chưa phân công GV nhận xét).
* **Khi hết hạn chốt tên (Job chạy khi mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` đã đóng với sinh viên: quá `end_date`, hoặc TBM chuyển sang `EXTENDED` / `COMPLETED`; xem Quy tắc chung):**
  * **Phạm vi quét:** Các đề tài trong học kỳ (học kỳ đang `ONGOING`) có `thesis_topic.status == IN_PROGRESS`, chưa có tên chính thức (`thesis_topic.name == null`), và ở mốc `STAGE_1_ADVISOR_ASSIGNED` hoặc `STAGE_2_TOPIC_CONFIRMED`.
  * 👉 **Bỏ qua bản `PENDING` (Ưu tiên cao nhất):** Sinh viên đã gửi tên mới đúng hạn nhưng GVHD chưa xác nhận (`topic_title_history.status = PENDING`) thì Job **bỏ qua hoàn toàn, sinh viên KHÔNG bị loại** (đồng nhất với quy tắc ở GĐ 3 và GĐ 4). GVHD xác nhận hoặc từ chối trong thời gian chấm theo Quy tắc chung; hết `end_date` mà còn `PENDING` thì TBM bắt buộc lùi `end_date` và giữ mốc ở `EXTENDED`.
  * 👉 **Xử lý các trường hợp không có tên được xác nhận** (sinh viên không gửi tên, hoặc tên đã bị GVHD từ chối mà sinh viên không gửi lại, và không còn bản `PENDING`):
    * Hệ thống chuyển `thesis_topic.status = DISQUALIFIED`, `disqualificationReason = "Không chốt tên đề tài đúng hạn"`. Sinh viên dừng đồ án trong kỳ này.
    * Gửi **thông báo trên hệ thống** (không gửi email) cho sinh viên của từng đề tài bị loại.
  * **Thứ tự 2 Job khi cùng mốc đóng:** Job chốt tên (mục này) chạy **trước** Job đề cương (GĐ 3 Pha 4). Đề tài đã bị loại vì không chốt tên thì Job đề cương bỏ qua (chỉ quét đề tài `IN_PROGRESS`), nên lý do loại không bị ghi đè.

#### 2. Luồng hoạt động khi code Service: Đổi tên đề tài (`topic_title_history`)
* **Pha 1: Sinh viên gửi yêu cầu xin đổi tên đề tài**
  1. **Validate điều kiện:**
     * `thesis_topic.status == IN_PROGRESS`.
     * `thesis_topic.current_stage == STAGE_2_TOPIC_CONFIRMED` (đã có tên chính thức `thesis_topic.name != null` và đề cương **chưa** được duyệt ĐẠT).
     * **Không được đổi tên sau khi đề cương đã `APPROVED`** (đã chốt): đề tài đã lên `STAGE_3_OUTLINE_APPROVED` trở đi thì chặn, kể cả khi mốc còn trong thời gian nộp. Dùng mã lỗi `TOPIC_STAGE_INVALID_FOR_TITLE`.
     * Mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` đang trong thời gian nộp (Quy tắc chung). Mốc đã đóng thì không đổi tên được nữa.
     * Kiểm tra không có yêu cầu nào khác của đề tài này đang ở trạng thái `PENDING` (chống spam / gửi trùng lặp).
  2. **Thực thi:** Gọi API `POST /topic/change-title`, tạo mới 1 bản ghi vào bảng `topic_title_history`:
     * `thesis_topic_id`: ID của đề tài.
     * `old_name`: `thesis_topic.name` (tên đề tài hiện tại).
     * `new_name`: Tên đề tài mới sinh viên đề xuất.
     * `status`: `PENDING` (Chờ GVHD duyệt).
     * `requested_at`: Thời điểm gửi yêu cầu (`LocalDateTime.now()`).
     * `thesis_topic.name` **vẫn giữ nguyên tên cũ** trong thời gian chờ GVHD xét duyệt.

* **Pha 2: GVHD xem xét và Phê duyệt / Từ chối**
  1. **Validate quyền hạn:** Giảng viên thực hiện phải đúng là GVHD chính của đề tài (`teacher.id == thesis_topic.lecturer_id`). Đồng hướng dẫn (`coLecturer`) chỉ có quyền xem.
  2. **Trường hợp Phê duyệt (`APPROVED`):**
     * Cập nhật bản ghi `topic_title_history`:
       * `status = APPROVED`.
       * `reviewed_at = LocalDateTime.now()`.
       * `reviewer_id = teacher.id`.
     * **Cập nhật đề tài chính thức:**
       * `thesis_topic.name = history.getNewName()`.
  3. **Trường hợp Từ chối (`REJECTED`):**
     * Cập nhật bản ghi `topic_title_history`:
       * `status = REJECTED`.
       * `reviewed_at = LocalDateTime.now()`.
       * `reviewer_id = teacher.id`.
     * `thesis_topic.name` **giữ nguyên không đổi**.
  4. **Gửi thông báo:** Cả 2 kết quả (`APPROVED`, `REJECTED`) đều gửi **thông báo trên hệ thống** cho sinh viên (real-time qua SSE bằng `NotificationService`), **không gửi email**. Nội dung nêu kết quả và tên đề tài sinh viên đã gửi.

---

## PHẦN 4: GIAI ĐOẠN 3 - NỘP & THẨM ĐỊNH ĐỀ CƯƠNG

* **Điều kiện tiên quyết:** `thesis_topic.status == IN_PROGRESS`, đã được phân công GVHD (`lecturer != null`), `thesis_topic.current_stage == STAGE_2_TOPIC_CONFIRMED` và **đã có tên đề tài chính thức** (`thesis_topic.name != null`, chưa có đề cương `APPROVED`). Sinh viên **chưa cần** có GV nhận xét vẫn nộp được đề cương.
* **Bảng tác động:** `thesis_outline`, `thesis_outline_history`, `thesis_topic`.

### Luồng hoạt động khi code Service (4 Pha chuẩn)

#### Pha 1: Trưởng bộ môn phân công Giảng viên nhận xét (`assignCommentingLecturerManual` / `distributeCommentingLecturersEqually`)
* **Actor:** Trưởng bộ môn (`ADMIN`, `HEAD_OF_MAJOR` hoặc quyền `ASSIGN_OUTLINE_REVIEWER`).
* **Code:** `features/outline/service/impl/CommentingAssignmentServiceImpl.java`, có 2 cách phân công:
  * **Phân công thủ công:** `POST /api/v1/assignments/commenting-lecturers/manual` (hoặc alias `/api/v1/outlines/commenting-lecturers/manual`). Input: `commentingLecturerId` (hoặc `commentingLecturerPublicId`), danh sách đề tài / sinh viên `studentOrTopicIds` (hoặc `publicIds`). Một GV nhận xét được gán cho nhiều đề tài trong một lần gọi.
  * **Chia đều tự động:** `POST /api/v1/assignments/commenting-lecturers/auto-distribute` (hoặc alias `/api/v1/outlines/commenting-lecturers/auto-distribute`). Input: `semesterId`, `departmentId` (lọc theo bộ môn quản lý), `preview` (`true`: chỉ trả kết quả xem trước, không lưu; `false`: lưu CSDL).
* **Chỗ lưu:** GV nhận xét lưu trực tiếp ở **`thesis_outline.commenting_lecture_id`** (field `ThesisOutline.reviewer`, FK tới `teacher.id`). Cột `commenting_lecturer_id` trong bảng `thesis_topic` đã được **loại bỏ hoàn toàn**.
* **Khởi tạo / Cập nhật bản ghi đề cương:**
  * Nếu đề tài chưa có bản ghi `ThesisOutline` (SV chưa nộp): hệ thống **tự động khởi tạo bản ghi `ThesisOutline`** gắn với `topic` và gán `reviewer` (`status = null`).
  * Nếu đề tài đã có bản ghi `ThesisOutline` (SV đã nộp đề cương trước khi phân công GVNX): hệ thống giữ nguyên file, trạng thái (`PENDING`) và lịch sử đã nộp, chỉ cập nhật `reviewer`.
* **Quan hệ với GĐ 2 & Xem danh sách phân công:** Chốt tên / đổi tên (GĐ 2) và nộp đề cương (GĐ 3) dùng chung mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG`. Sinh viên đã có GVHD và tên đề tài có thể nộp đề cương trước hoặc sau khi TBM phân công GVNX. Sau khi TBM phân công GVNX, giảng viên nhận xét xem được danh sách sinh viên được phân công qua `GET /outline/review-list` (bao gồm cả SV chưa nộp `status = null` với `canReview = false` lẫn SV đã nộp với `canReview = true`).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * **Quy tắc BR-05:** Giảng viên nhận xét **không được trùng** với GVHD chính hoặc GV đồng hướng dẫn của đề tài (`commentingLecturer != topic.lecturer`, `commentingLecturer != topic.coLecturer`). Vi phạm thì báo `COMMENTING_LECTURER_CONFLICT_WITH_SUPERVISOR` (thủ công) hoặc `NO_VALID_COMMENTING_LECTURER_AVAILABLE` (tự động).
     * Chia đều tự động chỉ lấy đề tài trong học kỳ có `status == IN_PROGRESS` và chưa có GV nhận xét. Ứng viên là các GV đang hoạt động trong học kỳ (`SemesterAdvisor`).
     * Thuật toán Min-Workload Greedy kết hợp sắp xếp đề tài có GVHD đông sinh viên trước để giải quyết ràng buộc BR-05 tối ưu nhất.
  2. **Thực thi:**
     * Cập nhật `outline.reviewer = commentingTeacher` và lưu vào bảng `thesis_outline`.
* **Điều kiện đề tài khi phân công (đã chốt):**
  * Cả 2 cách chỉ phân công cho đề tài có `thesis_topic.status == IN_PROGRESS` (chưa bị loại).
* **Thông báo (đã chốt):** **Không** gửi thông báo cho GV nhận xét hay sinh viên khi phân công (cả 2 cách).

#### Pha 2: Sinh viên nộp đề cương (`submitOutline`)
* **Actor:** Sinh viên thực hiện đề tài.
* **Input:** `file` (MultipartFile - đề cương Word/PDF), `submissionNote` (ghi chú nộp bài), `title` (tiêu đề đề cương tùy chọn).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Sinh viên đăng nhập đúng là người sở hữu đề tài (`topic.student.id == currentStudentId`).
     * `thesis_topic.status == IN_PROGRESS` (chặn mọi thao tác nộp của sinh viên đã bị `DISQUALIFIED`).
     * `thesis_topic.lecturer != null` (đã được phân công GVHD) và `currentStage == STAGE_2_TOPIC_CONFIRMED` và `thesis_topic.name != null && !thesis_topic.name.isBlank()` (đã có tên đề tài chính thức; nếu chưa có tên báo `OUTLINE_TOPIC_TITLE_REQUIRED` - `3101`).
     * **Không bắt buộc** đề tài đã có GVNX (`outline` có thể chưa tồn tại hoặc `outline.reviewer == null`). Nếu chưa có `ThesisOutline`, hệ thống tạo mới bản ghi với `reviewer = null`.
     * **Kiểm tra Deadline:** mốc đang trong thời gian nộp (`start_date <= now <= end_date`, mốc không ở `EXTENDED` / `COMPLETED`).
     * **Trạng thái cho phép:** `ThesisOutline` có `status == null` (chưa nộp bản nội dung), `PENDING` (nộp đè trước khi GV chấm), hoặc `REQUEST_CHANGES` (nộp bản sửa). Sinh viên được nộp lại nhiều lần miễn là còn hạn. Chặn nếu đã `APPROVED` hoặc `REJECTED`.
     * **Validate file tải lên:** File không rỗng; chỉ nhận định dạng `.doc`, `.docx`, `.pdf`; dung lượng `< 10 MB`.
  2. **Thực thi (Upload & Lưu vết Lịch sử):**
     * Upload file lên Cloudinary $\rightarrow$ nhận về chuỗi đường dẫn URL (`fileUrl`).
     * **Cập nhật bản ghi chính `ThesisOutline`**:
       * Cập nhật `outlineFile = fileUrl`, `title = resolvedTitle`, `status = OutlineStatus.PENDING`, `submittedAt = LocalDateTime.now()`.
     * **Lưu vết bản ghi lịch sử trong `ThesisOutlineHistory` (Cơ chế cập nhật đè khi đang PENDING):**
       * 👉 **Nếu trước đó bài nộp đang ở `PENDING` (sinh viên nộp đè bản mới trước khi GV chấm):** Hệ thống **cập nhật đè trực tiếp vào bản ghi `ThesisOutlineHistory` đang `PENDING` gần nhất** (cập nhật `outlineHistoryFile = fileUrl`, `submissionNote = submissionNote`, `submittedAt = LocalDateTime.now()`). **Không tạo bản ghi mới** trong bảng lịch sử, giúp không sinh dữ liệu rác khi giảng viên chưa kịp chấm.
       * 👉 **Nếu nộp lần đầu (`status == null`) hoặc nộp lại bản sửa sau khi GV yêu cầu sửa (`REQUEST_CHANGES`):** Hệ thống **tạo mới 1 bản ghi trong `ThesisOutlineHistory`** với `outlineHistoryFile = fileUrl`, `submissionNote = submissionNote`, `status = OutlineStatus.PENDING`, `submittedAt = LocalDateTime.now()`.
     * Nếu đề tài đã có GV nhận xét (`outline.reviewer != null`), gửi thông báo đến GV nhận xét có bài nộp mới.

#### Pha 3: Giảng viên nhận xét thẩm định & Cho kết quả (`reviewOutline`)
* **Actor:** Giảng viên nhận xét.
* **Input:** `outlineId`, `decision` (Enum `OutlineStatus`), `feedback` (ý kiến nhận xét).
  * Thời gian nộp (mốc chưa `EXTENDED`): chỉ chọn `APPROVED` hoặc `REQUEST_CHANGES`.
  * Thời gian chấm (mốc `EXTENDED`): chỉ chọn `APPROVED` hoặc `REJECTED` (KHÔNG ĐẠT), không được chọn `REQUEST_CHANGES`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Giảng viên đăng nhập đúng là `reviewer` được phân công.
     * `ThesisOutline` đang ở trạng thái `PENDING`.
     * `thesis_topic.status == IN_PROGRESS`.
     * **Kiểm tra hạn chấm:** `start_date <= now <= end_date` và mốc chưa `COMPLETED`. Quá `end_date` thì chặn, TBM phải lùi `end_date` (giữ `EXTENDED`).
     * `decision` hợp lệ với khoảng thời gian hiện tại như mô tả ở Input.
     * **Chỉ được chọn `APPROVED` khi tên đề tài đã được GVHD xác nhận (đã chốt):** `thesis_topic.name != null`, `currentStage == STAGE_2_TOPIC_CONFIRMED` và không có yêu cầu chốt tên / đổi tên nào của đề tài đang `PENDING` trong `topic_title_history`. Vi phạm thì báo `OUTLINE_TOPIC_TITLE_NOT_CONFIRMED` (mã mới, xem bên dưới). `REQUEST_CHANGES` và `REJECTED` không cần điều kiện này.
       * Trong thời gian chấm (`EXTENDED`), nếu tên còn `PENDING` thì GVHD cần xác nhận tên trước, sau đó GV nhận xét mới duyệt ĐẠT được.
       * Nếu đề tài không thể có tên được xác nhận (chưa gửi tên, hoặc bị từ chối mà không gửi lại) thì GV nhận xét chỉ chọn được `REQUEST_CHANGES` (thời gian nộp) hoặc `REJECTED` (thời gian chấm); hết hạn thì đề tài bị Job chốt tên loại (GĐ 2 mục 1).
     * **Mã lỗi mới cần thêm vào `ErrorCode.java`** (nhóm `OUTLINE_*`; dải `3089–3099` đã dành cho GĐ 4 nên đánh số `3100`):

| Tên | Mã | HTTP | Message |
| :--- | :--- | :--- | :--- |
| `OUTLINE_TOPIC_TITLE_NOT_CONFIRMED` | 3100 | `CONFLICT` | Tên đề tài chưa được GVHD xác nhận, chưa thể duyệt đạt đề cương |
| `OUTLINE_TOPIC_TITLE_REQUIRED` | 3101 | `CONFLICT` | Đề tài chưa có tên chính thức, vui lòng chốt tên đề tài trước khi nộp đề cương |

  2. **Thực thi cập nhật kết quả:**
     * **Cập nhật History (lần nộp gần nhất)**:
       * Gán `reviewer = giảng viên nhận xét`, `reviewFeedback = feedback`, `status = decision`, `reviewedAt = LocalDateTime.now()`.
     * **Cập nhật Outline chính**:
       * Gán `status = decision`, `reviewFeedback = feedback`, `reviewedAt = LocalDateTime.now()`.
  3. **Rẽ nhánh trạng thái đồ án:**
     * 👉 **Nếu Duyệt ĐẠT (`APPROVED`):**
       * Tự động nâng mốc tiến trình đề tài: `thesis_topic.currentStage = STAGE_3_OUTLINE_APPROVED`.
       * Sinh viên hoàn thành GĐ 3, chính thức mở quyền bước sang GĐ 4 (Làm đồ án & theo dõi tiến độ).
     * 👉 **Nếu Chưa đạt / Yêu cầu chỉnh sửa (`REQUEST_CHANGES`):**
       * Mốc tiến trình giữ nguyên (`STAGE_1_ADVISOR_ASSIGNED` hoặc `STAGE_2_TOPIC_CONFIRMED`).
       * Sinh viên nhận thông báo kèm nhận xét của GV để sửa lại bài và nộp lại, được nộp nhiều lần miễn là còn hạn Deadline.
     * 👉 **Nếu KHÔNG ĐẠT (`REJECTED`, chỉ trong thời gian chấm):**
       * Chuyển `thesis_topic.status = DISQUALIFIED`, `disqualificationReason = "Không hoàn thành phê duyệt đề cương đúng hạn"`.
  4. **Gửi thông báo:** Cả 3 kết quả (`APPROVED`, `REQUEST_CHANGES`, `REJECTED`) đều gửi **thông báo trên hệ thống** cho sinh viên (real-time qua SSE bằng `NotificationService`), **không gửi email**. Nội dung nêu kết quả đề cương và nhận xét của GV nhận xét.

#### Pha 3b: GVHD viết nhận xét cho đề cương (`writeAdvisorFeedback`)
* **Actor:** Giảng viên hướng dẫn của đề tài.
* **Input:** `outlineId`, `feedback` (ý kiến nhận xét của GVHD).
* **Đặc điểm:** Nhận xét của GVHD chỉ mang tính góp ý cho sinh viên. GVHD **không** quyết định kết quả đề cương: không đổi `ThesisOutline.status`, không đổi `thesis_topic.currentStage` (quyết định ĐẠT / YÊU CẦU SỬA / KHÔNG ĐẠT vẫn thuộc GV nhận xét ở Pha 3).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Giảng viên đăng nhập đúng là GVHD của đề tài (`topic.lecturer.id == currentTeacherId`).
     * `thesis_topic.status == IN_PROGRESS`.
     * Sinh viên **đã nộp đề cương** (`ThesisOutline.status != null`, tức đã có `outlineFile`). Chưa nộp thì chặn.
     * **Kiểm tra hạn chấm:** `start_date <= now <= end_date` và mốc chưa `COMPLETED` (mốc lấy từ `ThesisOutline.deadline`, chưa có thì lấy mốc của học kỳ). GVHD được nhận xét cả trong thời gian nộp lẫn thời gian chấm; quá `end_date` thì chặn (nếu TBM lùi `end_date` thì GVHD được nhận xét tới mốc mới).
  2. **Thực thi:**
     * Gán `ThesisOutline.advisorFeedback = feedback`. GVHD được viết lại nhiều lần, lần sau ghi đè lần trước.
     * `advisorFeedback` chỉ lưu ở `ThesisOutline` (bảng `thesis_outline_history` không có field này nên không lưu vết theo từng lần nộp).
     * Gửi thông báo cho sinh viên: *"GVHD đã nhận xét đề cương"*.

#### Pha 4: Job tự động quét khi hết hạn Deadline (Scheduled Task)
* **Actor:** Hệ thống chạy tự động khi đợt nộp đề cương kết thúc.
* **Lưu ý:** Job xử lý vi phạm (`DISQUALIFIED`) không áp dụng cho Giai đoạn 1; hết hạn đăng ký GVHD không ai bị `DISQUALIFIED`, hệ thống chỉ tự động chuyển các đơn `advisor_registration` còn `PENDING` thành `REJECTED`.
* **Luồng xử lý trong Service:**
  1. Quét các đề tài trong học kỳ (học kỳ đang `ONGOING`) có `thesis_topic.status == IN_PROGRESS` (bỏ qua đề tài đã `DISQUALIFIED`), đang ở mốc `STAGE_1_ADVISOR_ASSIGNED` hoặc `STAGE_2_TOPIC_CONFIRMED` (chưa có đề cương `APPROVED`), chạy **sau** Job chốt tên (GĐ 2 mục 1), khi mốc `SV_CHINH_SUA_NOP_LAI_DE_CUONG` của học kỳ đã đóng với sinh viên (quá `end_date`, hoặc TBM chuyển sang `EXTENDED` / `COMPLETED`; xem Quy tắc chung). Đề tài chưa nộp lần nào có thể chưa có bản ghi `ThesisOutline`.
  2. **Điều kiện vi phạm:**
     * Sinh viên không nộp bài (không có bản ghi `ThesisOutline`, hoặc `status == null`), HOẶC
     * Đề cương đang ở `REQUEST_CHANGES` (sinh viên không nộp lại bản sửa trước hạn).
  3. **Bỏ qua bản `PENDING`:** Đề cương sinh viên đã nộp đúng hạn nhưng GV nhận xét chưa chấm (`status == PENDING`) thì Job không xử lý, sinh viên không bị loại. GV nhận xét chấm ĐẠT hoặc KHÔNG ĐẠT trong thời gian chấm (Pha 3); hết `end_date` mà còn `PENDING` thì TBM bắt buộc lùi `end_date` và giữ mốc ở `EXTENDED`.
  4. **Thực thi (với đề tài vi phạm):**
     * Nếu đề cương đang ở `REQUEST_CHANGES`: tự động chuyển `ThesisOutline.status = OutlineStatus.REJECTED`.
     * Chuyển trạng thái đề tài: `thesis_topic.status = DISQUALIFIED`.
     * Ghi rõ: `disqualificationReason = "Không hoàn thành phê duyệt đề cương đúng hạn"`.
     * Dừng quyền thực hiện đồ án của sinh viên trong kỳ này.
     * Gửi **thông báo trên hệ thống** (không gửi email) cho sinh viên của từng đề tài vi phạm: đề cương bị chuyển `REJECTED` (nếu đang `REQUEST_CHANGES`) và đề tài bị `DISQUALIFIED` vì không hoàn thành đề cương đúng hạn.


## PHẦN 5: GIAI ĐOẠN 4 - THỰC HIỆN ĐỒ ÁN & NỘP BÁO CÁO FINAL
* **Điều kiện tiên quyết:** `thesis_topic.status == IN_PROGRESS` và `thesis_topic.current_stage >= STAGE_3_OUTLINE_APPROVED`.
* **Bảng tác động:** `thesis_progress_report`, `thesis_final_report`, `thesis_final_report_history`, `thesis_topic`.

### Luồng hoạt động khi code Service (4 Pha chuẩn)

#### Pha 1: GVHD nộp Phiếu theo dõi tiến độ (`submitProgressReport`)
* **Actor:** Giảng viên hướng dẫn (Supervisor).
* **Input:** `topicId`, `file` (MultipartFile - phiếu theo dõi tiến độ định dạng Word `.doc`/`.docx` hoặc `.pdf`), `supervisorNote` (nhận xét đánh giá chung).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Đề tài hợp lệ: `status == IN_PROGRESS` và `currentStage == STAGE_3_OUTLINE_APPROVED` (đang trong GĐ 4, chưa được duyệt hoàn thành báo cáo Final lên `STAGE_4_REPORT_APPROVED`).
     * Giảng viên thực hiện phải đúng là GVHD chính của đề tài (`topic.lecturer.id == currentTeacherId`). GVHD đồng hướng dẫn (`coLecturer`) **không** được nộp phiếu (đã chốt, đồng nhất với GĐ 2).
     * **Kiểm tra Deadline (đã chốt, theo Quy tắc chung):** Chưa có mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` cho học kỳ thì chặn (`REPORT_DEADLINE_NOT_FOUND`). Có mốc thì phải `start_date <= now <= end_date` và mốc chưa `COMPLETED` (được nộp cả khi mốc đang `EXTENDED`). Trước `start_date`, quá `end_date` hoặc mốc `COMPLETED` thì chặn (`PROGRESS_REPORT_DEADLINE_CLOSED`).
     * **Validate file tải lên:** File không rỗng; chỉ nhận định dạng `.doc`, `.docx`, `.pdf`; dung lượng `< 10 MB`.
  2. **Thực thi:**
     * Upload file lên Cloudinary $\rightarrow$ lưu BE nhận chuỗi URL (`fileUrl`).
     * Tìm bản ghi `ThesisProgressReport` theo `topicId`:
       * Nếu chưa có: Tạo mới `ThesisProgressReport` gắn với `topic`, gán `supervisor`.
       * Nếu đã có: Cho phép GVHD cập nhật lại file và ghi chú mới khi đề tài còn `IN_PROGRESS` và chưa lên `STAGE_4_REPORT_APPROVED` (kể cả trong thời gian chấm khi mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` đang `EXTENDED`, để GVHD nộp phiếu rồi chấm bài đang `PENDING`).
     * Gán `progressFile = fileUrl`, `supervisorNote = supervisorNote`, `submittedAt = LocalDateTime.now()`.
     * Lưu vào Database.
     * Bắn thông báo cho sinh viên: *"GVHD đã nộp phiếu theo dõi tiến độ"*.

#### Pha 2: Sinh viên nộp Báo cáo Final (`submitFinalReport`)
* **Actor:** Sinh viên thực hiện đề tài.
* **Input:** `topicId`, `file` (MultipartFile - báo cáo toàn văn Word/PDF).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Sinh viên đăng nhập đúng là chủ sở hữu đề tài (`topic.student.id == currentStudentId`).
     * `thesis_topic.status == IN_PROGRESS` (chặn mọi thao tác nộp của sinh viên đã bị `DISQUALIFIED`).
     * `currentStage >= STAGE_3_OUTLINE_APPROVED`.
     * **Kiểm tra Deadline:** mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` đang trong thời gian nộp (`start_date <= now <= end_date`, mốc không ở `EXTENDED` / `COMPLETED`).
     * **Trạng thái cho phép:** `ThesisFinalReport` chưa nộp, hoặc đang ở `PENDING` (nộp đè trước khi GV chấm), hoặc `REQUEST_CHANGES` (nộp bản sửa). Sinh viên được nộp lại nhiều lần miễn là còn hạn. Chặn nếu đã `APPROVED` hoặc `REJECTED`.
     * **Validate file tải lên:** File không rỗng; chỉ nhận định dạng `.doc`, `.docx`, `.pdf`; dung lượng `< 10 MB`.
  2. **Thực thi (Upload & Lưu vết Lịch sử):**
     * Upload file lên Cloudinary $\rightarrow$ nhận chuỗi URL (`fileUrl`).
     * Tìm hoặc tạo mới bản ghi `ThesisFinalReport` gắn với `topic`.
     * **Tạo bản ghi mới trong `ThesisFinalReportHistory`**:
       * Lưu `finalHistoryFile = fileUrl`, `status = FinalReportStatus.PENDING`, `submittedAt = LocalDateTime.now()`.
     * **Cập nhật `ThesisFinalReport` chính**:
       * Cập nhật `finalReportFile = fileUrl`, `status = FinalReportStatus.PENDING`, `submittedAt = LocalDateTime.now()`.
     * Gửi thông báo đến GVHD: *"Sinh viên đã nộp báo cáo hoàn thiện (Final Report)"*.

#### Pha 3: GVHD kiểm tra đạo văn & Thẩm định Báo cáo Final (`reviewFinalReport`)
* **Actor:** Giảng viên hướng dẫn.
* **Input:** `finalReportId`, `plagiarismRate` (Double - tỷ lệ đạo văn %), `plagiarismFile` (MultipartFile - file kết quả quét Turnitin/DoIT, bắt buộc), `decision` (Enum `FinalReportStatus`), `feedback` (ý kiến nhận xét).
  * Thời gian nộp (mốc chưa `EXTENDED`): chỉ chọn `APPROVED` hoặc `REQUEST_CHANGES`.
  * Thời gian chấm (mốc `EXTENDED`): chỉ chọn `APPROVED` hoặc `REJECTED` (KHÔNG ĐẠT), không được chọn `REQUEST_CHANGES`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Người duyệt đúng là GVHD chính của đề tài (`topic.lecturer.id == currentTeacherId`). GVHD đồng hướng dẫn (`coLecturer`) **không** được duyệt (đã chốt, đồng nhất với GĐ 2).
     * Báo cáo đang ở trạng thái `PENDING`.
     * `thesis_topic.status == IN_PROGRESS`.
     * **Kiểm tra hạn chấm:** `start_date <= now <= end_date` và mốc chưa `COMPLETED` (mốc lấy từ `ThesisFinalReport.deadline`). Quá `end_date` thì chặn, TBM phải lùi `end_date` (giữ `EXTENDED`).
     * `decision` hợp lệ với khoảng thời gian hiện tại như mô tả ở Input.
     * **Validate tỷ lệ đạo văn (`plagiarismRate`, đã chốt):** Bắt buộc nhập; phải nằm trong khoảng `0 <= plagiarismRate <= 100` (%). Bỏ trống hoặc ngoài khoảng thì chặn.
     * **Quy tắc tỷ lệ đạo văn tối đa 35% (đã chốt):**
       * Báo cáo chỉ đủ điều kiện duyệt **ĐẠT (`APPROVED`)** khi **`plagiarismRate <= 35.0%`**.
       * Nếu **`plagiarismRate > 35.0%`**: Hệ thống **tuyệt đối KHÔNG CHO PHÉP chọn `APPROVED`**. Nếu GVHD cố tình chọn `APPROVED`, hệ thống chặn lại và báo lỗi `PLAGIARISM_RATE_EXCEEDED` *(Tỷ lệ đạo văn vượt quá 35%, không đủ điều kiện phê duyệt Đạt)*.
       * Khi `plagiarismRate > 35.0%`:
         * *Trong thời gian nhận bài (mốc chưa `EXTENDED`):* GVHD chọn **`REQUEST_CHANGES`** (Yêu cầu chỉnh sửa), hệ thống cho phép sinh viên chỉnh sửa lại bài để giảm tỷ lệ trùng lặp và **nộp lại báo cáo**. Sinh viên được nộp lại nhiều lần miễn là còn trong thời hạn nộp của mốc.
         * *Trong thời gian chấm (mốc `EXTENDED`):* Do sinh viên không còn quyền nộp lại, nếu tỷ lệ đạo văn quá 35% thì GVHD chỉ được chọn **`REJECTED`** (Không đạt).
     * **Validate file check trùng (`plagiarismFile`, đã chốt):** Bắt buộc tải lên. File không rỗng; chỉ nhận định dạng `.doc`, `.docx`, `.pdf`; dung lượng `< 10 MB`.
     * **Cơ chế tự động đọc file và đối chiếu tỷ lệ trùng lặp (`PlagiarismReportExtractorService`):**
       Để đảm bảo tính trung thực, khách quan và loại trừ triệt để sai sót thao tác (GVHD nhập nhầm số liệu hoặc tải nhầm file báo cáo của sinh viên khác), hệ thống tích hợp module kiểm tra và đối chiếu tự động file PDF báo cáo kiểm tra trùng lặp:
       * **Kiến trúc bóc tách 2 tầng (Hybrid Engine):**
         * *Tầng 1 - Apache PDFBox + Regex (Xử lý chính, 99% trường hợp):* Đọc text layer ở Trang 1 của file PDF, nhận diện tiêu đề báo cáo chuẩn, bóc tách điểm trùng lặp và mã sinh viên siêu tốc (vài mili-giây, hoàn toàn miễn phí và bảo mật nội bộ).
         * *Tầng 2 - Spring AI Vision Fallback (Xử lý file scan/ảnh chụp):* Nếu file PDF không có text layer (ảnh chụp/scan), hệ thống tự động render Trang 1 thành ảnh và gọi Multimodal ChatClient để trích xuất dữ liệu. Nếu AI gặp sự cố mạng hoặc timeout, hệ thống trả về lỗi `AI_SERVICE_TIMEOUT` (*Mạng rớt & AI timeout. Hãy thử lại*).
       * **Các ràng buộc đối chiếu khắt khe:**
         1. *Kiểm tra tính toàn vẹn & chống gian lận file:* So khớp điểm số ở mục thông tin và biểu đồ kết quả trên Trang 1. Nếu có sự sai lệch giữa hai vị trí $\rightarrow$ chặn và báo lỗi `PLAGIARISM_REPORT_INTERNAL_INCONSISTENCY`.
         2. *Đối chiếu 1-1 giữa tỷ lệ GVHD nhập và tỷ lệ thực tế trong file PDF:* Tỷ lệ `plagiarismRate` GVHD nhập phải khớp hoàn toàn với tỷ lệ trích xuất được từ file báo cáo (sai số cho phép $< 0.01\%$). Nếu không khớp, hệ thống chặn lại và báo lỗi `PLAGIARISM_SCORE_MISMATCH`.
         3. *Kiểm tra ngưỡng tối đa 35%:* Điểm số bóc tách từ file báo cáo không được vượt quá `35.0%`. Nếu vượt quá $\rightarrow$ báo lỗi `PLAGIARISM_RATE_EXCEEDED`.
         4. *Đối chiếu Mã sinh viên (Chống nộp nhầm file của sinh viên khác):* Hệ thống bóc tách mã sinh viên từ mục *Tên tài liệu* trên báo cáo PDF (quy chuẩn `Lop_MSV_HoTen`) và đối chiếu với mã sinh viên của đề tài đang duyệt (`expectedStudentId`). Nếu không tìm thấy MSV hoặc MSV không khớp $\rightarrow$ báo lỗi `PLAGIARISM_REPORT_STUDENT_ID_NOT_FOUND` hoặc `PLAGIARISM_REPORT_STUDENT_ID_MISMATCH`.
     * **Điều kiện tiên quyết (đã chốt):** GVHD phải **đã nộp Phiếu theo dõi tiến độ** (`ThesisProgressReport`) cho đề tài. Chưa nộp thì **chặn mọi quyết định** (`APPROVED`, `REQUEST_CHANGES`, `REJECTED`), báo `PROGRESS_REPORT_NOT_SUBMITTED`.
  2. **Thực thi cập nhật kết quả:**
     * Upload file kết quả quét đạo văn $\rightarrow$ lấy chuỗi URL `plagiarismUrl`.
     * **Cập nhật History (lần nộp gần nhất)**:
       * Gán `plagiarismRate = plagiarismRate`, `plagiarismHistoryFile = plagiarismUrl`, `supervisorFeedback = feedback`, `status = decision`, `reviewedAt = LocalDateTime.now()`.
     * **Cập nhật `ThesisFinalReport` chính**:
       * Gán `plagiarismRate = plagiarismRate`, `plagiarismFile = plagiarismUrl`, `supervisorFeedback = feedback`, `status = decision`, `reviewedAt = LocalDateTime.now()`.
       
  3. **Rẽ nhánh trạng thái đồ án:**
     * 👉 **Nếu Duyệt ĐẠT (`APPROVED`):**
       * Điều kiện: `plagiarismRate <= 35.0%` và nội dung báo cáo đạt yêu cầu.
       * Tự động nâng mốc tiến trình đề tài: 
         `thesis_topic.currentStage = STAGE_4_REPORT_APPROVED`.
       * Sinh viên hoàn thành GĐ 4, **đủ điều kiện chuyển sang GĐ 5 (Thành lập Hội đồng & phân công GV phản biện)**.
     * 👉 **Nếu Chưa đạt / Yêu cầu chỉnh sửa (`REQUEST_CHANGES`):**
       * Áp dụng khi `plagiarismRate > 35.0%` hoặc nội dung chuyên môn cần sửa chữa bổ sung (trong thời gian nhận bài).
       * Mốc tiến trình giữ nguyên `STAGE_3_OUTLINE_APPROVED`.
       * Sinh viên nhận thông báo kèm tỷ lệ đạo văn, file kết quả quét và nhận xét để sửa lại bài và nộp lại; được nộp lại nhiều lần miễn là còn hạn Deadline.
     * 👉 **Nếu KHÔNG ĐẠT (`REJECTED`, chỉ trong thời gian chấm):**
       * Áp dụng khi `plagiarismRate > 35.0%` hoặc nội dung không đạt yêu cầu mà không còn thời gian nộp lại.
       * Chuyển `thesis_topic.status = DISQUALIFIED`, `disqualificationReason = "Không hoàn thành phê duyệt báo cáo đúng hạn"`.
       * Sinh viên bị dừng đồ án (coi như trượt đồ án trong kỳ này), không được phân công ra phản biện ở Giai đoạn 5.
  4. **Gửi thông báo:** Cả 3 kết quả (`APPROVED`, `REQUEST_CHANGES`, `REJECTED`) đều gửi **thông báo trên hệ thống** cho sinh viên (real-time qua SSE bằng `NotificationService`), **không gửi email**. Nội dung nêu kết quả báo cáo, tỷ lệ đạo văn và nhận xét của GVHD.

#### Pha 4: Job tự động quét khi hết hạn Deadline Báo cáo (Scheduled Task)
* **Actor:** Hệ thống chạy tự động khi đợt nộp báo cáo kết thúc.
* **Luồng xử lý trong Service:**
  1. Quét các đề tài trong học kỳ (học kỳ đang `ONGOING`) có `thesis_topic.status == IN_PROGRESS` (bỏ qua đề tài đã `DISQUALIFIED`), đang ở mốc `STAGE_3_OUTLINE_APPROVED`, khi mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` của học kỳ đã đóng với sinh viên (quá `end_date`, hoặc TBM chuyển sang `EXTENDED` / `COMPLETED`; xem Quy tắc chung).
  2. **Thứ tự kiểm tra ưu tiên:**
     * 👉 **Ưu tiên 1 - Bỏ qua bản `PENDING` (Không xử lý, không bị loại):**
       Nếu sinh viên đã nộp báo cáo đúng hạn và đang ở trạng thái `PENDING` thì Job **bỏ qua hoàn toàn, sinh viên KHÔNG bị loại** (kể cả khi GVHD chưa nộp Phiếu theo dõi tiến độ). Trách nhiệm nộp phiếu và chấm bài thuộc về GVHD, thực hiện trong thời gian chấm (Pha 1, Pha 3); hết `end_date` mà còn `PENDING` thì TBM bắt buộc lùi `end_date` và giữ mốc ở `EXTENDED`.
     * 👉 **Ưu tiên 2 - Xử lý vi phạm kỷ luật (`DISQUALIFIED` - Trượt đồ án):**
       Chỉ áp dụng với các đề tài vi phạm:
       - Sinh viên không nộp báo cáo Final trước hạn (`thesis_final_report == null` hoặc `status == null`), HOẶC
       - Báo cáo đang ở `REQUEST_CHANGES` (do tỷ lệ đạo văn quá 35% hoặc do nội dung chưa đạt mà sinh viên không nộp lại bản sửa trước khi hết hạn).
  3. **Thực thi (với đề tài vi phạm):**
     * Nếu báo cáo đang ở `REQUEST_CHANGES`: tự động chuyển `ThesisFinalReport.status = FinalReportStatus.REJECTED`.
     * Chuyển trạng thái đề tài: `thesis_topic.status = DISQUALIFIED`.
     * Ghi rõ lý do: `disqualificationReason = "Không hoàn thành phê duyệt báo cáo đúng hạn"`.
     * Sinh viên bị dừng đồ án, không được phân công ra phản biện ở Giai đoạn 5.
     * Gửi **thông báo trên hệ thống** (không gửi email) cho sinh viên của từng đề tài vi phạm: báo cáo bị chuyển `REJECTED` (nếu đang `REQUEST_CHANGES`) và đề tài bị `DISQUALIFIED` vì không hoàn thành báo cáo đúng hạn.

#### Các API xem của GĐ 4 (đã chốt)
* **Sinh viên** (chỉ xem đề tài của chính mình, `topic.student.id == currentStudentId`):
  * Xem báo cáo Final của mình (`ThesisFinalReport`): file, trạng thái, tỷ lệ đạo văn, file kết quả quét, nhận xét của GVHD.
  * Xem lịch sử các lần nộp báo cáo (`ThesisFinalReportHistory`).
  * Xem phiếu theo dõi tiến độ do GVHD nộp (`ThesisProgressReport`): file phiếu, `supervisorNote`.
* **GVHD:**
  * Xem danh sách báo cáo Final của các sinh viên mình hướng dẫn.
  * Được xem cả khi là GVHD chính (`topic.lecturer`) lẫn GVHD đồng hướng dẫn (`topic.coLecturer`). GVHD đồng hướng dẫn **chỉ được xem**, không được nộp phiếu tiến độ hay duyệt báo cáo (Pha 1, Pha 3).

#### Phân quyền GĐ 4 (đã chốt)
* Viết theo mẫu đang dùng ở GĐ 3 (`ThesisOutlineServiceImpl`): `@PreAuthorize` đặt ở Service, dạng `hasAuthority('<quyền>') or hasRole('<vai trò>')`. Các quyền dưới đây **đã có sẵn** trong `db_update/data_role_permissions.txt`, không tạo quyền mới.
* `@PreAuthorize` chỉ kiểm tra vai trò. Service vẫn phải kiểm tra đúng người: sinh viên là chủ đề tài, GVHD là `topic.lecturer` (thao tác ghi) hoặc `topic.lecturer` / `topic.coLecturer` (thao tác xem). Sai người thì báo `FORBIDDEN`.

| Thao tác | `@PreAuthorize` | Kiểm tra người trong Service |
| :--- | :--- | :--- |
| Pha 1 `submitProgressReport` | `hasAuthority('SUBMIT_PROGRESS_FORM') or hasRole('SUPERVISOR')` | GVHD chính |
| Pha 2 `submitFinalReport` | `hasAuthority('SUBMIT_REPORT') or hasRole('STUDENT')` | Chủ đề tài |
| Pha 3 `reviewFinalReport` | `hasAuthority('REVIEW_REPORT') or hasRole('SUPERVISOR')` | GVHD chính |
| Sinh viên xem báo cáo, lịch sử, phiếu tiến độ | `hasAuthority('VIEW_TOPIC') or hasAuthority('SUBMIT_REPORT') or hasRole('STUDENT')` | Chủ đề tài |
| GVHD xem danh sách báo cáo | `hasAuthority('VIEW_REPORT') or hasRole('SUPERVISOR')` | GVHD chính hoặc đồng hướng dẫn |

* Quyền `SUBMIT_PLAGIARISM_RESULT` **không kiểm tra riêng**: file kết quả quét đạo văn nộp cùng lúc với quyết định duyệt ở Pha 3, nên dùng chung quyền `REVIEW_REPORT`.

#### Mã lỗi GĐ 4 (đã chốt)
* Thêm vào `ErrorCode.java` theo mẫu nhóm `OUTLINE_*` của GĐ 3: lỗi nhập liệu dùng `4000`, lỗi nghiệp vụ đánh số tiếp từ `3089`. Thêm comment nhóm `// FINAL REPORT & PROGRESS REPORT (STAGE 4) (3089 - 3099)`.
* **Dùng lại mã có sẵn:** `THESIS_TOPIC_NOT_FOUND` (3049, không tìm thấy đề tài), `TOPIC_NOT_IN_PROGRESS` (3057, đề tài không `IN_PROGRESS`), `FORBIDDEN` (2001, sai người thực hiện / xem).

| Mã | Code | HttpStatus | Message | Dùng ở |
| :--- | :--- | :--- | :--- | :--- |
| `REPORT_FILE_EMPTY` | 4000 | `BAD_REQUEST` | File tải lên không được để trống | Pha 1, 2, 3 |
| `REPORT_FILE_INVALID_FORMAT` | 4000 | `BAD_REQUEST` | File tải lên chỉ nhận định dạng .doc, .docx hoặc .pdf | Pha 1, 2, 3 |
| `REPORT_FILE_TOO_LARGE` | 4000 | `BAD_REQUEST` | File tải lên phải nhỏ hơn 10MB | Pha 1, 2, 3 |
| `FINAL_REPORT_DECISION_NULL` | 4000 | `BAD_REQUEST` | Vui lòng chọn kết quả thẩm định báo cáo | Pha 3 |
| `PLAGIARISM_RATE_REQUIRED` | 4000 | `BAD_REQUEST` | Vui lòng nhập tỷ lệ đạo văn | Pha 3 |
| `PLAGIARISM_RATE_INVALID` | 4000 | `BAD_REQUEST` | Tỷ lệ đạo văn phải nằm trong khoảng 0% đến 100% | Pha 3 |
| `PLAGIARISM_RATE_EXCEEDED` | 4000 | `BAD_REQUEST` | Tỷ lệ đạo văn vượt quá 35%, không đủ điều kiện phê duyệt Đạt | Pha 3 |
| `PLAGIARISM_REPORT_FILE_REQUIRED` | 4000 | `BAD_REQUEST` | Vui lòng tải lên file PDF báo cáo kiểm tra trùng lặp! | Pha 3 |
| `PLAGIARISM_REPORT_DATA_NOT_FOUND` | 4000 | `BAD_REQUEST` | Không tìm thấy dữ liệu tỷ lệ trùng lặp hợp lệ trên trang 1 của tài liệu. Vui lòng kiểm tra lại đúng mẫu báo cáo PDF! | Pha 3 |
| `PLAGIARISM_SCORE_MISMATCH` | 4000 | `BAD_REQUEST` | Số liệu không khớp! Tỷ lệ trùng lặp bạn nhập khác với kết quả trong file báo cáo PDF. Vui lòng kiểm tra lại tài liệu! | Pha 3 |
| `EXPECTED_STUDENT_ID_REQUIRED` | 4000 | `BAD_REQUEST` | Mã sinh viên cần đối chiếu (expectedStudentId) không được để trống! | Pha 3 |
| `PLAGIARISM_REPORT_STUDENT_ID_NOT_FOUND` | 4000 | `BAD_REQUEST` | Không tìm thấy Mã sinh viên hợp lệ trong mục 'Tên tài liệu' của file báo cáo PDF (Quy chuẩn: Lop_MSV_HoTen)! | Pha 3 |
| `PLAGIARISM_REPORT_STUDENT_ID_MISMATCH` | 4000 | `BAD_REQUEST` | Cảnh báo nhầm tài liệu! File báo cáo PDF có mã sinh viên không khớp với sinh viên đang duyệt. | Pha 3 |
| `PDF_FILE_EMPTY` | 4000 | `BAD_REQUEST` | File PDF rỗng! | Pha 3 |
| `PLAGIARISM_REPORT_INTERNAL_INCONSISTENCY` | 4000 | `BAD_REQUEST` | Phát hiện bất thường trong file PDF: 'Điểm trùng lặp' ở phần thông tin không khớp với biểu đồ kết quả! | Pha 3 |
| `AI_SERVICE_TIMEOUT` | 4000 | `BAD_REQUEST` | Mạng rớt & AI timeout. Hãy thử lại | Pha 3 |
| `THESIS_FINAL_REPORT_NOT_FOUND` | 3089 | `NOT_FOUND` | Không tìm thấy báo cáo Final của đề tài | Pha 3, API xem |
| `REPORT_STAGE_INVALID` | 3090 | `CONFLICT` | Đề tài chưa được duyệt đề cương hoặc không ở giai đoạn làm báo cáo | Pha 1, 2 |
| `FINAL_REPORT_ALREADY_FINALIZED` | 3091 | `CONFLICT` | Báo cáo đã được phê duyệt hoặc đã có kết quả cuối cùng, không thể nộp lại | Pha 2 |
| `FINAL_REPORT_NOT_PENDING` | 3092 | `CONFLICT` | Báo cáo không ở trạng thái chờ thẩm định | Pha 3 |
| `PROGRESS_REPORT_NOT_SUBMITTED` | 3093 | `CONFLICT` | GVHD chưa nộp phiếu theo dõi tiến độ cho đề tài này | Pha 3 |
| `REPORT_DEADLINE_NOT_FOUND` | 3094 | `NOT_FOUND` | Chưa cấu hình thời hạn nộp báo cáo cho học kỳ này | Pha 1, 2, 3 |
| `FINAL_REPORT_SUBMISSION_DEADLINE_CLOSED` | 3095 | `FORBIDDEN` | Thời hạn sinh viên nộp báo cáo chưa mở hoặc đã kết thúc | Pha 2 |
| `PROGRESS_REPORT_DEADLINE_CLOSED` | 3096 | `FORBIDDEN` | Thời hạn nộp phiếu theo dõi tiến độ chưa mở hoặc đã kết thúc | Pha 1 |
| `FINAL_REPORT_GRADING_CLOSED` | 3097 | `FORBIDDEN` | Đã quá thời hạn GVHD thẩm định báo cáo, vui lòng liên hệ Trưởng bộ môn gia hạn | Pha 3 |
| `FINAL_REPORT_DECISION_INVALID_IN_SUBMISSION_PERIOD` | 3098 | `BAD_REQUEST` | Trong thời gian nhận bài chỉ được chọn Đạt (APPROVED) hoặc Yêu cầu chỉnh sửa (REQUEST_CHANGES) | Pha 3 |
| `FINAL_REPORT_DECISION_INVALID_IN_GRADING_PERIOD` | 3099 | `BAD_REQUEST` | Trong thời gian gia hạn chấm chỉ được chọn Đạt (APPROVED) hoặc Không đạt (REJECTED) | Pha 3 |

* API xem **không báo lỗi** khi chưa có dữ liệu: sinh viên chưa nộp báo cáo, hoặc GVHD chưa nộp phiếu tiến độ, thì trả `result = null` (lịch sử nộp trả danh sách rỗng). Đây là trạng thái bình thường, màn hình hiển thị "Chưa nộp".