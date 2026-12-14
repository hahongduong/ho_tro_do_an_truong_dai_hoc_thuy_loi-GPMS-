# INTER 3 – QUY TRÌNH GIAI ĐOẠN 5 & 6 (HỘI ĐỒNG, PHẢN BIỆN, BẢO VỆ)

> Tài liệu đặc tả để code cho Inter 3. Bổ sung / điều chỉnh so với [GD3_BVe_DoAn.md](GD3_BVe_DoAn.md).
> Chỗ nào tài liệu này khác `GD3_BVe_DoAn.md` thì **lấy theo tài liệu này** (đánh dấu 🆕).
> Các điểm nghiệp vụ chưa chốt nằm ở mục **V. Câu hỏi mở** – cần xác nhận trước khi code phần liên quan.
> Căn cứ quy chế: **QĐ 1305/QĐ-ĐHTL ngày 01/8/2013** – Quy định về Học phần tốt nghiệp (HPTN), áp dụng phần ĐATN hệ chính quy (Điều 2, 6, 7, 8, 9, 14). Chỗ nào trích từ quy chế ghi `[QĐ1305 – Điều x]`.

---

## I. THAM CHIẾU NHANH

### 1. Mốc thời gian (`semester_deadlines`, hằng số trong `DeadlineCodeConstants`)

| Code | Ý nghĩa | Dùng cho |
| :--- | :--- | :--- |
| `GVPB_NOP_BAN_MEM_NHAN_XET` | Hạn GVPB nộp bản mềm nhận xét phản biện | Bước 12 – Pha 2 (lịch phản biện), Pha 3 (mở chấm điểm) |
| `TO_CHUC_HOI_DONG_BAO_VE` | Thời gian tổ chức Hội đồng bảo vệ ĐATN | Bước 12 – Pha 3 (hạn chấm), Bước 13, Bước 14 |

Kiểm tra mốc qua `DeadlineCheckService` (`checkDeadline` / `isDeadlineOpen` / `getDeadline`) theo `semesterId` của Hội đồng (mốc chung cả khoa).

### 2. Trạng thái liên quan

* `ThesisStage`: `STAGE_4_REPORT_APPROVED` (4) → `STAGE_5_REVIEW_PASSED` (5) → `STAGE_6_DEFENSE_COMPLETED` (6)
* `CouncilStatus`: `DRAFT`, `PUBLISHED`, `COMPLETED`, `CANCELLED`
* `DefenseStatus`: `ASSIGNED_TO_COUNCIL`, `FAILED_REVIEW`, `READY_FOR_DEFENSE`, `SCHEDULED`, `COMPLETED`
* `DefenseMinutesStatus`: `DRAFT`, `FINALIZED`
* `CouncilMemberRole`: `CHAIRPERSON`, `SECRETARY`, `COUNCIL_MEMBER`

### 3. Quy ước điểm `[QĐ1305 – Điều 2.3]`
* Thang 0–10, làm tròn **1 chữ số thập phân, `HALF_UP`** (`round1`) – chỉ áp dụng cho điểm **lưu / hiển thị** (`councilScore`, `examinerScore`, `finalScore`...).
* 🆕 **Điểm đạt (mức "trung bình") của hệ chính quy là `>= 5.5`** (hệ VLVH là `>= 5.0`). Đề xuất đặt thành hằng số `PASS_SCORE = 5.5` để đổi được (xem Q8).
* 🆕 Khi xét điểm không hợp lệ (Bước 14), các điểm trung bình dùng để so sánh tính bằng `BigDecimal` **không làm tròn**; điểm bị coi là không hợp lệ khi độ lệch **`>= 1.5`** ("lệch từ 1,5 điểm trở lên").

---

## II. GIAI ĐOẠN 5 – THÀNH LẬP HỘI ĐỒNG & PHẢN BIỆN ĐỒ ÁN

### Bước 11: Thành lập Hội đồng & Lập lịch bảo vệ (Trưởng ngành – `HEAD_OF_MAJOR`)

> Pha 1 (tạo Hội đồng) và Pha 4 (công bố Hội đồng) giữ nguyên như `GD3_BVe_DoAn.md`.

#### Pha 2: TBM phân công / điều chỉnh Thành viên Hội đồng (`addCouncilMember` / `removeCouncilMember`)

* **Actor:** `HEAD_OF_MAJOR` (kiểm tra phạm vi ngành qua `MajorScopeResolver`).
* **Input:** `councilId`, `teacherId`, `role`.
* **Ràng buộc:**
  1. 🆕 **Được chọn tất cả giảng viên trong bảng `teacher`** (không lọc theo trạng thái tài khoản, không giới hạn theo ngành).
  2. 🆕 Nếu tài khoản của giảng viên được chọn có `account.status = false` → **tự động kích hoạt** (`account.status = true`) khi lưu thành viên.
     * Việc cập nhật `Account` phải gọi qua **Service của feature `account`** (không inject `AccountRepository` vào `defense`).
     * Thực hiện trong cùng transaction với việc lưu `DefenseCouncilMember`.
  3. Giảng viên chưa có trong Hội đồng này (`UK(council_id, teacher_id)`).
  4. Tối đa 5 thành viên: 1 `CHAIRPERSON`, 1 `SECRETARY`, 3 `COUNCIL_MEMBER`.
     * *Quy chế `[QĐ1305 – Điều 8.2]` cho phép 3–7 thành viên, gồm CTHĐ, TKHĐ và ít nhất 1 UVHĐ; số thành viên ngoài trường phải < 1/2 tổng số. Hệ thống đang cố định 5 người (xem Q9).*
  5. Hội đồng `PUBLISHED`: chỉ cho thay thế, chặn thay người đã là GVPB hoặc đã có phiếu `COUNCIL`.
* **Thực thi:** Lưu `DefenseCouncilMember`; (nếu có) kích hoạt tài khoản giảng viên.

