# Giai đoạn 1: Đăng ký Giáo viên hướng dẫn & Đề tài

---

## 0. Quy ước trạng thái & Bảng nguồn chân lý (Status Conventions & Source of Truth)

### 0.1. Trạng thái tài khoản (Account Status)
- `Account.status = true`: Tài khoản hoạt động, được phép đăng nhập.
- `Account.status = false`: Tài khoản bị khóa, không được đăng nhập.

### 0.2. Trạng thái sinh viên trong trường & trong đợt đồ án
- Bảng `student` **không còn trường trạng thái** (`Student.status` đã bị xóa). Khóa / mở đăng nhập của sinh viên dùng `Account.status` (mục 0.1).
- Sinh viên dừng làm đồ án (đình chỉ, hủy) thể hiện qua `thesis_topic.status` (`DISQUALIFIED`, `CANCELLED`), không qua bảng `student`.
- **Tư cách và tiến trình làm đồ án trong kỳ:** Được quản lý **100% bằng bảng `thesis_topic`** (với ràng buộc duy nhất `UK(student_id, semester_id)`). 
  - Ngay khi Trưởng bộ môn import file Excel sinh viên đủ điều kiện từ Phòng Đào tạo vào kỳ mới, hệ thống tự động khởi tạo bản ghi trong bảng `thesis_topic` đại diện cho đồ án của sinh viên trong học kỳ đó.
  - Bảng `advisor_registration` thuần túy đóng vai trò là **Đơn đăng ký nguyện vọng GVHD** của sinh viên trong quá trình diễn ra Giai đoạn 1.

---

## 1. Mục đích nghiệp vụ

Giai đoạn 1 là giai đoạn khởi đầu của một đợt đồ án tốt nghiệp tại Khoa Công nghệ Thông tin, Trường Đại học Thủy lợi. 

Toàn bộ quy trình thực hiện đồ án tốt nghiệp được chia thành **6 giai đoạn tuần tự**:
1. **Giai đoạn 1:** Đăng ký Giáo viên hướng dẫn (GVHD)
2. **Giai đoạn 2:** Đăng ký / Cập nhật tên đề tài chính thức
3. **Giai đoạn 3:** Nộp đề cương
4. **Giai đoạn 4:** Nộp báo cáo final
5. **Giai đoạn 5:** Thành lập hội đồng & tham gia phản biện
6. **Giai đoạn 6:** Tham gia bảo vệ trước hội đồng

Mục tiêu chính của Giai đoạn 1:
- Xác lập danh sách sinh viên đủ điều kiện tham gia làm đồ án tốt nghiệp trong học kỳ (khởi tạo vào bảng `thesis_topic`).
- Cho phép sinh viên chủ động đăng ký Giảng viên hướng dẫn (GVHD) và đề xuất ý tưởng đề tài sơ bộ thông qua bảng `advisor_registration`.
- Cho phép giảng viên rà soát, đồng ý tiếp nhận hoặc từ chối hướng dẫn sinh viên.
- Hỗ trợ Trưởng bộ môn thẩm định tổng thể, điều phối cân bằng tải hướng dẫn giữa các giảng viên và chốt danh sách phân công chính thức cho toàn khóa.

---

## 2. Đối tượng (Actor) tham gia

1. **Trưởng bộ môn (TBM, role `HEAD_OF_MAJOR` trong hệ thống):**
   - Khởi tạo danh sách sinh viên đủ điều kiện làm đồ án trong học kỳ bằng file Excel do Phòng Đào tạo cấp $\rightarrow$ Hệ thống khởi tạo các bản ghi `thesis_topic` tương ứng.
   - Cấu hình danh sách giảng viên tham gia hướng dẫn và chỉ tiêu tối đa của từng giảng viên trong kỳ theo cấp bậc (Thạc sĩ, Tiến sĩ...) và đơn vị công tác (trong/ngoài trường) tại bảng `semester_advisor`.
   - Thẩm định toàn diện danh sách tiếp nhận của các giảng viên.
   - Từ chối đơn đã được GV duyệt sơ bộ (`TEACHER_APPROVED` → `HOD_REJECTED`) khi cần cân bằng tải (tránh người thừa, người thiếu). Không nhập lý do, không gửi thông báo khi từ chối.
   - Phân công GVHD cho các sinh viên chưa có đơn hiệu lực (bị TBM từ chối, bị GV từ chối hết, hoặc không đăng ký) bằng cách tạo đơn mới `ASSIGNED_BY_HOD`.
   - Đổi GV trực tiếp trên đơn `ASSIGNED_BY_HOD` do chính TBM đã tạo.
   - Thực hiện chốt và công bố danh sách phân công GVHD chính thức cho toàn khóa $\rightarrow$ Cập nhật GVHD vào `thesis_topic` và đẩy mốc tiến trình sang hoàn tất Giai đoạn 1.

