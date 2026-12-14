# ĐẶC TẢ KỸ THUẬT: CẤU HÌNH RUBRIC CHẤM ĐIỂM (TRƯỞNG NGÀNH)

> **Mục đích tài liệu:** Mô tả luồng nghiệp vụ và API cấu hình rubric chấm điểm (mẫu phiếu chấm) theo đúng code đã cài đặt:
> danh sách / chi tiết / tạo / nhân bản / sửa / xóa rubric, vòng đời áp dụng theo **khoảng học kỳ** (xem trước, áp dụng,
> sửa kỳ áp dụng, hủy áp dụng) và xem rubric của học kỳ. Tài liệu nghiệp vụ gốc: `doc/screen/CauHinhRubikDiem.md`,
> `doc/screen/TeamplatePhieuCham.md`.

---

## 0. CÁC QUYẾT ĐỊNH ĐÃ CHỐT

| # | Vấn đề | Quyết định |
|---|---|---|
| 1 | Role được gọi | Chỉ `HEAD_OF_MAJOR` (`@PreAuthorize("hasRole('HEAD_OF_MAJOR')")` ở Service). Không thêm permission mới, không cần sửa `DB_UPDATE/DATA_ROLE_PERMISSION.txt` |
| 2 | Phạm vi rubric | Dùng chung toàn trường (không theo ngành) |
| 3 | Rubric áp dụng theo gì | Theo **khoảng học kỳ** `fromSemester` ("Từ kỳ") – `toSemester` ("Đến kỳ"), không theo ngày. Thứ tự kỳ so theo `start_date` |
| 4 | "Từ kỳ" | Bắt buộc khi áp dụng; được chọn kỳ đang diễn ra, không được chọn kỳ đã kết thúc |
| 5 | "Đến kỳ" | Được để trống (= chưa xác định kỳ kết thúc) và được sửa sau |
| 6 | Khoảng kỳ trùng với rubric khác cùng loại | Báo lỗi `3125`, nêu tên rubric bị trùng. Hệ thống **không** tự cắt khoảng của rubric kia |
| 7 | Học kỳ không có rubric | Cho phép (kỳ nằm ngoài mọi khoảng) |
| 8 | Rubric Đang áp dụng chưa có phiếu chấm | Vẫn sửa được nội dung, "Từ kỳ", "Đến kỳ" và hủy áp dụng được |
| 9 | Rubric Hết áp dụng | Chỉ được xem (và nhân bản) |
| 10 | Đổi rubric tay ở màn học kỳ (API B2 cũ `PUT /semester/{id}/evaluation-template`) | **Đã bỏ**. Rubric của học kỳ chỉ do khoảng kỳ của rubric quyết định |
| 11 | Sửa `start_date` của học kỳ | Gán lại rubric theo `start_date` mới cho các loại phiếu chưa có phiếu chấm |
| 12 | Hai người cùng sửa một rubric | `@Version` (optimistic lock). FE gửi `version` khi lưu; lệch → `3109` (409) |
| 13 | Hai thao tác áp dụng / sửa kỳ cùng lúc cho cùng loại phiếu | Khóa bi quan `lockAllByType(type)` trước khi kiểm tra trùng kỳ |
| 14 | Vị trí phiếu chấm (`EvaluationSheet`, `EvaluationDetail`, `ThesisScore`) | Feature `grade_capstone`. `score_config` chỉ hỏi qua `EvaluationSheetService` (`existsByTemplate`, `existsBySemesterAndType`) |
| 15 | Trạng thái rubric | Không lưu cột trạng thái; tính từ `fromSemester` / `toSemester` so với ngày hiện tại |

---

## 1. BỐI CẢNH NGHIỆP VỤ

