# CHI TIẾT QUY TRÌNH & ĐẶC TẢ SERVICE: GIAI ĐOẠN 5 & GIAI ĐOẠN 6 (HỘI ĐỒNG, PHẢN BIỆN & BẢO VỆ ĐỒ ÁN)

> Tài liệu này đặc tả chi tiết mô hình dữ liệu (Entity) và luồng xử lý Service cho **Giai đoạn 5 (Bước 11–12)** và **Giai đoạn 6 (Bước 13–14)**, đồng bộ hoàn toàn với [Tong_Quan_3GDoan.md](Tong_Quan_3GDoan.md), [CauHinhRubikDiem.md](../screen/CauHinhRubikDiem.md) và [Project_Context.md](../Project_Context.md).

---

## I. QUY TẮC CỐT LÕI & QUYỀN HẠN TRONG GIAI ĐOẠN 5 – 6

1. **Phân quyền theo Ngành & theo từng Hội đồng:**
   * **Trưởng ngành (`HEAD_OF_MAJOR`):** Quản lý toàn bộ trong phạm vi ngành phụ trách (`MajorScopeResolver`): tạo Hội đồng, **ấn định lịch bảo vệ tổng thể của Hội đồng** (`defenseStartTime`, `defenseEndTime`, `location`), phân công thành viên, gán sinh viên cùng ngành vào Hội đồng và công bố Hội đồng (BR-09). Lịch bảo vệ chung này do TBM quyết định, Chủ tịch / Thư ký không có quyền thay đổi.
   * **Chủ tịch (`CHAIRPERSON`) & Thư ký (`SECRETARY`):** Quyền gắn **động theo từng Hội đồng** qua bảng `defense_council_member`, không dựa vào role tĩnh toàn hệ thống. Chủ tịch/Thư ký của Hội đồng nào chỉ thao tác được với sinh viên thuộc **đúng Hội đồng đó** (phân công 2 GVPB theo BR-06, **tạo lịch chi tiết ca bảo vệ cho sinh viên** trong khung giờ do TBM quy định theo BR-10, bấm hoàn tất bảo vệ). Chủ tịch / Thư ký **tuyệt đối không có quyền thay đổi lịch bảo vệ tổng thể do TBM đã sắp đặt**. Riêng **Thư ký** là người ghi và chốt biên bản bảo vệ.
   * **Giảng viên hướng dẫn làm thành viên Hội đồng:** GVHD (chính hoặc phụ) **được phép** nằm trong Hội đồng có chứa sinh viên mình hướng dẫn. Khi bảo vệ, cả 5 thành viên (bao gồm GVHD) đều chấm phiếu `COUNCIL` độc lập; riêng ở bước phân công Phản biện vẫn cấm chọn GVHD chính & phụ (BR-06).
2. **Đủ 5 thành viên & Đủ 5/5 phiếu Hội đồng:**
   * Khi TBM bấm **Công bố Hội đồng** (`DRAFT` $\rightarrow$ `PUBLISHED`), Hội đồng **bắt buộc phải có đủ đúng 5 thành viên**: `1 Chủ tịch + 1 Thư ký + 3 Ủy viên`.
   * Nhờ đủ 5 người, ngay cả khi GVHD chính và đồng GVHD đều có mặt trong Hội đồng, vẫn luôn còn ít nhất 3 thành viên khác để chọn đủ **2 Giảng viên phản biện**.
   * Điểm Hội đồng (`council_score`) và Điểm tổng kết (`final_score`) trong `thesis_score` **chỉ được tính khi có đủ 5/5 phiếu Hội đồng ở trạng thái `SUBMITTED`** (cùng 1 phiếu `ADVISOR` và 2 phiếu `EXAMINER`).