#### Pha 3: TBM gán Danh sách Sinh viên vào Hội đồng (`assignTopicsToCouncil`)
* **Actor:** `HEAD_OF_MAJOR`.
* **Input:** `councilId`, `topicIds`.
* **Ràng buộc với từng đề tài:**
  1. `thesisTopic.currentStage == STAGE_4_REPORT_APPROVED` (đã hoàn thiện GĐ4).
  2. 🆕 Sinh viên **không bị đình chỉ trong kỳ này**: `thesisTopic.status` khác `DISQUALIFIED` / đã hủy (hiện tại `ThesisTopicRepository` lọc "không đình chỉ/hủy" – dùng lại query này).
  3. Đề tài thuộc đúng `council.semester` và `council.major`.
  4. Sinh viên chưa được gán vào Hội đồng khác.
* **Thực thi:** Tạo `DefenseAssignment` (`defenseStatus = ASSIGNED_TO_COUNCIL`). Giữ nguyên `STAGE_4_REPORT_APPROVED`.

---

### Bước 12: Phân công Giảng viên phản biện & Chấm điểm phản biện

#### Pha 1: Chủ tịch / Thư ký phân công 2 GVPB (`assignExaminers`)

* **Actor:** `CHAIRPERSON` hoặc `SECRETARY` của **đúng Hội đồng** chứa sinh viên (kiểm tra động qua `defense_council_member`).
* **Input:** `defenseAssignmentId`, `councilMemberId1`, `councilMemberId2`.
* **Ràng buộc:**
  1. Cả 2 GVPB **phải nằm trong Hội đồng được phân công** (`member.council == defenseAssignment.council`).
  2. GVPB **không được là GVHD** của đề tài (GVHD chính và đồng GVHD nếu có).
  3. **Hai GVPB phải khác nhau** (`member1 != member2`, so theo `teacherId`).
  4. `council.status == PUBLISHED`, `defenseStatus == ASSIGNED_TO_COUNCIL`, `currentStage == STAGE_4_REPORT_APPROVED`.
  5. Đổi GVPB: chặn nếu GVPB cũ đã có phiếu `EXAMINER` `SUBMITTED` hoặc đã quyết định Approve/Reject.
* **Thực thi:** Lưu 2 `ExaminerAssignment` (`examinerOrder = 1, 2`), `assignedBy`, `assignedAt`; gửi thông báo cho 2 GVPB và sinh viên.

#### Pha 2: GVPB tạo chi tiết Lịch phản biện cho sinh viên (`scheduleExaminerReviewBatch`)

> Cập nhật 30/11/2026: đã bỏ API xếp lịch riêng từng sinh viên. Chỉ còn xếp lịch chung
> `PUT /defense-council/{councilPublicId}/examiner-schedule` cho 1 hoặc nhiều sinh viên (tất cả hoặc không).

* **Actor:** GVPB được phân công (`examinerAssignment.councilMember.teacher == currentTeacher`).
* **Input:** `examinerAssignmentId`, `reviewDate`, `reviewStartTime`, `reviewEndTime`, `reviewLocation`, `reviewNote`.
* **Ràng buộc:**
  1. Lịch tạo/sửa phải nằm trong mốc **`GVPB_NOP_BAN_MEM_NHAN_XET`**:
     * Thời điểm thao tác: `startDate <= now <= endDate` của mốc.
     * `reviewDate` nằm trong `[startDate, endDate]` của mốc.
  2. `reviewStartTime < reviewEndTime`.
* **Thực thi:** Cập nhật các field lịch + `scheduledAt = now()`; gửi thông báo lịch cho sinh viên.

#### Pha 3: GVPB Approve, chấm điểm & nộp bản mềm nhận xét

🆕 Tách thành 2 hành động độc lập của **mỗi** GVPB:

| Hành động | Mô tả | Thời điểm |
| :--- | :--- | :--- |
| **Quyết định (Approve / Reject)** | GVPB đồng ý hay không cho sinh viên ra Hội đồng | Có thể làm **trước** khi chấm điểm |
| **Chấm điểm + nộp bản mềm nhận xét** | Phiếu `EXAMINER` (`score_config`) + file nhận xét | Có thể làm **sau** khi đã Approve |

* **Dữ liệu cần bổ sung** trên `ExaminerAssignment` (đề xuất):
  * `reviewDecision` (enum mới `ExaminerDecision`: `PENDING`, `APPROVED`, `REJECTED`), mặc định `PENDING`.
  * `decidedAt` (`LocalDateTime`).
* **Khung thời gian được chấm / sửa điểm (🆕):**
  * Bắt đầu: `startDate` của mốc `GVPB_NOP_BAN_MEM_NHAN_XET`.
  * Kết thúc: **trước ngày bảo vệ 2 ngày**, với *ngày bảo vệ* = `startDate` của mốc `TO_CHUC_HOI_DONG_BAO_VE`.
    *Căn cứ `[QĐ1305 – Điều 7.2]`: mỗi GVPB gửi kết quả chấm và **ít nhất 02 câu hỏi** cho Chủ tịch HĐ trước ít nhất 2 ngày khi bảo vệ.*
  * 🆕 Phiếu `EXAMINER` cần có **ít nhất 2 câu hỏi** cho sinh viên (đề xuất thêm vào phiếu: danh sách câu hỏi, chặn nộp khi < 2 câu). Chủ tịch dùng các câu này để chọn 3 câu hỏi bắt buộc khi bảo vệ `[QĐ1305 – Điều 8.3]`.
  * Công thức: `gvpbStart <= now < (defenseDeadline.startDate - 2 ngày)` (so theo ngày, xem câu hỏi mở Q3).
  * Ngoài khung → chặn tạo / sửa / nộp phiếu `EXAMINER`.
* **Điều kiện ĐẠT phản biện (cho ra Hội đồng):**
  1. **Cả 2 GVPB đều `APPROVED`**, và
  2. Đã có đủ 2 phiếu `EXAMINER` `SUBMITTED`, và
  3. `examinerScore = round1((score1 + score2) / 2) >= PASS_SCORE`, và
  4. 🆕 **Điểm GVHD `advisorScore >= PASS_SCORE`** `[QĐ1305 – Điều 8.1]`: *"SV được bảo vệ khi các điểm đánh giá của CBHD và điểm trung bình của 02 cán bộ phản biện đều đạt từ trung bình trở lên"*.
  * ⚠️ Tài liệu gốc Inter 3 ghi ngưỡng `>= 5`, quy chế hệ chính quy là `>= 5.5` (xem Q8).