Mỗi loại phiếu chấm (`EvaluationType`: hướng dẫn, phản biện, hội đồng) có nhiều phiên bản rubric. Mỗi rubric đã áp dụng
phủ một khoảng học kỳ liên tiếp. Mỗi học kỳ trỏ tới tối đa 3 rubric (một rubric cho mỗi loại, qua 3 cột
`advisor_template_id`, `examiner_template_id`, `council_template_id`); hệ thống tự đồng bộ các cột này khi rubric đổi khoảng kỳ.

### 1.1. Trạng thái hiển thị (`TemplateStatusRules.resolveStatus`)

| Điều kiện (so với hôm nay) | Trạng thái | Tên hiển thị |
|---|---|---|
| `fromSemester = null` | `DRAFT` | Nháp |
| `fromSemester.startDate > hôm nay` | `SCHEDULED` | Sắp áp dụng |
| `toSemester != null` và `toSemester.endDate < hôm nay` | `EXPIRED` | Hết áp dụng |
| Còn lại | `ACTIVE` | Đang áp dụng |

"Đã áp dụng" (`isApplied`) = `SCHEDULED` hoặc `ACTIVE`.

### 1.2. Thao tác được phép (`TemplateStatusRules`)

| Thao tác | Cờ | Điều kiện |
|---|---|---|
| Sửa nội dung | `canEdit` | `DRAFT`, hoặc đã áp dụng và chưa có phiếu chấm |
| Áp dụng | `canApply` | `DRAFT` và cây tiêu chí hợp lệ (`applyBlockedReason = null`) |
| Sửa "Từ kỳ" | `canChangeFromSemester` | Đã áp dụng và chưa có phiếu chấm |
| Sửa "Đến kỳ" | `canChangeToSemester` | Đã áp dụng (kể cả đã có phiếu, nhưng không được bỏ kỳ có phiếu ra khỏi khoảng – R5) |
| Hủy áp dụng | `canCancelApply` | Đã áp dụng và chưa có phiếu chấm |
| Xóa | `canDelete` | `DRAFT` (và không có học kỳ / phiếu chấm trỏ tới) |
| Nhân bản | – | Mọi trạng thái; bản sao luôn là Nháp, cùng loại, không chép khoảng kỳ |

### 1.3. Điều kiện cây tiêu chí để áp dụng (`TemplateTreeValidator.applyBlockedReason`)
Trả lý do chặn theo thứ tự:
1. Rubric chưa có nhóm tiêu chí nào.
2. Có nhóm chưa có tiêu chí.
3. Tổng trọng số khác 100%.

Khi lưu (`validateTreeRequest`), từng nhóm / tiêu chí còn được kiểm tra tên rỗng, độ dài và trọng số (key `EVALUATION_*` mã 4000).

### 1.4. Quy tắc khoảng học kỳ (`SemesterRangeRules`, kiểm tra trong `planRangeChange`)

| Mã | Quy tắc | Lỗi |
|---|---|---|
| – | Rubric đã có phiếu chấm thì không đổi được "Từ kỳ" | `3106` |
| R1 | "Từ kỳ" mới chọn phải là kỳ chưa kết thúc (`endDate >= hôm nay`). Chỉ xét khi "Từ kỳ" thay đổi, nên rubric Đang áp dụng có "Từ kỳ" đã kết thúc vẫn sửa được "Đến kỳ" | `3123` |
| R2 | "Đến kỳ" (nếu có) không được bắt đầu trước "Từ kỳ" | `3124` |
| R3 | Khoảng kỳ không giao với khoảng của rubric khác cùng loại đã áp dụng, kể cả rubric Hết áp dụng (`findOverlapping`). Message nêu tên rubric bị trùng | `3125` |
| R4 | Được phép có học kỳ không thuộc khoảng của rubric nào (kỳ trống) | – |
| R5 | Rubric đã có phiếu: học kỳ đã có phiếu của loại này trong khoảng cũ không được rời khỏi khoảng mới. Message nêu tên học kỳ | `3126` |

Vì R3, mỗi loại có tối đa 1 rubric đã áp dụng có `toSemester = null`.