3. **Mốc thời gian quy định cho Giai đoạn 5 – 6 (các mốc trong bảng `semester_deadlines`):**
   * **Mốc Phân công GVPB (`PHAN_CONG_GVPB`):** Chủ tịch / Thư ký thực hiện phân công 2 Giảng viên phản biện trong Hội đồng cho từng sinh viên. Thao tác phân công bắt buộc phải thực hiện trong thời gian của mốc này.
   * **Mốc Hạn GVPB nộp bản mềm nhận xét phản biện (`GVPB_NOP_BAN_MEM_NHAN_XET`):** 
     - Giảng viên phản biện chủ động tạo chi tiết lịch phản biện cho sinh viên (ghi rõ từng ngày sẽ có sinh viên nào tham gia phản biện, giờ và địa điểm).
     - Giảng viên phản biện chấm điểm theo Rubric (phiếu `EXAMINER`), tải lên file bản mềm nhận xét phản biện và nộp phiếu điểm `SUBMITTED`.
   * **Mốc Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN (`TO_CHUC_HOI_DONG_BAO_VE`):** Tổ chức bảo vệ trước Hội đồng, chấm phiếu `COUNCIL` và hoàn tất bảo vệ.
   * **Mốc Hạn hoàn thiện hồ sơ sau bảo vệ (`HOAN_THIEN_HO_SO_SAU_BAO_VE`):** Sinh viên nộp bản báo cáo hoàn thiện sau bảo vệ.
   *(Chi tiết cấu hình Rubric điểm xem tại [CauHinhRubikDiem.md](../screen/CauHinhRubikDiem.md)).*
4. **Tái sử dụng module chấm điểm (`score_config`):**
   * Module `defense` **không** tạo lại bảng điểm. Toàn bộ điểm phản biện (`EXAMINER`) và điểm Hội đồng (`COUNCIL`) lưu ở `evaluation_sheet` + `evaluation_detail`, tổng hợp tự động vào `thesis_score`.

---

---

## PHẦN 6: GIAI ĐOẠN 5 - THÀNH LẬP HỘI ĐỒNG & PHẢN BIỆN ĐỒ ÁN

### Bước 11: Thành lập Hội đồng & Lập lịch bảo vệ (Trưởng ngành)

#### Pha 1: TBM tạo Hội đồng & Lập lịch bảo vệ (`createDefenseCouncil`)
* **Actor:** Trưởng ngành (`HEAD_OF_MAJOR`).
* **Input:** `semesterId`, `majorId`, `code`, `name`, `location`, `defenseStartTime`, `defenseEndTime`, `description`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Kiểm tra quyền phạm vi ngành qua `MajorScopeResolver.requireAllows(major)`.
     * Kiểm tra `semester` tồn tại và đang `ONGOING`.
     * Kiểm tra không trùng `code` trong cùng học kỳ (`!existsBySemesterIdAndCode`).
     * Nếu nhập `defenseStartTime` và `defenseEndTime`: phải thỏa `defenseStartTime < defenseEndTime` (và nằm trong khoảng thời gian của `DeadlineType.DEFENSE_SESSION` nếu kỳ đã thiết lập mốc này).
  2. **Thực thi:** Tạo `DefenseCouncil` với `status = CouncilStatus.DRAFT`, `createdBy = currentAccount`.

#### Pha 2: TBM phân công / điều chỉnh Thành viên Hội đồng (`addCouncilMember` / `removeCouncilMember`)
* **Actor:** Trưởng ngành (`HEAD_OF_MAJOR`).
* **Input:** `councilId`, `teacherId`, `role` (`CHAIRPERSON` / `SECRETARY` / `COUNCIL_MEMBER`).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Kiểm tra quyền ngành trên `council.major`.
     * Khóa bản ghi `DefenseCouncil` (tránh 2 request thêm vượt quá 5 thành viên).
     * Kiểm tra `teacher` hợp lệ (tài khoản đang hoạt động).
     * Kiểm tra giảng viên chưa có mặt trong Hội đồng này (`UK(council_id, teacher_id)`).
     * **Quy tắc BR-09:** Tổng thành viên không vượt quá 5; tối đa **1 `CHAIRPERSON`**, **1 `SECRETARY`**, **3 `COUNCIL_MEMBER`**.
     * Nếu Hội đồng đang `PUBLISHED`: chỉ cho phép **thay thế thành viên** (giữ nguyên sĩ số đúng 5 người), và **chặn thay thế** người cũ nếu người cũ đã được gán làm GVPB (`ExaminerAssignment`) hoặc đã có phiếu chấm `COUNCIL` cho bất kỳ SV nào trong Hội đồng.
  2. **Thực thi:** Lưu / cập nhật `DefenseCouncilMember`.

