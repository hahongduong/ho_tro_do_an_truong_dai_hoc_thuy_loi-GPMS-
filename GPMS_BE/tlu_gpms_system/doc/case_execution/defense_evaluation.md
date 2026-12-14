# Triển khai Bước 14 (Inter 3): Bảo vệ, Chấm điểm Hội đồng, Biên bản, Hoàn tất bảo vệ & Nộp lại báo cáo sau bảo vệ

Tài liệu đặc tả: [inter_3.md](../work_flow/inter_3.md) – mục III Bước 14 (Pha 1, 1b, 1c, 2, 3, 3b), mục IV, mục V.
Tài liệu này mô tả **những gì đã code** và các quyết định nghiệp vụ đã chốt khi triển khai.

---

## 0. Quyết định nghiệp vụ đã chốt

| # | Nội dung | Giá trị chốt |
|---|---|---|
| 1 | Điểm đạt | `PASS_SCORE = 5.5`, đặt duy nhất ở `ScoreConstants`; **Bước 12 cũng đổi từ 5 sang 5.5** (dùng chung hằng số) |
| 2 | Hội đồng | Cố định 5 thành viên (1 `CHAIRPERSON`, 1 `SECRETARY`, 3 `COUNCIL_MEMBER`), cả 5 chấm phiếu `COUNCIL`. Thành viên chưa nộp phiếu coi như **vắng** (không tính điểm); cần **tối thiểu 3 phiếu** mới tính điểm và Hoàn tất bảo vệ (1 người vắng → 7 điểm) |
| 3 | Điểm lệch (cập nhật 20/11/2026) | Lệch **>= 1.5** **chỉ cảnh báo, KHÔNG loại điểm**: điểm lệch vẫn được tính. Xét HĐ (so với TB 5 HĐ) → PB (so với TB 5 HĐ) → HD (so với TB gộp PB + HĐ). Trung bình so sánh dùng `BigDecimal` **không làm tròn**; điểm lưu / hiển thị `round1` HALF_UP |
| 4 | Điểm cá nhân đưa vào xét | `EvaluationSheet.totalScore` (chưa làm tròn, giống Bước 12). Đề tài có GV đồng hướng dẫn: **mỗi GVHD 1 phiếu `ADVISOR`**, điểm GVHD = **TB 2 phiếu, tính là 1 điểm cá nhân** (pool tối đa 8 điểm); Điểm Hướng dẫn hiển thị = `round1(TB 2 phiếu)` |
| 5 | `councilScore` / `finalScore` | `councilScore = round1(TB điểm HĐ đã nộp, 3 - 5)`; `finalScore = round1(TB mọi điểm cá nhân: GVHD (TB nếu có 2) + 2 GVPB + 3 - 5 HĐ)`, **luôn tính** khi đủ phiếu. **ĐẠT** khi `councilScore >= 5.5` **và** `finalScore >= 5.5`, ngược lại KHÔNG ĐẠT (vẫn lưu `finalScore`) |
| 6 | `examinerScore` | Không bị Bước 14 ghi đè |
| 7 | Xử lý điểm lệch | Bảng điểm hiện cảnh báo (`deviated`, `hasDeviation`). Chủ tịch / Thư ký có **bảng thử điểm** (`POST /defense-assignment/{id}/defense-score/trial`, chỉ tính, không lưu). Người chấm (HĐ, GVHD, GVPB) **tự sửa và nộp lại phiếu của mình** tới khi Chủ tịch bấm Hoàn tất bảo vệ. Không chặn Hoàn tất (bỏ `DEFENSE_SCORE_GROUP_ALL_INVALID`) |
| 8 | Chấm / sửa phiếu `COUNCIL` (cập nhật 30/11/2026) | Mở **theo ca**: từ giờ bắt đầu ca (`defense_session`) chứa sinh viên, mọi sinh viên cùng ca mở cùng lúc (SV phải `SCHEDULED` và thuộc 1 ca; chưa thuộc ca → `DEFENSE_SLOT_NOT_SCHEDULED` 3144; ca chưa bắt đầu → `DEFENSE_GRADING_NOT_STARTED` 3215) **tới khi Chủ tịch / Thư ký Hoàn tất** (`COMPLETED`). Không phụ thuộc mốc `TO_CHUC_HOI_DONG_BAO_VE`. Được sửa / nộp lại (kể cả đã `SUBMITTED`) trong khoảng đó; mỗi lần lưu chạy lại Pha 1b |
| 8a | Rubric theo loại phiếu | Phiếu hướng dẫn dùng rubric hướng dẫn (`semester.advisorTemplate`), phiếu phản biện dùng rubric phản biện (`semester.examinerTemplate`), phiếu Hội đồng dùng rubric bảo vệ (`semester.councilTemplate`) |
| 8b | Sửa phiếu `EXAMINER` / `ADVISOR` trong buổi bảo vệ | GVPB: khi SV đã xếp ca (`SCHEDULED`), trong mốc `TO_CHUC_HOI_DONG_BAO_VE`, chưa Hoàn tất → chỉ sửa điểm / nhận xét và **nộp lại** (không lưu nháp, không đổi quyết định / câu hỏi / file; sai → `EXAMINER_DEFENSE_EDIT_INVALID` 3180); cập nhật `examinerScore` rồi tính lại Pha 1b. GVHD: luồng `/report/advisor-evaluation` mở thêm trong mốc `TO_CHUC_HOI_DONG_BAO_VE`; luồng `/advisor-grade` khóa sau `endDate` mốc này |
| 9 | Không đạt khi bảo vệ (`councilScore < 5.5` hoặc `finalScore < 5.5`) | `thesisTopic.status = DISQUALIFIED`, giữ `STAGE_5_REVIEW_PASSED`, `disqualificationReason = "Điểm trung bình Hội đồng dưới trung bình"` |
| 10 | Điểm GVHD | **Thêm API cho GVHD chấm phiếu `ADVISOR`** (trước đây chưa có). GVHD chính **và GV đồng hướng dẫn** (mỗi người 1 phiếu), trong mốc `NOP_BAO_CAO_VA_PHIEU_THEO_DOI` (cùng hạn Phiếu theo dõi tiến độ) |
| 11 | Xem điểm realtime | CT, TK, TBM đúng ngành, ADMIN: thấy điểm mọi phiếu `SUBMITTED`. Ủy viên: điểm của mình + trạng thái người khác, thấy toàn bộ khi đủ 5/5 `SUBMITTED`. Phiếu `DRAFT` chỉ hiện trạng thái. Sinh viên KHÔNG xem |
| 12 | Nộp lại báo cáo | Người duyệt: Thư ký, Chủ tịch. File báo cáo đã sửa bắt buộc, file giải trình tùy chọn. Quá hạn → `OVERDUE`, GIỮ điểm, đề tài giữ `IN_PROGRESS`. Mốc chung được gia hạn thì bản `OVERDUE` tự mở lại (từng bị trả lại → `RETURNED`, chưa → `REQUIRED`) và sinh viên nộp được ngay. Không có hạn riêng cho từng bản: bị trả lại sau hạn thì chỉ nộp lại được khi mốc chung được gia hạn |
| 13 | Thông báo nộp lại | Hệ thống + email; nhắc hạn trước 3 ngày và 1 ngày; kỳ chưa cấu hình mốc → ghi "sẽ được thông báo sau", **job quét gửi lại** khi TBM cấu hình mốc (cờ `deadlineNotified`) |
| 14 | Permission | Dùng lại permission có sẵn + thêm `COMPLETE_DEFENSE`, `REVIEW_DEFENSE_REVISION` (xem mục 4) |

