# TÀI LIỆU CẤU HÌNH & ĐẶC TẢ CHẤM ĐIỂM RUBRIC ĐỒ ÁN TỐT NGHIỆP (TLU)

---

## I. TỔNG QUAN HỆ THỐNG ĐÁNH GIÁ ĐIỂM RUBRIC

Hệ thống đánh giá điểm đồ án tốt nghiệp Trường Đại học Thủy Lợi (TLU GPMS) được xây dựng theo **chuẩn Rubric phân tầng**, bảo đảm tính minh bạch, khách quan và phân định rõ ràng giữa các vai trò đánh giá.

Hệ thống gồm 2 tầng tách biệt:
* **Tầng thư viện Rubric (dùng chung nhiều kỳ):** Mỗi loại phiếu (`ADVISOR`, `EXAMINER`, `COUNCIL`) có các rubric áp dụng theo **khoảng học kỳ** ("Từ kỳ" `from_semester` → "Đến kỳ" `to_semester`), **không theo ngày**. `to_semester = null` nghĩa là rubric áp dụng **cho đến khi Trưởng ngành đặt kỳ kết thúc**, kể cả các kỳ được tạo sau này. Khi thang điểm / tiêu chí thay đổi thì **tạo rubric mới**, không sửa rubric đã có phiếu chấm. Rubric dùng **chung cho mọi ngành**; chỉ Trưởng ngành (`HEAD_OF_MAJOR`) được tạo và áp dụng rubric.
* **Học kỳ trỏ tới rubric:** Mỗi học kỳ có **3 khóa ngoại** (`advisor_template_id`, `examiner_template_id`, `council_template_id`) tới rubric áp dụng cho kỳ đó. Khóa ngoại do **hệ thống tự đồng bộ** theo khoảng học kỳ của rubric, Trưởng ngành không gán tay. Kỳ không thuộc khoảng của rubric nào thì khóa ngoại để `null`.
* **Tầng phiếu chấm của sinh viên:** Mỗi đầu điểm (hướng dẫn, phản biện, hội đồng) có các phiếu chấm riêng thuộc về đề tài của sinh viên đó. Phiếu lấy rubric từ khóa ngoại cùng loại của học kỳ.

```mermaid
graph TD
    A["Học kỳ (Semester)<br/>• advisor / examiner / council_template_id"] -- "3 khóa ngoại (hệ thống đồng bộ)" --> B["Biểu mẫu Rubric (EvaluationTemplate)<br/>• from_semester / to_semester<br/>• Dùng chung mọi ngành, nhiều kỳ"]
    B --> G1["Nhóm tiêu chí (EvaluationCriteriaGroup)"]
    G1 --> C["Tiêu chí (EvaluationCriteria)<br/>• Tên tiêu chí<br/>• Trọng số %"]

    D["Sinh viên / Đề tài (ThesisTopic)"] --> E["Phiếu chấm cá nhân (EvaluationSheet)"]
    B -. Áp dụng biểu mẫu .-> E
    F["Giảng viên chấm (Evaluator)"] --> E

    E --> G["Chi tiết điểm từng tiêu chí (EvaluationDetail)<br/>• Điểm 0 – 10, tối đa 1 chữ số thập phân"]
    D --> S["Điểm tổng kết (ThesisScore)<br/>• Điểm HD, PB, HĐ, tổng kết"]
    E -. Cập nhật khi nộp phiếu .-> S
```

---

## II. QUY TẮC NGHIỆP VỤ ĐÁNH GIÁ (BUSINESS RULES)

### 1. Số lượng phiếu chấm điểm theo từng đề tài (BR-07)
Mỗi đề tài sinh viên có tối đa **8 phiếu chấm điểm** độc lập:
* **01 Phiếu Hướng dẫn (`ADVISOR`):** Do Giảng viên hướng dẫn **chính** (`thesis_topic.lecturer`) chấm trong Giai đoạn 4. Giảng viên đồng hướng dẫn (`co_lecturer`) **không** có phiếu chấm.
* **02 Phiếu Phản biện (`EXAMINER`):** Do 02 Giảng viên phản biện độc lập chấm trong Giai đoạn 5.
* **05 Phiếu Hội đồng (`COUNCIL`):** Do **cả 05 thành viên** Hội đồng (Chủ tịch, Thư ký, 3 Ủy viên) chấm độc lập tại buổi bảo vệ (Giai đoạn 6).
  * Giảng viên phản biện đồng thời là thành viên Hội đồng nên chấm **2 phiếu riêng**: 1 phiếu `EXAMINER` và 1 phiếu `COUNCIL`.

> [!NOTE]
> * Tên loại phiếu dùng `EXAMINER` (khớp role `EXAMINER` — Giáo viên phản biện), **không** dùng `REVIEWER` để tránh nhầm với Giáo viên nhận xét đề cương (`COMMENTING_LECTURER`).
> * Giới hạn số phiếu mỗi loại (1 / 2 / 5) do **service kiểm tra**, ràng buộc duy nhất của bảng không chặn được.

### 2. Cách chấm và công thức tính điểm

| Bước | Cách tính | Làm tròn |
| :--- | :--- | :--- |
| **1. Điểm tiêu chí** | Giảng viên nhập điểm từ **0 đến 10**, tối đa **1 chữ số thập phân** (8.5 hợp lệ, 8.55 bị chặn). | Không cần (nhập đúng 1 chữ số). |
| **2. Tổng điểm phiếu** | $\sum (\text{Điểm tiêu chí} \times \text{Trọng số \%})$ | **Không làm tròn**, lưu đủ số lẻ. |
| **3. Điểm Hướng dẫn** | Tổng điểm của 1 phiếu GVHD. | Làm tròn **1 chữ số**. |
| **3. Điểm Phản biện** | Trung bình tổng điểm của 2 phiếu phản biện. | Làm tròn **1 chữ số**. |
| **3. Điểm Hội đồng** | Trung bình tổng điểm của **đủ 5 phiếu hội đồng đã nộp** (5/5 thành viên). | Làm tròn **1 chữ số**. |
| **4. Điểm Tổng kết ĐATN** | Theo QĐ1305: trung bình cộng **tất cả điểm cá nhân** của GVHD (có GV đồng hướng dẫn thì lấy TB 2 phiếu, tính là 1 điểm), 2 GVPB và các thành viên Hội đồng đã chấm (người vắng không tính, tối thiểu 3); điểm lệch ≥ 1.5 chỉ cảnh báo, vẫn được tính; Đạt khi Điểm Hội đồng và Điểm tổng kết đều ≥ 5.5; làm tròn 1 chữ số `[QĐ1305 – Điều 9.1]` (phần bảo vệ tính, xem `work_flow/inter_3.md` Pha 1b). **Không** dùng trọng số mục II.8. | Làm tròn **1 chữ số**. |

Trong đó:
* $\text{Điểm Hướng dẫn} = \text{round}_1(\text{Tổng điểm phiếu GVHD})$
* $\text{Điểm Phản biện} = \text{round}_1\left(\frac{\text{Tổng phiếu GVPB 1} + \text{Tổng phiếu GVPB 2}}{2}\right)$
* $\text{Điểm Hội đồng} = \text{round}_1\left(\frac{\sum_{i=1}^{5} \text{Tổng phiếu TVHĐ}_i}{5}\right) \quad (\text{chỉ tính khi đủ 5/5 phiếu đã nộp})$