* **Xét kết quả:** chạy lại mỗi khi có thay đổi quyết định hoặc điểm của 1 trong 2 GVPB:
  * **ĐẠT:** `thesisScore.examinerPassed = true`, `currentStage = STAGE_5_REVIEW_PASSED`, `defenseStatus = READY_FOR_DEFENSE`, thông báo sinh viên + Chủ tịch/Thư ký.
  * **KHÔNG ĐẠT** (có GVPB `REJECTED`, hoặc điểm TB phản biện / điểm GVHD < `PASS_SCORE` khi đã đủ dữ liệu): `examinerPassed = false`, `defenseStatus = FAILED_REVIEW` (xử lý `DISQUALIFIED` – xem Q1, Q2).
    Theo `[QĐ1305 – Điều 14.1]`, SV không đủ điều kiện bảo vệ phải **đăng ký làm ĐATN với đề tài khác** ở lần sau → đề tài hiện tại kết thúc ở trạng thái `DISQUALIFIED`.
  * **Chưa đủ dữ liệu:** giữ nguyên `ASSIGNED_TO_COUNCIL`, `STAGE_4_REPORT_APPROVED`.

---

## III. GIAI ĐOẠN 6 – BẢO VỆ TRƯỚC HỘI ĐỒNG & TỔNG KẾT

### Bước 13: Xếp ca bảo vệ cho sinh viên (`scheduleDefenseSlot`)

* **Actor:** `CHAIRPERSON` hoặc `SECRETARY` của đúng Hội đồng.
* **Input:** `defenseAssignmentId`, `slotOrder`, `defenseStartTime`, `defenseEndTime`, `room`.
* **Ràng buộc:**
  1. Sinh viên **thuộc Hội đồng do Trưởng ngành phân công** (`defenseAssignment.council` = Hội đồng của người thao tác).
  2. Sinh viên **đã pass phản biện**: `currentStage == STAGE_5_REVIEW_PASSED` và `defenseStatus ∈ {READY_FOR_DEFENSE, SCHEDULED}`.
  3. 🆕 Lịch bảo vệ & ca phải nằm trong mốc **`TO_CHUC_HOI_DONG_BAO_VE`**: `deadline.startDate <= defenseStartTime < defenseEndTime <= deadline.endDate`.
  4. Ca nằm trong khung lịch tổng thể của Hội đồng (`council.defenseStartTime/EndTime`), không chồng lấn ca khác, không trùng `slotOrder`.
* **Thực thi:** Lưu thông tin ca, `scheduledAt = now()`, `defenseStatus = SCHEDULED`; thông báo sinh viên + thành viên Hội đồng.

---

### Bước 14: Bảo vệ, Ghi biên bản, Chấm điểm Hội đồng & Hoàn tất bảo vệ

#### Pha 1: 5 Thành viên Hội đồng chấm điểm (`EvaluationType.COUNCIL`)

* **Actor:** 5 thành viên Hội đồng; trong mốc `TO_CHUC_HOI_DONG_BAO_VE`.
* Mỗi thành viên chấm độc lập phiếu `COUNCIL` theo Rubric và nộp `SUBMITTED`.

#### 🆕 Pha 1b: Xác định điểm không hợp lệ & tính điểm `[QĐ1305 – Điều 9]`

> ✅ **Cập nhật 20/11/2026 (đã chốt, thay cho cách loại điểm bên dưới):**
> * Điểm lệch ≥ 1.5 **chỉ cảnh báo, KHÔNG loại**: mọi điểm vẫn được tính. So sánh: HĐ với TB 5 HĐ; PB với TB 5 HĐ; GVHD với TB gộp PB + HĐ.
> * `councilScore = round1(TB điểm HĐ đã nộp)`; `finalScore = round1(TB tất cả điểm cá nhân: GVHD + 2 GVPB + HĐ)` = 8 điểm. Có GV đồng hướng dẫn: mỗi GVHD chấm 1 phiếu, **điểm GVHD = TB 2 phiếu, tính là 1 điểm**. Thành viên HĐ chưa nộp coi như vắng (1 người vắng → 7 điểm), cần tối thiểu 3 phiếu HĐ.
> * **Đạt** khi `councilScore ≥ 5.5` **và** `finalScore ≥ 5.5`; không đạt vẫn lưu `finalScore`.
> * Khi có điểm lệch: Chủ tịch / Thư ký dùng **bảng thử điểm** (chỉ tính, không lưu); thành viên HĐ, GVHD, GVPB **tự sửa và nộp lại phiếu của mình** tới khi Chủ tịch bấm Hoàn tất bảo vệ. Không chặn Hoàn tất vì điểm lệch.
> * Chi tiết triển khai: `doc/case_execution/defense_evaluation.md`.

> Điểm không hợp lệ **không làm hệ thống báo lỗi**: điểm đó vẫn được lưu nhưng **bị loại khỏi các điểm trung bình** dùng để tính điểm. Việc xét chạy theo đúng thứ tự 3 bước dưới đây; bước sau dùng kết quả đã loại của bước trước.

* **Điều kiện chạy:** đã có đủ dữ liệu đầu vào: 5/5 phiếu `COUNCIL`, 2/2 phiếu `EXAMINER`, 1 phiếu `ADVISOR` đều `SUBMITTED`.
  Chạy lại mỗi khi có phiếu `COUNCIL` được nộp / sửa, cho tới khi bảo vệ `COMPLETED`.

* **Bước 1 – Điểm không hợp lệ của thành viên Hội đồng:**
  * `avgCouncilAll = trung bình 5 điểm COUNCIL`.
  * Điểm thành viên `i` **không hợp lệ** nếu `|council_i − avgCouncilAll| >= 1.5`.
  * `validCouncil` = các điểm Hội đồng còn lại.