#### Pha 3: TBM gán Danh sách Sinh viên vào Hội đồng (`assignTopicsToCouncil`)
* **Actor:** Trưởng ngành (`HEAD_OF_MAJOR`).
* **Input:** `councilId`, `topicIds` (`List<UUID>`).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Kiểm tra quyền ngành trên `council.major`.
     * Kiểm tra `council.status` là `DRAFT` hoặc `PUBLISHED`.
     * Với từng `ThesisTopic`:
       * Thuộc đúng `council.semester` và ngành của sinh viên thuộc đúng `council.major`.
       * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_4_REPORT_APPROVED`.
       * Sinh viên **chưa được gán** vào Hội đồng nào khác (`!existsByThesisTopicId`).
     * **Lưu ý GVHD:** Cho phép gán sinh viên vào Hội đồng có mặt GVHD chính hoặc đồng GVHD của sinh viên đó.
  2. **Thực thi:** Tạo `DefenseAssignment` cho từng đề tài với `defenseStatus = DefenseStatus.ASSIGNED_TO_COUNCIL`, `assignedBy = currentAccount`, `assignedAt = now()`. Giữ nguyên `thesis_topic.currentStage = STAGE_4_REPORT_APPROVED`.
* *(TBM được phép gỡ sinh viên khỏi Hội đồng nếu `defenseStatus == ASSIGNED_TO_COUNCIL` và chưa có `ExaminerAssignment` / phiếu chấm `EXAMINER`).*

#### Pha 4: TBM Công bố Hội đồng (`publishCouncil`)
* **Actor:** Trưởng ngành (`HEAD_OF_MAJOR`).
* **Input:** `councilId`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * `council.status == CouncilStatus.DRAFT`.
     * **Bắt buộc đủ đúng 5 thành viên:** Đếm chính xác trong `defense_council_member`:
       * `count(CHAIRPERSON) == 1`
       * `count(SECRETARY) == 1`
       * `count(COUNCIL_MEMBER) == 3`
     * Lịch bảo vệ tổng thể của Hội đồng (`location`, `defenseStartTime`, `defenseEndTime`) đã được điền đầy đủ.
     * *(Khuyến nghị)* Hội đồng có ít nhất 1 sinh viên được gán.
  2. **Thực thi:**
     * Cập nhật `council.status = CouncilStatus.PUBLISHED`, `council.publishedAt = now()`.
     * Gửi thông báo (BR-08) đến toàn bộ 5 thành viên Hội đồng và các sinh viên thuộc Hội đồng.

---

### Bước 12: Phân công Giảng viên phản biện, Lập lịch phản biện & Chấm điểm phản biện

#### Pha 1: Chủ tịch / Thư ký phân công 2 Giảng viên phản biện cho sinh viên (`assignExaminers`)
* **Actor:** Chủ tịch (`CHAIRPERSON`) hoặc Thư ký (`SECRETARY`) của Hội đồng.
* **Input:** `defenseAssignmentId`, danh sách 2 suất phân công (`councilMemberId1`, `councilMemberId2` tương ứng `examinerOrder` = 1 và 2).
* **Ràng buộc mốc thời gian bắt buộc:**
  * Thao tác Chủ tịch hoặc Thư ký phân công GVPB **bắt buộc phải nằm trong mốc thời gian "Phân công GVPB" (`PHAN_CONG_GVPB`)** của học kỳ (mốc chung cả khoa) (`startDate <= now <= endDate` và mốc chưa ở trạng thái `COMPLETED`).
  * Nếu nằm ngoài thời hạn này: hệ thống chặn thao tác và báo lỗi `EXAMINER_ASSIGNMENT_DEADLINE_CLOSED`.
* **Luồng xử lý trong Service:**
  1. **Validate quyền hạn (BR-06):**
     * Kiểm tra giảng viên đăng nhập phải đang giữ vai trò `CHAIRPERSON` hoặc `SECRETARY` trong bảng `defense_council_member` của **đúng `defenseAssignment.council`**.
  2. **Validate điều kiện:**
     * `council.status == CouncilStatus.PUBLISHED`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_4_REPORT_APPROVED`.
     * `defenseAssignment.defenseStatus == ASSIGNED_TO_COUNCIL`.
     * Phải chọn đủ **2 thành viên khác nhau** (`member1 != member2`) cùng thuộc `defenseAssignment.council`.
     * **Quy tắc BR-06:** Cả 2 thành viên được chọn **không được trùng với GVHD chính và đồng GVHD** (`teacherId != topic.lecturer.id` và `teacherId != topic.coLecturer.id` nếu có).
     * Nếu thay đổi GVPB đã phân công trước đó: **chặn thay thế** nếu giảng viên đó đã nộp phiếu chấm `EXAMINER` (`EvaluationSheet.status == SUBMITTED`) hoặc đã lên lịch phản biện; nếu đang `DRAFT` thì xóa/hủy phiếu nháp cũ trước khi đổi.
  3. **Thực thi:**
     * Lưu 2 bản ghi `ExaminerAssignment` (`examinerOrder = 1`, `examinerOrder = 2`).
     * Gửi thông báo cho 2 GVPB được phân công và sinh viên.