> [!NOTE]
> * Thang điểm 10. Làm tròn kiểu **HALF_UP** (VD: 4.95 → 5.0).
> * Cột "Điểm tối đa" của tiêu chí trên biểu mẫu chỉ để hiển thị phần đóng góp tối đa ($\text{Trọng số \%} \times 10$), **không** phải giới hạn khi chấm. Mọi tiêu chí đều chấm trên thang 0 – 10.
> * Biểu mẫu **không có xếp mức** (Yếu / Trung bình / Khá / Giỏi / Xuất sắc): không cấu hình thang đo, không mô tả mức, không hiển thị mức theo điểm. Giảng viên chỉ nhập điểm số.

**Ví dụ:** Phiếu hướng dẫn có 5 tiêu chí với trọng số 20% / 30% / 25% / 15% / 10%, giảng viên chấm 8.6 / 9.1 / 9.3 / 8.4 / 9.8:

| Tiêu chí | Điểm (thang 10) | Trọng số | Đóng góp |
| :---: | :---: | :---: | :---: |
| 1 | 8.6 | 20% | 1.720 |
| 2 | 9.1 | 30% | 2.730 |
| 3 | 9.3 | 25% | 2.325 |
| 4 | 8.4 | 15% | 1.260 |
| 5 | 9.8 | 10% | 0.980 |
| **Tổng phiếu** | | **100%** | **9.015** |

→ Điểm Hướng dẫn = $\text{round}_1(9.015)$ = **9.0**.

### 3. Điều kiện tính Điểm Tổng kết
* Chỉ tính Điểm Hội đồng và Điểm Tổng kết khi đã có đủ phiếu **đã nộp (`SUBMITTED`)**: **1** phiếu hướng dẫn, **2** phiếu phản biện và **đủ 5/5** phiếu hội đồng.
* Khi chưa đủ 5/5 phiếu hội đồng (kể cả sau khi hết thời gian `DEFENSE_SESSION`), `council_score` và `final_score` giữ trạng thái **"chưa có điểm"** (`null`).
* `final_score` theo QĐ1305 là **trung bình cộng** điểm cá nhân của giáo viên hướng dẫn, 2 cán bộ phản biện và các thành viên hội đồng bảo vệ (chi tiết: [Tong_Quan_3GDoan.md](../work_flow/Tong_Quan_3GDoan.md)). Hệ thống **không có** cấu hình trọng số cho 3 đầu điểm.

### 4. Điều kiện qua phản biện
* So sánh trên **Điểm Phản biện đã làm tròn** (VD: trung bình 4.96 → 5.0 → đạt).
* Khi phiếu phản biện thứ 2 được nộp, hệ thống tự động xét:
  * **Điểm Phản biện ≥ 5.0:** đạt, `thesis_topic.current_stage` chuyển sang `STAGE_5_REVIEW_PASSED`, được ra bảo vệ trước Hội đồng.
  * **Điểm Phản biện < 5.0:** **tự động** chuyển `thesis_topic.status = DISQUALIFIED` và ghi `disqualification_reason`.

### 5. Thời gian chấm điểm
* **Chấm hướng dẫn** không có mốc mở chấm riêng: đề tài đã duyệt báo cáo (`STAGE_4_REPORT_APPROVED` / `STAGE_5_REVIEW_PASSED`) là chấm được. Khóa chấm khi qua `endDate` của mốc `TO_CHUC_HOI_DONG_BAO_VE` của học kỳ (mốc chung cả khoa); học kỳ chưa có mốc thì vẫn cho chấm. TBM muốn cho sửa tiếp thì gia hạn mốc này. Chi tiết: [ChamDiemHuongDan.md](ChamDiemHuongDan.md) mục BR-ADV-02.
* **Chấm phản biện** dùng mốc `EXAMINER_GRADING` (chưa có trong code, chốt khi làm phiếu phản biện). Trưởng ngành đặt mốc này như các deadline khác.
* Phiếu hội đồng chấm trong thời gian của mốc `DEFENSE_SESSION`.
* Ngoài thời gian chấm của loại phiếu tương ứng, hệ thống không cho tạo, sửa hoặc nộp phiếu.
* Không cho chấm đề tài có `status` là `DISQUALIFIED` hoặc `CANCELLED`.

### 6. Vòng đời biểu mẫu Rubric (EvaluationTemplate)

#### 6.1. Khoảng học kỳ áp dụng
Rubric áp dụng theo **học kỳ**, không theo ngày. Mỗi rubric có 2 khóa ngoại tới bảng `semester`:

| Cột | Ai đặt | Ý nghĩa |
| :--- | :--- | :--- |
| `from_semester_id` ("Từ kỳ") | Trưởng ngành chọn khi **áp dụng**, bắt buộc | Kỳ đầu tiên dùng rubric. `null` = rubric **Nháp**. |
| `to_semester_id` ("Đến kỳ") | Trưởng ngành chọn, **không bắt buộc** | Kỳ cuối cùng dùng rubric. `null` = áp dụng **cho đến khi Trưởng ngành đặt kỳ kết thúc**, kể cả các kỳ tạo sau này. |

* **Thứ tự học kỳ** so theo `semester.start_date`. Kỳ S thuộc khoảng của rubric khi `from.start_date ≤ S.start_date` và (`to = null` hoặc `S.start_date ≤ to.start_date`).
* **Kỳ đã kết thúc:** `semester.end_date < hôm nay`.

Các quy tắc (service kiểm tra, xét **theo từng loại phiếu**):
* **R1 – Từ kỳ chưa kết thúc:** khi áp dụng hoặc đổi "Từ kỳ", kỳ được chọn phải **chưa kết thúc** (kỳ đang diễn ra hoặc kỳ tương lai). Kỳ đang diễn ra chọn được nếu kỳ đó chưa có phiếu chấm loại tương ứng (R5).
* **R2 – Hợp lệ khoảng kỳ:** "Đến kỳ" (nếu có) không được trước "Từ kỳ" (`to.start_date ≥ from.start_date`). Chỉ chọn được kỳ đã có trong hệ thống.
* **R3 – Không trùng kỳ:** khoảng kỳ của các rubric cùng loại đã áp dụng không được giao nhau. Hệ quả: tối đa 1 rubric cùng loại có "Đến kỳ" để trống. Vi phạm thì **báo lỗi** nêu tên rubric bị trùng; hệ thống **không tự cắt** rubric khác, Trưởng ngành phải tự sửa "Đến kỳ" của rubric kia trước. MySQL không có unique index có điều kiện nên service kiểm tra trong transaction và **khóa các rubric cùng loại** (`SELECT ... FOR UPDATE`) để 2 request đồng thời không cùng thành công.
* **R4 – Cho phép kỳ trống:** các rubric **không bắt buộc liền mạch**. Kỳ không thuộc khoảng của rubric nào thì khóa ngoại để `null`; màn học kỳ cảnh báo "Chưa có rubric" và giảng viên không chấm được loại phiếu đó cho tới khi Trưởng ngành áp dụng rubric cho kỳ.
* **R5 – Bảo vệ kỳ đã có phiếu:** kỳ đã có phiếu chấm loại nào thì **luôn phải nằm trong khoảng** của rubric mà các phiếu đó đang dùng. Mọi thao tác (sửa Từ kỳ / Đến kỳ, hủy áp dụng) làm kỳ đó rời khỏi khoảng đều bị chặn.