---

## 1. Kiến trúc & luồng tổng quát

```mermaid
flowchart TD
    subgraph P0["GĐ4 – GVHD chính chấm phiếu ADVISOR (PUT /report/advisor-evaluation/{topicId})"]
        A1["Trong mốc NOP_BAO_CAO_VA_PHIEU_THEO_DOI"] --> A2["EvaluationSheetService.saveSheet(ADVISOR)"]
        A2 --> A3["advisorScore = round1(total) hoặc null nếu nháp"]
        A3 --> A4["DefenseEvaluationService.recalculateByTopicId (nếu đã gán HĐ)"]
    end

    subgraph P1["Pha 1 + 1b – Thành viên HĐ chấm phiếu COUNCIL"]
        B1["GRADE_COUNCIL + HĐ PUBLISHED + STAGE_5 + SCHEDULED + thuộc 1 ca + ca đã bắt đầu + chưa COMPLETED"] --> B2["EvaluationSheetService.saveSheet(COUNCIL)"]
        B2 --> B3["DefenseScoreSnapshotService.recalculate"]
        B3 --> B4["DefenseScoreCalculator: HĐ → PB → HD"]
        B4 --> B5["Lưu validForFinal / deviation từng phiếu + councilScore / finalScore"]
        B2 -. "EvaluationSheetChangedEvent" .-> B6["AFTER_COMMIT: đẩy bảng điểm WebSocket"]
    end

    subgraph P2["Pha 2 – Thư ký ghi & chốt biên bản"]
        C1["PUT defense-minutes (nháp)"] --> C2["PATCH defense-minutes/finalize"]
        C2 --> C3{"Đủ 3 nội dung + revisionRequired đã chọn + (true ⇒ có nội dung yêu cầu)?"}
        C3 -- "Có" --> C4["FINALIZED (khóa sửa)"]
    end

    subgraph P3["Pha 3 – CT/TK Hoàn tất bảo vệ (POST completion)"]
        D1["recalculate"] --> D2{"5/5 COUNCIL SUBMITTED, đủ advisor/examiner/council(/final), biên bản FINALIZED? (điểm lệch chỉ cảnh báo)"}
        D2 -- "Có" --> D3["defenseStatus = COMPLETED"]
        D3 --> D4{"councilScore >= 5.5 và finalScore >= 5.5?"}
        D4 -- "Đạt, không sửa" --> D5["STAGE_6, topic COMPLETED"]
        D4 -- "Đạt, phải sửa" --> D6["STAGE_6, giữ IN_PROGRESS, tạo DefenseRevision REQUIRED"]
        D4 -- "Không đạt" --> D7["Giữ STAGE_5, topic DISQUALIFIED"]
        D3 --> D8["Mọi SV COMPLETED/FAILED_REVIEW ⇒ council COMPLETED"]
    end

    subgraph P3b["Pha 3b – Nộp lại báo cáo sau bảo vệ"]
        E1["REQUIRED / RETURNED"] -- "SV nộp trong mốc HOAN_THIEN_HO_SO_SAU_BAO_VE" --> E2["SUBMITTED"]
        E2 -- "TK/CT duyệt" --> E3["APPROVED ⇒ topic COMPLETED"]
        E2 -- "TK/CT trả lại (bắt buộc lý do)" --> E1
        E1 -- "Job: hết mốc" --> E4["OVERDUE (giữ điểm, giữ IN_PROGRESS)"]
        E4 -- "Mốc được gia hạn: job mở lại / SV nộp" --> E1
    end

    D6 --> E1
```

