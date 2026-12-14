## II. THIẾT KẾ CÁC ENTITY & ENUM (FEATURE `defense`)

```mermaid
erDiagram
    SEMESTER ||--o{ DEFENSE_COUNCIL : "1 kỳ có nhiều Hội đồng"
    MAJOR ||--o{ DEFENSE_COUNCIL : "thuộc 1 ngành"
    DEFENSE_COUNCIL ||--o{ DEFENSE_COUNCIL_MEMBER : "công bố đủ 5 thành viên"
    TEACHER ||--o{ DEFENSE_COUNCIL_MEMBER : "tham gia HĐ"

    DEFENSE_COUNCIL ||--o{ DEFENSE_ASSIGNMENT : "gán danh sách SV"
    THESIS_TOPIC ||--o| DEFENSE_ASSIGNMENT : "1 đề tài - 1 HĐ & 1 ca"

    DEFENSE_ASSIGNMENT ||--o{ EXAMINER_ASSIGNMENT : "đúng 2 suất phản biện"
    DEFENSE_COUNCIL_MEMBER ||--o{ EXAMINER_ASSIGNMENT : "GVPB thuộc HĐ (BR-06)"

    DEFENSE_ASSIGNMENT ||--o| DEFENSE_MINUTES : "biên bản bảo vệ"

    THESIS_TOPIC ||--o{ EVALUATION_SHEET : "phiếu EXAMINER / COUNCIL"
    THESIS_TOPIC ||--o| THESIS_SCORE : "tính tổng khi đủ 5/5 HĐ"
```

### 1. Các Enum sử dụng
*(Toàn bộ Enum lưu DB dưới dạng `@Enumerated(EnumType.STRING)` + `@JdbcTypeCode(SqlTypes.VARCHAR)`).*

| Enum | Giá trị | Diễn giải |
| :--- | :--- | :--- |
| **`CouncilStatus`** | `DRAFT` | Mới tạo nháp, TBM đang thêm thành viên & gán sinh viên |
| | `PUBLISHED` | Đã công bố chính thức (**đủ 5 thành viên**), mở quyền cho Chủ tịch/Thư ký phân công GVPB & tạo ca bảo vệ chi tiết cho sinh viên |
| | `COMPLETED` | Toàn bộ đề tài trong Hội đồng đã hoàn tất bảo vệ hoặc dừng ở phản biện |
| | `CANCELLED` | Hủy Hội đồng (chỉ khi chưa phát sinh phân công/chấm điểm) |
| **`CouncilMemberRole`** | `CHAIRPERSON` | Chủ tịch Hội đồng (tối đa 1 người/Hội đồng) |
| | `SECRETARY` | Thư ký Hội đồng (tối đa 1 người/Hội đồng) |
| | `COUNCIL_MEMBER` | Ủy viên Hội đồng (tối đa 3 người/Hội đồng) |
| **`DefenseStatus`** | `ASSIGNED_TO_COUNCIL` | Đã gán vào Hội đồng (Bước 11), đang chờ phân công & chấm phản biện |
| | `FAILED_REVIEW` | Trượt phản biện (`examinerScore < 5.0`), không được xếp ca bảo vệ |
| | `READY_FOR_DEFENSE` | Đạt phản biện (`examinerScore >= 5.0`), `STAGE_5_REVIEW_PASSED`, chờ xếp ca |
| | `SCHEDULED` | Đã được Chủ tịch/Thư ký xếp ca bảo vệ cụ thể (Bước 13) |
| | `COMPLETED` | Chủ tịch/Thư ký đã bấm **"Hoàn tất bảo vệ"** (Bước 14) |
| **`DefenseMinutesStatus`** | `DRAFT` | Biên bản đang lưu nháp trong/sau buổi bảo vệ |
| | `FINALIZED` | Thư ký đã chốt biên bản chính thức |

---