**Ví dụ (phiếu Hướng dẫn), hôm nay HK1 2026–2027 đang diễn ra, chưa có phiếu:**

| Bước | Thao tác | Kết quả |
| :--- | :--- | :--- |
| 1 | Áp dụng rubric A: Từ HK1 2026–2027, Đến *(trống)* | Hợp lệ. HK1 2026–2027 và mọi kỳ sau dùng A. |
| 2 | Áp dụng rubric B: Từ HK1 2027–2028, Đến *(trống)* | **Báo lỗi trùng kỳ** với A (R3). |
| 3 | Sửa "Đến kỳ" của A thành HK2 2026–2027, rồi áp dụng lại B | Hợp lệ. A: HK1–HK2 2026–2027; B: từ HK1 2027–2028. |
| 3' | Nếu ở bước 3 sửa "Đến kỳ" của A thành HK1 2026–2027 | Hợp lệ (R4). HK2 2026–2027 không có rubric, màn học kỳ cảnh báo. |

#### 6.2. Trạng thái (suy ra, không lưu DB)

| Trạng thái | Điều kiện | Được làm gì |
| :--- | :--- | :--- |
| **Nháp** | `from_semester = null` | Thêm, sửa, xóa nhóm tiêu chí / tiêu chí; sửa tên; **xóa rubric**; áp dụng. |
| **Sắp áp dụng** | `from.start_date > hôm nay` | Sửa nội dung, sửa Từ kỳ / Đến kỳ, hủy áp dụng (rubric này chưa thể có phiếu). |
| **Đang áp dụng** | `from.start_date ≤ hôm nay` và (`to = null` hoặc `to.end_date ≥ hôm nay`) | Sửa "Đến kỳ" (theo R2, R3, R5). **Chưa có phiếu** nào dùng thì được thêm: sửa nội dung, sửa Từ kỳ, hủy áp dụng. Đã có phiếu thì nội dung **chỉ xem**; muốn đổi thang điểm thì **tạo rubric mới** (nhân bản rồi sửa). |
| **Hết áp dụng** | `to.end_date < hôm nay` | **Chỉ xem.** |

* Rubric mới tạo (hoặc nhân bản) luôn ở trạng thái **Nháp**.
* Rubric đã áp dụng thì nội dung luôn phải hợp lệ (tổng trọng số **100%**, mỗi nhóm có ít nhất 1 tiêu chí), kể cả khi sửa nội dung sau khi áp dụng.
* Chỉ **Trưởng ngành** (`HEAD_OF_MAJOR`) được tạo, sửa, áp dụng, sửa khoảng kỳ, hủy áp dụng rubric. Mọi Trưởng ngành đều thao tác được (rubric dùng chung mọi ngành), lưu `updated_by` để biết ai sửa gần nhất.
* Mỗi loại phiếu có **bộ tiêu chí riêng** nhưng **cùng cấu trúc**: nhóm tiêu chí, tiêu chí, trọng số, điểm tối đa (hiển thị), điểm đánh giá.
* **Trọng số và Điểm tối đa:** chỉ lưu `weight`. Điểm tối đa = `weight × 10 / 100` (tổng biểu mẫu luôn là 10), tính ra khi hiển thị. Trên giao diện sửa ô nào thì ô kia tự cập nhật theo, nhưng gửi về BE chỉ có `weight`.

#### 6.3. Các thao tác

**a. Áp dụng rubric (Nháp → Sắp áp dụng / Đang áp dụng)**
* Trưởng ngành chọn **Từ kỳ** (bắt buộc) và **Đến kỳ** (không bắt buộc).
* Điều kiện nội dung: tổng trọng số đúng **100%**, mỗi nhóm có **ít nhất 1** tiêu chí.
* Điều kiện kỳ: R1, R2, R3. Được chọn khoảng nằm giữa 2 rubric khác (lấp kỳ trống), miễn không trùng kỳ.
* Trong 1 transaction:
  1. Khóa các rubric cùng loại.
  2. Kiểm tra R1–R3.
  3. Gán khóa ngoại cùng loại = rubric này cho mọi học kỳ thuộc khoảng (các kỳ này đang `null` vì không trùng kỳ với rubric khác).

**b. Sửa nội dung rubric:** khi Nháp, hoặc đã áp dụng (Sắp áp dụng / Đang áp dụng) mà **chưa có phiếu nào dùng**. Rubric đã có phiếu hoặc Hết áp dụng thì cấm sửa → tạo rubric mới.

**c. Sửa khoảng kỳ áp dụng** (rubric Sắp áp dụng / Đang áp dụng):
* **Sửa "Đến kỳ":** kéo dài, rút ngắn, hoặc để trống. Phải thỏa R2, R3; rút ngắn không được bỏ ra ngoài kỳ đã có phiếu dùng rubric này (R5). Đây là cách nhường chỗ cho rubric mới (ví dụ bước 3 mục 6.1).
* **Sửa "Từ kỳ":** chỉ khi rubric **chưa có phiếu** nào dùng; kỳ mới phải thỏa R1–R3.
* Trong 1 transaction: khóa các rubric cùng loại → kiểm tra → kỳ **rời khỏi** khoảng: khóa ngoại về `null`; kỳ **mới vào** khoảng: khóa ngoại = rubric này.

**d. Hủy áp dụng:** chỉ khi rubric **chưa có phiếu nào dùng**. Rubric quay về **Nháp** (`from_semester = to_semester = null`); các học kỳ đang trỏ tới rubric này về `null`, **không** tự gán rubric khác. Trưởng ngành tự áp dụng rubric khác cho các kỳ đó nếu cần.

**e. Dừng áp dụng:** đặt "Đến kỳ" (thao tác c). Các kỳ sau "Đến kỳ" không có rubric cho tới khi áp dụng rubric khác.

**f. Xóa rubric:** chỉ rubric **Nháp**, xóa theo toàn bộ nhóm tiêu chí và tiêu chí. Service vẫn kiểm tra không còn học kỳ / phiếu nào trỏ tới.

#### 6.4. Rubric của học kỳ (3 khóa ngoại trên `semester`)
* Khóa ngoại là **bản chốt do hệ thống đồng bộ** từ khoảng kỳ của rubric, để phần chấm điểm đọc trực tiếp, không phải tìm khoảng mỗi lần.
* Trưởng ngành **không đổi tay** rubric của kỳ: màn học kỳ **không có** nút "Đổi rubric". Mọi thay đổi làm qua Áp dụng / Sửa khoảng kỳ / Hủy áp dụng của rubric.
* **Tự gán khi tạo học kỳ:** với mỗi loại phiếu, hệ thống tìm rubric đã áp dụng có khoảng kỳ chứa kỳ mới (thường là rubric có "Đến kỳ" để trống). Không tìm thấy thì để `null`.
* **Sửa `start_date` của kỳ:** thứ tự kỳ có thể đổi nên hệ thống tính lại khóa ngoại cho kỳ đó nếu kỳ **chưa có phiếu** loại tương ứng; đã có phiếu thì giữ nguyên. Khóa ngoại thay đổi thì ghi log WARN (không ghi dữ liệu cá nhân) để truy vết.
* Khóa ngoại `null` → màn học kỳ cảnh báo "Chưa có rubric"; tạo phiếu loại đó bị chặn ("Học kỳ chưa có rubric áp dụng", mục 7).
* Kỳ đã có phiếu loại đó thì khóa ngoại tương ứng không đổi được (R5).

