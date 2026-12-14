# Thông báo thay đổi Backend cho Frontend: Nộp Đề cương (SV) & Danh sách Sinh viên được phân công (GVNX)

Tài liệu này mô tả chi tiết các thay đổi vừa cập nhật ở Backend (`tlu_gpms_system`) để team Frontend (`Frontend/Student` và `Frontend/Lecturer`) điều chỉnh UI, điều kiện validate và xử lý API cho đúng.

> Tham chiếu tài liệu cũ phía SV: [API_Student_Outline.md](./API_Student_Outline.md)

---

## 1. Tóm tắt thay đổi nghiệp vụ

1. **Sinh viên nộp đề cương (`POST /outline/submit`):**
   * **Bắt buộc** đề tài phải **đã có GVHD** (`lecturerPublicId != null`) **và đã có tên đề tài chính thức** (`topicName != null && topicName.trim() !== ''`, ở `STAGE_2_TOPIC_CONFIRMED`).
   * **Không còn bắt buộc** đề tài phải được phân công Giảng viên nhận xét (GVNX) trước khi nộp. Sinh viên có thể nộp đề cương ngay sau khi có GVHD và tên đề tài, kể cả khi TBM chưa phân công GVNX (`reviewerPublicId: null`, `reviewerName: null`).
2. **TBM phân công GVNX & Thông báo:**
   * TBM có thể phân công GVNX **trước hoặc sau** khi sinh viên nộp đề cương. Nếu SV đã nộp trước (`PENDING`), khi phân công BE giữ nguyên file, trạng thái và lịch sử nộp, chỉ gán `reviewer` vào bản ghi `ThesisOutline`.
   * Giữ nguyên quy tắc **không gửi thông báo** cho GVNX hay SV khi TBM phân công GVNX.
3. **GVNX xem danh sách sinh viên được phân công (`GET /outline/review-list`):**
   * Sau khi TBM phân công, GVNX gọi `GET /outline/review-list` (không truyền `status`) sẽ thấy **đầy đủ** cả sinh viên **đã nộp đề cương** lẫn sinh viên **chưa nộp đề cương** (`status: null`).
   * Với sinh viên **chưa nộp đề cương** (`status === null`), BE trả về **`canReview: false`**.

---

## 2. Chi tiết thay đổi cho Frontend Sinh viên (`Frontend/Student`)

### 2.1. Thay đổi điều kiện mở khóa nút Nộp đề cương (`POST /outline/submit`)

> **Lưu ý quan trọng:** Khi TBM chốt danh sách GVHD cuối GĐ 1, Backend đẩy tất cả sinh viên lên `currentStage = "STAGE_2_TOPIC_CONFIRMED"` (kể cả sinh viên chưa có tên đề tài, `topicName = null`). Do đó, Frontend **không được** chỉ kiểm tra `currentStage >= STAGE_2_TOPIC_CONFIRMED` như trước, mà phải kiểm tra thêm **`lecturerPublicId` và `topicName`**.

Cập nhật lại logic `canSubmitOutline` trên UI từ dữ liệu của `GET /outline/my-outline`:

```typescript
const STAGE_ORDER: Record<string, number> = {
  STAGE_1_REGISTERING_ADVISOR: 0,
  STAGE_1_ADVISOR_ASSIGNED: 1,
  STAGE_2_TOPIC_CONFIRMED: 2,
  STAGE_3_OUTLINE_APPROVED: 3,
  STAGE_4_REPORT_APPROVED: 4,
  STAGE_5_REVIEW_PASSED: 5,
  STAGE_6_DEFENSE_COMPLETED: 6,
};

const hasAssignedSupervisor = Boolean(outlineData?.lecturerPublicId);
const hasOfficialTopicTitle =
  outlineData?.currentStage === 'STAGE_2_TOPIC_CONFIRMED' &&
  Boolean(outlineData?.topicName?.trim());

const canSubmitOutline =
  outlineData?.topicStatus === 'IN_PROGRESS' &&
  hasAssignedSupervisor &&
  hasOfficialTopicTitle &&
  outlineData?.deadlineStatus === 'OPEN' &&
  outlineData?.status !== 'APPROVED' &&
  outlineData?.status !== 'REJECTED';
```