Nguyên tắc modular monolith được giữ: feature `defense` chỉ gọi `EvaluationSheetService` (score_config), `ThesisTopicService` (outline), `DeadlineCheckService`, `NotificationService`, `AccountQueryService`… không inject Repository của feature khác. Feature `report` gọi `DefenseEvaluationService.recalculateByTopicId` (không có chiều ngược lại).

---

## 2. Pha 1b – Lớp tính toán `DefenseScoreCalculator`

File: `features/defense/service/helper/DefenseScoreCalculator.java` (class `final`, method `static`, không phụ thuộc Spring).

- **Đầu vào:** điểm từng GVHD (GVHD chính, rồi GV đồng hướng dẫn nếu có), điểm 2 GVPB (theo thứ tự 1, 2), 5 điểm HĐ. Thiếu bất kỳ điểm nào → `complete = false`, `result = PENDING`, không xét.
- **Cảnh báo lệch (không loại điểm):** Bước 1 điểm HĐ so với TB 5 HĐ; Bước 2 điểm PB so với TB 5 HĐ; Bước 3 điểm GVHD so với TB gộp từng điểm PB + HĐ. Lệch `>= 1.5` → `deviated = true`.
- **Kết quả:** `councilScore = round1(TB 5 HĐ)`; `finalScore = round1(TB mọi điểm cá nhân)`; `PASSED` khi cả 2 `>= 5.5`, ngược lại `FAILED` (vẫn có `finalScore`).
- Phép chia dùng `MathContext.DECIMAL128` (không làm tròn về 1 chữ số).
- **Ví dụ** (HĐ 8, 8, 9, 8, 6 / PB 7, 5.6 / HD 8): HĐ 6 và PB 5.6 bị cảnh báo nhưng vẫn tính; `councilScore = 7.8`; `finalScore = round1(59.6 / 8) = 7.5`; ĐẠT.