### 7. Vòng đời phiếu chấm (EvaluationSheet)
* Phiếu được tạo khi giảng viên **mở màn hình chấm lần đầu**. Lúc đó hệ thống kiểm tra:
  * Giảng viên đúng là người được phân công cho loại phiếu đó.
  * Đang trong thời gian chấm.
  * Học kỳ đã có rubric cho loại phiếu đó (khóa ngoại khác `null`), nếu chưa có thì báo lỗi "Học kỳ chưa có rubric áp dụng".
  * Rồi lấy phiếu đã có, hoặc tạo phiếu mới với `template` = rubric cùng loại của học kỳ.
* **`DRAFT`:** giảng viên đang nhập điểm dở dang, có thể chỉnh sửa tự do. Điểm chưa được tính vào điểm tổng kết.
* **`SUBMITTED`:** muốn nộp phải chấm **đủ mọi tiêu chí**. Tổng điểm phiếu do **server tính**, không nhận từ client.
* Phiếu đã nộp không quay về nháp. Phiếu `EXAMINER` / `COUNCIL` bị **khóa vĩnh viễn**. Riêng phiếu `ADVISOR` được **nộp lại** (sửa điểm) cho đến khi qua `endDate` mốc `TO_CHUC_HOI_DONG_BAO_VE`. Màn hình nộp phải hỏi xác nhận rõ ràng trước khi nộp.

---

## III. CHI TIẾT CÁC ENTITY TRONG CƠ SỞ DỮ LIỆU

> [!NOTE]
> Toàn bộ điểm số và trọng số dùng kiểu `BigDecimal` (cột `DECIMAL`), **không** dùng `Double`, để tránh sai số khi cộng số thực (VD: 1.5 + 0.3 + 1.4 có thể ra 3.1999999), ảnh hưởng tới ngưỡng phản biện 5.0.

### 1. Enum `EvaluationType` (Loại phiếu chấm)

| Giá trị | Ý nghĩa | Người chấm |
| :--- | :--- | :--- |
| `ADVISOR` | Phiếu hướng dẫn | GVHD chính (`thesis_topic.lecturer`) |
| `EXAMINER` | Phiếu phản biện | Giảng viên phản biện |
| `COUNCIL` | Phiếu hội đồng | Thành viên Hội đồng (Chủ tịch, Thư ký, Ủy viên) |

---

### 2. Entity `EvaluationTemplate` (Biểu mẫu Rubric)
* **Bảng Database:** `evaluation_template`
* **Mục đích:** Quản lý mẫu phiếu chấm chuẩn cho từng loại phiếu (`ADVISOR`, `EXAMINER`, `COUNCIL`), dùng chung cho mọi ngành và nhiều học kỳ. Rubric lưu khoảng học kỳ áp dụng; học kỳ trỏ tới rubric qua khóa ngoại do hệ thống đồng bộ (xem mục 8).
* **Quy tắc:** các rubric cùng `type` đã áp dụng có khoảng kỳ không giao nhau, tối đa 1 rubric `to_semester = null`, được phép có kỳ trống (R1–R5, mục II.6.1). Service kiểm tra trong transaction (có khóa bản ghi).
* **Index:** (`type`, `from_semester_id`).
* **Chuyển đổi DB:** `ddl-auto=update` chỉ thêm cột mới, **không xóa** cột cũ `effective_from` / `effective_to`. Phải xóa tay 2 cột này (và dữ liệu test cũ) sau khi chuyển code.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh an toàn giao tiếp API |
| `name` | `String (255)` | Not Null | Tên biểu mẫu (VD: *"Rubric đánh giá ĐATN - Cán bộ hướng dẫn"*) |
| `type` | `EvaluationType` | `@Enumerated(STRING)`, Not Null | Loại phiếu: `ADVISOR`, `EXAMINER`, `COUNCIL` |
| `from_semester` | `Semester` | `@ManyToOne(LAZY)`, Nullable | "Từ kỳ" (`from_semester_id`); `null` = rubric Nháp. Khi áp dụng phải là kỳ chưa kết thúc. |
| `to_semester` | `Semester` | `@ManyToOne(LAZY)`, Nullable | "Đến kỳ" (`to_semester_id`), Trưởng ngành chọn; `null` = áp dụng cho đến khi đặt kỳ kết thúc |
| `created_by` | `Account` | `@ManyToOne`, Not Null | Trưởng ngành tạo biểu mẫu |
| `updated_by` | `Account` | `@ManyToOne`, Nullable | Trưởng ngành sửa gần nhất |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm sửa gần nhất |

---

### 3. Entity `EvaluationCriteriaGroup` (Nhóm tiêu chí)
* **Bảng Database:** `evaluation_criteria_group`
* **Mục đích:** Lưu các nhóm tiêu chí lớn của biểu mẫu (VD: *"Chuyên cần, ý thức và thái độ"*). Tổng trọng số của nhóm **tính ra từ các tiêu chí con**, không lưu.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh công khai |
| `template` | `EvaluationTemplate` | `@ManyToOne`, Not Null | Thuộc biểu mẫu nào |
| `display_order` | `Integer` | Not Null | Thứ tự nhóm trong biểu mẫu (1, 2, 3, 4...) |
| `name` | `String (255)` | Not Null | Tên nhóm tiêu chí |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm sửa gần nhất |

---

### 4. Entity `EvaluationCriteria` (Tiêu chí chấm chi tiết)
* **Bảng Database:** `evaluation_criteria`
* **Mục đích:** Lưu từng tiêu chí đánh giá trong nhóm: tên và trọng số. Không có mô tả theo mức.
* **Điểm tối đa hiển thị** = $\text{weight} \times 10 / 100$ (VD: 15% → 1.5 điểm), **không lưu** vào DB.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh công khai |
| `criteria_group` | `EvaluationCriteriaGroup` | `@ManyToOne`, Not Null | Thuộc nhóm tiêu chí nào (cột `criteria_group_id`; field Java `criteriaGroup`, không đặt `group` vì là từ khóa SQL / JPQL) |
| `display_order` | `Integer` | Not Null | Thứ tự tiêu chí trong nhóm (VD: 2.1 → `1`, 2.2 → `2`) |
| `name` | `String (500)` | Not Null | Tên tiêu chí (VD: *"Thực hiện các nội dung theo đúng đề cương"*) |
| `weight` | `BigDecimal` (`DECIMAL(5,2)`) | Not Null, `> 0` | Trọng số phần trăm (VD: `15.00` tương ứng 15%) |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm sửa gần nhất |

---