#### Pha 2: Giảng viên phản biện tạo chi tiết Lịch phản biện cho sinh viên (`scheduleExaminerReviewBatch`)
> Cập nhật 30/11/2026: đã bỏ API xếp lịch riêng từng sinh viên (`PUT /examiner-assignment/{id}/schedule`). GVPB chỉ xếp
> lịch chung cho 1 hoặc nhiều sinh viên mình phản biện trong 1 Hội đồng: `PUT /defense-council/{councilPublicId}/examiner-schedule`
> (input như dưới, thay `examinerAssignmentId` bằng danh sách `examinerAssignmentPublicIds`; 1 sinh viên lỗi thì không lưu ai).
* **Actor:** Giảng viên phản biện (GVPB) được phân công.
* **Input:** `examinerAssignmentId`, `reviewDate` (ngày phản biện), `reviewStartTime` (giờ bắt đầu), `reviewEndTime` (giờ kết thúc), `reviewLocation` (phòng / địa điểm phản biện), `note` (ghi chú / dặn dò cho sinh viên).
* **Đặc tả nghiệp vụ:**
  * Sau khi được Chủ tịch hoặc Thư ký phân công, GVPB xem danh sách các sinh viên mình phụ trách phản biện trong Hội đồng.
  * GVPB chủ động sắp xếp và **tạo chi tiết lịch phản biện cho sinh viên**: Lịch này phải **ghi rõ nội dung từng ngày sẽ có sinh viên nào tham gia phản biện**, khung giờ bắt đầu - kết thúc, địa điểm/phòng phản biện và các yêu cầu chuẩn bị cho sinh viên.
* **Ràng buộc mốc thời gian bắt buộc:**
  * Việc Giảng viên phản biện gán lịch phản biện cho sinh viên **bắt buộc phải nằm trong mốc "Hạn GVPB nộp bản mềm nhận xét phản biện" (`GVPB_NOP_BAN_MEM_NHAN_XET`)** của học kỳ / ngành (`startDate <= now <= endDate` và mốc chưa `COMPLETED`).
  * Nếu nằm ngoài mốc thời gian này: hệ thống chặn thao tác tạo hoặc chỉnh sửa lịch phản biện.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Giảng viên đăng nhập phải đúng là GVPB được phân công của đề tài (`examinerAssignment.councilMember.teacher.id == currentTeacher.id`).
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_4_REPORT_APPROVED`.
     * Kiểm tra `reviewStartTime < reviewEndTime`.
     * Kiểm tra `reviewDate` nằm trong khoảng thời gian hợp lệ của mốc phản biện.
  2. **Thực thi:**
     * Cập nhật vào bản ghi `ExaminerAssignment`: `reviewDate`, `reviewStartTime`, `reviewEndTime`, `reviewLocation`, `note`, `scheduledAt = LocalDateTime.now()`.
     * Gửi thông báo chi tiết lịch phản biện (ngày, giờ, địa điểm, tên GVPB) cho sinh viên để sinh viên chủ động tham gia buổi phản biện.

#### Pha 3: Giảng viên phản biện chấm điểm & nộp bản mềm nhận xét (`reviewByExaminer` — `score_config` / `EvaluationType.EXAMINER`)
* **Actor:** 2 Giảng viên phản biện được phân công.
* **Ràng buộc mốc thời gian:**
  * Nằm trong khoảng thời gian của mốc **"Hạn GVPB nộp bản mềm nhận xét phản biện" (`GVPB_NOP_BAN_MEM_NHAN_XET`)** của học kỳ / ngành.
* **Luồng xử lý kết hợp giữa `score_config` và `defense`:**
  1. **Validate khi mở phiếu & nộp phiếu:**
     * Tồn tại bản ghi `ExaminerAssignment` khớp `thesisTopic` và `currentTeacher`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_4_REPORT_APPROVED`.
     * Sinh viên đã có lịch phản biện hoặc đã tham gia buổi phản biện theo lịch của GVPB.
  2. **Thực hiện đánh giá:**
     * Thực hiện chấm điểm từng tiêu chí theo Rubric (0–10, làm tròn 1 chữ số thập phân).
     * Nhập nhận xét đánh giá phản biện.
     * **Bắt buộc tải lên file bản mềm nhận xét phản biện** (file Word/PDF có chữ ký/nhận xét của GVPB).
     * Nộp phiếu `SUBMITTED` theo đúng đặc tả tại [CauHinhRubikDiem.md](../screen/CauHinhRubikDiem.md).