Sau khi kiểm tra, `planRangeChange` lấy các học kỳ từ `start_date` sớm hơn giữa "Từ kỳ" cũ và mới, rồi chia thành:
- `inRange`: học kỳ thuộc khoảng mới.
- `assigned`: học kỳ mới vào khoảng (thuộc khoảng mới, không thuộc khoảng cũ).
- `released`: học kỳ rời khỏi khoảng (thuộc khoảng cũ, không thuộc khoảng mới).

---

## 2. CẤU TRÚC ENTITY

| Entity | Feature | Ghi chú |
|---|---|---|
| `EvaluationTemplate` | `score_config` | `type`, `name`, `fromSemester` (`from_semester_id`), `toSemester` (`to_semester_id`), `createdBy`, `updatedBy`, `version` (`@Version`); index (`type`, `from_semester_id`) |
| `EvaluationCriteriaGroup` | `score_config` | Thuộc template; unique `(template_id, display_order)` |
| `EvaluationCriteria` | `score_config` | Thuộc group; `weight`; unique `(criteria_group_id, display_order)` |
| `Semester` | `semester` | 3 FK tới `EvaluationTemplate`, mỗi FK ứng với một `EvaluationType` |
| `EvaluationSheet`, `EvaluationDetail`, `ThesisScore` | `grade_capstone` | Phiếu chấm; `score_config` chỉ đọc qua `EvaluationSheetService` |

---

## 3. DANH SÁCH API

Tất cả API yêu cầu role `HEAD_OF_MAJOR` (sai role → 403 / 2001; chưa đăng nhập → 401 / 2000). Lỗi kiểm tra liệt kê đúng thứ tự trong code.

Học kỳ rút gọn (`TemplateSemesterResponse`) trong mọi response gồm `publicId`, `name`.

### A1. `GET /evaluation-template?type=` — Danh sách rubric theo loại
- `type` mặc định `ADVISOR`; `null` → `EVALUATION_TYPE_NULL`.
- Sắp xếp: Nháp ở đầu, sau đó theo `start_date` của "Từ kỳ" giảm dần.
- Mỗi dòng có `displayStatus`, `fromSemester`, `toSemester`, `isValid` (cây tiêu chí đủ điều kiện áp dụng), `semesterCount`, `sheetCount`.

### A2. `GET /evaluation-template/{publicId}` — Chi tiết rubric
- Không tìm thấy → `3101`.
- Trả cây nhóm / tiêu chí, `version`, `fromSemester`, `toSemester`, `semesterCount`, `sheetCount`, các cờ ở mục 1.2
  và `applyBlockedReason` (chỉ tính khi Nháp).

### A3. `POST /evaluation-template` — Tạo rubric Nháp
- Tên rỗng sau chuẩn hóa → `EVALUATION_TEMPLATE_NAME_EMPTY`. Rubric mới có `fromSemester = toSemester = null`. Message "Thêm mới thành công".

### A4. `POST /evaluation-template/{publicId}/clone` — Nhân bản
- Chép nhóm và tiêu chí (giữ thứ tự, trọng số). Bản sao là Nháp. Message "Nhân bản thành công".

### A5. `PUT /evaluation-template/{publicId}` — Lưu tên và cây tiêu chí
Thứ tự kiểm tra:
1. `validateTreeRequest` (lỗi 4000 theo field).
2. Tên rỗng → `EVALUATION_TEMPLATE_NAME_EMPTY`.
3. Không tìm thấy → `3101`.
4. Không sửa được (`canEdit` sai: Hết áp dụng, hoặc đã có phiếu chấm) → `3102`.
5. `version` lệch → `3109`.
6. Rubric **đã áp dụng** (Sắp áp dụng / Đang áp dụng) mà cây trong request không đủ 3 điều kiện ở mục 1.3 → `3103`.
   Rubric **Nháp** vẫn được lưu dở dang, chỉ kiểm tra khi bấm Áp dụng.