* **Bước 2 – Điểm không hợp lệ của cán bộ phản biện:**
  * `avgCouncilValid = trung bình validCouncil` (đã loại điểm không hợp lệ ở Bước 1).
  * Điểm GVPB `j` **không hợp lệ** nếu `|examiner_j − avgCouncilValid| >= 1.5`.
  * `validExaminer` = các điểm phản biện còn lại.

* **Bước 3 – Điểm không hợp lệ của CBHD (GVHD):**
  * `avgReviewValid = trung bình (validExaminer ∪ validCouncil)` – gộp **từng điểm cá nhân** hợp lệ của GVPB và thành viên HĐ (xem Q4).
  * Điểm GVHD **không hợp lệ** nếu `|advisor − avgReviewValid| >= 1.5`.

* **Tính điểm lưu vào `ThesisScore`** `[QĐ1305 – Điều 9.1]`:
  * `councilScore = round1(avg(validCouncil))` – điểm trung bình chung của Hội đồng sau khi loại điểm không hợp lệ.
  * 🆕 **Nếu `councilScore < PASS_SCORE`** → **không tính điểm HPTN** (`finalScore = null`), sinh viên **không đạt**, xử lý theo Điều 14 (đăng ký làm ĐATN với đề tài khác ở lần sau).
  * **Nếu `councilScore >= PASS_SCORE`** → `finalScore = round1(trung bình cộng TẤT CẢ điểm cá nhân còn hợp lệ của GVHD, 2 GVPB và các thành viên HĐ)`.
    *Quy chế: "Điểm HPTN là điểm trung bình cộng của CBHD, 02 cán bộ phản biện và của các thành viên HĐ bảo vệ (sau khi đã loại các điểm không hợp lệ)".* → gộp từng điểm cá nhân, **không** lấy trung bình của 3 đầu điểm.
  * `examinerScore` (TB 2 GVPB, dùng xét ĐẠT phản biện ở Bước 12) giữ nguyên, không bị ghi đè.

* **Ví dụ:**
  * Hội đồng: `8, 8, 9, 8, 6` → `avgCouncilAll = 7.8`. Điểm `6` lệch `1.8` → **không hợp lệ**; điểm `9` lệch `1.2` → hợp lệ.
    `validCouncil = {8, 8, 9, 8}` → `avgCouncilValid = 8.25`.
  * Phản biện: `7` và `5.6` → `7` lệch `1.25` → hợp lệ; `5.6` lệch `2.65` → **không hợp lệ**. `validExaminer = {7}`.
    *(Điểm TB phản biện = 6.3 ≥ 5.5 nên SV vẫn được ra bảo vệ ở Bước 12.)*
  * Hướng dẫn: `8` → `avgReviewValid = avg(7, 8, 8, 9, 8) = 8.0` → lệch `0` → hợp lệ.
  * Kết quả: `councilScore = round1(8.25) = 8.3 >= 5.5` → được tính điểm HPTN.
    `finalScore = round1(avg(8, 7, 8, 8, 9, 8)) = round1(48 / 6) = 8.0`.
  * Biên: độ lệch **đúng bằng 1.5** cũng là không hợp lệ.

* **Lưu vết:** đánh dấu từng phiếu bị loại để Chủ tịch / Thư ký và TBM xem được.
  * Đề xuất thêm vào `EvaluationSheet` (feature `score_config`, cập nhật qua Service của `score_config`): `validForFinal` (`Boolean`, `null` = chưa xét) và `deviation` (`BigDecimal`, độ lệch tại thời điểm xét).
  * Màn hình chấm điểm Hội đồng hiển thị điểm bị loại kèm độ lệch và lý do (Bước 1 / 2 / 3).

* **Trường hợp đặc biệt** (xem Q5): nếu một nhóm bị loại **hết** điểm (VD: cả 5 điểm HĐ đều lệch ≥ 1.5 so với trung bình, hoặc cả 2 điểm PB đều không hợp lệ) thì không tính được trung bình nhóm đó → đề xuất **chặn "Hoàn tất bảo vệ"** và báo lỗi `DEFENSE_SCORE_GROUP_ALL_INVALID` để Hội đồng chấm lại.

#### 🆕 Pha 1c: Xem điểm trực tiếp qua WebSocket (bảng điểm realtime)

> Mục tiêu: trong buổi bảo vệ, khi một thành viên Hội đồng **lưu nháp / nộp** phiếu `COUNCIL`, màn hình bảng điểm của những người được xem **cập nhật ngay** (không phải F5), kèm kết quả xét điểm không hợp lệ (Pha 1b) tính lại tức thời.

* **Công nghệ:** Spring WebSocket + **STOMP** (`spring-boot-starter-websocket`, chưa có trong `pom.xml` → cần thêm), simple in-memory broker.
  * *Hiện hệ thống đã có SSE cho thông báo (`/connection`, `NotificationService`). SSE vẫn giữ cho thông báo; bảng điểm dùng WebSocket.*
  * Cấu hình đặt ở `configuration/websocket/WebSocketConfig.java` (`@EnableWebSocketMessageBroker`).

* **Kết nối & xác thực:**
  * Endpoint handshake: `/ws` (SockJS fallback tùy FE).
  * Xác thực JWT ở frame STOMP `CONNECT`: đọc header `Authorization: Bearer <token>`, hoặc cookie `access_token` lúc handshake (cùng cơ chế REST). Decode bằng `CustomJwtDecoder` (đã có kiểm tra blacklist) trong một `ChannelInterceptor` → gắn `Principal` = `account.id`.
  * Token sai / hết hạn → từ chối `CONNECT`.

* **Kênh (topic):** mỗi sinh viên bảo vệ một kênh, khóa theo `defenseAssignment.publicId`:
  * `/topic/defense-score/{defenseAssignmentPublicId}`
  * Kiểm tra quyền ở frame `SUBSCRIBE` (trong `ChannelInterceptor`), **không** dựa vào role tĩnh:
    * Thành viên của **đúng Hội đồng** chứa sinh viên (`defense_council_member`).
    * `HEAD_OF_MAJOR` trong phạm vi ngành (`MajorScopeResolver`) và `ADMIN`.
    * Người khác (kể cả sinh viên, GVHD không thuộc HĐ) → từ chối (xem Q11).