#### Pha 4: Tự động xét kết quả khi đủ 2 phiếu Phản biện đã nộp
* **Trigger:** Ngay khi phiếu `EXAMINER` **thứ 2** chuyển sang `SUBMITTED` trong cùng transaction nộp phiếu:
  1. Tính `examinerScore = round1((totalScore_1 + totalScore_2) / 2)` (làm tròn `HALF_UP` 1 chữ số) và lưu vào `thesis_score.examiner_score`.
  2. **Rẽ nhánh kết quả (trên điểm đã làm tròn):**
     * 👉 **Nếu ĐẠT (`examinerScore >= 5.0`):**
       * `thesisScore.examinerPassed = true`.
       * `thesisTopic.currentStage = STAGE_5_REVIEW_PASSED` (Mở quyền Giai đoạn 6).
       * `defenseAssignment.defenseStatus = DefenseStatus.READY_FOR_DEFENSE`.
       * Gửi thông báo chúc mừng sinh viên đủ điều kiện bảo vệ và báo Chủ tịch/Thư ký xếp ca bảo vệ trước Hội đồng.
     * 👉 **Nếu KHÔNG ĐẠT (`examinerScore < 5.0`):**
       * `thesisScore.examinerPassed = false`.
       * `defenseAssignment.defenseStatus = DefenseStatus.FAILED_REVIEW`.
       * `thesisTopic.status = TopicStatus.DISQUALIFIED`.
       * `thesisTopic.disqualificationReason = "Không đạt yêu cầu phản biện (điểm trung bình < 5.0)"`.
       * Gửi thông báo dừng đồ án cho sinh viên và GVHD.

---

## PHẦN 7: GIAI ĐOẠN 6 - BẢO VỆ TRƯỚC HỘI ĐỒNG & TỔNG KẾT

### Bước 13: Xếp ca bảo vệ chi tiết cho sinh viên (Chủ tịch / Thư ký)

> **Quy tắc phân quyền lịch bảo vệ (BR-10):**
> * **Lịch bảo vệ tổng thể của Hội đồng (`defenseStartTime`, `defenseEndTime`, `location`):** Do ** Trưởng ngành (`HEAD_OF_MAJOR`)** quyết định và ấn định ngay từ Bước 11. **Chủ tịch và Thư ký tuyệt đối không có quyền thay đổi** lịch bảo vệ tổng thể này.
> * **Quyền của Chủ tịch / Thư ký:** Chỉ được phép **tạo và sắp xếp lịch chi tiết từng ca bảo vệ cho sinh viên** trong Hội đồng (`scheduleDefenseSlot`), gồm: thứ tự ca bảo vệ (`slotOrder`), ngày, giờ bắt đầu - kết thúc ca bảo vệ và phòng bảo vệ cụ thể.
> * **Ràng buộc khung thời gian:** Khung giờ ca bảo vệ chi tiết của từng sinh viên **bắt buộc phải nằm trọn trong khoảng thời gian bảo vệ chung của Hội đồng** do TBM đã ấn định (`council.defenseStartTime <= defenseStartTime < defenseEndTime <= council.defenseEndTime`).