`DefenseScoreSnapshotService` (`load` / `recalculate`) gom dữ liệu: 5 thành viên hiện tại của HĐ (CT → TK → UV), 2 suất phản biện, phiếu `ADVISOR` của từng GVHD hiện tại; chỉ phiếu `SUBMITTED` của người **hiện tại** được tính. `recalculate` lưu `validForFinal` (= không lệch; `false` chỉ là cảnh báo) / `deviation` từng phiếu (chưa đủ dữ liệu thì xóa kết quả cũ) và `councilScore` / `finalScore` vào `thesis_score`.

**Bảng thử điểm** (`DefenseEvaluationService.trialScore`): Chủ tịch / Thư ký (`VIEW_COUNCIL_FINAL_SCORES`) gửi `{advisorScores, examinerScores, councilScores}` (đúng số GVHD của đề tài, 2 PB, 5 HĐ, mỗi điểm 0 - 10, sai → `DEFENSE_TRIAL_SCORE_INVALID` 3181); trả điểm HD / PB / HĐ / Tổng kết, Đạt / Không đạt và cảnh báo lệch từng điểm. Không ghi DB.

---

## 3. Thay đổi dữ liệu (ddl-auto=update tự thêm cột / bảng)

| Bảng | Thay đổi |
|---|---|
| `evaluation_sheet` | + `valid_for_final` (Boolean, null = chưa xét), `deviation` DECIMAL(8,5) |
| `defense_minutes` | + `revision_required` (Boolean), `revision_requirement` (TEXT) |
| `defense_revision` (mới) | 1-1 `defense_assignment`; `requirement`, file báo cáo đã sửa / giải trình (url, tên, publicId Cloudinary), `student_note`, `status` (`RevisionStatus`), `submitted_at`, `reviewed_by`, `reviewed_at`, `review_note`, `last_reminder_type` (`D3`/`D1`), `deadline_notified`, `created_at`, `updated_at` |
| `defense_revision_history` (mới) | Mỗi lần SV nộp 1 dòng: file, ghi chú, `status` (SUBMITTED → APPROVED/RETURNED khi duyệt), người duyệt, lý do, `created_at`, `updated_at` |

Enum mới (`features/defense/enums/`): `RevisionStatus` (REQUIRED, SUBMITTED, APPROVED, RETURNED, OVERDUE), `RevisionReminderType`, `DefenseScoreResult`, `DefenseScoreGroup`, `ScoreEntryStatus`, `ScoreBoardAccess`.

---

## 4. Phân quyền

`@PreAuthorize` ở ServiceImpl chỉ chặn mức "là giảng viên" (`TEACHER_ROLES`) hoặc `hasRole('STUDENT')`; quyền thật trong Hội đồng kiểm tra qua `CouncilPermissionService.requirePermission(council, teacher, PERMISSION)` (vai trò trong `defense_council_member` → `role_permission`).

| Permission | Vai trò | Dùng cho |
|---|---|---|
| `GRADE_COUNCIL` (có sẵn) | CT, TK, UV | Chấm phiếu `COUNCIL` |
| `VIEW_COUNCIL_FINAL_SCORES` (có sẵn) | CT, TK | Xem bảng điểm đầy đủ (không có → Ủy viên xem giới hạn) |
| `VIEW_MINUTES` (có sẵn, **thêm cho CT**) | CT, TK | Xem biên bản |
| `CREATE_MINUTES`, `UPDATE_MINUTES` (có sẵn) | TK | Lập / sửa / chốt biên bản |
| `COMPLETE_DEFENSE` (**mới**) | CT, TK | Hoàn tất bảo vệ |
| `REVIEW_DEFENSE_REVISION` (**mới**) | CT, TK | Xem danh sách & duyệt bản sửa |