### 2. Entity `DefenseCouncil` (Bảng `defense_council`)
* **Mục đích:** Quản lý Hội đồng bảo vệ, lịch bảo vệ tổng thể và khoảng thời gian phản biện dự kiến của Hội đồng.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh API |
| `semester` | `Semester` | `@ManyToOne`, Not Null | Học kỳ tổ chức |
| `major` | `Major` | `@ManyToOne`, Not Null | Ngành của Hội đồng (khớp ngành sinh viên) |
| `code` | `String (50)` | Not Null | Mã hội đồng (VD: `HD-KTPM-01`). `UK(semester_id, code)` |
| `name` | `String (255)` | Not Null | Tên hội đồng |
| `location` | `String (255)` | Nullable | Địa điểm bảo vệ chung của Hội đồng do TBM ấn định (Chủ tịch / Thư ký không được đổi) |
| `defense_start_time` | `LocalDateTime` | Nullable | Ngày giờ bắt đầu bảo vệ tổng thể của Hội đồng do TBM ấn định |
| `defense_end_time` | `LocalDateTime` | Nullable | Ngày giờ kết thúc bảo vệ tổng thể của Hội đồng do TBM ấn định |
| `review_start_time` | `LocalDateTime` | Nullable | Ngày giờ bắt đầu phản biện của Hội đồng |
| `review_end_time` | `LocalDateTime` | Nullable | Ngày giờ kết thúc phản biện dự kiến của Hội đồng |
| `status` | `CouncilStatus` | VARCHAR, Not Null | Mặc định `DRAFT` |
| `description` | `String (TEXT)` | Nullable | Ghi chú của TBM / Hội đồng |
| `created_by` | `Account` | `@ManyToOne`, Not Null | Trưởng ngành tạo Hội đồng |
| `published_at` | `LocalDateTime` | Nullable | Thời điểm công bố Hội đồng |
| `created_at` / `updated_at` | `LocalDateTime` | Audit | Thời điểm tạo / cập nhật |

---

### 3. Entity `DefenseCouncilMember` (Bảng `defense_council_member`)
* **Mục đích:** Lưu danh sách thành viên (tối đa 5 người) và vai trò của từng giảng viên trong Hội đồng.
* **Ràng buộc duy nhất:** `UK(council_id, teacher_id)` (1 giảng viên chỉ giữ 1 vai trò trong cùng 1 Hội đồng).

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh API |
| `council` | `DefenseCouncil` | `@ManyToOne`, Not Null | Thuộc Hội đồng nào |
| `teacher` | `Teacher` | `@ManyToOne`, Not Null | Giảng viên thành viên |
| `role` | `CouncilMemberRole` | VARCHAR, Not Null | `CHAIRPERSON` (1), `SECRETARY` (1), `COUNCIL_MEMBER` (3) |
| `assigned_at` | `LocalDateTime` | Not Null | Thời điểm phân công |

---

### 4. Entity `DefenseAssignment` (Bảng `defense_assignment`)
* **Mục đích:** Gắn đề tài sinh viên vào Hội đồng (quan hệ 1-1 với `thesis_topic`) kiêm lưu ca bảo vệ chi tiết và dấu vết bấm "Hoàn tất bảo vệ".

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh API |
| `council` | `DefenseCouncil` | `@ManyToOne`, Not Null | Hội đồng mà đề tài được gán vào |
| `thesis_topic` | `ThesisTopic` | `@OneToOne`, Unique, Not Null | 1 đề tài chỉ thuộc tối đa 1 Hội đồng trong kỳ |
| `defense_status` | `DefenseStatus` | VARCHAR, Not Null | Mặc định `ASSIGNED_TO_COUNCIL` |
| `slot_order` | `Integer` | Nullable | Thứ tự ca bảo vệ trong Hội đồng (1, 2, 3...) |
| `defense_start_time` | `LocalDateTime` | Nullable | Giờ bắt đầu bảo vệ riêng của sinh viên |
| `defense_end_time` | `LocalDateTime` | Nullable | Giờ kết thúc dự kiến của ca bảo vệ |
| `room` | `String (255)` | Nullable | Phòng bảo vệ ca này (kế thừa từ `council.location` hoặc ghi đè) |
| `assigned_by` | `Account` | `@ManyToOne`, Not Null | TBM gán đề tài vào Hội đồng |
| `assigned_at` | `LocalDateTime` | Not Null | Thời điểm gán |
| `scheduled_by` | `Teacher` | `@ManyToOne`, Nullable | Chủ tịch / Thư ký tạo ca bảo vệ chi tiết cho sinh viên (trong khung lịch do TBM ấn định) |
| `scheduled_at` | `LocalDateTime` | Nullable | Thời điểm Chủ tịch / Thư ký tạo ca bảo vệ chi tiết |
| `completed_by` | `Teacher` | `@ManyToOne`, Nullable | Chủ tịch / Thư ký bấm nút **"Hoàn tất bảo vệ"** |
| `completed_at` | `LocalDateTime` | Nullable | Thời điểm bấm hoàn tất bảo vệ |