#### Pha xử lý: Chủ tịch / Thư ký tạo ca bảo vệ chi tiết cho sinh viên (`scheduleDefenseSlot`)
* **Actor:** Chủ tịch (`CHAIRPERSON`) hoặc Thư ký (`SECRETARY`) của Hội đồng.
* **Input:** `defenseAssignmentId`, `slotOrder` (thứ tự ca: 1, 2, 3...), `defenseStartTime` (giờ bắt đầu ca), `defenseEndTime` (giờ kết thúc ca), `room` (phòng bảo vệ chi tiết; mặc định gợi ý từ `council.location`).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Đúng `CHAIRPERSON` hoặc `SECRETARY` trong `defense_council_member` của đúng `defenseAssignment.council`.
     * `council.status == CouncilStatus.PUBLISHED`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage >= STAGE_5_REVIEW_PASSED`.
     * `defenseAssignment.defenseStatus` là `READY_FOR_DEFENSE` hoặc `SCHEDULED` (chặn xếp ca cho sinh viên `FAILED_REVIEW` hoặc đã `COMPLETED`).
     * **Ràng buộc với lịch do TBM ấn định:** 
       * `defenseStartTime < defenseEndTime`.
       * Ca bảo vệ chi tiết **phải nằm trọn trong thời gian bảo vệ tổng thể của Hội đồng**: `defenseStartTime >= council.defenseStartTime` và `defenseEndTime <= council.defenseEndTime`.
     * Kiểm tra khung giờ ca mới **không bị chồng lấn** với ca của sinh viên khác trong cùng Hội đồng và không trùng `slotOrder`.
  2. **Thực thi:**
     * Cập nhật `slotOrder`, `defenseStartTime`, `defenseEndTime`, `room`, `scheduledBy = currentTeacher`, `scheduledAt = LocalDateTime.now()`.
     * Cập nhật `defenseAssignment.defenseStatus = DefenseStatus.SCHEDULED`.
     * Gửi thông báo lịch ca bảo vệ chi tiết (ngày, giờ, phòng bảo vệ, thứ tự ca) cho sinh viên và các thành viên Hội đồng.

---

### Bước 14: Bảo vệ, Chấm điểm Hội đồng, Ghi biên bản & Hoàn tất bảo vệ

#### Pha 1: 5 Thành viên Hội đồng chấm điểm (`score_config` — `EvaluationType.COUNCIL`)
* **Actor:** Toàn bộ **5 thành viên Hội đồng** (Chủ tịch, Thư ký, 3 Ủy viên — bao gồm cả GVHD nếu có mặt trong Hội đồng).
* **Ràng buộc mốc thời gian:**
  * Thời điểm chấm điểm bảo vệ nằm trong mốc thời gian **"Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN" (`TO_CHUC_HOI_DONG_BAO_VE`)** của học kỳ / ngành.
* **Luồng xử lý kết hợp giữa `score_config` và `defense`:**
  1. **Validate khi mở & nộp phiếu:**
     * Tồn tại bản ghi `DefenseCouncilMember` khớp `currentTeacher` và `defenseAssignment.council`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_5_REVIEW_PASSED`.
     * Ca bảo vệ của sinh viên đã được lên lịch (`defenseAssignment.defenseStatus == SCHEDULED` hoặc `READY_FOR_DEFENSE`).
  2. **Chấm điểm & Tính điểm trên `ThesisScore`:**
     * Cả 5 thành viên Hội đồng chấm điểm độc lập theo phiếu Rubric Hội đồng (thang điểm 10, làm tròn 1 chữ số thập phân) và nộp phiếu `SUBMITTED`.
     * Hệ thống đếm số phiếu `COUNCIL` trạng thái `SUBMITTED` của đề tài:
       * Nếu **chưa đủ 5/5 phiếu**: `thesisScore.councilScore` và `thesisScore.finalScore` giữ `null` (*"Chưa có điểm"*).
       * Khi **đủ 5/5 phiếu `COUNCIL` đã `SUBMITTED`**:
         * Tính `councilScore = round1(sum(5 phiếu) / 5)`.
         * Nếu đã có đủ `advisorScore != null` và `examinerScore != null`: tự động tính Điểm tổng kết:
           $$\text{finalScore} = \text{round1}\left(\frac{\text{advisorScore} + \text{examinerScore} + \text{councilScore}}{3}\right)$$

