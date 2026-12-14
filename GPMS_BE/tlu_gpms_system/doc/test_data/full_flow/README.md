# Bộ data test luồng đồ án từ đầu đến cuối (full_flow)

Đi hết luồng: import GV/SV → GVHD của kỳ → SV đăng ký GVHD → TBM chốt → chốt tên + đề cương → báo cáo Final → hội đồng + phản biện → bảo vệ → hoàn thiện sau bảo vệ.

- Học kỳ: học kỳ đang diễn ra (`status = 'ONGOING'`).
- Ngành: **AI01 – Trí tuệ nhân tạo và Khoa học dữ liệu**. Ngành này chưa có SV/hội đồng nên không lẫn với data KTPM có sẵn.
- TBM ngành AI01: `truongnganh.ai@tlu.edu.vn`. Admin: `duonghh2305@gmail.com`.
- Các mốc thời hạn được đặt bằng `CALL flow_phase(n);`, tính từ `NOW()`, nên không phải chờ ngày thật.

> **Chỉ chạy trên DB test.** Mốc GLOBAL (đăng ký GVHD, chốt GVHD, đề cương, báo cáo) dùng chung cho mọi ngành trong kỳ. `01_chuan_bi.sql` sao lưu mốc cũ vào `flow_backup_semester_deadlines` (cách khôi phục ở cuối file này).
>
> Scheduler chạy mỗi 5 phút: khi đóng mốc, nó **tự từ chối đơn PENDING** và **tự đình chỉ đề tài** chưa xong đề cương/báo cáo, kể cả đề tài của ngành khác trong kỳ. Đó là case mong đợi của SV 0005, 0006.

## Đăng nhập

FE chỉ đăng nhập bằng Google, nên các email ở đây không đăng nhập được trên FE. Có 2 cách:

1. **Postman**: `POST /login-postman`, body **raw text** là email (VD `flow.gv01@tlu.edu.vn`), rồi dùng token trả về làm header `Authorization: Bearer <token>`.
2. **FE**: sửa cột Email trong file Excel thành Gmail thật của bạn trước khi import.

## Tài khoản

| Ký hiệu | Email | Học hàm | Hạn mức | Vai trò trong luồng |
| :--- | :--- | :--- | :--- | :--- |
| GV01 | flow.gv01@tlu.edu.vn | TS. | 3 | GVHD của SV01, SV02; ủy viên HĐ |
| GV02 | flow.gv02@tlu.edu.vn | ThS. | **1** | GVHD của SV04 (test hết chỉ tiêu); ủy viên HĐ |
| GV03 | flow.gv03@tlu.edu.vn | PGS.TS. | 3 | GVHD của SV03; **chủ tịch HĐ** |
| GV04 | flow.gv04@tlu.edu.vn | TS. | 2 | GV nhận xét đề cương (SV01–03); **thư ký HĐ**; GVPB |
| GV05 | flow.gv05@tlu.edu.vn | ThS. | 2 | GV nhận xét đề cương (SV04, SV05); GVHD của SV06; ủy viên HĐ; GVPB |
| GV06 | flow.ngoai06@gmail.com | TS. | 2 | GV ngoài trường: GVHD của SV05, đồng hướng dẫn SV04 |

| Ký hiệu | Mã SV / email | Họ tên | Kịch bản |
| :--- | :--- | :--- | :--- |
| SV01 | 2251190001 | Nguyễn Hoàng An | Đi hết luồng, đạt, phải sửa sau bảo vệ |
| SV02 | 2251190002 | Trần Minh Bảo | Đăng ký không kèm tên đề tài; đề cương bị yêu cầu sửa; test file KTTL lỗi |
| SV03 | 2251190003 | Lê Thu Chi | Bị GV02 từ chối → đăng ký GV03; **trượt phản biện** |
| SV04 | 2251190004 | Phạm Quốc Dũng | Không đăng ký → TBM phân công GV02 + đồng HD GV06 |
| SV05 | 2251190005 | Hoàng Gia Hân | GVHD ngoài trường; **không nộp báo cáo → bị đình chỉ** |
| SV06 | 2251190006 | Đặng Thảo Linh | Test hết chỉ tiêu; **không nộp đề cương → bị đình chỉ** |