---

### 5. Entity `ExaminerAssignment` (Bảng `examiner_assignment`)
* **Mục đích:** Phân công **2 Giảng viên phản biện độc lập** (thuộc đúng Hội đồng) cho từng đề tài và lưu lịch phản biện.
* **Ràng buộc duy nhất:**
  * `UK(defense_assignment_id, council_member_id)`: Chống phân công trùng 1 giảng viên cho cả 2 suất phản biện.
  * `UK(defense_assignment_id, examiner_order)`: Khóa cứng tối đa 2 suất phản biện (`1` và `2`).

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh API |
| `defense_assignment` | `DefenseAssignment` | `@ManyToOne`, Not Null | Thuộc phân công Hội đồng nào |
| `council_member` | `DefenseCouncilMember` | `@ManyToOne`, Not Null | Thành viên HĐ làm GVPB (bảo đảm BR-06) |
| `examiner_order` | `Integer` | Not Null (`1` hoặc `2`) | Suất Phản biện 1 / Phản biện 2 |
| `review_date` | `LocalDate` | Nullable | Ngày sinh viên tham gia phản biện |
| `review_start_time` | `LocalTime` | Nullable | Giờ bắt đầu ca phản biện của sinh viên |
| `review_end_time` | `LocalTime` | Nullable | Giờ kết thúc dự kiến ca phản biện |
| `review_location` | `String (255)` | Nullable | Phòng / địa điểm phản biện |
| `review_note` | `String (TEXT)` | Nullable | Ghi chú, dặn dò của GVPB cho sinh viên |
| `scheduled_at` | `LocalDateTime` | Nullable | Thời điểm GVPB tạo / cập nhật lịch phản biện |
| `assigned_by` | `Teacher` | `@ManyToOne`, Not Null | Chủ tịch hoặc Thư ký Hội đồng phân công |
| `assigned_at` | `LocalDateTime` | Not Null | Thời điểm phân công |

---

### 6. Entity `DefenseMinutes` (Bảng `defense_minutes`)
* **Mục đích:** Lưu biên bản buổi bảo vệ của sinh viên do Thư ký Hội đồng ghi nhận.

| Tên trường (Field) | Kiểu dữ liệu | Ràng buộc | Diễn giải |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK, Auto Increment | Khóa chính nội bộ |
| `public_id` | `UUID` | Unique, Not Null | Định danh API |
| `defense_assignment` | `DefenseAssignment` | `@OneToOne`, Unique, Not Null | 1-1 với ca bảo vệ của sinh viên |
| `secretary` | `Teacher` | `@ManyToOne`, Not Null | Thư ký Hội đồng thực hiện ghi biên bản |
| `presentation_summary` | `String (TEXT)` | Nullable | Tóm tắt nội dung thuyết trình của sinh viên |
| `qa_content` | `String (TEXT)` | Nullable | Nội dung câu hỏi của Hội đồng & trả lời của sinh viên |
| `council_conclusion` | `String (TEXT)` | Nullable | Kết luận, nhận xét chung của Hội đồng |
| `minutes_file` | `String (500)` | Nullable | URL file biên bản đính kèm/bản scan có chữ ký (nếu có) |
| `status` | `DefenseMinutesStatus` | VARCHAR, Not Null | `DRAFT` (nháp) $\rightarrow$ `FINALIZED` (đã chốt) |
| `finalized_at` | `LocalDateTime` | Nullable | Thời điểm Thư ký chốt biên bản |
| `created_at` / `updated_at` | `LocalDateTime` | Audit | Thời điểm tạo / cập nhật |