Đã cập nhật `DB_UPDATE/data_role_permissions.txt`: thêm 2 permission mới, cấp cho CHAIRPERSON (SECRETARY sao chép quyền của CHAIRPERSON nên bỏ dòng `('SECRETARY','VIEW_MINUTES')` riêng để không trùng khóa), và **mục 6 – migration (`INSERT IGNORE`) cho DB đang chạy**.

TBM đúng ngành (`MajorScopeResolver`) và ADMIN: xem bảng điểm đầy đủ, xem danh sách / chi tiết nộp lại báo cáo (chỉ xem, không duyệt trừ khi là CT/TK của HĐ đó).

---

## 5. API mới

| Method | URL | Quyền | Mô tả |
|---|---|---|---|
| GET | `/report/advisor-evaluation/my?semesterPublicId=` | GVHD chính | Đề tài mình hướng dẫn chính + trạng thái phiếu, `advisorScore` |
| GET | `/report/advisor-evaluation/{topicPublicId}` | GVHD chính | Form chấm phiếu `ADVISOR` |
| PUT | `/report/advisor-evaluation/{topicPublicId}` | GVHD chính, trong mốc | Lưu nháp / nộp phiếu `ADVISOR` |
| GET | `/defense-assignment/{id}/council-evaluation` | `GRADE_COUNCIL` | Form chấm phiếu `COUNCIL` |
| PUT | `/defense-assignment/{id}/council-evaluation` | `GRADE_COUNCIL`, trong mốc | Lưu nháp / nộp phiếu `COUNCIL` + Pha 1b |
| GET | `/defense-score/{id}` | Thành viên HĐ, TBM đúng ngành, ADMIN | Snapshot bảng điểm (cùng payload WebSocket) |
| GET | `/defense-assignment/{id}/defense-minutes` | `VIEW_MINUTES` | Xem biên bản (+ cờ `editable`) |
| PUT | `/defense-assignment/{id}/defense-minutes` | `CREATE_MINUTES` / `UPDATE_MINUTES` | Lưu nháp biên bản |
| PATCH | `/defense-assignment/{id}/defense-minutes/finalize` | `UPDATE_MINUTES` | Chốt biên bản |
| POST | `/defense-assignment/{id}/completion` | `COMPLETE_DEFENSE` | Hoàn tất bảo vệ |
| GET | `/defense-revision/my?semesterId=` | `STUDENT` | Yêu cầu nộp lại của mình (banner) |
| POST (multipart) | `/defense-revision/{id}/submission` | `STUDENT` chủ đề tài | Parts `revisedReportFile` (bắt buộc), `explanationFile` (tùy chọn), param `studentNote` |
| GET | `/defense-council/{councilId}/defense-revision` | `REVIEW_DEFENSE_REVISION` / TBM / ADMIN | Kết quả bảo vệ + cột "Chỉnh sửa sau bảo vệ" (`revisionStatus = null` = Không yêu cầu) |
| GET | `/defense-revision/{id}` | `REVIEW_DEFENSE_REVISION` / TBM / ADMIN | Chi tiết + lịch sử nộp |
| PATCH | `/defense-revision/{id}/review` | `REVIEW_DEFENSE_REVISION` | Body `{decision: APPROVED \| RETURNED, reviewNote}` |

Mọi API trả `APIResponse` (`code = 1000`); API ghi trả `message` tiếng Việt.

---

## 6. Pha 1c – Bảng điểm realtime (WebSocket STOMP)

- Thêm `spring-boot-starter-websocket`; cấu hình ở `configuration/websocket/`:
  - `WebSocketConfig`: endpoint `/ws` (origin như CORS), simple broker `/topic`, `/queue`, user prefix `/user`.
  - `AccessTokenHandshakeInterceptor`: chép cookie `access_token` vào session attributes lúc handshake.
  - `WebSocketAuthChannelInterceptor`:
    - `CONNECT`: đọc `Authorization: Bearer` hoặc cookie, decode bằng `CustomJwtDecoder` (có blacklist), Principal = `account.id`. Sai / hết hạn → ERROR frame.
    - `SUBSCRIBE`: chỉ cho `/topic/defense-score/{id}` (FULL hoặc LIMITED) và `/user/queue/defense-score/{id}` (chỉ FULL); quyền kiểm tra bằng `DefenseScoreBoardService.resolveAccess` (đặt tạm SecurityContext).
    - `SEND`: từ chối (nhập điểm vẫn qua REST).