2. **Sinh viên (Student):**
   - Xem danh sách giảng viên hướng dẫn và chỉ tiêu của từng giảng viên trong kỳ.
   - Nộp đơn đăng ký GVHD và đề xuất tên đề tài sơ bộ (`advisor_registration`).
   - Cập nhật thông tin đề tài sơ bộ hoặc thay đổi GVHD khi đơn còn đang ở trạng thái chờ giảng viên duyệt (`PENDING`).
   - Theo dõi trạng thái đơn và xem lịch sử các lần bị từ chối (nếu có).
   - Nộp đơn mới nếu đơn trước đó bị từ chối và thời hạn đăng ký vẫn còn hiệu lực.
   - Làm việc với GVHD để chốt tên đề tài chính thức ở Giai đoạn 2 (chi tiết xem tại tài liệu `GD2_LamDoAn.md`).

3. **Giảng viên hướng dẫn (Supervisor / Teacher):**
   - Xem danh sách các đơn đăng ký do sinh viên gửi đến mình.
   - Duyệt tiếp nhận sơ bộ sinh viên (`TEACHER_APPROVED`).
   - Từ chối tiếp nhận sinh viên (`REJECTED`) (không cần nêu lý do từ chối).
   - Giám sát số lượng sinh viên đã nhận so với chỉ tiêu `max_students` được giao trong kỳ.

4. **Hệ thống (System):**
   - Tự động kiểm tra thời hạn mở/đóng cổng đăng ký theo mốc hạn chót (`deadline`).
   - Tự động chuyển toàn bộ đơn còn `PENDING` thành `REJECTED` khi hết hạn đăng ký GVHD, và gửi thông báo cho từng sinh viên có đơn bị từ chối.
   - Tự động kiểm tra chỉ tiêu (Quota Check) của giảng viên và báo lỗi ngăn chặn khi giảng viên đã đủ số lượng sinh viên tối đa.
   - Tự động chuyển toàn bộ đơn còn `PENDING` gửi đến một giảng viên thành `REJECTED` ngay khi giảng viên đó đủ chỉ tiêu, và gửi thông báo cho từng sinh viên có đơn bị từ chối.
   - Tự động cập nhật `lecturer_id` và chuyển mốc giai đoạn trong `thesis_topic` sau khi Trưởng bộ môn bấm chốt danh sách.
   - Gửi thông báo trên hệ thống cho sinh viên mỗi khi GV duyệt (`TEACHER_APPROVED`) hoặc từ chối (`REJECTED`) đơn đăng ký của sinh viên đó.
   - Gửi thông báo khi TBM phân công GV (tạo đơn mới hoặc đổi GV trên đơn `ASSIGNED_BY_HOD`). Không gửi thông báo khi TBM từ chối đơn.
   - Gửi thông báo sự kiện đồng loạt sau khi danh sách được chốt.

---

## 3. Các quy tắc nghiệp vụ (Business Rules)

### 3.1. Quy tắc về sinh viên & đề tài
- **BR-01:** Một sinh viên chỉ thực hiện một đồ án tốt nghiệp trong một học kỳ (1 Sinh viên ↔ 1 Đồ án). Ràng buộc duy nhất `UK(student_id, semester_id)` trên bảng `thesis_topic`.
- **BR-02:** Một sinh viên chỉ đăng ký một giáo viên hướng dẫn (1 Sinh viên → 1 GVHD).
- **BR-03:** Một đề tài thông thường có một giáo viên hướng dẫn chính.
- **BR-04:** Trường hợp đặc biệt do Trưởng bộ môn phân công, một đề tài có thể có hai giáo viên hướng dẫn (1 GVHD chính và 1 GV đồng hướng dẫn/GV phụ).
  - GV phụ chỉ do TBM phân công, gán lúc TBM chốt danh sách GVHD (lưu ở `thesis_topic.co_lecturer_id`). Sinh viên không đăng ký GV phụ qua đơn.
  - GV phụ **bắt buộc nằm trong danh sách `semester_advisor` của học kỳ** (giống GVHD chính).
  - Đề tài làm GV phụ cũng được tính vào chỉ tiêu `max_students` của GV đó.
- **Quy tắc tên đề tài:** Tên đề tài sinh viên nhập lúc nộp đơn đăng ký GVHD chỉ là tên đề tài dự kiến/sơ bộ (`advisor_registration.topic_name`, **tùy chọn**, sinh viên có thể để trống), không phải tên chính thức. Tên đề tài chính thức được lưu tại `thesis_topic.name` sau khi sinh viên và GVHD thống nhất ở Giai đoạn 2.
- **Quy tắc làm lại đồ án:** Trường hợp sinh viên bị rớt hoặc xin hoãn đồ án sang kỳ sau:
  - Hệ thống sẽ tạo một bản ghi đề tài mới (`thesis_topic`) gắn với học kỳ mới (`semester_id` mới).
  - Sinh viên trải qua lại toàn bộ quy trình đăng ký GVHD từ đầu ở học kỳ mới.