7. `publicId` nhóm / tiêu chí gửi lên không thuộc rubric này → `3113`.

Sau đó xóa tiêu chí bị bỏ, đổi `display_order` sang số âm tạm rồi flush (tránh vướng unique), rồi dựng lại cây theo thứ tự request.
Message "Cập nhật thành công".

### A6. `DELETE /evaluation-template/{publicId}` — Xóa cứng rubric Nháp
- Không phải Nháp → `3107`; có học kỳ hoặc phiếu chấm trỏ tới → `3108`.
- Xóa theo thứ tự tiêu chí → nhóm → rubric. Message "Xóa thành công".

### A7. Xem trước (không khóa, không ghi; khi lưu sẽ kiểm tra lại trong transaction có khóa)

**`GET /evaluation-template/{publicId}/apply-preview?fromSemesterId=&toSemesterId=`** — xem trước Áp dụng / Sửa kỳ áp dụng
1. Không tìm thấy → `3101`.
2. Không phải Nháp và không phải đã áp dụng (tức Hết áp dụng) → `3127`.
3. Nháp: cây chưa hợp lệ → `3103`.
4. Thiếu `fromSemesterId` → `EVALUATION_FROM_SEMESTER_NULL` (4000). Học kỳ không tồn tại → `SEMESTER_NOT_FOUND`.
5. Kiểm tra khoảng kỳ như mục 1.4.

Trả `EvaluationTemplateApplyPreviewResponse`: `fromSemester`, `toSemester`, `assignedSemesters` (học kỳ sẽ chuyển sang
dùng rubric này), `releasedSemesters` (học kỳ đang dùng rubric này sẽ không còn rubric); 2 danh sách sắp theo `start_date` tăng dần.

**`GET /evaluation-template/{publicId}/cancel-apply-preview`** — xem trước Hủy áp dụng
- Cùng điều kiện A10 (`3127` / `3106`). Trả `releasedSemesters` = các học kỳ thuộc khoảng hiện tại; `fromSemester`, `toSemester` = `null`.

### A8. `POST /evaluation-template/{publicId}/apply` — Áp dụng
Body `{fromSemesterId, toSemesterId}` (`EvaluationTemplateSemesterRangeRequest`; `toSemesterId` không bắt buộc). Thứ tự:
1. Validate body: thiếu `fromSemesterId` → `EVALUATION_FROM_SEMESTER_NULL` (4000).
2. Không tìm thấy → `3101`; không phải Nháp → `3107`.
3. Cây chưa hợp lệ → `3103`.
4. `lockAllByType(type)` (`SELECT ... FOR UPDATE`) khóa **mọi** rubric cùng loại, kể cả Nháp. Rubric đang được Áp dụng
   luôn nằm trong tập này nên tập khóa không bao giờ rỗng; nhờ vậy 2 request Áp dụng / Sửa kỳ cùng loại phải chờ nhau, giữ được R3.
5. `planRangeChange` (mục 1.4).
6. Set `fromSemester`, `toSemester`, flush (lỗi optimistic lock → `3109`).
7. `semesterService.syncEvaluationTemplate(type, rubric, inRange, [])` (mục 4).

Message "Áp dụng thành công".

### A9. `PATCH /evaluation-template/{publicId}/semester-range` — Sửa kỳ áp dụng
Body như A8. Thứ tự:
1. Không tìm thấy → `3101`; không phải đã áp dụng → `3127`.
2. `lockAllByType(type)`.
3. `planRangeChange` (mục 1.4): đổi "Từ kỳ" khi đã có phiếu → `3106`, R1–R3, R5.
4. Set khoảng mới, flush (`3109`).
5. `syncEvaluationTemplate(type, rubric, inRange, released)`.

Message "Cập nhật thành công".