Email SV = `<mã SV>@gmail.com`. Lớp `64TTNT1`, khóa `K64`.

## File

| File | Dùng ở bước |
| :--- | :--- |
| `00_reset_flow.sql` | Xóa sạch data của bộ test để chạy lại |
| `01_chuan_bi.sql` | Sao lưu mốc, mở khóa phân công GVHD, tạo procedure `flow_phase` |
| `F01_giao_vien.xlsx` | B1 – Admin import giáo viên |
| `F02_gvhd_hoc_ky.xlsx` | B2 – TBM import GVHD của kỳ (có học hàm + hạn mức) |
| `F03_sinh_vien.xlsx` | B3 – TBM import sinh viên |
| `files/DeCuong_<mã>_<tên>.pdf` | Đề cương |
| `files/PhieuTheoDoi_<mã>_<tên>.pdf` | Phiếu theo dõi tiến độ (GVHD nộp) |
| `files/BaoCao_<mã>_<tên>.pdf` | Báo cáo Final |
| `files/64TTNT1_<mã>_<tên>.pdf` | Báo cáo kiểm tra trùng lặp hợp lệ, **12.5%** |
| `files/KTTL40_2251190002_TranMinhBao.pdf` | KTTL trùng **40%** (> 35%) |
| `files/KTTLSaiMa_2251190002_TranMinhBao.pdf` | KTTL ghi mã SV 2251190001 (sai SV) |
| `files/BaoCaoSuaSauBV_…pdf`, `files/GiaiTrinh_…pdf` | Hồ sơ sau bảo vệ |
| `files/DeCuongSaiTen.pdf` | Tên file không đúng dạng `A_B_C` |

Mọi file nộp phải đặt tên đúng 3 phần ngăn bởi `_` (VD `DeCuong_2251190001_NguyenHoangAn.pdf`), nếu không sẽ bị lỗi tên file.

---

## Bước 0 – Chuẩn bị (SQL)

```sql
SOURCE 00_reset_flow.sql;   -- lần đầu chạy cũng không sao
SOURCE 01_chuan_bi.sql;     -- tự gọi CALL flow_phase(1)
```

Kiểm tra: `GET /semester/current` trả học kỳ ONGOING, và cờ khóa phân công GVHD đã tắt.

## Bước 1 – Admin import giáo viên

Admin, `POST /teacher/import`, file `F01_giao_vien.xlsx`.

- Mong đợi: 6 dòng thêm thành công. GV01–05 trong trường, ngành AI01. GV06 ngoài trường, không có ngành.

## Bước 2 – TBM thêm GVHD vào kỳ

TBM AI01, `POST /semesters/{semesterId}/advisors/import-excel`, file `F02_gvhd_hoc_ky.xlsx`.

- Mong đợi: 6 GV vào danh sách GVHD của kỳ, học hàm và hạn mức đúng bảng trên (GV02 hạn mức 1).
- Cách khác: `POST /semesters/{semesterId}/advisors` với `teacherIds` + `maxStudentsPerTeacher`.

## Bước 3 – TBM import sinh viên

TBM AI01, `POST /student/import`, file `F03_sinh_vien.xlsx`.

- Mong đợi: 6 SV thêm thành công, mỗi SV có đề tài `IN_PROGRESS`, giai đoạn `STAGE_1_REGISTERING_ADVISOR`.
- Case phụ: TBM ngành khác (VD `truongnganh.httt@tlu.edu.vn`) import file này → lỗi phạm vi ngành.

## Bước 4 – SV đăng ký GVHD, GV duyệt (`CALL flow_phase(1);`)

SV: `POST /api/student/advisor-registrations` body `{ "teacherPublicId": "<publicId GV>", "topicName": "..." }`. Lấy `publicId` GV ở `GET /api/student/advisor-registrations/advisors`.
GV: `GET /api/teacher/advisor-registrations`, `PATCH /api/teacher/advisor-registrations/{publicId}/approve` hoặc `.../reject`.

Làm đúng thứ tự:

| # | Ai | Thao tác | Mong đợi |
| :--- | :--- | :--- | :--- |
| 4.1 | SV01 | Đăng ký GV01, tên "Xây dựng hệ thống gợi ý khóa học dựa trên học sâu" | Đơn `PENDING` |
| 4.2 | SV01 | Đăng ký thêm lần nữa | Lỗi: đã có đơn chưa bị từ chối |
| 4.3 | SV02 | Đăng ký GV01, **bỏ trống** tên đề tài | Đơn `PENDING` |
| 4.4 | SV03 | Đăng ký GV02, tên "Nhận dạng biển số xe bằng YOLOv8 trên thiết bị biên" | Đơn `PENDING`, GV02 đã đủ 1/1 |
| 4.5 | SV06 | Đăng ký GV02 | Lỗi: Giảng viên đã đủ chỉ tiêu hướng dẫn |
| 4.6 | SV06 | Đăng ký GV05, tên "Phân loại cảm xúc bình luận mạng xã hội" | Đơn `PENDING` |
| 4.7 | SV05 | Đăng ký GV06, tên "Chatbot tư vấn tuyển sinh sử dụng RAG" | Đơn `PENDING` |
| 4.8 | GV02 | Từ chối đơn của SV03 | Đơn `REJECTED`, GV02 trống chỉ tiêu |
| 4.9 | SV03 | Đăng ký GV03 (cùng tên đề tài) | Đơn `PENDING` |
| 4.10 | GV01 | Duyệt SV01, SV02 | `TEACHER_APPROVED` |
| 4.11 | GV03, GV05, GV06 | Duyệt SV03, SV06, SV05 | `TEACHER_APPROVED` |
| 4.12 | TBM | Thử chốt danh sách lúc này | Lỗi: đang trong thời gian đăng ký GVHD |

SV04 **không** đăng ký.

## Bước 5 – TBM phân công và chốt GVHD (`CALL flow_phase(2);`)

API: `/semesters/{semesterId}/advisor-assignments/...`

| # | Thao tác | Mong đợi |
| :--- | :--- | :--- |
| 5.1 | SV thử đăng ký GVHD | Lỗi: đợt đăng ký chưa mở hoặc đã hết hạn |
| 5.2 | `PUT /lock-status` `{ "isLocked": true }` | Lỗi: còn sinh viên chưa có GVHD (SV04) |
| 5.3 | `POST /assign` `{ "studentPublicIds": ["<SV04>"], "teacherPublicId": "<GV02>" }` | SV04 có GVHD GV02 (`ASSIGNED_BY_HOD`) |
| 5.4 | `PUT /students/{SV04}/co-supervisor` `{ "coTeacherPublicId": "<GV02>" }` | Lỗi: đồng HD trùng GVHD chính |
| 5.5 | `PUT /students/{SV04}/co-supervisor` `{ "coTeacherPublicId": "<GV06>" }` | SV04 có đồng HD GV06 |
| 5.6 | `PUT /lock-status` `{ "isLocked": true }` | Chốt thành công. Đơn `TEACHER_APPROVED` → `HOD_APPROVED`. 6 đề tài lên `STAGE_2_TOPIC_CONFIRMED` và có `lecturer_id`. SV/GV nhận thông báo |

## Bước 6 – Chốt tên đề tài + đề cương (`CALL flow_phase(3);`)

- SV chốt/đổi tên: `POST /topic/confirm-title` hoặc `/topic/change-title`, body `{ "newName": "..." }`. GVHD duyệt: `PUT /topic/title-request/{publicId}/review` `{ "decision": "APPROVED" }`.
- TBM phân công GV nhận xét: `POST /api/v1/assignments/commenting-lecturers/manual` `{ "commentingLecturerPublicId": "<GV>", "publicIds": ["<topic/student>"] }`.
- SV nộp đề cương: `POST /outline/submit` (multipart `file`, `submissionNote`).
- GV nhận xét chấm: `PUT /outline/{publicId}/review` `{ "decision": "APPROVED" | "REQUEST_CHANGES", "feedback": "..." }`.

