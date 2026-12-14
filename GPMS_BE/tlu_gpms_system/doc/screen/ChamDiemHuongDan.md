# ĐẶC TẢ CHỨC NĂNG CHẤM ĐIỂM HƯỚNG DẪN (PHIẾU `ADVISOR`)

> Tài liệu gốc về rubric, công thức điểm và entity: [CauHinhRubikDiem.md](CauHinhRubikDiem.md). Mẫu phiếu giấy: [TeamplatePhieuCham.md](TeamplatePhieuCham.md).
> Tài liệu này chỉ đặc tả **phiếu chấm hướng dẫn** do GVHD chính và GV đồng hướng dẫn chấm (mỗi người 1 phiếu riêng). Phiếu phản biện (`EXAMINER`) và hội đồng (`COUNCIL`) đặc tả riêng.

---

## I. TỔNG QUAN

* **Actor:** Giảng viên hướng dẫn **chính** của đề tài (`thesis_topic.lecturer`), role `SUPERVISOR`.
* **Mục đích:** GVHD chấm điểm từng tiêu chí theo rubric `ADVISOR` của học kỳ, viết nhận xét, lưu nháp nhiều lần rồi nộp chính thức. Khi nộp, hệ thống tính Điểm Hướng dẫn và lưu vào `thesis_score.advisor_score`. Phiếu đã nộp vẫn **nộp lại** được (sửa điểm) cho đến khi khóa chấm.
* **Vị trí trong luồng đồ án:** từ khi báo cáo ĐATN được GVHD duyệt (`STAGE_4_REPORT_APPROVED`), qua giai đoạn phản biện (`STAGE_5_REVIEW_PASSED`), đến hết thời gian tổ chức hội đồng bảo vệ (mốc `TO_CHUC_HOI_DONG_BAO_VE` của ngành).
* **Code:** feature `features/grade_capstone/`, các class `SupervisorGradeController`, `SupervisorGradeService`, `SupervisorGradeServiceImpl`; tạo phiếu và gửi thông báo trong transaction riêng qua `EvaluationSheetCommandService`.

```mermaid
flowchart LR
    A["Báo cáo được duyệt<br/>STAGE_4_REPORT_APPROVED"] --> B["GVHD mở phiếu lần đầu<br/>(tạo phiếu DRAFT)"]
    B --> C["Lưu nháp<br/>(sửa tự do)"]
    C --> C
    C --> D["Nộp phiếu<br/>SUBMITTED"]
    D --> E["Cập nhật thesis_score.advisor_score<br/>Gửi thông báo cho sinh viên"]
    E --> F["Nộp lại (sửa điểm)<br/>đến hết endDate mốc TO_CHUC_HOI_DONG_BAO_VE"]
    F --> E
    E --> G["Qua endDate mốc hội đồng<br/>khóa chấm, chỉ xem"]
```

---

## II. QUY TẮC NGHIỆP VỤ

### BR-ADV-01. Người chấm
* Chỉ GVHD **chính** (`thesis_topic.lecturer`) được mở, lưu và nộp phiếu.
* (Cập nhật 20/11/2026) GV đồng hướng dẫn (`co_lecturer`) **có phiếu riêng**, chấm cùng khung thời gian với GVHD chính; mỗi người chỉ thấy phiếu của mình. Điểm Hướng dẫn = `round1(TB phiếu đã nộp của mọi GVHD)`, còn GVHD chưa nộp thì chưa có điểm. Ở phần bảo vệ, điểm GVHD = TB 2 phiếu, tính là 1 điểm cá nhân trong điểm Tổng kết.
* `@PreAuthorize("hasRole('SUPERVISOR')")` chỉ chặn theo role. Service kiểm tra thêm `topic.lecturer` = giáo viên của tài khoản hiện tại (`AuthenticationService.getAccountInfo()`), sai người thì ném `FORBIDDEN` (2001).
* Mỗi đề tài có **tối đa 1** phiếu `ADVISOR` (bảng đã có unique `(thesis_topic_id, evaluator_id, type)`; service tìm phiếu theo `(thesis_topic_id, type)`).
* **Không đổi GVHD khi đã có phiếu:** lúc chấm điểm (stage 4) đã qua giai đoạn chốt danh sách GVHD, nên `evaluator` của phiếu luôn trùng `thesis_topic.lecturer`. Nếu dữ liệu lệch (phiếu thuộc GV khác), service trả `FORBIDDEN`, không tự chuyển phiếu.