### A10. `POST /evaluation-template/{publicId}/cancel-apply` — Hủy áp dụng
1. Không tìm thấy → `3101`; không phải đã áp dụng → `3127`; đã có phiếu chấm → `3106`.
2. `lockAllByType(type)`.
3. Rubric về Nháp (`fromSemester = toSemester = null`), flush (`3109`).
4. `syncEvaluationTemplate(type, rubric, [], released)`: các học kỳ đang trỏ tới rubric này về `null`, **không** tự gán rubric khác.

Message "Hủy áp dụng thành công".

### B1. `GET /semester/{publicId}/evaluation-template` — Rubric của học kỳ (chỉ xem)
- Học kỳ không tồn tại → `SEMESTER_NOT_FOUND` (4041).
- Trả đủ 3 dòng theo thứ tự `ADVISOR`, `EXAMINER`, `COUNCIL`. Mỗi dòng: `evaluationType`, `evaluationTypeName`,
  `templatePublicId`, `templateName`, `fromSemester`, `toSemester`, `displayStatus`, `displayStatusName`.
  Loại chưa có rubric thì các field rubric = `null` (bị ẩn khỏi JSON).
- Không còn cờ `canChange` và không còn API đổi tay (B2 cũ đã bỏ).

---

## 4. ĐỒNG BỘ RUBRIC CHO HỌC KỲ (feature `semester`)

### 4.1. `SemesterService.syncEvaluationTemplate(type, template, assignSemesterIds, clearSemesterIds)`
Được A8, A9, A10 gọi (lấy `SemesterService` qua `ObjectProvider` vì `SemesterServiceImpl` đã phụ thuộc `EvaluationTemplateService`).
- `assignSemesterIds`: học kỳ thuộc khoảng → trỏ tới `template`.
- `clearSemesterIds`: học kỳ rời khỏi khoảng → `null`, **chỉ khi** đang trỏ tới `template`; kỳ đang trỏ tới rubric khác giữ nguyên.
- Học kỳ đã có phiếu chấm loại `type` giữ nguyên rubric (ghi log WARN). Bỏ qua kỳ đã trỏ đúng rubric.
- Mỗi lần rubric của học kỳ bị đổi đều ghi log để truy vết.

### 4.2. Tạo / sửa học kỳ
- Khi tạo học kỳ, hoặc khi sửa làm `start_date` thay đổi: với từng loại phiếu chưa có phiếu chấm, gán rubric có khoảng kỳ
  chứa `start_date` của học kỳ (`EvaluationTemplateService.findEffectiveTemplate` → `findCoveringSemesterStart`:
  `from.start_date <= start_date` và (`to` null hoặc `to.start_date >= start_date`), bỏ rubric Nháp). Không có → `null`.
- Loại đã có phiếu chấm giữ nguyên rubric.

---

## 5. CẬP NHẬT DATABASE
- `ddl-auto=update` tự thêm cột `from_semester_id`, `to_semester_id` (và `version`) cho `evaluation_template`.
- `ddl-auto=update` **không xóa** cột cũ `effective_from` / `effective_to`: sau khi khởi động ứng dụng với code mới,
  xóa tay 2 cột này và dữ liệu rubric test cũ (rubric cũ không còn khoảng kỳ, sẽ hiển thị là Nháp).
- Nếu cột `version` còn `NULL`: chạy `DB_UPDATE/evaluation_template_version.sql`
  (`UPDATE evaluation_template SET version = 0 WHERE version IS NULL;`).

---

## 6. MÃ LỖI