### 3.2. Quy tắc về đơn đăng ký & quyền chỉnh sửa
- **Số lượng đơn:** Sinh viên chỉ được nộp **1 đơn duy nhất tại một thời điểm**. Trong 1 đơn chỉ được đăng ký **1 giáo viên**.
- **Không tự hủy đơn:** Sinh viên **không được phép hủy đơn** sau khi đã bấm gửi.
- **Quyền cập nhật khi đơn chờ duyệt (`PENDING`):** Khi đơn đang ở trạng thái `PENDING` (chờ GV duyệt):
  - Sinh viên được phép cập nhật lại tên đề tài sơ bộ (`topic_name`) và mô tả ý tưởng (`description`).
  - Sinh viên được phép sửa/đổi Giảng viên hướng dẫn (`lecturer_id`) sang một thầy/cô khác.
- **Khi giảng viên đủ chỉ tiêu:** Áp dụng ở 2 thời điểm: (1) ngay khi GV duyệt đơn làm số suất đã dùng đạt `max_students` (mục 3.3); (2) ngay khi TBM giảm `max_students` của GV trong `semester_advisor` xuống bằng hoặc thấp hơn số suất đã dùng. Khi đó hệ thống tự động chuyển toàn bộ đơn còn `PENDING` đang gửi đến GV đó thành `REJECTED` (ghi `processed_at`) và gửi thông báo cho từng sinh viên có đơn bị từ chối (nội dung: GV đã đủ chỉ tiêu, cần đăng ký GV khác). Các đơn này được xử lý như đơn bị GV từ chối: hiển thị trong lịch sử, sinh viên được nộp đơn mới cho GV khác nếu còn hạn đăng ký.
- **Khi hết hạn đăng ký GVHD:** Hệ thống tự động chuyển toàn bộ đơn còn `PENDING` (GV chưa duyệt) thành `REJECTED` và gửi thông báo cho từng sinh viên có đơn bị từ chối (nội dung: đơn hết hạn mà GV chưa duyệt, sinh viên sẽ được TBM phân công GV). Sau thời điểm này sinh viên không nộp/sửa đơn được, GV không còn đơn `PENDING` để duyệt; sinh viên chưa có đơn được duyệt sẽ được TBM gán GV (mục 3.4).
- **Quy tắc khi bị từ chối (`REJECTED`):**
  - Giảng viên không cần nêu lý do khi từ chối tiếp nhận sinh viên.
  - Sinh viên xem được lịch sử các lần bị từ chối trước đó.
  - Khi bị từ chối và thời hạn đăng ký vẫn còn hiệu lực, sinh viên được quyền nộp tiếp đơn mới cho giảng viên khác.

### 3.3. Quy tắc chỉ tiêu & kiểm tra hạn ngạch (Quota Check)
- **Cấu hình hạn ngạch:** Trưởng bộ môn cấu hình danh sách và số lượng sinh viên tối đa (`max_students`) được hướng dẫn trong kỳ cho từng giảng viên tại bảng `semester_advisor`, dựa trên:
  - Cấp bậc / Học hàm, học vị (Thạc sĩ, Tiến sĩ, PGS, GS).
  - Đơn vị công tác (Giảng viên trong trường hoặc Giảng viên thỉnh giảng/ngoài trường).
- **Kiểm tra vượt chỉ tiêu:** Hệ thống kiểm tra ở **cả 2 thời điểm**: khi sinh viên nộp đơn (hoặc đổi sang GV khác) **và** khi GV bấm Accept. Nếu GV đó đã đủ số lượng sinh viên tối đa trong kỳ thì hệ thống tự động báo lỗi và chặn thao tác.
- **Tự động từ chối khi đủ chỉ tiêu:** Khi GV đạt đủ `max_students`, các đơn `PENDING` còn lại gửi đến GV đó bị hệ thống tự động chuyển `REJECTED` (mục 3.2), để sinh viên biết sớm và đăng ký GV khác thay vì chờ đến hết hạn.
- **Đơn chiếm chỉ tiêu:** Chỉ các đơn ở trạng thái `TEACHER_APPROVED`, `HOD_APPROVED`, `ASSIGNED_BY_HOD` được tính vào chỉ tiêu. Đơn `PENDING`, `REJECTED` và `HOD_REJECTED` không chiếm chỉ tiêu (TBM từ chối đơn thì GV cũ được trả lại 1 suất). Ngoài ra, mỗi đề tài GV làm GV phụ (`thesis_topic.co_lecturer_id`) cũng chiếm 1 chỉ tiêu (BR-04).
- **Giới hạn với Trưởng bộ môn:** TBM cũng không được phân công vượt `max_students` của giảng viên, cả khi tạo đơn phân công mới lẫn khi đổi GV trên đơn `ASSIGNED_BY_HOD`.