* **Khi nào đẩy dữ liệu (server → client):**
  * Sau khi **transaction commit thành công** của các thao tác: lưu nháp / nộp / sửa phiếu `COUNCIL` (và phiếu `EXAMINER`, `ADVISOR` nếu thay đổi trong lúc bảo vệ).
  * Cách làm: `EvaluationSheetService.saveSheet(...)` phát `ApplicationEvent` (VD `EvaluationSheetChangedEvent(topicId)`); listener `@TransactionalEventListener(phase = AFTER_COMMIT)` ở feature `defense` tính lại Pha 1b và gọi `SimpMessagingTemplate.convertAndSend(...)`. Không đẩy khi transaction rollback.
  * Client **không** gửi điểm qua WebSocket: việc nhập / nộp điểm vẫn đi qua REST API hiện có (có validate, phân quyền, mốc thời gian). WebSocket chỉ để **nhận** cập nhật.

* **Payload đẩy xuống (snapshot đầy đủ, không gửi delta)** – đề xuất `DefenseScoreBoardResponse`:
  ```json
  {
    "defenseAssignmentPublicId": "uuid",
    "version": 12,
    "updatedAt": "2026-11-20T09:15:30",
    "advisor":   { "teacherName": "...", "score": 8.0, "status": "SUBMITTED", "validForFinal": true,  "deviation": 0.0 },
    "examiners": [ { "order": 1, "teacherName": "...", "score": 7.0, "status": "SUBMITTED", "validForFinal": true,  "deviation": 1.25 } ],
    "council":   [ { "role": "CHAIRPERSON", "teacherName": "...", "score": 8.0, "status": "DRAFT", "validForFinal": null, "deviation": null } ],
    "submittedCouncilCount": 4,
    "councilScore": null,
    "finalScore": null,
    "result": "PENDING"
  }
  ```
  * `result`: `PENDING` (chưa đủ 5/5), `PASSED` (`councilScore >= PASS_SCORE`), `FAILED`.
  * `validForFinal` / `deviation` chỉ có giá trị khi đã đủ dữ liệu chạy Pha 1b.
  * `version` tăng dần để client bỏ qua bản tin cũ đến muộn.

* **Tải lần đầu / mất kết nối:** thêm REST `GET /defense-score/{defenseAssignmentPublicId}` trả cùng `DefenseScoreBoardResponse` (cùng quy tắc quyền như `SUBSCRIBE`). Client gọi API này khi mở màn hình và sau mỗi lần kết nối lại, rồi mới nghe topic.

* **Phạm vi hiển thị theo vai trò** (đề xuất, xem Q11) – để giữ nguyên tắc **chấm độc lập**:
  * Chủ tịch, Thư ký, TBM, ADMIN: thấy **điểm của mọi người** ngay khi lưu.
  * Ủy viên: thấy điểm của chính mình + **trạng thái** (chưa chấm / nháp / đã nộp) của người khác; chỉ thấy điểm người khác khi đã đủ 5/5 phiếu `SUBMITTED`.
  * → Server gửi 2 loại payload: topic chung (đã ẩn điểm) và kênh riêng `/user/queue/defense-score/{defenseAssignmentPublicId}` cho người được xem đầy đủ.

* **Lưu ý triển khai:**
  * Simple broker chỉ chạy đúng khi BE **1 instance**. Nếu scale nhiều instance cần chuyển sang broker relay (RabbitMQ / Redis pub-sub).
  * Thêm `/ws/**` vào cấu hình Security (cho phép handshake; xác thực thực hiện ở STOMP `CONNECT`).
  * Không log token / dữ liệu cá nhân ở mức INFO.

#### Pha 2: Thư ký ghi & chốt biên bản (`saveDefenseMinutes` / `finalizeDefenseMinutes`)
Giữ nguyên như `GD3_BVe_DoAn.md` (chỉ `SECRETARY` của Hội đồng; `DRAFT` → `FINALIZED`), bổ sung:

* 🆕 **Thư ký đánh dấu yêu cầu chỉnh sửa báo cáo sau bảo vệ** ngay trong biên bản (vì yêu cầu chỉnh sửa là một phần kết luận của Hội đồng):
  * Thêm vào `DefenseMinutes`:
    * `revisionRequired` (`Boolean`) – sinh viên có phải nộp lại báo cáo cuối cùng không.
    * `revisionRequirement` (`TEXT`) – nội dung Hội đồng yêu cầu sửa (bắt buộc khi `revisionRequired = true`).
  * Khi **Chốt biên bản**: bắt buộc chọn `revisionRequired` (có / không), không được để `null`; chọn "có" thì `revisionRequirement` không được trống.
  * Biên bản đã `FINALIZED` thì không sửa được cờ này nữa (sửa = mở lại biên bản, xem Q12).

#### Pha 3: Chủ tịch / Thư ký bấm "Hoàn tất bảo vệ" (`completeDefense`)

* **Actor:** `CHAIRPERSON` hoặc `SECRETARY` của Hội đồng.
* **Điều kiện hoàn thành:**
  1. **Cả 5 thành viên đã hoàn thiện tất cả đầu điểm**: đúng 5 phiếu `COUNCIL` `SUBMITTED`, và `advisorScore`, `examinerScore`, `councilScore`, `finalScore` đều `!= null`.
  2. **Thư ký đã nộp biên bản lên hệ thống**: `DefenseMinutes.status == FINALIZED`.
  3. 🆕 Đã chạy xét điểm không hợp lệ (Pha 1b) trên bộ điểm mới nhất, và không có nhóm điểm nào bị loại hết.
  * *(Bỏ điều kiện `finalScore != null` khi rơi vào nhánh `councilScore < PASS_SCORE`.)*