| Key | Code | HTTP | Dùng ở |
|---|---|---|---|
| `EVALUATION_TEMPLATE_NOT_FOUND` | 3101 | 404 | A2–A10 |
| `EVALUATION_TEMPLATE_NOT_EDITABLE` | 3102 | 409 | A5 |
| `EVALUATION_TEMPLATE_NOT_READY_TO_APPLY` | 3103 | 400 | A5 (rubric đã áp dụng), A7, A8 |
| `EVALUATION_TEMPLATE_HAS_SHEETS` | 3106 | 409 | A7, A9 (đổi "Từ kỳ"), A10 |
| `EVALUATION_TEMPLATE_NOT_DRAFT` | 3107 | 409 | A6, A8 |
| `EVALUATION_TEMPLATE_IN_USE` | 3108 | 409 | A6 |
| `EVALUATION_TEMPLATE_VERSION_CONFLICT` | 3109 | 409 | A5, A8–A10 |
| `EVALUATION_TREE_ITEM_INVALID` | 3113 | 400 | A5 |
| `EVALUATION_TEMPLATE_FROM_SEMESTER_ENDED` | 3123 | 400 | A7–A9 (R1) |
| `EVALUATION_TEMPLATE_SEMESTER_RANGE_INVALID` | 3124 | 400 | A7–A9 (R2) |
| `EVALUATION_TEMPLATE_SEMESTER_OVERLAP` | 3125 | 409 | A7–A9 (R3), message nêu tên rubric bị trùng |
| `EVALUATION_TEMPLATE_SEMESTER_HAS_SHEETS_EXCLUDED` | 3126 | 409 | A7, A9 (R5), message nêu tên học kỳ |
| `EVALUATION_TEMPLATE_NOT_APPLIED_STATUS` | 3127 | 409 | A7, A9, A10 |
| `SEMESTER_NOT_FOUND` | 4041 | 404 | A7–A9 (học kỳ trong body / query), B1 |
| `EVALUATION_TYPE_NULL`, `EVALUATION_TEMPLATE_NAME_EMPTY`, `EVALUATION_FROM_SEMESTER_NULL`, `EVALUATION_GROUP_*`, `EVALUATION_CRITERIA_*`, ... | 4000 | 400 | Validate field |

Các mã của logic theo ngày / đổi tay rubric (`3104`, `3105`, `3110`, `3111`, `3112`, `3114`, `EVALUATION_EFFECTIVE_FROM_NULL`,
`EVALUATION_TEMPLATE_PUBLIC_ID_REQUIRED`) đã bị xóa khỏi `ErrorCode`. Message tiếng Việt và HTTP status đầy đủ xem trong `ErrorCode.java`.

---

## 7. KIỂM THỬ

### 7.1. Unit test (báo cáo 5.1)

| Module | Mã UTC | Số case |
|---|---|---|
| `TemplateStatusRules` | UTC447–UTC461, UTC617–UTC620 | 19 |
| `TemplateTreeValidator` | UTC462–UTC478, UTC536–UTC540 | 22 |
| `EvaluationTemplateServiceImpl` | UTC361–UTC365, UTC479–UTC525, UTC541–UTC544 | 56 |
| `SemesterServiceImpl` (B1, đồng bộ rubric) | UTC526–UTC535, UTC545–UTC548 (bổ sung vào module có sẵn) | 14 mới / 32 tổng |

Lần chạy sau refactor khoảng học kỳ: `TemplateStatusRulesTest`, `EvaluationTemplateServiceImplTest`, `SemesterServiceImplTest`
đều pass (107/107). File mapping: `doc/test_report/Unit_Test_Report/<Module>_round<N>.xlsx` (đã `.gitignore`, không commit).
Phân quyền `@PreAuthorize` không kiểm tra được bằng unit test → thuộc integration test.

### 7.2. Integration test (MockMvc, cần MySQL)

| Class | Phạm vi | Số case |
|---|---|---|
| `EvaluationTemplateControllerIntegrationTest` | A1–A10 | 44 |
| `SemesterEvaluationTemplateIntegrationTest` | B1 | 6 |

Dữ liệu test tạo trong transaction của test và rollback khi xong. Học kỳ test đặt sau mọi học kỳ có sẵn trong DB để không
trùng khoảng với rubric thật.