### BR-ADV-02. Thời điểm khóa chấm
* **Không có mốc mở chấm riêng.** Đề tài đủ điều kiện (BR-ADV-03) là chấm được ngay. Không còn dùng mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI`.
* **Khóa chấm** theo mốc **`TO_CHUC_HOI_DONG_BAO_VE`** trong `semester_deadlines` của **học kỳ của đề tài** (mốc chung cả khoa, không phụ thuộc ngành), qua `DeadlineCheckService.getToChucHoiDongBaoVeDeadline(semesterId)`.
* Khóa khi `now > endDate` của mốc. Đúng thời điểm `endDate` vẫn sửa được. Không xét `startDate` (trước khi hội đồng bắt đầu vẫn chấm bình thường).
* Ngành chưa có mốc, hoặc mốc chưa có `endDate` → **chưa khóa**, vẫn cho chấm.
* Đã khóa thì 3 thao tác ghi (**mở phiếu lần đầu**, **lưu nháp**, **nộp / nộp lại phiếu**) bị chặn bằng `ADVISOR_GRADING_LOCKED` (3168, 403). Xem phiếu không bị giới hạn thời gian.
* TBM muốn cho sửa tiếp thì gia hạn mốc `TO_CHUC_HOI_DONG_BAO_VE` của ngành (chức năng gia hạn deadline đã có).

### BR-ADV-03. Điều kiện đề tài
* Chỉ chấm được khi `thesis_topic.status = IN_PROGRESS` **và** `thesis_topic.current_stage` là `STAGE_4_REPORT_APPROVED` hoặc `STAGE_5_REVIEW_PASSED`.
* Đề tài `DISQUALIFIED` / `CANCELLED` / `COMPLETED`, chưa tới stage 4, hoặc đã sang `STAGE_6_DEFENSE_COMPLETED` trở đi thì không được tạo, lưu, nộp phiếu → `GRADING_TOPIC_NOT_ELIGIBLE`.
* Phiếu đã có từ trước (đã nháp / đã nộp) vẫn **xem** được khi đề tài đổi trạng thái.

### BR-ADV-04. Rubric của phiếu
* Khi tạo phiếu, `template` = `semester.advisor_template` của học kỳ đề tài. Học kỳ chưa gán rubric (`null`) → `SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED` ("Học kỳ chưa có rubric áp dụng").
* Rubric của phiếu **cố định** từ lúc tạo. Học kỳ đã có phiếu loại `ADVISOR` thì không đổi được rubric hướng dẫn (đã chặn ở phần cấu hình rubric bằng `SEMESTER_TEMPLATE_LOCKED`).

### BR-ADV-05. Mở phiếu (lấy hoặc tạo)
* Phiếu được tạo khi GVHD bấm **Chấm điểm** lần đầu. Không có nút "Tạo phiếu" riêng.
* Thứ tự kiểm tra: đề tài tồn tại → đúng GVHD (chính hoặc đồng hướng dẫn) → đã có phiếu thì **trả phiếu đó** (bỏ qua các kiểm tra sau) → điều kiện đề tài (BR-ADV-03) → chưa khóa chấm (BR-ADV-02) → học kỳ có rubric (BR-ADV-04) → tạo phiếu `DRAFT`, `evaluator = topic.lecturer`, `type = ADVISOR`, chưa có `EvaluationDetail`.
* Gọi 2 lần liền (double click) không được tạo 2 phiếu: nếu `save` vi phạm unique thì đọc lại phiếu vừa được tạo và trả về.

### BR-ADV-06. Lưu nháp
* Chỉ lưu nháp khi phiếu đang `DRAFT`. Phiếu `SUBMITTED` → `EVALUATION_SHEET_ALREADY_SUBMITTED` ("Phiếu đã nộp, không thể lưu nháp. Vui lòng nộp lại phiếu"): phiếu đã nộp không quay về nháp, muốn sửa thì dùng nộp lại (C5).
* Thứ tự kiểm tra: phiếu tồn tại → đúng GVHD (chính hoặc đồng hướng dẫn) → phiếu `DRAFT` → điều kiện đề tài (BR-ADV-03) → chưa khóa chấm (BR-ADV-02).
* Request gửi **toàn bộ** danh sách tiêu chí của phiếu (thay thế toàn phần): tiêu chí có `score` thì thêm/cập nhật `EvaluationDetail`; `score = null` nghĩa là chưa chấm, xóa `EvaluationDetail` nếu có; tiêu chí không gửi lên cũng coi là chưa chấm.
* Điểm từng tiêu chí: **0 → 10**, tối đa **1 chữ số thập phân** (8.5 hợp lệ, 8.55 bị chặn).
* `criteriaId` phải thuộc rubric của phiếu (`EVALUATION_CRITERIA_NOT_IN_TEMPLATE`), không được lặp trong request (`EVALUATION_CRITERIA_DUPLICATED`).
* `generalComment` được để trống khi lưu nháp.
* Phiếu nháp **không** tính `total_score` (giữ `null`), không đụng tới `thesis_score`. FE tự tính "Tổng phiếu (tạm tính)" để hiển thị.

### BR-ADV-07. Nộp phiếu
* Nộp nhận cùng body với lưu nháp: server **lưu nội dung gửi lên rồi nộp** trong cùng transaction (FE không phải gọi lưu nháp trước).
* Điều kiện nộp (thêm vào điều kiện lưu nháp):
  * **Chấm đủ mọi tiêu chí** của rubric → thiếu thì `EVALUATION_SHEET_INCOMPLETE`.
  * **Nhận xét chung bắt buộc** (sau khi trim không rỗng) → `EVALUATION_GENERAL_COMMENT_REQUIRED`.
  * Không có upload file.
* Khi nộp:
  1. `total_score = Σ(score × weight / 100)` do **server tính**, không làm tròn, lưu `DECIMAL(8,5)`.
  2. `status = SUBMITTED`, `submitted_at = now`.
  3. Lấy hoặc tạo `ThesisScore` của đề tài, gán `advisor_score = round1(total_score)` (`HALF_UP`, `DECIMAL(3,1)`).
  4. Gửi thông báo cho sinh viên của đề tài (xem BR-ADV-08).
* **Không** có ngưỡng đạt / không đạt, **không** đổi `current_stage` hay `status` của đề tài.
* **Nộp lại:** phiếu `SUBMITTED` được gọi C5 lại để sửa điểm / nhận xét, khi đề tài vẫn đủ điều kiện (BR-ADV-03) và chưa khóa chấm (BR-ADV-02). Server tính lại `total_score`, cập nhật `submitted_at` và `advisor_score`, phiếu vẫn `SUBMITTED`.
* Qua `endDate` mốc `TO_CHUC_HOI_DONG_BAO_VE` thì phiếu chỉ xem, không ai sửa được. Không có thao tác xóa phiếu hay đưa phiếu về nháp.
* Chống ghi đồng thời: đọc phiếu bằng khóa ghi (`PESSIMISTIC_WRITE`) ở lưu nháp và nộp phiếu.

**Ví dụ tính điểm** (theo [CauHinhRubikDiem.md](CauHinhRubikDiem.md) mục II.2): 5 tiêu chí trọng số 20 / 30 / 25 / 15 / 10, chấm 8.6 / 9.1 / 9.3 / 8.4 / 9.8 → `total_score = 9.015` → `advisor_score = 9.0`.

### BR-ADV-08. Thông báo
* Sau khi nộp thành công, gọi `notificationService.pushNotification(message, studentAccount)` với `studentAccount = thesis_topic.student.account`.
* Nội dung:
  * Nộp lần đầu: `"Giảng viên hướng dẫn đã chấm điểm hướng dẫn cho đồ án \"{tên đề tài}\" của bạn."`
  * Nộp lại: `"Giảng viên hướng dẫn đã cập nhật điểm hướng dẫn cho đồ án \"{tên đề tài}\" của bạn."`
* **Không** ghi số điểm trong thông báo.
* Lỗi gửi thông báo **không** làm rollback việc nộp phiếu (bắt lỗi, ghi log WARN không kèm dữ liệu cá nhân).

### BR-ADV-09. Quyền xem
* GVHD (chính hoặc đồng hướng dẫn) xem được phiếu của mình ở mọi trạng thái, kể cả khi đã khóa chấm hoặc đề tài đã bị loại.
* Sinh viên **không** gọi được các API của tài liệu này (chặn bằng role). Sinh viên xem điểm cuối qua `ThesisScore` ở màn "Điểm của Sinh viên" (ngoài phạm vi tài liệu này).

---

## III. DỮ LIỆU SỬ DỤNG

Các entity đã có, không thêm cột mới:

| Entity | Feature | Dùng để |
| :--- | :--- | :--- |
| `EvaluationSheet` | `grade_capstone` | Phiếu chấm: `thesis_topic`, `evaluator`, `template`, `type = ADVISOR`, `general_comment`, `total_score`, `status`, `submitted_at` |
| `EvaluationDetail` | `grade_capstone` | Điểm từng tiêu chí: `evaluation_sheet`, `criteria`, `score` |
| `ThesisScore` | `grade_capstone` | `advisor_score` |
| `EvaluationTemplate` / `EvaluationCriteriaGroup` / `EvaluationCriteria` | `score_config` | Cây rubric (nhóm, tiêu chí, `weight`, `display_order`) |
| `ThesisTopic` | `outline` | `student`, `lecturer`, `semester`, `status`, `current_stage` |
| `Semester` | `semester` | `advisor_template` |
| `SemesterDeadline` | `deadline` | mốc `TO_CHUC_HOI_DONG_BAO_VE` của học kỳ (thời điểm khóa chấm) |
| `Student` | `account` | (không dùng để chọn mốc: mốc chung cả khoa) |

**Phần cần bổ sung trong `grade_capstone`:**
* `EvaluationDetailRepository`, `ThesisScoreRepository`.
* `EvaluationSheetRepository`: tìm phiếu theo `(thesisTopicId, type)`, tìm theo `publicId` có khóa ghi, query danh sách cho màn 4a.
* DTO request / response ở mục IV. Không dùng MapStruct: response dựng bằng helper `EvaluationSheetAssembler`, quy tắc được chấm ở `AdvisorGradingRules`, tính điểm ở `EvaluationScoreCalculator` (cùng `service/helper/`).

**Giao tiếp giữa feature** (theo quy tắc Modular Monolith):
* Lấy đề tài: qua `ThesisTopicService` (feature `outline`), không inject `ThesisTopicRepository`.
* Lấy cây rubric: qua service của `score_config`.
* Kiểm tra mốc: `DeadlineCheckService`.
* Màn danh sách được viết `@Query` JOIN sang `ThesisTopic` / `Student` / `Account` **chỉ để đọc** (DTO Projection) để tránh N+1.

---

## IV. ĐẶC TẢ API

Mọi API: role `SUPERVISOR` (`@PreAuthorize` đặt ở `SupervisorGradeServiceImpl`), response bọc `APIResponse<T>`, thành công `code = 1000`.

| # | Method | Endpoint | Mô tả |
| :--- | :--- | :--- | :--- |
| C1 | `GET` | `/advisor-grade/topic?semesterId={uuid}` | Danh sách đề tài GVHD cần chấm |
| C2 | `POST` | `/advisor-grade/topic/{topicPublicId}/sheet` | Mở phiếu: lấy phiếu đã có hoặc tạo mới |
| C3 | `GET` | `/advisor-grade/sheet/{sheetPublicId}` | Xem chi tiết phiếu |
| C4 | `PUT` | `/advisor-grade/sheet/{sheetPublicId}` | Lưu nháp |
| C5 | `POST` | `/advisor-grade/sheet/{sheetPublicId}/submit` | Lưu và nộp phiếu |

> `CauHinhRubikDiem.md` mục VI.4a phác thảo API chung `GET /grading/assignments?type=`. Vì code tách controller theo từng loại phiếu (`SupervisorGrade*`, `ExaminerGrade*`, `CouncilGrade*`), phiếu hướng dẫn dùng prefix riêng `/advisor-grade`. Phiếu phản biện / hội đồng sẽ có prefix tương ứng.

### C1. Danh sách đề tài cần chấm
`GET /advisor-grade/topic?semesterId={uuid}`

* `semesterId` (UUID `publicId` của học kỳ) **không bắt buộc**: bỏ trống thì lấy học kỳ đang diễn ra; không có học kỳ đang diễn ra → `SEMESTER_REQUIRED` (3022, "Vui lòng chọn học kỳ"). `semesterId` không tồn tại → `SEMESTER_NOT_FOUND` (4041). (Không dùng `CURRENT_SEMESTER_NOT_FOUND` vì message của mã này gắn với thao tác thêm sinh viên.)
* Trả **mọi** đề tài của học kỳ có `lecturer` = giáo viên hiện tại (không phân trang, số lượng nhỏ theo `semester_advisor.max_students`). Đề tài chưa đủ điều kiện vẫn hiện, `canGrade = false` kèm lý do.
* Sắp xếp mặc định: `DRAFT` → `NOT_STARTED` có `canGrade = true` → còn lại `NOT_STARTED` → `SUBMITTED`; trong nhóm theo mã sinh viên tăng dần.
* Mốc hội đồng truy vấn **1 lần cho mỗi ngành** có trong danh sách; danh sách rỗng thì không truy vấn.

**Response `data`:**
```json
{
  "semesterId": "uuid",
  "summary": { "notStarted": 3, "draft": 1, "submitted": 2 },
  "items": [
    {
      "topicPublicId": "uuid",
      "topicName": "Xây dựng hệ thống ...",
      "studentCode": "2151060001",
      "studentName": "Nguyễn Văn A",
      "className": "63CNTT1",
      "topicStatus": "IN_PROGRESS",
      "currentStage": "STAGE_4_REPORT_APPROVED",
      "sheetPublicId": "uuid | null",
      "sheetStatus": "NOT_STARTED | DRAFT | SUBMITTED",
      "gradedCount": 5,
      "totalCriteria": 9,
      "advisorScore": 9.0,
      "lockAt": "2027-06-15T23:59:59",
      "canGrade": true,
      "readonlyReason": null
    }
  ]
}
```
* Không còn `deadline` ở cấp danh sách, vì mỗi sinh viên có thể thuộc ngành khác nhau. Mỗi dòng có `lockAt` = `endDate` mốc `TO_CHUC_HOI_DONG_BAO_VE` của ngành sinh viên; `null` khi ngành chưa có mốc hoặc mốc chưa có `endDate`.
* `sheetStatus = NOT_STARTED` chỉ là giá trị hiển thị (chưa có phiếu), không lưu DB.
* `totalCriteria`: số tiêu chí của rubric phiếu (đã có phiếu) hoặc rubric `ADVISOR` của học kỳ (chưa có phiếu); `null` nếu học kỳ chưa có rubric.
* `advisorScore`: chỉ có khi `SUBMITTED`.
* `canGrade = true` khi thỏa BR-ADV-02, BR-ADV-03, BR-ADV-04, **kể cả phiếu đã nộp** (còn được nộp lại).

**Giá trị `readonlyReason`** (dùng chung cho C1 và C3, ưu tiên từ trên xuống, FE hiển thị theo bảng):

| Mã | Hiển thị |
| :--- | :--- |
| `TOPIC_DISQUALIFIED` | Đề tài đã bị đình chỉ |
| `TOPIC_CANCELLED` | Đề tài đã bị hủy |
| `TOPIC_NOT_READY` | Đề tài chưa được duyệt báo cáo (hoặc đã bảo vệ xong) |
| `GRADING_LOCKED` | Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm |
| `TEMPLATE_NOT_ASSIGNED` | Học kỳ chưa có rubric hướng dẫn |

Đã bỏ các mã cũ `SUBMITTED`, `DEADLINE_NOT_CONFIGURED`, `DEADLINE_NOT_OPEN`, `DEADLINE_EXPIRED`.

### C2. Mở phiếu (lấy hoặc tạo)
`POST /advisor-grade/topic/{topicPublicId}/sheet` — không có body.

* Xử lý theo BR-ADV-05.
* Thành công trả `data` giống C3 (để FE chuyển thẳng sang màn phiếu). Đây là ngoại lệ của quy ước "API ghi trả `APIResponse<Void>`", vì API này vừa lấy vừa tạo.

| Lỗi | Khi nào |
| :--- | :--- |
| `THESIS_TOPIC_NOT_FOUND` (3049, 404) | Không có đề tài |
| `FORBIDDEN` (2001, 403) | Không phải GVHD chính hoặc GV đồng hướng dẫn của đề tài |
| `GRADING_TOPIC_NOT_ELIGIBLE` (409) | Chưa có phiếu và đề tài không đủ điều kiện (BR-ADV-03) |
| `ADVISOR_GRADING_LOCKED` (3168, 403) | Chưa có phiếu và đã qua `endDate` mốc hội đồng |
| `SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED` (409) | Chưa có phiếu và học kỳ chưa gán rubric hướng dẫn |

### C3. Xem chi tiết phiếu
`GET /advisor-grade/sheet/{sheetPublicId}`

```json
{
  "sheetPublicId": "uuid",
  "status": "DRAFT",
  "topic": { "publicId": "uuid", "name": "...", "status": "IN_PROGRESS", "currentStage": "STAGE_4_REPORT_APPROVED" },
  "student": { "studentCode": "...", "fullName": "...", "className": "...", "majorName": "..." },
  "evaluator": { "teacherCode": "...", "fullName": "...", "academicTitle": "...", "organization": "Trường Đại học Thủy lợi" },
  "template": { "publicId": "uuid", "name": "Rubric đánh giá ĐATN - Cán bộ hướng dẫn" },
  "groups": [
    {
      "publicId": "uuid", "name": "Nhóm 1 ...", "displayOrder": 1, "weight": 20,
      "criteria": [
        { "publicId": "uuid", "name": "...", "displayOrder": 1, "weight": 5, "maxScore": 0.5, "score": 8.6 }
      ]
    }
  ],
  "generalComment": "...",
  "gradedCount": 5,
  "totalCriteria": 9,
  "totalScore": null,
  "advisorScore": null,
  "submittedAt": null,
  "updatedAt": "2026-12-05T10:15:00",
  "deadline": { "startDate": "...", "endDate": "...", "locked": false },
  "canEdit": true,
  "readonlyReason": null
}
```
* Nhóm và tiêu chí sắp theo `displayOrder`. `group.weight` = tổng `weight` các tiêu chí trong nhóm. `maxScore = weight / 10` (điểm đóng góp tối đa vào thang 10).
* `score = null`: tiêu chí chưa chấm.
* `totalScore` (không làm tròn) và `advisorScore` (làm tròn 1 chữ số) chỉ có khi `SUBMITTED`.
* `updatedAt` dùng cho dòng "Đã lưu lúc …".
* `deadline`: mốc `TO_CHUC_HOI_DONG_BAO_VE` của ngành sinh viên, `locked = true` khi đã qua `endDate`; `null` khi ngành chưa có mốc hoặc mốc chưa có `endDate`.
* `canEdit` / `readonlyReason` theo bảng ở C1. Phiếu `SUBMITTED` chưa khóa vẫn `canEdit = true` (chỉ dùng được nút Nộp lại).

| Lỗi | Khi nào |
| :--- | :--- |
| `EVALUATION_SHEET_NOT_FOUND` (404) | Không có phiếu, hoặc phiếu không phải loại `ADVISOR` |
| `FORBIDDEN` (2001, 403) | Phiếu không phải của giáo viên hiện tại |

### C4. Lưu nháp
`PUT /advisor-grade/sheet/{sheetPublicId}`

**Request `EvaluationSheetRequest`:**
```json
{
  "generalComment": "Nêu rõ ưu, nhược điểm ...",
  "details": [
    { "criteriaId": "uuid", "score": 8.6 },
    { "criteriaId": "uuid", "score": null }
  ]
}
```

| Field | Kiểu | Validate (`message` = key `ErrorCode`) |
| :--- | :--- | :--- |
| `generalComment` | `String` | Không bắt buộc khi lưu nháp |
| `details` | `List<EvaluationDetailRequest>` | `@NotNull(message = "EVALUATION_DETAILS_REQUIRED")`, `@Valid` |
| `details[].criteriaId` | `UUID` (`publicId` tiêu chí) | `@NotNull(message = "EVALUATION_CRITERIA_ID_REQUIRED")` |
| `details[].score` | `BigDecimal`, nullable | `@DecimalMin("0.0")`, `@DecimalMax("10.0")`, `@Digits(integer = 2, fraction = 1)`, cùng `message = "EVALUATION_SCORE_INVALID"` |

* Response: `APIResponse<Void>`, `message = "Lưu nháp thành công"`.

| Lỗi | Khi nào |
| :--- | :--- |
| `EVALUATION_SHEET_NOT_FOUND` / `FORBIDDEN` | Như C3 |
| `EVALUATION_SHEET_ALREADY_SUBMITTED` (409) | Phiếu đã nộp (dùng C5 để nộp lại) |
| `GRADING_TOPIC_NOT_ELIGIBLE` (409) | Đề tài không còn đủ điều kiện |
| `ADVISOR_GRADING_LOCKED` (3168, 403) | Đã qua `endDate` mốc hội đồng |
| `EVALUATION_CRITERIA_NOT_IN_TEMPLATE` (400) | `criteriaId` không thuộc rubric của phiếu |
| `EVALUATION_CRITERIA_DUPLICATED` (400) | `criteriaId` lặp trong request |
| `EVALUATION_SCORE_INVALID` (4000) | Điểm ngoài 0–10 hoặc quá 1 chữ số thập phân |

### C5. Lưu và nộp phiếu
`POST /advisor-grade/sheet/{sheetPublicId}/submit` — body giống C4.

* Xử lý theo BR-ADV-07, BR-ADV-08.
* Nhận cả phiếu `DRAFT` (nộp lần đầu) và phiếu `SUBMITTED` (nộp lại). Thứ tự kiểm tra: phiếu tồn tại → đúng GVHD (chính hoặc đồng hướng dẫn) → điều kiện đề tài → chưa khóa chấm → đủ tiêu chí → có nhận xét.
* Response `data` giống C3 (phiếu đã ở `SUBMITTED`, có `totalScore`, `advisorScore` chính thức để FE hiện trong toast), `message = "Nộp phiếu thành công"`. Ngoại lệ của quy ước API ghi, vì FE cần con số chính thức do server tính.
* Lỗi: toàn bộ lỗi của C4 (trừ `EVALUATION_SHEET_ALREADY_SUBMITTED`), thêm:

| Lỗi | Khi nào |
| :--- | :--- |
| `EVALUATION_SHEET_INCOMPLETE` (400) | Còn tiêu chí chưa chấm |
| `EVALUATION_GENERAL_COMMENT_REQUIRED` (400) | Nhận xét chung trống |

---

## V. ERROR CODE BỔ SUNG

Tiếp nối dải `3101–3114` của phần cấu hình rubric:

| Key | Code | Message | HTTP |
| :--- | :--- | :--- | :--- |
| `EVALUATION_SHEET_NOT_FOUND` | 3115 | Không tìm thấy phiếu chấm | 404 |
| `SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED` | 3116 | Học kỳ chưa có rubric áp dụng cho phiếu hướng dẫn | 409 |
| `GRADING_TOPIC_NOT_ELIGIBLE` | 3117 | Đề tài chưa được duyệt báo cáo, đã bảo vệ xong hoặc không còn trong quá trình thực hiện, không thể chấm điểm | 409 |
| `EVALUATION_SHEET_ALREADY_SUBMITTED` | 3118 | Phiếu đã nộp, không thể lưu nháp. Vui lòng nộp lại phiếu | 409 |
| `EVALUATION_SHEET_INCOMPLETE` | 3119 | Phải chấm đủ mọi tiêu chí trước khi nộp phiếu | 400 |
| `EVALUATION_GENERAL_COMMENT_REQUIRED` | 3120 | Vui lòng nhập nhận xét trước khi nộp phiếu | 400 |
| `EVALUATION_CRITERIA_NOT_IN_TEMPLATE` | 3121 | Tiêu chí không thuộc rubric của phiếu chấm | 400 |
| `EVALUATION_CRITERIA_DUPLICATED` | 3122 | Một tiêu chí bị gửi lên nhiều lần | 400 |
| `EVALUATION_DETAILS_REQUIRED` | 4000 | Danh sách điểm tiêu chí không được để trống | 400 |
| `EVALUATION_CRITERIA_ID_REQUIRED` | 4000 | Mã tiêu chí không được để trống | 400 |
| `EVALUATION_SCORE_INVALID` | 4000 | Điểm tiêu chí phải từ 0 đến 10, tối đa 1 chữ số thập phân | 400 |
| `ADVISOR_GRADING_LOCKED` | 3168 | Đã qua thời gian tổ chức hội đồng bảo vệ, không thể chấm hoặc sửa điểm hướng dẫn | 403 |

Dùng lại: `FORBIDDEN` (2001), `THESIS_TOPIC_NOT_FOUND` (3049), lỗi học kỳ của `SemesterService`. Chức năng này không còn trả `DEADLINE_NOT_CONFIGURED` / `DEADLINE_NOT_OPEN` / `DEADLINE_EXPIRED`.

---

## VI. GIAO DIỆN (TÓM TẮT)

Bố cục chi tiết theo [CauHinhRubikDiem.md](CauHinhRubikDiem.md) mục VI.4a và VI.4b. Điểm riêng của phiếu hướng dẫn:

* **Màn danh sách (C1):** mỗi dòng hiện "Sửa được đến: {lockAt}" (không hiện khi `lockAt = null`). Bấm **Chấm điểm** / **Tiếp tục chấm** / **Sửa điểm** → gọi C2 rồi chuyển màn phiếu; **Xem phiếu** → C3. Dòng `canGrade = false` và chưa có phiếu thì không có nút, hiện tooltip theo `readonlyReason`.
* **Màn phiếu (C3):** tiêu đề "Rubric đánh giá đồ án tốt nghiệp dành cho cán bộ hướng dẫn".
  * Phiếu `DRAFT`: nút **Lưu nháp** → C4; **Nộp phiếu** → kiểm tra phía FE (đủ tiêu chí, có nhận xét) → hộp xác nhận → C5. Thiếu nhận xét thì cuộn tới ô nhận xét, không mở hộp xác nhận.
  * Phiếu `SUBMITTED` còn `canEdit = true`: ẩn **Lưu nháp**, chỉ có **Nộp lại** → C5. Hộp xác nhận nhắc "Điểm sửa được đến {deadline.endDate}".
* `canEdit = false` thì toàn bộ ô nhập chỉ đọc, hiện `ReadonlyBanner` theo `readonlyReason`.

---

## VII. KỊCH BẢN KIỂM THỬ GỢI Ý

| # | Tình huống | Kết quả mong đợi |
| :--- | :--- | :--- |
| 1 | GVHD chính mở phiếu lần đầu, chưa khóa chấm, đề tài stage 4 hoặc stage 5 | Tạo phiếu `DRAFT`, template = `semester.advisor_template` |
| 2 | Mở phiếu lần 2 | Trả đúng phiếu cũ, không tạo thêm |
| 3 | GV đồng hướng dẫn mở phiếu / GV khác mở phiếu | GV đồng hướng dẫn: mở / tạo phiếu của riêng mình; GV khác: `FORBIDDEN` |
| 4 | Đề tài stage 3, stage 6 hoặc `DISQUALIFIED` | `GRADING_TOPIC_NOT_ELIGIBLE` |
| 5 | Đúng `endDate` / sau `endDate` mốc hội đồng / ngành chưa có mốc | Chấm được / `ADVISOR_GRADING_LOCKED` / chấm được |
| 6 | Học kỳ chưa gán rubric hướng dẫn | `SEMESTER_ADVISOR_TEMPLATE_NOT_ASSIGNED` |
| 7 | Lưu nháp điểm 8.55 / 10.1 / -1 | `EVALUATION_SCORE_INVALID` |
| 8 | Biên: điểm 0 và 10 | Lưu thành công |
| 9 | Lưu nháp với `criteriaId` của rubric khác / lặp | `EVALUATION_CRITERIA_NOT_IN_TEMPLATE` / `EVALUATION_CRITERIA_DUPLICATED` |
| 10 | Lưu nháp gửi `score = null` cho tiêu chí đã chấm | Xóa điểm tiêu chí đó, `gradedCount` giảm |
| 11 | Nộp khi thiếu 1 tiêu chí | `EVALUATION_SHEET_INCOMPLETE`, phiếu vẫn `DRAFT` |
| 12 | Nộp khi nhận xét trống / chỉ có khoảng trắng | `EVALUATION_GENERAL_COMMENT_REQUIRED` |
| 13 | Nộp hợp lệ (ví dụ mục BR-ADV-07) | `total_score = 9.015`, `advisor_score = 9.0`, `SUBMITTED`, có `submitted_at`, sinh viên nhận thông báo, stage đề tài không đổi |
| 14 | Biên làm tròn: `total_score = 8.95` / `8.94999` | `advisor_score = 9.0` / `8.9` |
| 15 | Lưu nháp phiếu đã nộp | `EVALUATION_SHEET_ALREADY_SUBMITTED` |
| 15b | Nộp lại phiếu đã nộp khi chưa khóa | Thành công, `advisor_score` cập nhật, thông báo "đã cập nhật điểm" |
| 15c | Nộp lại phiếu đã nộp sau `endDate` mốc hội đồng | `ADVISOR_GRADING_LOCKED`, `advisor_score` không đổi |
| 16 | Xem phiếu đã nộp sau khi khóa chấm | Xem được, `canEdit = false`, `readonlyReason = GRADING_LOCKED` |
| 17 | Sinh viên gọi bất kỳ API C1–C5 | `FORBIDDEN` |
| 18 | Gửi thông báo lỗi | Phiếu vẫn nộp thành công |