### 5. Entity `EvaluationSheet` (Phiếu chấm điểm của Giảng viên)
* **Bảng Database:** `evaluation_sheet`
* **Mục đích:** Lưu phiếu chấm thực tế của một Giảng viên cụ thể chấm cho một Đề tài sinh viên.
* **Ràng buộc duy nhất:** `@UniqueConstraint(columnNames = {"thesis_topic_id", "evaluator_id", "type"})` $\rightarrow$ Một giảng viên chỉ chấm duy nhất 1 phiếu cho 1 sinh viên trong cùng 1 loại phiếu.
* `type` luôn **bằng** `template.type`. Vẫn giữ cột `type` vì nó nằm trong ràng buộc duy nhất.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh phiếu chấm |
| `thesis_topic` | `ThesisTopic` | `@ManyToOne`, Not Null | Đề tài / Sinh viên được đánh giá |
| `evaluator` | `Teacher` | `@ManyToOne`, Not Null | Cán bộ chấm điểm (GVHD, GVPB, Thành viên Hội đồng) |
| `template` | `EvaluationTemplate` | `@ManyToOne`, Not Null | Biểu mẫu Rubric được áp dụng, lấy từ khóa ngoại cùng loại của học kỳ khi tạo phiếu |
| `type` | `EvaluationType` | `@Enumerated(STRING)`, Not Null | Loại phiếu: `ADVISOR`, `EXAMINER`, `COUNCIL` |
| `general_comment` | `String (TEXT)` | Nullable | Nhận xét tổng quát của cán bộ chấm điểm |
| `total_score` | `BigDecimal` (`DECIMAL(8,5)`) | Nullable | Tổng điểm phiếu = $\sum (\text{score} \times \text{weight} / 100)$, **không làm tròn**. Server tính khi nộp, `null` khi đang nháp. |
| `status` | `EvaluationSheetStatus`| `@Enumerated(STRING)`, Not Null | `DRAFT` (lưu tạm) hoặc `SUBMITTED` (chính thức; phiếu `ADVISOR` được nộp lại đến khi khóa chấm) |
| `submitted_at` | `LocalDateTime` | Nullable | Thời điểm cán bộ nộp phiếu chấm chính thức |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo phiếu |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm sửa gần nhất |

> [!IMPORTANT]
> * **`DRAFT`:** Giảng viên đang nhập điểm dở dang, có thể chỉnh sửa tự do. Điểm chưa được tính vào điểm tổng kết.
> * **`SUBMITTED`:** Giảng viên đã xác nhận nộp chính thức. Hệ thống cập nhật `ThesisScore`. Phiếu `ADVISOR` được nộp lại (tính lại điểm, cập nhật `submitted_at`) đến khi qua `endDate` mốc `TO_CHUC_HOI_DONG_BAO_VE`; các loại phiếu khác khóa vĩnh viễn.

---

### 6. Entity `EvaluationDetail` (Chi tiết điểm từng tiêu chí)
* **Bảng Database:** `evaluation_detail`
* **Mục đích:** Lưu điểm cụ thể giảng viên chấm cho từng tiêu chí trên phiếu.
* **Ràng buộc duy nhất:** `@UniqueConstraint(columnNames = {"sheet_id", "criteria_id"})` $\rightarrow$ Chống trùng lặp tiêu chí trên cùng một phiếu chấm.
* Không cần `public_id`: API xác định dòng điểm bằng `public_id` của phiếu và của tiêu chí.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `evaluation_sheet` | `EvaluationSheet` | `@ManyToOne`, Not Null | Thuộc về phiếu chấm nào |
| `criteria` | `EvaluationCriteria` | `@ManyToOne`, Not Null | Tiêu chí được chấm điểm |
| `score` | `BigDecimal` (`DECIMAL(3,1)`) | Not Null | Điểm đánh giá trên **thang 10**: $0 \le \text{score} \le 10$, tối đa 1 chữ số thập phân |

---

### 7. Entity `ThesisScore` (Điểm tổng kết của đề tài)
* **Bảng Database:** `thesis_score`
* **Mục đích:** Lưu 3 điểm thành phần và điểm tổng kết của đề tài, để xem danh sách và xuất báo cáo không phải cộng lại toàn bộ phiếu. Được cập nhật mỗi khi có phiếu chấm của đề tài được nộp.
* **Quan hệ:** 1-1 với `thesis_topic` (unique `thesis_topic_id`).

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh công khai |
| `thesis_topic` | `ThesisTopic` | `@OneToOne`, Unique, Not Null | Đề tài được tổng hợp điểm |
| `advisor_score` | `BigDecimal` (`DECIMAL(3,1)`) | Nullable | Điểm Hướng dẫn (đã làm tròn 1 chữ số) |
| `examiner_score` | `BigDecimal` (`DECIMAL(3,1)`) | Nullable | Điểm Phản biện (đã làm tròn), chỉ có khi đủ 2 phiếu |
| `examiner_passed` | `Boolean` | Nullable | `true` nếu Điểm Phản biện ≥ 5.0; `null` khi chưa đủ phiếu |
| `council_score` | `BigDecimal` (`DECIMAL(3,1)`) | Nullable | Điểm Hội đồng (đã làm tròn), chỉ có khi đủ 5/5 phiếu |
| `final_score` | `BigDecimal` (`DECIMAL(3,1)`) | Nullable | Điểm Tổng kết ĐATN theo QĐ1305 (phần bảo vệ tính khi đủ 1 HD + 2 PB + 5/5 HĐ); `null` = "chưa có điểm" |
| `created_at` | `LocalDateTime` | Not Null | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | Nullable | Thời điểm cập nhật gần nhất |

---

### 8. Bổ sung vào Entity `Semester` (Học kỳ)
* **Bảng Database:** `semester` (thuộc feature `semester`).
* Thêm 3 khóa ngoại tới rubric áp dụng cho kỳ. Khóa ngoại do hệ thống đồng bộ theo khoảng kỳ của rubric, Trưởng ngành không gán tay: xem mục II.6.4.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `advisor_template` | `EvaluationTemplate` | `@ManyToOne`, Nullable | Rubric phiếu Hướng dẫn của kỳ (`advisor_template_id`) |
| `examiner_template` | `EvaluationTemplate` | `@ManyToOne`, Nullable | Rubric phiếu Phản biện của kỳ (`examiner_template_id`) |
| `council_template` | `EvaluationTemplate` | `@ManyToOne`, Nullable | Rubric phiếu Hội đồng của kỳ (`council_template_id`) |

> [!NOTE]
> Service phải kiểm tra rubric gán vào cột nào thì có `type` đúng loại cột đó (VD: `advisor_template_id` chỉ trỏ rubric `ADVISOR`).

---

## IV. MẪU PHIẾU THAM CHIẾU

* Mẫu phiếu chấm **Hướng dẫn** (Rubric đánh giá ĐATN dành cho cán bộ hướng dẫn): xem [`TeamplatePhieuCham.md`](TeamplatePhieuCham.md). Gồm 4 nhóm 20% / 30% / 40% / 10%, 9 tiêu chí, cột Trọng số · Điểm tối đa · Điểm đánh giá và ô Nhận xét.
* **Cả 3 loại phiếu đều không có xếp mức** (Yếu / Trung bình / Khá / Giỏi / Xuất sắc). Bảng tiêu chí luôn có 4 cột: Tiêu chí đánh giá · Trọng số · Điểm tối đa · Điểm đánh giá.
* Mẫu phiếu **Phản biện** và **Hội đồng** có tên và nội dung tiêu chí riêng nhưng **cùng cấu trúc** (nhóm tiêu chí, tiêu chí, trọng số, điểm tối đa hiển thị, điểm đánh giá).