#### Pha 2: Thư ký ghi và chốt Biên bản bảo vệ (`saveDefenseMinutes` / `finalizeDefenseMinutes`)
* **Actor:** Thư ký (`SECRETARY`) của Hội đồng.
* **Thời điểm thực hiện:** Sau khi sinh viên bảo vệ và các thành viên Hội đồng đã chấm điểm, thống nhất ý kiến nhận xét chung.
* **Input:** `defenseAssignmentId`, `presentationSummary`, `qaContent`, `councilConclusion`, `minutesFile` (URL file nếu đính kèm).
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện:**
     * Giảng viên đăng nhập phải giữ đúng vai trò **`SECRETARY`** trong `defense_council_member` của đúng `defenseAssignment.council` (Chủ tịch hoặc Ủy viên không ghi thay Thư ký).
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_5_REVIEW_PASSED`.
     * `defenseAssignment.defenseStatus == SCHEDULED` (hoặc `READY_FOR_DEFENSE`).
     * Nếu biên bản đã `FINALIZED` thì chặn chỉnh sửa.
  2. **Thực thi:**
     * Thư ký tạo mới hoặc cập nhật `DefenseMinutes` (`status = DRAFT`).
     * Khi Thư ký bấm **Chốt biên bản**: kiểm tra các nội dung bắt buộc (`presentationSummary`, `qaContent`, `councilConclusion`) không được để trống $\rightarrow$ chuyển `status = DefenseMinutesStatus.FINALIZED`, `finalizedAt = LocalDateTime.now()`.

#### Pha 3: Chủ tịch / Thư ký bấm nút "Hoàn tất bảo vệ" (`completeDefense`)
* **Actor:** Chủ tịch (`CHAIRPERSON`) hoặc Thư ký (`SECRETARY`) của Hội đồng.
* **Input:** `defenseAssignmentId`.
* **Luồng xử lý trong Service:**
  1. **Validate điều kiện nghiêm ngặt:**
     * Giảng viên đăng nhập phải là `CHAIRPERSON` hoặc `SECRETARY` của `defenseAssignment.council`.
     * `thesisTopic.status == IN_PROGRESS` và `thesisTopic.currentStage == STAGE_5_REVIEW_PASSED`.
     * `defenseAssignment.defenseStatus != DefenseStatus.COMPLETED` và `!= FAILED_REVIEW`.
     * **Điều kiện điểm (đủ 5/5 phiếu Hội đồng & đủ 3 đầu điểm):**
       * Số phiếu `EvaluationSheet (type = COUNCIL, status = SUBMITTED)` của đề tài **đúng bằng 5**.
       * Trong `ThesisScore`: `advisorScore != null`, `examinerScore != null`, `councilScore != null`, `finalScore != null`.
     * **Điều kiện biên bản:** Tồn tại `DefenseMinutes` của ca bảo vệ này và đang ở trạng thái **`FINALIZED`**.
  2. **Thực thi (1 Transaction):**
     * Cập nhật `DefenseAssignment`:
       * `defenseStatus = DefenseStatus.COMPLETED`.
       * `completedBy = currentTeacher`, `completedAt = now()`.
     * Cập nhật `ThesisTopic`:
       * 👉 `currentStage = ThesisStage.STAGE_6_DEFENSE_COMPLETED`.
       * 👉 `status = TopicStatus.COMPLETED`.
     * Kiểm tra Hội đồng: nếu 100% `DefenseAssignment` trong Hội đồng đều ở trạng thái `COMPLETED` hoặc `FAILED_REVIEW`, cập nhật `council.status = CouncilStatus.COMPLETED`.
     * Gửi thông báo hoàn thành đồ án & kết quả điểm tổng kết đến sinh viên và GVHD.

#### Pha 4: Kết thúc học kỳ
* Khi toàn bộ đề tài trong học kỳ đã hoàn tất hoặc bị đình chỉ và hết thời gian học kỳ, hệ thống / Admin / TBM đóng học kỳ $\rightarrow$ `semester.status = SemesterStatus.COMPLETED`. TBM xuất báo cáo thống kê kết quả đồ án từ bảng `thesis_score`.

---

## IV. BẢNG TỔNG KẾT CHUYỂN TRẠNG THÁI (GIAI ĐOẠN 5 – 6)

| Bước | Hành động | Bảng tác động | Trạng thái trên `defense_*` | Trạng thái trên `thesis_topic` / `thesis_score` |
| :---: | :--- | :--- | :--- | :--- |
| **11** | TBM tạo HĐ, gán 5 TV & gán SV, Công bố HĐ | `defense_council`<br>`defense_council_member`<br>`defense_assignment` | `Council`: `DRAFT` $\rightarrow$ `PUBLISHED` (khi đủ 5 TV)<br>`Assignment`: `ASSIGNED_TO_COUNCIL` | Giữ `STAGE_4_REPORT_APPROVED`, `IN_PROGRESS` |
| **12a** | Chủ tịch/Thư ký phân công 2 GVPB cho SV *(mốc `PHAN_CONG_GVPB`)* | `examiner_assignment` | Tạo 2 bản ghi (`order = 1, 2`) thuộc `council_member`, khác GVHD chính & phụ | Giữ `STAGE_4_REPORT_APPROVED`, `IN_PROGRESS` |
| **12b** | GVPB tạo chi tiết lịch phản biện cho SV *(mốc `GVPB_NOP_BAN_MEM_NHAN_XET`)* | `examiner_assignment` | Cập nhật ngày, giờ, phòng phản biện, ghi rõ từng ngày có SV nào tham gia | Giữ `STAGE_4_REPORT_APPROVED`, `IN_PROGRESS` |
| **12c** | 2 GVPB chấm & nộp đủ 2 phiếu `EXAMINER` ($\ge 5.0$) *(mốc `GVPB_NOP_BAN_MEM_NHAN_XET`)* | `evaluation_sheet`<br>`thesis_score`<br>`defense_assignment`<br>`thesis_topic` | `Assignment`: `READY_FOR_DEFENSE` | `examinerPassed = true`<br>👉 Nhảy mốc: **`STAGE_5_REVIEW_PASSED`** |
| **12d** | 2 GVPB chấm & nộp đủ 2 phiếu `EXAMINER` ($< 5.0$) | `evaluation_sheet`<br>`thesis_score`<br>`defense_assignment`<br>`thesis_topic` | `Assignment`: `FAILED_REVIEW` | `examinerPassed = false`<br>👉 **`status = DISQUALIFIED`** |
| **13** | Chủ tịch/Thư ký tạo ca bảo vệ chi tiết cho SV *(trong khung lịch do TBM ấn định)* | `defense_assignment` | `Assignment`: `SCHEDULED` (lưu `slotOrder`, ca, ngày, giờ, phòng) | Giữ `STAGE_5_REVIEW_PASSED`, `IN_PROGRESS` |
| **14a** | 5 TVHĐ chấm & nộp đủ 5/5 phiếu `COUNCIL` *(mốc `TO_CHUC_HOI_DONG_BAO_VE`)* | `evaluation_sheet`<br>`thesis_score` | Chờ Thư ký chốt biên bản & hoàn tất bảo vệ | Khi đủ 5/5 HĐ (+ 1 HD + 2 PB): tự động tính `councilScore` và `finalScore` |
| **14b** | Thư ký ghi & chốt biên bản bảo vệ | `defense_minutes` | `Minutes`: `DRAFT` $\rightarrow$ `FINALIZED` | Lưu biên bản chính thức của ca bảo vệ |
| **14c** | Chủ tịch/Thư ký bấm **"Hoàn tất bảo vệ"** | `defense_assignment`<br>`thesis_topic`<br>`defense_council` | `Assignment`: `COMPLETED` (lưu `completedBy`, `completedAt`)<br>`Council`: `COMPLETED` (nếu xong hết SV) | 👉 **`STAGE_6_DEFENSE_COMPLETED`**<br>👉 **`status = COMPLETED`** |