* **Nếu chưa có tên đề tài (`!hasOfficialTopicTitle`):**
  * Khóa/ẩn thao tác nộp đề cương (hoặc hiển thị hướng dẫn: *"Bạn cần chốt tên đề tài chính thức với GVHD trước khi nộp đề cương"* và dẫn sang màn hình chốt tên đề tài).
  * *Lưu ý trường hợp xin đổi tên:* Nếu đề tài **đã có** tên chính thức trước đó (`topicName != null`) và SV đang gửi yêu cầu **đổi tên** (`PENDING`), `hasOfficialTopicTitle` vẫn là `true` nên SV vẫn nộp đề cương bình thường (chỉ lưu ý GVNX chưa thể duyệt ĐẠT cho đến khi yêu cầu đổi tên được GVHD xử lý xong).
* **Không kiểm tra/chặn theo `reviewerPublicId`:**
  * Khi `outlineData?.reviewerPublicId === null`:
    * Trước khi nộp (`status === null`): SV vẫn nộp bình thường.
    * Sau khi đã nộp (`status === 'PENDING'`): `reviewerPublicId` và `reviewerName` có thể vẫn là `null` cho đến khi TBM phân công GVNX. UI nên hiển thị nhãn trung tính như **"Chưa phân công"** ở cột/trường GV nhận xét, **không** hiển thị lỗi.

### 2.2. Thay đổi bảng mã lỗi của `POST /outline/submit`

| Hành động / Tình huống | Trước đây | Hiện tại |
|---|---|---|
| Chưa có GVNX khi SV bấm nộp đề cương | Trả `409` — `3079` (`OUTLINE_REVIEWER_NOT_ASSIGNED`) | **Không còn báo lỗi**, nộp thành công (`200`, `code: 1000`), tạo `ThesisOutline` với `reviewerPublicId: null`. |
| Đã có GVHD nhưng chưa có tên đề tài chính thức (`topicName == null` hoặc rỗng, hoặc chưa lên `STAGE_2_TOPIC_CONFIRMED`) | Cho phép nộp | **Chặn nộp**, trả `409` — **`3101`** (`OUTLINE_TOPIC_TITLE_REQUIRED`). Message: `"Đề tài chưa có tên chính thức, vui lòng chốt tên đề tài trước khi nộp đề cương"`. |
| Chưa có GVHD (`lecturer == null`) hoặc đang ở `STAGE_1_REGISTERING_ADVISOR` / đã qua `STAGE_2_TOPIC_CONFIRMED` (chưa `APPROVED`/`REJECTED`) | Trả `409` — `3080` (`OUTLINE_STAGE_INVALID`) | Giữ nguyên `409` — `3080` (`OUTLINE_STAGE_INVALID`). |

**Việc cần sửa ở `Frontend/Student`:**
1. Cập nhật điều kiện `canSubmitOutline` như mục 2.1 (kiểm tra `lecturerPublicId` và `topicName`).
2. Thêm mapping hiển thị lỗi cho mã `3101` (`OUTLINE_TOPIC_TITLE_REQUIRED`).
3. Không coi `3079` là trường hợp lỗi chính của màn nộp đề cương; xử lý UI mượt khi `reviewerName === null` ở trạng thái `PENDING`.

---

## 3. Chi tiết thay đổi cho Frontend Giảng viên nhận xét (`Frontend/Lecturer`)

### 3.1. API `GET /outline/review-list`

* **Endpoint:** `GET /outline/review-list?semesterId={uuid}&status={OutlineStatus}`
  * `semesterId` (`UUID`, *tùy chọn*): bỏ trống sẽ lấy học kỳ `ONGOING`.
  * `status` (`PENDING | REQUEST_CHANGES | APPROVED | REJECTED`, *tùy chọn*):
    * **Khi bỏ trống (`status` không truyền):** Trả về **tất cả** sinh viên đã được phân công cho GVNX đó trong kỳ, **bao gồm cả sinh viên chưa nộp đề cương (`status: null`)**.
    * **Khi truyền `status=PENDING`:** Chỉ trả về các đề cương đã nộp đang chờ thẩm định (không gồm sinh viên `status: null`).