---

## V. PHỤ THUỘC CHƯA CÓ TRONG CODE

* Module **Hội đồng** (thành lập hội đồng, phân công thành viên, gán sinh viên) chưa được xây dựng.
* Chức năng **phân công Giảng viên phản biện** chưa được xây dựng.
* *(Phiếu `ADVISOR` khóa chấm theo mốc có sẵn `TO_CHUC_HOI_DONG_BAO_VE` của ngành, không cần thêm loại mốc mới. Mốc `EXAMINER_GRADING` chưa có trong code)*
* $\rightarrow$ Phiếu `ADVISOR` có thể làm trước. Phiếu `EXAMINER` và `COUNCIL` chỉ chấm được sau khi có các module trên, vì cần biết giảng viên nào được phân công chấm.

---

## VI. ĐẶC TẢ GIAO DIỆN (FRONTEND)

### 1. Nguyên tắc chung
* **Công nghệ:** hệ thống component tự dựng theo phong cách shadcn/ui, dùng Tailwind CSS v4 + Class Variance Authority (CVA) + Lucide React. **Không** dùng Ant Design, MUI, Chakra UI hay Radix UI → Dialog, Panel, Tooltip tự xử lý focus trap, phím `Esc` và thuộc tính `aria-*`.
* **Thiết bị:** tối ưu cho **máy tính / laptop** (màn hình rộng, bàn phím). Không cần tối ưu cảm ứng.
* **Rule nằm ở BE:** FE không tự suy luận quyền hay trạng thái mà hiển thị theo cờ BE trả về:
  * `GET /templates/{id}` → `displayStatus` (`DRAFT` / `SCHEDULED` / `ACTIVE` / `EXPIRED`), `canEdit`, `canApply`, `applyBlockedReason`, `canChangeFromSemester`, `canChangeToSemester`, `canCancelApply`, `canDelete`.
  * `GET /sheets/{id}` → `canEdit`, `readonlyReason`.
* **Hiển thị số:** dấu phẩy thập phân kiểu Việt Nam (`8,5`). Giá trị `null` hiển thị **"Chưa có điểm"**, không để trống, không hiện `0`.
* **Component dùng chung (CVA variants):** `Badge` (`draft` / `scheduled` / `active` / `expired` / `submitted` / `disqualified`), `ScoreInput`, `WeightBar`, `ConfirmDialog`, `ReadonlyBanner`, `Breadcrumb`, `StickyActionBar`.
* **Mỗi màn một việc (danh sách → chi tiết):** màn danh sách chỉ để xem tổng quan và chọn; màn chi tiết chỉ để sửa / chấm **một** đối tượng, chiếm toàn bộ chiều rộng. Mỗi màn có URL riêng (mở tab mới, gửi link, F5 không mất chỗ). Màn chi tiết có `Breadcrumb` và nút ← quay lại danh sách; rời màn khi còn thay đổi chưa lưu thì hỏi xác nhận.

| Vai trò | Màn danh sách | Màn chi tiết |
| :--- | :--- | :--- |
| Trưởng ngành | `/rubric/templates?type={ADVISOR\|EXAMINER\|COUNCIL}` – Thư viện rubric theo dòng thời gian | `/rubric/templates/{publicId}` – Cấu hình 1 rubric |
| Trưởng ngành | (khối "Rubric áp dụng" trong màn chi tiết học kỳ) | – |
| Giảng viên | `/grading?semester={id}&type={ADVISOR\|EXAMINER\|COUNCIL}` – Danh sách sinh viên cần chấm | `/grading/sheets/{publicId}` – Phiếu chấm của 1 sinh viên |

### 2. Trạng thái hiển thị của rubric (suy ra từ khoảng kỳ, không lưu DB)

| `displayStatus` | Điều kiện | Badge | Thao tác |
| :--- | :--- | :--- | :--- |
| `DRAFT` | `from_semester = null` | **Nháp** (xám) | Sửa, xóa, **Áp dụng** |
| `SCHEDULED` | "Từ kỳ" chưa bắt đầu | **Sắp áp dụng từ {tên Từ kỳ}** (xanh dương) | Sửa nội dung, **Sửa kỳ áp dụng**, **Hủy áp dụng** |
| `ACTIVE` | hôm nay nằm trong khoảng kỳ | **Đang áp dụng** (xanh lá) | **Sửa kỳ áp dụng** (chỉ "Đến kỳ" nếu đã có phiếu). Chưa có phiếu: thêm sửa nội dung, Hủy áp dụng. Đã có phiếu: nội dung chỉ xem, nút **Nhân bản để tạo rubric mới** |
| `EXPIRED` | "Đến kỳ" đã kết thúc | **Hết áp dụng** (xám nhạt) | Chỉ xem; nút Nhân bản |

### 3. Cấu hình rubric (Trưởng ngành) – 2 màn + khối trong màn học kỳ

#### 3a. Màn Thư viện rubric
* **API:** `GET /templates?type={type}` trả danh sách rút gọn (không kèm tiêu chí), sắp theo `start_date` của "Từ kỳ" giảm dần, Nháp ở đầu: `publicId`, `name`, `evaluationType`, `displayStatus`, `fromSemester`, `toSemester` (mỗi field gồm `publicId`, `name`; `null` nếu chưa có), `totalWeight`, `criteriaCount`, `isValid`, `updatedBy`, `updatedAt`, `semesterCount` (số học kỳ đang trỏ tới), `sheetCount` (số phiếu đang dùng).
* **Đầu trang:** tiêu đề "Cấu hình phiếu chấm", **tab loại phiếu** (Hướng dẫn / Phản biện / Hội đồng), nút **Tạo rubric** (loại theo tab đang chọn).
* **Thẻ "Đang áp dụng"** ở đầu tab: tên rubric, "Áp dụng: {Từ kỳ} → {Đến kỳ hoặc 'chưa xác định'}", số học kỳ đang dùng. Chưa có rubric nào áp dụng thì cảnh báo amber "Chưa có rubric áp dụng cho loại phiếu này".
* **Bảng rubric dạng dòng thời gian.** Cột: Tên · Trạng thái (badge) · Từ kỳ · Đến kỳ (trống = "Chưa xác định", Nháp = "–") · Tổng trọng số (đỏ nếu ≠ 100%) · Số tiêu chí · Số học kỳ · Sửa gần nhất · Thao tác.
  * Nháp chưa hợp lệ (`isValid=false`) hiện icon cảnh báo cạnh tên, tooltip "Chưa đủ điều kiện áp dụng".
  * Thao tác: **Mở** (bấm cả dòng cũng được) · menu `⋯` gồm Nhân bản, Xóa (chỉ Nháp).
  * **Không** áp dụng từ danh sách: áp dụng cần kiểm tra lỗi và chỉ ra chỗ sai, làm ở màn chi tiết.