* **Thực thi (1 transaction):**
  * `defenseStatus = COMPLETED`, `completedAt = now()`.
  * 🆕 Rẽ nhánh theo kết quả `[QĐ1305 – Điều 9.1, 14.1]`:
    * **Đạt** (`councilScore >= PASS_SCORE`): `thesisTopic.currentStage = STAGE_6_DEFENSE_COMPLETED` (qua Service của feature `outline`), sau đó:
      * `minutes.revisionRequired = false` → `thesisTopic.status = COMPLETED` (xong hẳn).
      * 🆕 `minutes.revisionRequired = true` → **giữ `thesisTopic.status = IN_PROGRESS`**, tạo bản ghi `DefenseRevision` (`status = REQUIRED`) và chuyển sang **Pha 3b**. Điểm đã chốt, không thay đổi.
    * **Không đạt** (`councilScore < PASS_SCORE`, `finalScore = null`): giữ `STAGE_5_REVIEW_PASSED`, `thesisTopic.status = DISQUALIFIED`, `disqualificationReason = "Điểm trung bình Hội đồng dưới trung bình"` (xem Q10).
  * Nếu mọi `DefenseAssignment` của Hội đồng đều `COMPLETED`/`FAILED_REVIEW` → `council.status = COMPLETED`.
  * Thông báo kết quả cho sinh viên và GVHD.

#### 🆕 Pha 3b: Sinh viên nộp lại báo cáo cuối cùng sau bảo vệ (chỉ SV có `revisionRequired = true`)

> Dùng mốc đã có sẵn **`HOAN_THIEN_HO_SO_SAU_BAO_VE`** ("Sinh viên chỉnh sửa theo góp ý của Hội đồng và nộp hồ sơ lưu chiểu", `DeadlineCheckService` đã có hàm kiểm tra).
> Tạo entity **mới** trong feature `defense`, **không** dùng lại `ThesisFinalReport` (bảng đó là báo cáo GĐ4 do GVHD duyệt, có kiểm tra đạo văn, trạng thái riêng) để tránh lẫn luồng.

* **Entity `DefenseRevision`** (bảng `defense_revision`, quan hệ 1–1 với `DefenseAssignment`):
  * `defenseAssignment`, `requirement` (copy từ `minutes.revisionRequirement` lúc tạo).
  * `revisedReportFile` (báo cáo đã sửa), `explanationFile` (bản giải trình các điểm đã sửa theo góp ý), `studentNote`.
  * `status` – enum mới `RevisionStatus`: `REQUIRED` → `SUBMITTED` → `APPROVED` | `RETURNED` (trả lại, nộp lại) | `OVERDUE` (quá hạn).
  * `submittedAt`, `reviewedBy` (`Teacher`), `reviewedAt`, `reviewNote`, `lastReminderType` (`D3` / `D1`, chống gửi nhắc trùng), `createdAt`, `updatedAt`.
  * Mỗi lần nộp lại lưu lịch sử (bảng `defense_revision_history`, giống cách `ThesisFinalReportHistory` đang làm).

* **Bước 1 – Thông báo sinh viên phải nộp lại** (🆕 bắt buộc):
  * **Thời điểm:** ngay khi Chủ tịch / Thư ký bấm "Hoàn tất bảo vệ" và sinh viên có `revisionRequired = true`.
    Gửi **sau khi transaction commit** (`@TransactionalEventListener(phase = AFTER_COMMIT)`) → không gửi nhầm nếu thao tác bị rollback.
  * **Người nhận:**
    * Sinh viên (bắt buộc).
    * GVHD chính và đồng GVHD (để nắm và hỗ trợ sinh viên sửa).
  * **Kênh gửi:**
    1. **Thông báo trong hệ thống**: `notificationService.pushNotification(message, studentAccount)` → lưu vào danh sách thông báo + đẩy realtime qua SSE (`/connection`) nếu sinh viên đang online.
    2. **Email** đến email tài khoản sinh viên qua `NotificationMailSender.sendToStudent(account, title, body)` (gửi bằng SendGrid) – vì sinh viên có thể không đăng nhập trong thời gian này. Gửi mail lỗi **không được** làm hỏng thao tác "Hoàn tất bảo vệ" (bắt lỗi, ghi log mức WARN, không log email ở mức INFO).
  * **Nội dung** (không đưa điểm từng thành viên vào thông báo):
    ```text
    Tiêu đề: [GPMS] Yêu cầu chỉnh sửa và nộp lại báo cáo ĐATN sau bảo vệ
    Bạn đã hoàn thành bảo vệ đồ án "<tên đề tài>" tại Hội đồng <mã HĐ>.
    Hội đồng yêu cầu bạn chỉnh sửa và nộp lại báo cáo cuối cùng.
    Nội dung cần chỉnh sửa: <revisionRequirement>
    Hạn nộp: <endDate của mốc HOAN_THIEN_HO_SO_SAU_BAO_VE> (dd/MM/yyyy HH:mm)
    Hồ sơ cần nộp: báo cáo đã chỉnh sửa + bản giải trình chỉnh sửa.
    Nộp tại: GPMS > Đồ án của tôi > Nộp báo cáo sau bảo vệ.
    ```
  * Nếu kỳ chưa cấu hình mốc `HOAN_THIEN_HO_SO_SAU_BAO_VE` → thông báo ghi "Hạn nộp: sẽ được thông báo sau", và gửi lại thông báo khi TBM cấu hình mốc.
  * **Trên giao diện sinh viên:** hiển thị banner cố định ở trang đồ án (nội dung yêu cầu + hạn nộp + nút "Nộp báo cáo sau bảo vệ") cho tới khi bản sửa được `APPROVED`.

* **Thông báo ở các bước sau của luồng nộp lại:**

  | Sự kiện | Người nhận | Kênh | Nội dung chính |
  | :--- | :--- | :--- | :--- |
  | Nhắc hạn (còn 3 ngày, còn 1 ngày) khi `status ∈ {REQUIRED, RETURNED}` | Sinh viên | Hệ thống + Email | Sắp hết hạn nộp, hạn nộp |
  | SV nộp bản sửa (`SUBMITTED`) | Người duyệt (Thư ký), GVHD | Hệ thống | SV đã nộp, chờ duyệt |
  | Trả lại (`RETURNED`) | Sinh viên, GVHD | Hệ thống + Email | Lý do trả lại (`reviewNote`), hạn nộp còn lại |
  | Duyệt (`APPROVED`) | Sinh viên, GVHD | Hệ thống | Đồ án đã hoàn thành |
  | Quá hạn (`OVERDUE`) | Sinh viên, GVHD, TBM | Hệ thống + Email | Quá hạn chưa nộp / chưa được duyệt |

  * **Nhắc hạn:** thêm job vào `configuration/schedule/` (giống `StageDeadlineSchedule`, chạy định kỳ). Lưu `lastReminderType` (`D3`, `D1`) trên `DefenseRevision` để **không gửi trùng** mỗi lần job chạy.