### 3.4. Quy tắc phê duyệt 2 cấp & Cân bằng tải của Trưởng bộ môn (BR-11)
- Quy trình phê duyệt phân công GVHD là quy trình **2 cấp (Two-tier Approval)**:
  - **Cấp 1 (Giảng viên):** GV duyệt/từ chối đơn của sinh viên (chấp thuận tiếp nhận sơ bộ). Cả hai thao tác đều gửi thông báo trên hệ thống cho sinh viên.
  - **Cấp 2 (Trưởng bộ môn):** TBM là người xác nhận cuối cùng xem giáo viên đó có được hướng dẫn sinh viên hay không.
- **Nguyên tắc giữ lịch sử:** TBM **không sửa** đơn do sinh viên nộp (không đổi `lecturer_id` trên đơn sinh viên). Đơn sinh viên chỉ được đổi trạng thái; khi cần đổi GV thì tạo đơn mới. Nhờ vậy GV cũ vẫn xem được đơn mình đã duyệt, GV mới không thấy nội dung đơn viết cho người khác.
- **Đơn hiệu lực:** Tại một thời điểm, mỗi sinh viên có tối đa **1 đơn hiệu lực** (`TEACHER_APPROVED`, `HOD_APPROVED` hoặc `ASSIGNED_BY_HOD`) (BR-02). Các đơn `REJECTED`, `HOD_REJECTED` chỉ còn giá trị lịch sử.
- **Các trường hợp TBM xử lý** (sau khi hết hạn đăng ký GVHD):
  - **Case 1 - TBM đồng ý (SV đăng ký → GV duyệt → TBM duyệt):** Giữ nguyên đơn `TEACHER_APPROVED`. Khi TBM chốt danh sách, hệ thống cập nhật trạng thái **trực tiếp trên đơn của sinh viên** thành `HOD_APPROVED`.
  - **Case 2 - TBM từ chối (SV đăng ký → GV duyệt → TBM từ chối):** Gồm **2 thao tác riêng**:
    1. **TBM từ chối:** đơn chuyển `TEACHER_APPROVED` → `HOD_REJECTED` (cập nhật trạng thái trực tiếp trên đơn của sinh viên, ghi `processed_at`). Không nhập lý do, không gửi thông báo. GV cũ được trả lại 1 suất chỉ tiêu. Sinh viên trở thành "chưa có đơn hiệu lực".
    2. **TBM phân công:** hệ thống **tạo đơn mới** `ASSIGNED_BY_HOD` cho GV mới, **chép `topic_name`** từ đơn bị TBM từ chối (`HOD_REJECTED`) sang đơn mới. Gửi thông báo cho sinh viên và GV được phân công.
  - **Case 3 - Sinh viên không có đơn nào được duyệt** (bị GV từ chối hết, đơn `PENDING` tự chuyển `REJECTED` khi hết hạn, hoặc không đăng ký): TBM phân công → hệ thống **tạo đơn mới** `ASSIGNED_BY_HOD`, **để trống `topic_name`** (không lấy tên từ các đơn `REJECTED` cũ). Gửi thông báo cho sinh viên và GV được phân công.
    - *Hệ quả:* sinh viên này không có tên đề tài dự kiến, nên ở GĐ 2 bắt buộc phải gửi tên và được GVHD xác nhận trước hạn chốt tên, nếu không sẽ bị `DISQUALIFIED` (xem `GD2_LamDoAn.md`).
  - **Đổi GV trên đơn `ASSIGNED_BY_HOD`:** Đơn do chính TBM tạo nên TBM **sửa trực tiếp** `lecturer_id` trên đơn đó (giữ nguyên trạng thái `ASSIGNED_BY_HOD`, không tạo đơn mới). Hệ thống kiểm tra chỉ tiêu GV mới và gửi thông báo cho sinh viên và GV mới.
  - TBM chỉ từ chối được đơn `TEACHER_APPROVED`. Không có thao tác từ chối đơn `ASSIGNED_BY_HOD` (đổi GV trực tiếp như trên).
- **Điều kiện chốt danh sách:** Không còn đơn nào ở trạng thái `PENDING`, và 100% sinh viên đều có 1 đơn hiệu lực (`TEACHER_APPROVED` hoặc `ASSIGNED_BY_HOD`). Sinh viên chỉ có đơn `HOD_REJECTED`/`REJECTED` (TBM từ chối nhưng quên phân công) sẽ chặn thao tác chốt.
- **Công bố danh sách:** TBM chốt danh sách hoàn tất thì hệ thống mới gửi thông báo chính thức và danh sách phân công mới có hiệu lực.