- `SecurityConfiguration`: `permitAll` cho `/ws`, `/ws/**` và `BearerTokenResolver` bỏ qua `/ws` (tránh 401 khi cookie hết hạn trước khi tới STOMP).
- Phát sự kiện: `EvaluationSheetService.saveSheet` publish `EvaluationSheetChangedEvent(topicId, type)`; `DefenseEventListener` nghe `AFTER_COMMIT` → `DefenseScoreBoardService.broadcastByTopicId` (transaction `REQUIRES_NEW` readOnly) gửi:
  - topic chung: bản ẩn điểm theo quy tắc Ủy viên (đủ 5/5 phiếu HĐ hoặc bảo vệ đã hoàn tất thì hiện toàn bộ);
  - `/user/queue/...`: bản đầy đủ cho từng user đang subscribe kênh riêng.
- Payload `DefenseScoreBoardResponse` theo mẫu inter_3.md, bổ sung: `defenseStatus`, `allInvalidGroup`, `scoreHidden`, và trên mỗi dòng `invalidStep` (Bước 1/2/3), `mine`. `version` tăng dần theo từng SV (giữ trong bộ nhớ).
- **Lưu ý:**
  - Simple broker chỉ đúng khi BE chạy 1 instance.
  - Trên topic chung Ủy viên không thấy cả điểm của chính mình; điểm của mình xem qua REST GET hoặc form chấm.
  - Token không được kiểm tra lại sau khi đã CONNECT.

Luồng FE đề xuất: mở màn → `GET /defense-score/{id}` → kết nối `/ws` → subscribe topic (và `/user/queue/...` nếu là CT/TK/TBM/ADMIN) → bỏ qua bản tin có `version` nhỏ hơn bản đang giữ; mất kết nối thì gọi lại GET rồi subscribe lại.

---

## 7. Pha 3b – Thông báo & job

Thông báo gửi **sau commit** (`DefenseEventListener` `AFTER_COMMIT` → `DefenseNotificationService`, transaction `REQUIRES_NEW`). Lỗi gửi mail chỉ log WARN (không log email), không rollback thao tác gốc.

> **Email đang TẠM DỪNG** (chức năng email sẽ phát triển sau): cờ `gpms.defense.mail-enabled` mặc định `false`
> nên hiện chỉ gửi thông báo trong hệ thống (cột "Email" ở bảng dưới chưa có hiệu lực).
> Khi chức năng email sẵn sàng, thêm `gpms.defense.mail-enabled=true` vào cấu hình là bật lại, không cần sửa code.

| Sự kiện | Người nhận | Kênh |
|---|---|---|
| Hoàn tất bảo vệ – Đạt, không sửa / Không đạt | SV, GVHD (+ đồng GVHD) | Hệ thống |
| Hoàn tất bảo vệ – phải sửa (`REQUIRED`) / TBM mới cấu hình mốc (`DEADLINE_ANNOUNCED`) | SV (hệ thống + email theo mẫu inter_3.md); GVHD (hệ thống) | Hệ thống + Email |
| Nhắc hạn D3 / D1 | SV | Hệ thống + Email |
| SV nộp bản sửa | Thư ký, GVHD | Hệ thống |
| Trả lại | SV, GVHD | Hệ thống + Email |
| Duyệt | SV, GVHD | Hệ thống |
| Quá hạn | SV, GVHD, TBM | Hệ thống + Email |

Job `configuration/schedule/DefenseRevisionSchedule` (mỗi 30 phút) → `DefenseRevisionService.processRevisionDeadlines()` với các revision `REQUIRED` / `RETURNED`:
1. Kỳ chưa cấu hình mốc → bỏ qua.
2. Hết mốc → `OVERDUE` + thông báo.
3. `deadlineNotified = false` → gửi lại thông báo có hạn nộp, bật cờ (đồng thời đánh dấu mốc nhắc hiện tại để không gửi trùng).
4. Còn `<= 1 ngày` và chưa nhắc D1 → nhắc D1; còn `<= 3 ngày` và chưa nhắc lần nào → nhắc D3.