* **Bước 2 – Sinh viên nộp bản sửa (`submitDefenseRevision`):**
  * Actor: `STUDENT` – chủ của đề tài.
  * Điều kiện: `revision.status ∈ {REQUIRED, RETURNED}`; trong mốc `HOAN_THIEN_HO_SO_SAU_BAO_VE` (`startDate <= now <= endDate`).
  * Bắt buộc file báo cáo đã sửa (PDF/DOCX, upload qua `CloudinaryFunction`); file giải trình khuyến nghị bắt buộc (xem Q12).
  * Thực thi: lưu file, `status = SUBMITTED`, `submittedAt = now()`, ghi lịch sử; thông báo cho người duyệt.

* **Bước 3 – Duyệt bản sửa (`reviewDefenseRevision`):**
  * Actor đề xuất: **Thư ký** của Hội đồng (người ghi yêu cầu sửa); cho phép thêm **Chủ tịch** (xem Q12 – có thể là GVHD).
  * Điều kiện: `status == SUBMITTED`.
  * `APPROVED` → `revision.status = APPROVED`; **`thesisTopic.status = COMPLETED`** (đồ án xong hẳn); thông báo SV + GVHD.
  * `RETURNED` → bắt buộc `reviewNote`; SV được nộp lại nếu còn trong mốc.

* **Bước 4 – Quá hạn:** job định kỳ (cùng chỗ các job quét hạn hiện có) khi mốc `HOAN_THIEN_HO_SO_SAU_BAO_VE` kết thúc: revision còn `REQUIRED` / `RETURNED` → `OVERDUE`, thông báo SV + GVHD + TBM. Xử lý tiếp theo (vẫn giữ điểm hay không công nhận) – xem Q12.

* **Hiển thị:**
  * Màn hình Hội đồng / TBM: cột "Chỉnh sửa sau bảo vệ" (Không yêu cầu / Chờ nộp / Đã nộp – chờ duyệt / Đã duyệt / Quá hạn).
  * Hội đồng chuyển `COMPLETED` khi mọi sinh viên đã `COMPLETED` / `FAILED_REVIEW` (theo `defenseStatus`), **không** phải chờ chỉnh sửa báo cáo.

#### Pha 4: Kết thúc học kỳ
Toàn bộ đề tài đã hoàn tất hoặc bị đình chỉ và hết thời gian học kỳ → `semester.status = COMPLETED`; TBM xuất thống kê từ `thesis_score`.

---

## IV. BẢNG TỔNG KẾT CHUYỂN TRẠNG THÁI

| Bước | Hành động | Ràng buộc chính | `defense_*` | `thesis_topic` |
| :---: | :--- | :--- | :--- | :--- |
| 11.2 | TBM gán thành viên HĐ | Mọi GV trong `teacher`; tự kích hoạt account `status=false` | `council_member` | – |
| 11.3 | TBM gán SV vào HĐ | `STAGE_4_REPORT_APPROVED`, không đình chỉ | `ASSIGNED_TO_COUNCIL` | Giữ stage 4 |
| 12.1 | CT/TK phân công 2 GVPB | Trong HĐ, ≠ GVHD, 2 người khác nhau | 2 `examiner_assignment` | Giữ stage 4 |
| 12.2 | GVPB tạo lịch phản biện | Trong mốc `GVPB_NOP_BAN_MEM_NHAN_XET` | Cập nhật lịch | Giữ stage 4 |
| 12.3 | 2 GVPB Approve + TB PB ≥ 5.5 + điểm HD ≥ 5.5 | Chấm từ đầu mốc GVPB đến trước ngày bảo vệ 2 ngày | `READY_FOR_DEFENSE` | `STAGE_5_REVIEW_PASSED` |
| 12.3' | Có GVPB Reject, TB PB < 5.5 hoặc điểm HD < 5.5 | – | `FAILED_REVIEW` | `DISQUALIFIED` (Xem Q1/Q2) |
| 13 | CT/TK xếp ca bảo vệ | Đã pass PB, trong mốc `TO_CHUC_HOI_DONG_BAO_VE` | `SCHEDULED` | Giữ stage 5 |
| 14.1 | 5 TVHĐ chấm | Trong mốc `TO_CHUC_HOI_DONG_BAO_VE` | – | – |
| 14.1b | Cảnh báo điểm lệch | Lệch ≥ 1.5 chỉ cảnh báo, vẫn tính; CT / TK có bảng thử điểm; người chấm tự sửa phiếu tới khi Hoàn tất | Đánh dấu phiếu lệch | `councilScore` = TB 5 HĐ; `finalScore` = TB mọi điểm cá nhân (tối đa 8, GVHD TB 2 phiếu tính 1 điểm, HĐ vắng không tính); Đạt khi cả 2 ≥ 5.5 |
| 14.1c | Đẩy bảng điểm realtime | Sau commit mỗi lần lưu / nộp phiếu; chỉ người thuộc HĐ / TBM / ADMIN | WebSocket `/topic/defense-score/{id}` | – |
| 14.2 | Thư ký chốt biên bản | Bắt buộc chọn có / không yêu cầu sửa báo cáo | Minutes `FINALIZED` (+ `revisionRequired`) | – |
| 14.3 | Hoàn tất bảo vệ – Đạt, không phải sửa | Đủ 5/5 điểm + biên bản đã nộp, `councilScore ≥ 5.5` | `COMPLETED` | `STAGE_6_DEFENSE_COMPLETED`, `COMPLETED` |
| 14.3a | Hoàn tất bảo vệ – Đạt, phải sửa | Như trên + `revisionRequired = true` | `COMPLETED`; tạo `DefenseRevision` `REQUIRED` | `STAGE_6_DEFENSE_COMPLETED`, giữ `IN_PROGRESS` |
| 14.3b | SV nộp bản sửa → Thư ký duyệt | Trong mốc `HOAN_THIEN_HO_SO_SAU_BAO_VE` | Revision `SUBMITTED` → `APPROVED` / `RETURNED` / `OVERDUE` | `APPROVED` → `COMPLETED` |
| 14.3' | Hoàn tất bảo vệ – Không đạt | `councilScore < 5.5` | `COMPLETED` | `DISQUALIFIED` (Xem Q10) |