* Tạo hoặc nhân bản xong thì **chuyển thẳng sang màn chi tiết** của rubric mới.

#### 3b. Màn Chi tiết rubric
* **API:** `GET /templates/{publicId}` trả cả cây (nhóm, tiêu chí), `fromSemester`, `toSemester` và các cờ ở mục 1.
* **Đầu trang (gọn, 2 dòng):**
  * Dòng 1: `Breadcrumb` "Cấu hình phiếu chấm › Phiếu hướng dẫn › {tên rubric}", nút ← quay lại.
  * Dòng 2: tên rubric (sửa được khi `canEdit`) + badge trạng thái + "Áp dụng: {Từ kỳ} → {Đến kỳ hoặc 'chưa xác định'}" + chấm "Chưa lưu" nếu có thay đổi · `WeightBar` thu nhỏ (VD `90% / 100%`) · "Sửa gần nhất: {updated_by} lúc {updated_at}" · menu `⋯` (Nhân bản, Xóa, Sửa kỳ áp dụng, Hủy áp dụng – theo cờ BE).
  * `ReadonlyBanner` (nếu chỉ đọc) nằm ngay dưới, VD "Rubric đã có phiếu chấm nên không sửa được nội dung. Muốn thay đổi thang điểm, hãy tạo rubric mới", kèm nút **Nhân bản để tạo rubric mới**.
* **Nội dung chính:** bảng tiêu chí đánh giá chiếm toàn bộ chiều rộng (mô tả bên dưới). Không có tab.
* **Thanh thao tác dính đáy** (`StickyActionBar`): tóm tắt lỗi ("2 lỗi cần sửa", bấm thì nhảy tới lỗi đầu tiên) · nút **Lưu thay đổi** · nút **Áp dụng** (chỉ khi Nháp). Rubric chỉ đọc thì không hiện thanh này.
* **Bảng tiêu chí đánh giá** giống phiếu giấy của trường, 4 cột: Tiêu chí đánh giá · Trọng số · Điểm tối đa · Điểm đánh giá.
    * Dòng nhóm (tiêu chí lớn): tên nhóm, tổng trọng số và tổng điểm tối đa của nhóm (tính ra). Dòng cuối "TỔNG": 100% · 10,0.
    * Dòng tiêu chí (tiêu chí nhỏ, đánh số 1.1, 1.2... tự động): tên, trọng số, điểm tối đa.
    * Ở rubric sửa được (Nháp, hoặc đã áp dụng nhưng chưa có phiếu), mọi ô **sửa trực tiếp trong bảng**. Trọng số và điểm tối đa đồng bộ hai chiều (sửa 5% thì điểm tối đa thành 0,5 và ngược lại). Cột "Điểm đánh giá" được thay bằng cột thao tác (kéo thả `display_order`, xóa).
    * Nhóm chưa có tiêu chí hiện lỗi ngay tại chỗ: "Nhóm cần ít nhất 1 tiêu chí".
* **Lưu:** sửa trên màn hình rồi bấm **Lưu thay đổi** một lần.
  * FE giữ cả cây biểu mẫu trong state, có cờ chưa lưu và cảnh báo khi rời trang (`beforeunload` + chặn chuyển route).
  * BE nhận cả cây qua `PUT /templates/{id}` và validate trong 1 transaction. Rubric đã áp dụng thì BE kiểm tra lại tổng 100%.
  * Dùng optimistic lock (`@Version`): khi 2 Trưởng ngành sửa cùng lúc, BE trả `409` → FE báo "Biểu mẫu vừa được người khác sửa. Tải lại để xem bản mới".
* **Áp dụng (rubric Nháp):**
  * Nếu chưa hợp lệ thì cuộn tới chỗ lỗi đầu tiên. Còn thay đổi chưa lưu thì hỏi "Lưu rồi áp dụng?".
  * Hộp thoại có 2 ô chọn học kỳ:
    * **Từ kỳ** (bắt buộc): chỉ liệt kê kỳ chưa kết thúc.
    * **Đến kỳ** (không bắt buộc, để trống = "Chưa xác định"): chỉ liệt kê kỳ từ "Từ kỳ" trở về sau.
    * Kỳ đã thuộc rubric khác cùng loại hiện mờ, tooltip tên rubric đó. BE vẫn kiểm tra R1–R3 và trả lỗi trùng kỳ nêu tên rubric bị trùng.
  * Hộp xác nhận nêu rõ (BE cung cấp số liệu qua API xem trước): "{N} học kỳ sẽ dùng rubric này: {danh sách kỳ}".
* **Sửa kỳ áp dụng (rubric Sắp áp dụng / Đang áp dụng):** hộp thoại giống Áp dụng; ô "Từ kỳ" bị khóa khi rubric đã có phiếu (`canChangeFromSemester = false`). Hộp xác nhận nêu các học kỳ sẽ **chuyển sang** rubric này và các học kỳ sẽ **không còn rubric**. Bỏ kỳ đã có phiếu ra khỏi khoảng thì BE trả lỗi nêu tên kỳ.
* **Hủy áp dụng (chưa có phiếu):** hộp xác nhận nêu các học kỳ sẽ **không còn rubric** sau khi hủy.

#### 3c. Khối "Rubric áp dụng" trong màn chi tiết học kỳ (chỉ xem)
* 3 dòng (Hướng dẫn / Phản biện / Hội đồng): tên rubric đang gán + khoảng kỳ áp dụng (VD "HK1 2026–2027 → chưa xác định") + link mở rubric.
* Khóa ngoại `null` thì cảnh báo amber "Chưa có rubric áp dụng cho kỳ này. Giảng viên chưa chấm được loại phiếu này", kèm link sang Thư viện rubric của loại tương ứng.
* **Không có** nút "Đổi rubric". Muốn đổi thì vào Thư viện rubric, dùng Áp dụng / Sửa kỳ áp dụng / Hủy áp dụng.

### 4. Chấm điểm (Giảng viên) – 2 màn

#### 4a. Màn Danh sách sinh viên cần chấm
* **API:** `GET /grading/assignments?semesterId={id}&type={type}` trả mỗi dòng: thông tin sinh viên + đề tài, `thesisStatus`, `sheetPublicId` (null nếu chưa mở phiếu), `sheetStatus` (`NOT_STARTED` / `DRAFT` / `SUBMITTED`, `NOT_STARTED` chỉ là giá trị hiển thị, không lưu DB), `gradedCount`, `totalCriteria`, `totalScore` (chỉ khi đã nộp), `canGrade`, `readonlyReason`. Giảng viên chỉ thấy sinh viên được phân công cho mình.
* **Đầu trang:** tiêu đề "Chấm điểm đồ án", ô chọn học kỳ, **tab loại phiếu** chỉ hiện những loại giảng viên có phân công (Hướng dẫn / Phản biện / Hội đồng), mỗi tab kèm số lượng.
* **Dải tóm tắt:** hạn chấm của loại phiếu đang xem ("Hạn chấm: 20/12/2026 · còn 5 ngày", ngoài hạn thì đỏ) và 3 chip đếm **Chưa chấm x · Đang nháp y · Đã nộp z**. Bấm chip thì lọc bảng.
* **Bảng sinh viên** kèm ô tìm theo tên / mã SV. Cột: STT · Họ tên · Mã SV · Lớp · Tên đề tài (cắt 1 dòng, tooltip đầy đủ) · Trạng thái phiếu (badge) · Tiến độ "x/9 tiêu chí" (thanh nhỏ) · Điểm (chỉ khi đã nộp) · Thao tác.
  * Nút thao tác đổi theo trạng thái: **Chấm điểm** (chưa chấm) · **Tiếp tục chấm** (nháp) · **Xem phiếu** (đã nộp hoặc chỉ đọc).
  * Sắp xếp mặc định: việc cần làm lên trước (Nháp → Chưa chấm → Đã nộp).
  * Đề tài bị loại / đã hủy hiện badge xám, nút "Xem phiếu".