`lastReminderType` không reset khi SV nộp lại: mỗi mốc D3 / D1 chỉ nhắc 1 lần cho cả vòng đời yêu cầu.

---

## 8. ErrorCode mới

| Mã | Key | HTTP |
|---|---|---|
| 3147 | `COUNCIL_TEMPLATE_NOT_CONFIGURED` | 409 |
| 3148 | `ADVISOR_TEMPLATE_NOT_CONFIGURED` | 409 |
| 3149 | `DEFENSE_EVALUATION_NOT_ALLOWED` | 409 |
| 3150 | `DEFENSE_MINUTES_NOT_FOUND` | 404 |
| 3151 | `DEFENSE_MINUTES_FINALIZED` | 409 |
| 3152 | `DEFENSE_MINUTES_INCOMPLETE` | 400 |
| 3153 | `DEFENSE_REVISION_FLAG_REQUIRED` | 400 |
| 3154 | `DEFENSE_REVISION_REQUIREMENT_REQUIRED` | 400 |
| 3155 | `DEFENSE_MINUTES_NOT_FINALIZED` | 409 |
| 3156 | `DEFENSE_COUNCIL_SCORE_INCOMPLETE` | 409 |
| 3157 | `DEFENSE_SCORE_INCOMPLETE` | 409 |
| 3159 | `NOT_MAIN_SUPERVISOR` | 403 |
| 3160 | `ADVISOR_EVALUATION_NOT_ALLOWED` | 409 |
| 3161 | `ADVISOR_EVALUATION_DEADLINE_CLOSED` | 409 |
| 3162 | `DEFENSE_REVISION_NOT_FOUND` | 404 |
| 3163 | `DEFENSE_REVISION_SUBMIT_NOT_ALLOWED` | 409 |
| 3180 | `EXAMINER_DEFENSE_EDIT_INVALID` | 400 |
| 3181 | `DEFENSE_TRIAL_SCORE_INVALID` | 400 |
| 3164 | `DEFENSE_REVISION_REVIEW_NOT_ALLOWED` | 409 |
| 3165 | `DEFENSE_REVISION_DECISION_INVALID` | 400 (cũng là key `@NotNull` của `decision`) |
| 3166 | `DEFENSE_REVISION_REVIEW_NOTE_REQUIRED` | 400 |

Lỗi file upload nộp lại báo cáo dùng lại `REPORT_FILE_EMPTY` / `REPORT_FILE_INVALID_FORMAT` / `REPORT_FILE_TOO_LARGE` (PDF/DOC/DOCX, < 10MB). Mốc thời gian dùng lỗi sẵn có của `DeadlineCheckService`.

> Lỗi có từ trước, chưa sửa: `COUNCIL_PERMISSION_DENIED` và `COUNCIL_QUANTITY_NOT_GREATER_THAN_EXISTING` cùng mã 3146.

---

## 9. Danh sách file

**Tạo mới**
- `features/score_config/constant/ScoreConstants.java`, `features/score_config/event/EvaluationSheetChangedEvent.java`
- `features/defense/service/helper/`: `DefenseScoreCalculator`, `DefenseScoreSnapshot`, `DefenseScoreBoardAssembler`
- `features/defense/service/`: `DefenseEvaluationService`, `DefenseScoreSnapshotService`, `DefenseScoreBoardService`, `DefenseRevisionService`, `DefenseNotificationService` (+ `impl/`)
- `features/defense/controller/`: `DefenseEvaluationController`, `DefenseRevisionController`
- `features/defense/entity/`: `DefenseRevision`, `DefenseRevisionHistory`; `repository/`: `DefenseMinutesRepository`, `DefenseRevisionRepository`, `DefenseRevisionHistoryRepository`
- `features/defense/event/`: `DefenseCompletedEvent`, `DefenseRevisionEvent`, `DefenseEventListener`
- `features/defense/dto/`: `CouncilEvaluationRequest`, `DefenseMinutesRequest`, `DefenseRevisionReviewRequest`, `CouncilEvaluationResponse`, `DefenseMinutesResponse`, `DefenseScoreBoardResponse`, `DefenseScoreEntryResponse`, `DefenseRevisionResponse`, `DefenseRevisionHistoryResponse`, `CouncilRevisionItemResponse`
- `features/report/`: `AdvisorEvaluationService` (+ impl), `AdvisorEvaluationController`, `AdvisorEvaluationRequest`, `AdvisorEvaluationResponse`
- `configuration/websocket/`: `WebSocketConfig`, `WebSocketAuthChannelInterceptor`, `AccessTokenHandshakeInterceptor`
- `configuration/schedule/DefenseRevisionSchedule.java`
- Test: `src/test/.../features/defense/service/helper/DefenseScoreCalculatorTest.java`