| # | Ai | Thao tác | Mong đợi |
| :--- | :--- | :--- | :--- |
| 6.1 | SV02 | Chốt tên "Phát hiện tin giả tiếng Việt bằng mô hình PhoBERT" | Yêu cầu `PENDING` chờ GV01 |
| 6.2 | GV01 | Duyệt yêu cầu của SV02 | Đề tài SV02 có tên chính thức |
| 6.3 | SV04 | Chốt tên "Dự báo lưu lượng nước hồ chứa bằng mạng LSTM" | `PENDING` |
| 6.4 | GV06 (đồng HD) | Thử duyệt tên SV04 | Lỗi: GV đồng hướng dẫn chỉ có quyền xem |
| 6.5 | GV02 | Duyệt tên SV04 | Thành công |
| 6.6 | TBM | Gán GV01 làm GV nhận xét cho SV01 | Lỗi: trùng GVHD |
| 6.7 | TBM | Gán GV04 cho SV01, SV02, SV03; GV05 cho SV04, SV05 | Thành công. GV04, GV05 có role `COMMENTING_LECTURER` |
| 6.8 | SV01 | Nộp `DeCuongSaiTen.pdf` | Lỗi tên file |
| 6.9 | SV01–SV05 | Nộp `DeCuong_<mã>_<tên>.pdf` | Đề cương `PENDING` |
| 6.10 | GV04 | SV02: `REQUEST_CHANGES`, feedback "Bổ sung phần phương pháp" | Đề cương `REQUEST_CHANGES` |
| 6.11 | SV02 | Nộp lại đề cương | `PENDING` |
| 6.12 | GV04 | Duyệt `APPROVED` SV01, SV02, SV03 | Đề tài `STAGE_3_OUTLINE_APPROVED` |
| 6.13 | GV05 | Duyệt `APPROVED` SV04, SV05 | `STAGE_3_OUTLINE_APPROVED` |

SV06 **không** nộp đề cương.

## Bước 7 – Báo cáo Final (`CALL flow_phase(4);`)

Sau tối đa 5 phút: **SV06 bị đình chỉ** ("Không hoàn thành phê duyệt đề cương đúng hạn").

- GVHD nộp phiếu theo dõi: `POST /report/progress-report` (`topicPublicId`, `file`, `supervisorNote`).
- SV nộp báo cáo: `POST /report/submit` (`file`).
- GVHD thẩm định: `PUT /report/{publicId}/review` (multipart: `decision`, `feedback`, `plagiarismRate`, `plagiarismFile`).

| # | Ai | Thao tác | Mong đợi |
| :--- | :--- | :--- | :--- |
| 7.1 | SV06 | Nộp báo cáo | Lỗi: đề tài không ở trạng thái đang thực hiện |
| 7.2 | SV01–SV04 | Nộp `BaoCao_<mã>_<tên>.pdf` | Báo cáo `PENDING` |
| 7.3 | GV01 | Duyệt SV01 khi **chưa** nộp phiếu theo dõi | Lỗi: GVHD chưa nộp phiếu theo dõi |
| 7.4 | GV01, GV03, GV02 | Nộp `PhieuTheoDoi_<mã>_<tên>.pdf` cho SV01–04 | Thành công |
| 7.5 | GV06 | Nộp phiếu cho SV04 | Lỗi: đồng HD chỉ có quyền xem |
| 7.6 | GV01 | SV02: `APPROVED`, rate `40`, file `KTTL40_…` | Lỗi: tỉ lệ trùng lặp vượt quá 35% |
| 7.7 | GV01 | SV02: `APPROVED`, rate `12.5`, file `KTTLSaiMa_…` | Lỗi: mã SV trong báo cáo KTTL không khớp |
| 7.8 | GV01 | SV02: `APPROVED`, rate `10`, file `64TTNT1_2251190002_TranMinhBao.pdf` | Lỗi: tỉ lệ nhập không khớp file (12.5) |
| 7.9 | GVHD | SV01–SV04: `APPROVED`, rate `12.5`, file `64TTNT1_<mã>_<tên>.pdf` | Đề tài `STAGE_4_REPORT_APPROVED` |

SV05 **không** nộp báo cáo.

## Bước 8 – Hội đồng + phản biện (`CALL flow_phase(5);`)

Sau tối đa 5 phút: **SV05 bị đình chỉ** ("Không hoàn thành phê duyệt báo cáo đúng hạn").

TBM AI01:

| # | Thao tác | Mong đợi |
| :--- | :--- | :--- |
| 8.1 | `POST /defense-council/batch`: ngành AI01, `quantity: 1`, giờ bắt đầu/kết thúc bất kỳ (giờ kết thúc sau giờ bắt đầu) | Tạo "HD AI01 01" trạng thái `DRAFT` |
| 8.2 | `PUT /defense-council/{id}/member`: CT GV03, TK GV04, UV GV05, GV01, GV02 | Đủ 5 người → `PUBLISHED` |
| 8.3 | `POST /defense-council/{id}/assignment`: thêm SV01–SV04 | `ASSIGNED_TO_COUNCIL` |
| 8.4 | Thêm SV05 hoặc SV06 | Lỗi: đề tài chưa đủ điều kiện ra bảo vệ |

Thư ký GV04 (hoặc chủ tịch GV03) phân GVPB: `PUT /defense-assignment/{id}/examiner` `{ "councilMemberPublicId1": "...", "councilMemberPublicId2": "..." }`.

| # | Đề tài | GVPB | Mong đợi |
| :--- | :--- | :--- | :--- |
| 8.5 | SV04 | GV02 + GV05 | Lỗi: GVPB trùng GVHD |
| 8.6 | SV01, SV02 | GV04 + GV05 | Thành công |
| 8.7 | SV03 | GV04 + GV01 | Thành công |
| 8.8 | SV04 | GV05 + GV01 | Thành công |
| 8.9 | GV05 (ủy viên) | Thử phân GVPB | Lỗi: không có quyền (chỉ chủ tịch/thư ký) |

Mỗi GVPB (`GET /examiner-assignment/my`):

1. Lên lịch (chỉ có xếp lịch chung): `PUT /defense-council/{councilPublicId}/examiner-schedule` `{ "examinerAssignmentPublicIds": ["<id>", ...], "reviewDate": "<hôm nay>", "reviewStartTime": "08:00", "reviewEndTime": "09:00", "reviewLocation": "P.305 C1" }`. Ngày ngoài mốc GVPB → lỗi.
2. Chấm phiếu và bấm **Nộp**: `PUT /examiner-assignment/{id}/evaluation`. Phiếu nộp chính là bản nhận xét phản biện, không cần tải file riêng. Đạt cần ≥ 5.5 (cho khoảng 7–8 điểm).
3. Quyết định: `PATCH /examiner-assignment/{id}/decision` `{ "decision": "APPROVED" }`.

| Đề tài | Quyết định | Mong đợi |
| :--- | :--- | :--- |
| SV01, SV02, SV04 | Cả 2 GVPB `APPROVED` | `READY_FOR_DEFENSE`, `STAGE_5_REVIEW_PASSED` |
| SV03 | GV04 `APPROVED`, GV01 `REJECTED` | `FAILED_REVIEW`, không được ra bảo vệ |

GVHD chấm phiếu hướng dẫn (làm ở pha 5 hoặc 6): `GET /advisor-grade/topic` → `POST /advisor-grade/topic/{topicPublicId}/sheet` → `PUT` lưu nháp → `POST /advisor-grade/sheet/{id}/submit` (nhập đủ tiêu chí và nhận xét chung). Làm cho SV01, SV02 (GV01) và SV04 (GV02).

## Bước 9 – Bảo vệ (`CALL flow_phase(6);`)

Procedure tự kéo khung giờ của hội đồng AI01 về hôm nay.

| # | Ai | Thao tác | Mong đợi |
| :--- | :--- | :--- | :--- |
| 9.1 | GV05 | Thử chấm phản biện | Lỗi: hết hạn chấm phản biện |
| 9.2 | Thư ký GV04 | Xếp ca `PUT /defense-assignment/{id}/defense-slot`: SV01 ca 1, SV02 ca 2, SV04 ca 3, mỗi ca 30 phút từ giờ hiện tại, phòng "P.201 A2" | `SCHEDULED` |
| 9.3 | Thư ký GV04 | Xếp ca trùng giờ với ca 1 | Lỗi trùng giờ |
| 9.4 | GV03, GV04, GV05, GV01, GV02 | Chấm hội đồng `PUT /defense-assignment/{id}/council-evaluation` cho SV01, SV02, SV04 | Lưu điểm |
| 9.5 | Bất kỳ | `POST /defense-assignment/{id}/defense-score/trial` | Xem điểm thử theo QĐ1305 |
| 9.6 | Thư ký GV04 | Biên bản `PUT …/defense-minutes`: SV01 `revisionRequired: true`, `revisionRequirement: "Sửa chương 3"`; SV02, SV04 `false` | Lưu nháp |
| 9.7 | Thư ký GV04 | `PATCH …/defense-minutes/finalize` | Biên bản `FINALIZED`. SV01 có yêu cầu chỉnh sửa `REQUIRED` |
| 9.8 | Chủ tịch/thư ký | `POST /defense-assignment/{id}/completion` khi còn thành viên chưa chấm | Lỗi: điểm hội đồng chưa đủ |
| 9.9 | Chủ tịch/thư ký | Hoàn tất SV01, SV02, SV04 | `COMPLETED`, `STAGE_6_DEFENSE_COMPLETED` |
| 9.10 | SV01 | `GET /thesis-score/my-score` | Có điểm tổng kết |