* Bấm **Chấm điểm** lần đầu thì FE gọi `POST` lấy hoặc tạo phiếu rồi chuyển sang màn 4b. Không có nút "Tạo phiếu" riêng.

#### 4b. Màn Phiếu chấm của một sinh viên
* **Đầu phiếu (gọn):**
  * Dòng 1: `Breadcrumb` "Chấm điểm › Phiếu hướng dẫn › {Họ tên}", nút ← quay lại danh sách, nút **‹ Sinh viên trước** / **Sinh viên tiếp ›** (theo thứ tự trong danh sách đang lọc) để chấm liên tục không phải quay ra.
  * Dòng 2: họ tên, mã SV, lớp · tên đề tài · badge trạng thái · tiến độ "Đã chấm x/9 tiêu chí". Thông tin phụ (ngành, cán bộ chấm và đơn vị công tác lấy từ tài khoản, hạn chấm) để trong nút "Chi tiết" mở ra khi cần.
* **Tiêu đề phiếu** theo loại, VD phiếu hướng dẫn: "Rubric đánh giá đồ án tốt nghiệp dành cho cán bộ hướng dẫn".
* **Bảng tiêu chí đánh giá** giống phiếu giấy (cùng component với màn cấu hình, ở chế độ chấm), 4 cột: Tiêu chí đánh giá · Trọng số · Điểm tối đa · **Điểm đánh giá (thang 10)**.
  * Phím `Tab` / `Enter` nhảy sang ô điểm tiếp theo.
  * Ô điểm kiểm tra ngay khi gõ: 0–10, tối đa 1 chữ số thập phân. BE vẫn validate lại.
  * Dưới ô điểm hiện phần đóng góp (VD "→ 0,43 / 0,5"); dòng nhóm hiện tổng đóng góp tạm tính của nhóm.
* **Nhận xét** (`general_comment`) ở cuối bảng, placeholder "Nêu rõ ưu, nhược điểm và những nội dung cần chỉnh sửa trong đồ án, câu hỏi (nếu có)."
* **Thanh thao tác dính đáy** (`StickyActionBar`): "Tổng phiếu (tạm tính)" chỉ để tham khảo (con số chính thức lấy từ response của server sau khi nộp) · "Đã lưu lúc …" · nút **Lưu nháp** · nút **Nộp phiếu**.
* **Lưu nháp:** **chỉ lưu khi bấm nút** "Lưu nháp" (hỗ trợ `Ctrl+S`). Rời màn (quay lại, sang sinh viên khác) mà chưa lưu thì hỏi "Lưu nháp / Bỏ thay đổi / Ở lại".
* **Nộp phiếu:**
  * Còn thiếu tiêu chí thì cuộn tới tiêu chí chưa chấm, không mở hộp xác nhận.
  * Hộp xác nhận: với phiếu `ADVISOR`: "Điểm sửa được bằng Nộp lại đến {deadline.endDate}" (các phiếu khác: "Sau khi nộp, phiếu bị khóa vĩnh viễn"), hiện tổng phiếu và điểm sau làm tròn, có checkbox "Tôi đã kiểm tra lại toàn bộ điểm".
  * Nộp xong: phiếu `ADVISOR` ẩn nút Lưu nháp, chỉ còn **Nộp lại** khi `canEdit = true` (các phiếu khác chuyển chỉ đọc); toast kèm nút **Chấm sinh viên tiếp theo** (sinh viên kế tiếp chưa nộp); không còn ai thì quay về danh sách.
* **Chỉ đọc** khi: đã khóa chấm (`GRADING_LOCKED`; phiếu `EXAMINER` / `COUNCIL` thì cả khi đã nộp), học kỳ chưa có rubric, đề tài chưa đủ điều kiện, đề tài `DISQUALIFIED` / `CANCELLED`. Hiện `ReadonlyBanner` với lý do từ `readonlyReason`.

### 5. Màn Tổng hợp Hội đồng (Chủ tịch, Thư ký)
* Thành viên Hội đồng và GVPB **chỉ thấy phiếu của mình**. Chủ tịch và Thư ký có thêm màn tổng hợp.
* Danh sách sinh viên của buổi bảo vệ, mỗi dòng gồm:
  * Tiến độ nộp: "3/5 thành viên đã nộp".
  * Điểm từng thành viên (**chỉ phiếu đã nộp**; phiếu nháp hiện "Đang chấm").
  * Điểm Hội đồng chỉ tính khi đã có **đủ 5/5 phiếu nộp** (chưa đủ 5 phiếu thì hiện *"Chưa có điểm"*); khi đủ 5/5 phiếu và đáp ứng điều kiện bảo vệ, Chủ tịch/Thư ký bấm **Hoàn tất bảo vệ** để chuyển đề tài sang `STAGE_6_DEFENSE_COMPLETED` & `COMPLETED`.
* Phụ thuộc module Hội đồng (mục V), làm sau phiếu `ADVISOR`.

### 6. Màn Điểm của Sinh viên
* Sinh viên **chỉ thấy điểm cuối của từng đầu điểm** (đọc từ `ThesisScore`), **không** thấy từng phiếu, điểm từng tiêu chí hay nhận xét của từng giảng viên. BE phải chặn quyền: sinh viên không gọi được API `EvaluationSheet`.
* Điểm hiện **ngay khi có**, không cần Trưởng ngành công bố.

```
Điểm hướng dẫn:  8,5
Điểm phản biện:  8,8   (trung bình 2 GV phản biện)
Điểm hội đồng:   Chưa có điểm
Điểm tổng kết:   Chưa có điểm
```

* **API:** `GET /thesis-score/my-score?semesterId=` (role `STUDENT`; bỏ trống `semesterId` = học kỳ đang diễn ra). Trả `StudentScoreResponse`: thông tin kỳ + đề tài, `advisorScore`, `examinerScore`, `examinerPassed`, `councilScore`, `finalScore`.
* Điểm tổng kết là trung bình cộng điểm cá nhân của GVHD, 2 cán bộ phản biện và các thành viên hội đồng (QĐ1305); chưa có kết quả bảo vệ thì hiện *"Chưa có điểm"*.

* **Đề tài bị loại** (`DISQUALIFIED` vì Điểm Phản biện < 5,0): hiện badge **"Không đạt phản biện"** và lý do (`disqualification_reason`). Điểm hướng dẫn và điểm phản biện vẫn hiển thị. Điểm hội đồng và điểm tổng kết hiện **"Không xét"** thay vì "Chưa có điểm", vì sinh viên không được ra bảo vệ.