**Sửa**
- `pom.xml` (websocket), `ErrorCode`, `SecurityConfiguration`
- `EvaluationSheet` (2 cột), `ThesisScore` (javadoc), `EvaluationSheetRepository`, `EvaluationSheetService` (+ impl: `updateAdvisorScore`, `updateDefenseResult`, `updateSheetValidity`, `clearSheetValidity`, publish event)
- `DefenseMinutes` (2 cột), `DefenseAssignmentRepository` (`findByIdWithTopicDetails`), `CouncilPermissionService` (hằng số permission)
- `ExaminerReviewServiceImpl` (PASS_SCORE dùng chung 5.5)
- `DB_UPDATE/data_role_permissions.txt`

---

## 10. Kiểm tra

- `.\mvnw.cmd clean compile` (JDK 17): thành công.
- Unit test chuẩn UTC (`DefenseScoreCalculatorTest`, cập nhật 20/11/2026 theo luật chỉ cảnh báo lệch): **12/12 Passed**.

| ID | Type | Tình huống | Kỳ vọng |
|---|---|---|---|
| UTC515 | Normal | Ví dụ inter_3.md: HĐ 8,8,9,8,6 / PB 7, 5.6 / HD 8 | HĐ 6, PB 5.6 bị cảnh báo nhưng vẫn tính; councilScore 7.8; finalScore 7.5; PASSED |
| UTC516 | Boundary | PB lệch đúng 1.5 | Cảnh báo, vẫn tính; finalScore 7.8 |
| UTC517 | Boundary | PB lệch 1.49 | Không cảnh báo; finalScore 7.8 |
| UTC518 | Normal | TB HĐ 5.2 | FAILED, finalScore 5.4 (vẫn tính) |
| UTC519 | Boundary | Mọi điểm 5.45 → làm tròn 5.5 | PASSED |
| UTC520 | Abnormal | TB HĐ 6 nhưng finalScore 4.9 | FAILED |
| UTC521 | Abnormal | Cả 5 HĐ lệch | Vẫn tính: councilScore 4.0, finalScore 5.3, FAILED |
| UTC522 | Normal | 1 thành viên HĐ vắng (4/5 phiếu) | Tính 7 điểm; finalScore 7.7; PASSED |
| UTC636 | Boundary | Mới 2 phiếu HĐ (< 3) | PENDING, không xét |
| UTC523 | Normal | GVHD lệch ≈ 2.29 | Cảnh báo, vẫn tính; finalScore 8.0 |
| UTC634 | Normal | 2 GVHD (8, 6) | Điểm GVHD = TB 7, tính 1 điểm → 8 điểm; finalScore 7.6 |
| UTC635 | Boundary | GV đồng HD chưa nộp | PENDING |

- **Chưa kiểm tra end-to-end** (cần MySQL + cấu hình): REST, WebSocket (CONNECT / SUBSCRIBE / broadcast), gửi mail, job. Khi test tay nên đi theo thứ tự: chạy mục 6 file permission → GVHD chấm ADVISOR → 2 GVPB chấm (Bước 12) → xếp ca (Bước 13) → 5 thành viên chấm COUNCIL (xem bảng điểm realtime ở 2 tài khoản CT và UV) → Thư ký chốt biên bản → Hoàn tất bảo vệ → SV nộp lại → TK duyệt / trả lại.