---

## V. CÂU HỎI MỞ (cần chốt trước khi code)

* **Q1 – Reject / điểm < 5 có cho làm lại không?** Vì điểm được sửa đến trước ngày bảo vệ 2 ngày, nếu đặt ngay `thesisTopic.status = DISQUALIFIED` khi TB < 5 thì GVPB không sửa lại được. Đề xuất: chỉ đặt `FAILED_REVIEW` (có thể đảo lại), và **chốt `DISQUALIFIED` khi hết hạn chấm** (ngày bảo vệ − 2).
* **Q2 – Sinh viên đã `READY_FOR_DEFENSE` / `SCHEDULED` mà GVPB sửa điểm xuống < 5 hoặc đổi sang Reject** thì xử lý thế nào (hủy ca bảo vệ, lùi về stage 4)? Hay khóa sửa sau khi đã xếp ca?
* **Q3 – "Trước ngày bảo vệ 2 ngày"** tính `now < startDate − 2 ngày` (hết hạn lúc 00:00 của ngày D−2) hay `now <= cuối ngày D−2`? "Ngày bảo vệ" là `startDate` của mốc `TO_CHUC_HOI_DONG_BAO_VE` (không phải ca riêng của từng SV) – đúng không?
* ✅ **Q4 – Công thức điểm tổng kết:** đã chốt (20/11/2026): `finalScore` = trung bình cộng **tất cả điểm cá nhân** (GVHD 1-2, 2 GVPB, 5 HĐ), **không loại** điểm lệch; Đạt khi `councilScore` và `finalScore` đều ≥ 5.5.
* ✅ **Q5 – Điểm lệch:** đã chốt (20/11/2026): không loại điểm, chỉ cảnh báo; CT / TK có bảng thử điểm, người chấm (HĐ, GVHD, GVPB) tự sửa và nộp lại phiếu tới khi Chủ tịch bấm Hoàn tất bảo vệ.
* **Q6 – Kích hoạt tài khoản giảng viên (Bước 11 – Pha 2):** nếu sau đó gỡ giảng viên khỏi Hội đồng thì có tắt lại tài khoản không? Có cần gán thêm role (`CHAIRPERSON`/`SECRETARY`/`COUNCIL_MEMBER`) cho account không?
* **Q7 – Mốc `PHAN_CONG_GVPB`:** tài liệu Inter 3 không nhắc tới mốc này ở Bước 12 – Pha 1. Có bỏ ràng buộc mốc khi phân công GVPB không?
* **Q8 – Ngưỡng điểm đạt:** tài liệu gốc Inter 3 ghi `>= 5`, còn quy chế hệ chính quy là `>= 5.5` `[QĐ1305 – Điều 2.3]`. Hệ thống chỉ áp dụng hệ chính quy (5.5), hay cần cấu hình theo hệ đào tạo? Có thêm điều kiện **điểm GVHD ≥ 5.5** mới được ra bảo vệ không (quy chế Điều 8.1 có yêu cầu)?
* **Q9 – Số thành viên Hội đồng:** quy chế cho 3–7 người (ít nhất CT + TK + 1 UV, người ngoài trường < 1/2). Giữ cố định 5 người như hiện tại, hay đổi sang 3–7? Có kiểm tra tỷ lệ người ngoài trường không?
* **Q10 – Không đạt khi bảo vệ:** `councilScore < 5.5` thì đặt đề tài `DISQUALIFIED` (giống trượt phản biện), hay cần trạng thái riêng (VD: `FAILED_DEFENSE`) để thống kê? Hệ VLVH được bảo vệ lại 1 lần `[Điều 14.3]` – hệ thống có cần hỗ trợ không?
* **Q11 – Ai được xem điểm trực tiếp, xem ở mức nào?**
  * Ủy viên có được thấy điểm của thành viên khác **trước khi** mình nộp không? Quy chế yêu cầu Hội đồng chấm bằng phiếu độc lập `[QĐ1305 – Điều 8.3]`, nên đề xuất chỉ cho Chủ tịch / Thư ký / TBM thấy điểm ngay.
  * Có đẩy cả điểm **nháp** (`DRAFT`) hay chỉ khi **nộp** (`SUBMITTED`)?
  * Sinh viên / GVHD có được xem không? Quy chế: CTHĐ **công bố kết quả cuối mỗi buổi** → đề xuất sinh viên chỉ thấy kết quả sau khi "Hoàn tất bảo vệ".
* **Q12 – Nộp lại báo cáo sau bảo vệ:**
  * Ai duyệt bản sửa: Thư ký (đề xuất), Chủ tịch, hay GVHD?
  * Có bắt buộc nộp kèm **bản giải trình chỉnh sửa** không?
  * Quá hạn mà chưa nộp / chưa được duyệt thì sao: vẫn giữ điểm và chỉ đánh dấu "chưa hoàn thiện hồ sơ", hay không công nhận kết quả (`DISQUALIFIED`)?
  * Biên bản đã chốt mà Thư ký đánh dấu nhầm thì cho mở lại (ai được mở, trước khi "Hoàn tất bảo vệ" hay cả sau)?
  * Thông báo có cần gửi **email** ngoài thông báo trong hệ thống không (đề xuất: có, cho thông báo yêu cầu nộp lại, trả lại, nhắc hạn, quá hạn)? Nhắc hạn trước 3 ngày và 1 ngày có phù hợp không?