## Bước 10 – Hoàn thiện sau bảo vệ (`CALL flow_phase(7);`)

| # | Ai | Thao tác | Mong đợi |
| :--- | :--- | :--- | :--- |
| 10.1 | SV01 | `GET /defense-revision/my` | Yêu cầu `REQUIRED` |
| 10.2 | SV01 | `POST /defense-revision/{id}/submission`: `revisedReportFile` = `BaoCaoSuaSauBV_…`, `explanationFile` = `GiaiTrinh_…` | `SUBMITTED` |
| 10.3 | Thư ký/chủ tịch | `GET /defense-council/{id}/defense-revision`, `PATCH /defense-revision/{id}/review` duyệt | `APPROVED` |

---

## Kết quả cuối

| SV | Trạng thái đề tài | Giai đoạn |
| :--- | :--- | :--- |
| 0001 | IN_PROGRESS | STAGE_6_DEFENSE_COMPLETED (đã nộp sửa) |
| 0002, 0004 | IN_PROGRESS | STAGE_6_DEFENSE_COMPLETED |
| 0003 | IN_PROGRESS | STAGE_4_REPORT_APPROVED (`FAILED_REVIEW`) |
| 0005 | DISQUALIFIED | STAGE_3_OUTLINE_APPROVED |
| 0006 | DISQUALIFIED | STAGE_2_TOPIC_CONFIRMED |

```sql
SELECT s.student_code, t.name, t.status, t.current_stage, t.disqualification_reason
FROM thesis_topic t JOIN student s ON s.id = t.student_id
WHERE s.student_code LIKE '225119000_' ORDER BY s.student_code;
```

## Khôi phục mốc thời hạn và cờ khóa ban đầu

```sql
SET @sem = (SELECT id FROM semester WHERE status = 'ONGOING' ORDER BY id LIMIT 1);
UPDATE semester_deadlines sd JOIN flow_backup_semester_deadlines b ON b.id = sd.id
SET sd.start_date = b.start_date, sd.end_date = b.end_date, sd.status = b.status;
-- Xóa mốc do flow_phase tạo thêm (không có trong bản sao lưu)
DELETE sd FROM semester_deadlines sd
LEFT JOIN flow_backup_semester_deadlines b ON b.id = sd.id
LEFT JOIN advisor_registration ar ON ar.deadline_id = sd.id
LEFT JOIN thesis_outline o ON o.deadline_id = sd.id
LEFT JOIN thesis_final_report r ON r.deadline_id = sd.id
WHERE sd.semester_id = @sem AND b.id IS NULL AND ar.id IS NULL AND o.id IS NULL AND r.id IS NULL;
UPDATE semester s JOIN flow_backup_semester b ON b.id = s.id
SET s.is_advisor_assignment_locked = b.is_advisor_assignment_locked,
    s.advisor_assignment_locked_at = b.advisor_assignment_locked_at,
    s.advisor_assignment_locked_by = b.advisor_assignment_locked_by;
DROP TABLE flow_backup_semester_deadlines, flow_backup_semester;
DROP PROCEDURE IF EXISTS flow_phase;
DROP PROCEDURE IF EXISTS flow_set_deadline;
```

> Nên chạy `00_reset_flow.sql` trước khi khôi phục, để không còn đơn/đề cương của bộ test trỏ tới mốc tạo thêm.