### 3.5. Quy tắc kiểm soát cổng tuần tự giữa các giai đoạn (Stage-Gate Rule)
- **Nguyên tắc tuần tự (Sequential Progression):** Sinh viên bắt buộc phải hoàn thành và đạt yêu cầu của giai đoạn trước thì mới được phép thực hiện các giai đoạn tiếp theo.
- **Ràng buộc hoàn thành Giai đoạn 1:** Chỉ sau khi Giai đoạn 1 kết thúc thành công (`thesis_topic.current_stage = STAGE_1_ADVISOR_ASSIGNED`), sinh viên mới được mở quyền bước vào Giai đoạn 2 (Chốt tên đề tài chính thức).
- **Quy tắc đình chỉ đồ án (Disqualification):**
  - Sinh viên bị đình chỉ đồ án (`thesis_topic.status = DISQUALIFIED`) trong các trường hợp sau:
    1. **Hết hạn Deadline ở các giai đoạn thực hiện:**
       - *Hạn nộp đề cương (GĐ 3) và Hạn nộp báo cáo Final (GĐ 4):* Sinh viên không nộp bài trước hạn, hoặc hết hạn mà bài vẫn ở `REQUEST_CHANGES` (sinh viên không nộp lại bản sửa trước hạn). *(Lưu ý: Trong thời gian còn hạn Deadline, nếu đề cương hoặc báo cáo ở trạng thái `REQUEST_CHANGES`, sinh viên vẫn được quyền sửa và nộp lại bản khác, chưa bị kỷ luật. Bài đã nộp đúng hạn nhưng GV chưa chấm - trạng thái `PENDING` - thì Job bỏ qua, sinh viên KHÔNG bị loại kể cả khi GVHD chưa nộp phiếu tiến độ; GV chấm trong thời gian chấm `end_date < now <= grading_end_date`, chỉ chọn ĐẠT hoặc KHÔNG ĐẠT, KHÔNG ĐẠT thì bị đình chỉ ngay; hết `grading_end_date` mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date`, sinh viên không được nộp lại)*.
       - *Hạn chốt tên đề tài (GĐ 2):* Không có tên đề tài nào được GVHD xác nhận (không gửi tên, hoặc tên bị từ chối mà không gửi lại) **VÀ** trong đơn đăng ký cũng không có tên đề tài dự kiến. *(Nếu sinh viên có tên dự kiến ở đơn đăng ký thì hệ thống tự động chốt tên này và cho phép đi tiếp sang GĐ 3, không bị đình chỉ; nếu sinh viên đã nộp tên đúng hạn nhưng GVHD chưa xác nhận - trạng thái `PENDING` - thì Job bỏ qua, sinh viên KHÔNG bị loại; GVHD xác nhận hoặc từ chối trước `grading_end_date`, hết hạn mà còn `PENDING` thì TBM bắt buộc lùi `grading_end_date`)*.
    2. **Không đạt yêu cầu phản biện** ở Giai đoạn 5 (Điểm trung bình của 2 GV phản biện < 5.0 $\rightarrow$ bị đánh trượt và dừng đồ án ngay lập tức).
  - Khi bị `DISQUALIFIED`: Hệ thống khóa toàn bộ quyền tham gia các giai đoạn sau và sinh viên phải đăng ký làm lại đồ án ở học kỳ sau.
  - **Ngoại lệ Giai đoạn 1:** Quy tắc trên không áp dụng cho Giai đoạn 1. Sinh viên quên nộp đơn hoặc bị từ chối hết sẽ được TBM can thiệp gán GV; hết hạn đăng ký GVHD không ai bị loại. Job xử lý vi phạm (`DISQUALIFIED`) không được áp dụng cho Giai đoạn 1; khi hết hạn đăng ký, hệ thống chỉ tự động chuyển các đơn còn `PENDING` thành `REJECTED`.

### 3.6. Quy tắc gửi thông báo

- **Kênh gửi:** Mọi thông báo của Giai đoạn 1 là **thông báo trên hệ thống** (lưu vào bảng thông báo và đẩy real-time qua SSE bằng `NotificationService`). **Không gửi email.**
- **Các sự kiện gửi thông báo:**

| Sự kiện | Người nhận |
|---|---|
| GV duyệt đơn (`PENDING` → `TEACHER_APPROVED`) | Sinh viên |
| GV từ chối đơn (`PENDING` → `REJECTED`) | Sinh viên |
| Hệ thống tự từ chối đơn khi GV đủ chỉ tiêu, kể cả khi TBM giảm `max_students` (`PENDING` → `REJECTED`) | Từng sinh viên có đơn bị từ chối |
| Hệ thống tự từ chối đơn khi hết hạn đăng ký (`PENDING` → `REJECTED`) | Từng sinh viên có đơn bị từ chối |
| TBM phân công GV (tạo đơn `ASSIGNED_BY_HOD`) hoặc đổi GV trên đơn `ASSIGNED_BY_HOD` | Sinh viên và GV được phân công |
| TBM chốt danh sách | Toàn bộ sinh viên và giảng viên trong đợt (gửi đồng loạt) |

- **Không gửi thông báo:** TBM từ chối đơn (`TEACHER_APPROVED` → `HOD_REJECTED`).

---

## 4. Các trạng thái trong hệ thống (State Lifecycles)

### 4.1. Mốc tiến trình đồ án (`ThesisStage` trên bảng `thesis_topic`)

| Mốc tiến trình (`ThesisStage`) | Thứ tự (`order`) | Diễn giải nghiệp vụ |
| :--- | :---: | :--- |
| **`STAGE_1_REGISTERING_ADVISOR`** | **0** | **Khởi tạo:** Sinh viên có tên trong danh sách đợt đồ án (import từ Excel), đang thực hiện đăng ký GVHD. |
| **`STAGE_1_ADVISOR_ASSIGNED`** | **1** | **Xong GĐ1:** TBM đã chốt danh sách phân công GVHD chính thức cho sinh viên. |
| **`STAGE_2_TOPIC_CONFIRMED`** | **2** | **Xong GĐ2:** Sinh viên và GVHD đã thống nhất chốt tên đề tài chính thức. |
| **`STAGE_3_OUTLINE_APPROVED`** | **3** | **Xong GĐ3:** Đề cương đã được GV nhận xét đánh giá ĐẠT. |
| **`STAGE_4_REPORT_APPROVED`** | **4** | **Xong GĐ4:** Báo cáo final được GVHD duyệt cho phép ra phản biện. |
| **`STAGE_5_REVIEW_PASSED`** | **5** | **Xong GĐ5:** Đạt yêu cầu phản biện (đủ điều kiện bảo vệ trước Hội đồng). |
| **`STAGE_6_DEFENSE_COMPLETED`** | **6** | **Xong GĐ6:** Đã bảo vệ thành công trước Hội đồng và có điểm tổng kết. |

### 4.2. Trạng thái đơn đăng ký GVHD (`RegistrationStatus` trên bảng `advisor_registration`)

| Trạng thái | Diễn giải nghiệp vụ | Ghi chú & Quyền hạn |
| :--- | :--- | :--- |
| **`PENDING`** | Sinh viên đã nộp đơn, đang chờ GV duyệt. | - Sinh viên được phép sửa đề tài sơ bộ.<br>- Sinh viên được phép đổi GVHD.<br>- Sinh viên **không được** tự hủy đơn.<br>- Hệ thống tự động chuyển sang `REJECTED` khi GV được chọn đủ chỉ tiêu, hoặc khi hết hạn đăng ký mà GV chưa duyệt. |
| **`TEACHER_APPROVED`** | Giảng viên đã đồng ý tiếp nhận sơ bộ. | Đơn chuyển sang hàng đợi chờ Trưởng bộ môn thẩm định và chốt cuối cùng. |
| **`REJECTED`** | Giảng viên từ chối tiếp nhận, hoặc hệ thống tự động chuyển khi đơn còn `PENDING` mà GV đã đủ chỉ tiêu hoặc hết hạn đăng ký. | - Không cần nêu lý do từ chối.<br>- Hiển thị trong lịch sử của sinh viên.<br>- Sinh viên được nộp đơn mới nếu còn hạn. |
| **`HOD_APPROVED`** | Trưởng bộ môn phê chuẩn chính thức GV mà SV đã đăng ký. | Xác lập sau khi TBM thẩm định và bấm chốt danh sách. |
| **`HOD_REJECTED`** | Trưởng bộ môn từ chối đơn mà GV đã duyệt sơ bộ (`TEACHER_APPROVED`). | - Cập nhật trạng thái trực tiếp trên đơn của sinh viên, không nhập lý do, không gửi thông báo.<br>- Không chiếm chỉ tiêu.<br>- GV cũ và sinh viên vẫn xem được đơn (lịch sử).<br>- TBM phải phân công GV mới (tạo đơn `ASSIGNED_BY_HOD`) trước khi chốt danh sách. |
| **`ASSIGNED_BY_HOD`** | Đơn do Trưởng bộ môn tạo khi phân công GV cho sinh viên chưa có đơn hiệu lực. | - Luôn là **bản ghi mới**, không sửa đơn của sinh viên.<br>- `topic_name`: chép từ đơn `HOD_REJECTED` (case 2), để trống nếu sinh viên không có đơn được GV duyệt (case 3).<br>- TBM đổi GV: sửa trực tiếp `lecturer_id` trên đơn này.<br>- Giữ nguyên trạng thái này khi TBM chốt danh sách. |

---

## 5. Quy trình thực hiện chi tiết (Workflow Steps)

### Bước 1: Khởi tạo đợt đăng ký & Danh sách sinh viên
1. Quản trị viên / Trưởng bộ môn thiết lập học kỳ và mốc thời gian hạn chót (`deadline`) cho đợt Đăng ký GVHD. Các hạn chót của giai đoạn sau (chốt tên, nộp đề cương, nộp báo cáo) được tạo ở đầu từng giai đoạn, không tạo ở bước này.
2. Trưởng bộ môn cấu hình danh sách giảng viên hướng dẫn trong kỳ và chỉ tiêu tối đa `max_students` cho từng thầy/cô trong bảng `semester_advisor`.
3. Trưởng bộ môn upload file Excel danh sách sinh viên đủ điều kiện làm đồ án (do Phòng Đào tạo cấp).
4. **Hệ thống tự động khởi tạo bản ghi trong bảng `thesis_topic`** cho từng sinh viên trong kỳ:
   - `student_id`: ID sinh viên
   - `semester_id`: ID học kỳ
   - `lecturer_id`: `NULL` (chưa có GVHD)
   - `name`: `NULL` (chưa có tên đề tài chính thức)
   - `current_stage`: `STAGE_1_REGISTERING_ADVISOR`
   - `status`: `IN_PROGRESS`

### Bước 2: Sinh viên nộp đơn đăng ký GVHD & Đề tài sơ bộ
1. Sinh viên đăng nhập vào hệ thống trong thời gian mở đăng ký của `deadline`.
2. Hệ thống kiểm tra: Sinh viên có bản ghi `thesis_topic` với `current_stage = STAGE_1_REGISTERING_ADVISOR` $\rightarrow$ Mở quyền nộp đơn.
3. Sinh viên chọn 1 Giảng viên hướng dẫn trong danh sách (bắt buộc) và nhập tên đề tài dự kiến (`topic_name`, tùy chọn, có thể để trống).
4. Sinh viên bấm nộp đơn $\rightarrow$ Hệ thống kiểm tra hạn mức `max_students` của GV được chọn; nếu GV đã đủ chỉ tiêu thì báo lỗi và chặn nộp đơn. Nếu còn chỉ tiêu, hệ thống tạo 1 bản ghi trong bảng **`advisor_registration`** với trạng thái **`PENDING`** và `submitted_at = now()`.
5. *(Tùy chọn)* Trong khi đơn vẫn đang ở trạng thái `PENDING` và chưa được GV xử lý:
   - Sinh viên có thể cập nhật lại tên đề tài sơ bộ
   - Sinh viên có thể đổi sang chọn một giảng viên khác (hệ thống kiểm tra chỉ tiêu của GV mới như lúc nộp đơn).

### Bước 3: Giảng viên tiếp nhận & Phê duyệt cấp 1
1. Giảng viên đăng nhập, vào danh sách đơn gửi đến mình trong bảng `advisor_registration`.
2. Giảng viên kiểm tra thông tin sinh viên và ý tưởng đề tài:
   - **Nếu chấp thuận:** Giảng viên bấm duyệt $\rightarrow$ Hệ thống kiểm tra lại hạn mức `max_students` từ bảng `semester_advisor`. Nếu còn chỉ tiêu, trạng thái đơn chuyển thành **`TEACHER_APPROVED`** và hệ thống gửi thông báo cho sinh viên. Nếu đã hết chỉ tiêu, hệ thống báo lỗi chặn lại.
     - Nếu sau lần duyệt này GV vừa đủ `max_students`: hệ thống tự động chuyển toàn bộ đơn `PENDING` còn lại gửi đến GV đó thành **`REJECTED`** (cùng transaction với thao tác duyệt) và gửi thông báo cho các sinh viên đó.
   - **Nếu từ chối:** Giảng viên bấm từ chối (không cần nhập lý do) $\rightarrow$ Trạng thái đơn chuyển thành **`REJECTED`**, ghi nhận `processed_at = now()` và hệ thống gửi thông báo cho sinh viên.
3. Trường hợp bị từ chối: Sinh viên nhận được thông báo, xem được lịch sử các lần bị từ chối và được quyền nộp tiếp đơn mới cho GV khác (nếu còn hạn đăng ký).
4. **Khi hết hạn đăng ký GVHD:** Hệ thống tự động chuyển toàn bộ đơn còn `PENDING` (GV chưa duyệt) thành **`REJECTED`** và gửi thông báo cho các sinh viên đó. Sinh viên không bị `DISQUALIFIED`; các sinh viên này được TBM gán GV ở Bước 4.

### Bước 4: Trưởng bộ môn thẩm định, Cân bằng tải & Chốt danh sách (Cấp 2)
1. Sau khi hết hạn đăng ký (sinh viên không còn tự nộp đơn được, tránh chồng chéo với việc TBM gán), Trưởng bộ môn truy cập bảng tổng hợp phân bổ toàn khoa/bộ môn:
   - Rà soát số lượng sinh viên trên từng giảng viên để phát hiện tình trạng mất cân đối (người quá nhiều, người quá ít sinh viên).
   - Rà soát danh sách sinh viên chưa có GVHD (những sinh viên có `thesis_topic` ở stage `STAGE_1_REGISTERING_ADVISOR` nhưng chưa có đơn nào được duyệt).
2. Trưởng bộ môn thực hiện điều phối:
   - Với các sinh viên đã hợp lý (case 1): Giữ nguyên đơn `TEACHER_APPROVED` chờ chốt.
   - Với các sinh viên cần chuyển giáo viên để cân bằng tải (case 2):
     1. TBM bấm **từ chối** đơn $\rightarrow$ đơn chuyển `TEACHER_APPROVED` → **`HOD_REJECTED`** (không nhập lý do, không gửi thông báo).
     2. TBM bấm **phân công** GV mới $\rightarrow$ Hệ thống **tạo bản ghi mới** trong `advisor_registration` với trạng thái **`ASSIGNED_BY_HOD`**, `topic_name` chép từ đơn `HOD_REJECTED`, và gửi thông báo cho sinh viên và GV mới.
   - Với các sinh viên không có đơn nào được duyệt (case 3: quên nộp đơn, bị GV từ chối hết, hoặc đơn `PENDING` đã tự chuyển `REJECTED` khi hết hạn): TBM phân công GV $\rightarrow$ Hệ thống **tạo bản ghi mới** với trạng thái **`ASSIGNED_BY_HOD`**, `topic_name` để trống, và gửi thông báo cho sinh viên và GV.
   - Nếu cần đổi GV trên đơn `ASSIGNED_BY_HOD` đã tạo: TBM sửa trực tiếp `lecturer_id` trên đơn đó (kiểm tra chỉ tiêu GV mới, gửi thông báo).
   - *(Trường hợp đặc biệt, BR-04)* TBM phân công thêm GV hướng dẫn phụ cho đề tài nếu cần. GV phụ phải nằm trong danh sách `semester_advisor` của học kỳ.
   - TBM không được phân công vượt `max_students` của giảng viên (tính cả số đề tài làm GV phụ).
3. Trưởng bộ môn bấm **"Chốt danh sách & Công bố chính thức"** (chỉ thực hiện được khi không còn đơn `PENDING` và 100% sinh viên có 1 đơn hiệu lực `TEACHER_APPROVED` hoặc `ASSIGNED_BY_HOD`):
   - Tất cả các đơn ở `TEACHER_APPROVED` được chuyển thành **`HOD_APPROVED`**.
   - Các đơn ở `ASSIGNED_BY_HOD` giữ nguyên trạng thái (đã được TBM xác nhận).
   - **Cập nhật trực tiếp vào bản ghi `thesis_topic` có sẵn của từng sinh viên:**
     - `lecturer_id = ID giảng viên trên đơn`
     - `advisor_registration_id = ID của đơn đó`
     - `co_lecturer_id = ID GV hướng dẫn phụ` (chỉ khi TBM phân công, mặc định `NULL`)
     - `current_stage = ThesisStage.STAGE_1_ADVISOR_ASSIGNED` (Đánh dấu hoàn thành Giai đoạn 1).
   - Hệ thống gửi thông báo kết quả phân công chính thức đồng loạt đến toàn thể sinh viên và giảng viên.

### Bước 5: Chuyển tiếp sang Giai đoạn 2 (Chốt tên đề tài)
1. Sau khi danh sách phân công GVHD được TBM công bố chính thức (`thesis_topic.current_stage = STAGE_1_ADVISOR_ASSIGNED`), Giai đoạn 1 chính thức kết thúc thành công.
2. Sinh viên bắt đầu làm việc với GVHD được phân công để thống nhất và chốt tên đề tài nghiên cứu chính thức.
3. 👉 *Toàn bộ quy trình chốt tên đề tài, nghiệp vụ đổi tên qua `topic_title_history`, quy định hạn chót và chuyển mốc sang `STAGE_2_TOPIC_CONFIRMED` được mô tả chi tiết tại tài liệu [GD2_LamDoAn.md](GD2_LamDoAn.md).*