### 3.2. Thay đổi dữ liệu & thứ tự sắp xếp trả về

1. **Sinh viên chưa nộp đề cương (`status === null`):**
   ```json
   {
     "publicId": "018db26a-...",
     "topicPublicId": "018db26a-...",
     "topicName": "Xây dựng hệ thống Quản lý Đồ án TLU",
     "currentStage": "STAGE_2_TOPIC_CONFIRMED",
     "topicStatus": "IN_PROGRESS",
     "studentPublicId": "018db26a-...",
     "studentCode": "2051060001",
     "studentName": "Nguyễn Văn An",
     "lecturerPublicId": "018db26a-...",
     "lecturerName": "Trần Văn Bình",
     "reviewerPublicId": "018db26a-...",
     "reviewerName": "Phạm Thị Dung",
     "title": null,
     "outlineFile": null,
     "status": null,
     "statusDescription": null,
     "reviewFeedback": null,
     "advisorFeedback": null,
     "submittedAt": null,
     "reviewedAt": null,
     "canReview": false,
     "canWriteAdvisorFeedback": false
   }
   ```
   * **`canReview` là `false`** khi `status === null` (chưa nộp bài).
   * **`canReview` là `true`** khi `status !== null` (`PENDING`, `REQUEST_CHANGES`, `APPROVED`, `REJECTED`).
2. **Thứ tự sắp xếp mới từ Backend:**
   * Các bản ghi **đã nộp** (`submittedAt != null`) luôn được xếp lên trước theo `submittedAt DESC`.
   * Các bản ghi **chưa nộp** (`submittedAt === null`) xếp ở cuối danh sách theo `id DESC`.

### 3.3. Gợi ý xử lý UI cho màn hình GVNX (`Frontend/Lecturer`)

1. **Hiển thị danh sách sinh viên được phân công ngay cả khi chưa ai nộp bài:**
   * Gọi `GET /outline/review-list` **không truyền `status`** để lấy toàn bộ danh sách sinh viên được phân công, sau đó đếm badge và lọc các tab (`Tất cả`, `Chờ duyệt`, `Chưa nộp`, `Yêu cầu sửa`, `Đã duyệt`, `Không đạt`) ở FE (hoặc gọi lọc theo `status` với các tab đã nộp).
   * Với dòng có `status === null`:
     * Hiển thị badge trạng thái: **"Chưa nộp đề cương"**.
     * Ẩn hoặc disable nút xem file / tải file (`outlineFile === null`) và các nút thẩm định (`canReview === false`).
   * Chỉ bật nút **"Duyệt" / "Yêu cầu sửa" / "Không đạt"** khi `item.canReview === true && item.status === 'PENDING'`.
2. **Lưu ý về phân quyền & JWT khi TBM vừa phân công GVNX:**
   * Sau khi TBM phân công GVNX, giảng viên có thể gọi `GET /outline/review-list` và `GET /outline/{publicId}` để **xem danh sách và chi tiết ngay lập tức** mà không bị lỗi 403 từ JWT cũ.
   * Tuy nhiên, API thao tác chấm `PUT /outline/{publicId}/review` vẫn yêu cầu role `COMMENTING_LECTURER` hoặc quyền `REVIEW_OUTLINE` trong JWT. Nếu giảng viên đang đăng nhập từ trước khi TBM phân công và gặp `403`, UI nên nhắc giảng viên đăng xuất đăng nhập lại (hoặc refresh token) để cập nhật quyền thẩm định.
3. **Nhắc lại về thông báo:**
   * Khi TBM phân công GVNX (kể cả phân công cho SV đã nộp đề cương trước đó), BE **không** gửi thông báo SSE cho GVNX. Thông báo cho GVNX chỉ phát sinh khi SV thực hiện `POST /outline/submit` vào thời điểm đề tài đã có GVNX.
