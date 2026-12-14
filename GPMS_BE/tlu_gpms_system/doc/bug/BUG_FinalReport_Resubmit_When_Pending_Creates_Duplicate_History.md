# Báo Cáo Lỗi (Bug Report): Sinh viên nộp lại Báo cáo Final khi đơn đang ở trạng thái PENDING bị tạo thêm dòng lịch sử mới thay vì cập nhật trên đơn PENDING hiện tại

## 1. Thông tin chung
- **Phân hệ**: Quản lý & Thẩm định Báo cáo Đồ án Cuối kỳ (`report` — Giai đoạn 4: Nộp & Thẩm định Báo cáo Final)
- **Màn hình bị ảnh hưởng (FE)**:
  - **Portal Giảng viên (`Frontend/Lecturer`)**:
    - `src/features/lecturer/report_check/components/ReportCheckModals.tsx` (Modal **Lịch sử nộp báo cáo** `ReportHistoryModal` — dòng 547–750)
    - `src/features/lecturer/guiding_evaluation/components/GuidingEvaluationModals.tsx` (Modal **Chi tiết Báo cáo Final & Phiếu tiến độ** `StudentReportDetailModal` — bảng **Lịch sử các lần nộp Báo cáo Final**, dòng 1052–1143)
  - **Portal Sinh viên (`Frontend/Student`)**:
    - `src/features/reports_management/pages/StudentReportsPage.tsx` (Bảng **Lịch sử nộp báo cáo**, dòng 560–710)
- **Thành phần gây lỗi (BE — `tlu_gpms_system`)**:
  - `src/main/java/com/example/tlu_gpms_system/features/report/service/impl/ThesisReportServiceImpl.java` (Phương thức `submitFinalReport(MultipartFile file)` — dòng 150–221)
  - `src/main/java/com/example/tlu_gpms_system/features/report/repository/ThesisFinalReportHistoryRepository.java` (dòng 12–22)
  - API liên quan:
    - `POST /report/submit` (`ThesisReportController.submitFinalReport`)
    - `GET /report/{publicId}` (`ThesisReportController.getFinalReportDetail`)
    - `GET /report/my-report` (`ThesisReportController.getMyFinalReport`)
- **Mức độ ưu tiên**: Cao (Làm sai lệch số lần nộp thực tế trong bảng lịch sử nộp báo cáo và để lại các bản ghi lịch sử mồ côi vĩnh viễn ở trạng thái `PENDING` / *"Chưa chấm"* sau khi GVHD thẩm định).

---

## 2. Mô tả lỗi (Summary)
Theo đúng quy tắc nghiệp vụ (đồng nhất với luồng nộp Đề cương ở `ThesisOutlineServiceImpl.submitOutline`):
- **Trường hợp 1 — Đơn báo cáo hiện tại đang ở trạng thái `PENDING` (chờ GVHD thẩm định)**: Nếu sinh viên nộp lại file báo cáo mới (cập nhật lại file trước khi GVHD chấm), hệ thống **phải cập nhật đè file mới và thời gian nộp mới ngay trên bản ghi lịch sử (`ThesisFinalReportHistory`) đang `PENDING` hiện tại**, không được tạo thêm bản ghi lịch sử mới.
- **Trường hợp 2 — Đơn báo cáo chưa từng nộp (`null`) hoặc đã bị GVHD đánh giá `REQUEST_CHANGES` (Yêu cầu chỉnh sửa / nộp lại)**: Khi sinh viên nộp báo cáo, hệ thống **mới tạo một bản ghi lịch sử (`ThesisFinalReportHistory`) mới** với trạng thái `PENDING` (đồng thời làm mới các trường kết quả chấm cũ trên `ThesisFinalReport`).

**Hiện trạng lỗi**:
Trong `ThesisReportServiceImpl.submitFinalReport(...)`, mỗi khi sinh viên gọi `POST /report/submit` khi báo cáo đang ở trạng thái `PENDING`, Backend **luôn tạo mới (`INSERT`) thêm một bản ghi `ThesisFinalReportHistory`** thay vì cập nhật bản ghi `PENDING` hiện có.

Hệ quả:
1. Bảng **Lịch sử nộp báo cáo** trên màn hình Giảng viên (`ReportHistoryModal`) và Sinh viên (`StudentReportsPage`) hiển thị tăng thêm các lần nộp mới (**Lần 1, Lần 2, Lần 3...**) cùng mang trạng thái **`PENDING` ("Đã nộp, chờ nhận xét")** và kiểm tra trùng lặp **"Chưa chấm"**.
2. Khi GVHD chính vào thẩm định báo cáo (`PUT /report/{publicId}/review`), phương thức `reviewFinalReport` chỉ tìm và cập nhật **1 bản ghi `PENDING` mới nhất** (`findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc`), dẫn tới các bản ghi `PENDING` bị tạo thừa trước đó **bị treo vĩnh viễn ở trạng thái `PENDING` ("Đã nộp, chờ nhận xét" / "Chưa chấm")** ngay cả khi báo cáo của sinh viên đã được duyệt `APPROVED` hoặc `REQUEST_CHANGES`.
3. Ngoài ra, khi sinh viên nộp lại sau `REQUEST_CHANGES`, bản ghi cha `ThesisFinalReport` chưa được reset các trường kết quả thẩm định của lượt cũ (`plagiarismRate`, `plagiarismFile`, `supervisorFeedback`, `reviewedAt`).

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. **Sinh viên** (có đề tài ở `STAGE_3_OUTLINE_APPROVED`, `IN_PROGRESS`, hạn nộp `OPEN`) nộp file Báo cáo Final lần đầu (`file_v1.pdf`) qua `POST /report/submit`.
   - Hệ thống tạo `ThesisFinalReport` (`status = PENDING`) và 1 bản ghi `ThesisFinalReportHistory` (**Lần 1**, `status = PENDING`).
2. Khi **GVHD chưa thẩm định** (đơn vẫn đang ở trạng thái `PENDING`), **Sinh viên** bấm **"Cập nhật báo cáo Final"** và tải lên file mới (`file_v2.pdf`) qua `POST /report/submit`.
3. **Giảng viên hướng dẫn** mở màn hình **Kiểm tra báo cáo** (`/lecturer/report-check`), bấm vào nút **Lịch sử** của sinh viên đó (gọi `GET /report/{publicId}`).
4. Quan sát danh sách trong modal **Lịch sử nộp báo cáo** (`ReportHistoryModal`).

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Tình huống | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **SV nộp lại file khi báo cáo đang `PENDING` (chưa được GVHD chấm)** | Tạo thêm 1 dòng mới trong `thesis_final_report_history`. Bảng lịch sử hiển thị **2 lần nộp** (Lần 1 và Lần 2) đều ở trạng thái **`Đã nộp, chờ nhận xét` (`PENDING`)**. | **Không tạo dòng mới**. Cập nhật `finalHistoryFile` và `submittedAt` trực tiếp vào dòng `PENDING` hiện tại (bảng lịch sử vẫn chỉ có **1 lần nộp** đang `PENDING` với file mới nhất). |
| **Sau đó GVHD chấm báo cáo (`APPROVED` / `REQUEST_CHANGES`)** | Chỉ dòng `PENDING` mới nhất (Lần 2) được cập nhật kết quả chấm; dòng Lần 1 vẫn bị kẹt vĩnh viễn ở trạng thái **`Đã nộp, chờ nhận xét` (`PENDING`) — `Chưa chấm`**. | Dòng lịch sử của lượt nộp đó được cập nhật sang `APPROVED` / `REQUEST_CHANGES`; không có dòng `PENDING` dư thừa nào bị bỏ sót. |
| **SV nộp lại file sau khi bị GVHD đánh giá `REQUEST_CHANGES`** | Tạo dòng lịch sử mới (`PENDING`), nhưng trên bảng cha `ThesisFinalReport` vẫn giữ nguyên `plagiarismRate`, `plagiarismFile`, `supervisorFeedback`, `reviewedAt` của lần chấm cũ. | Giữ nguyên dòng lịch sử cũ (`REQUEST_CHANGES` kèm kết quả đạo văn & nhận xét cũ), **tạo mới 1 dòng lịch sử (`PENDING`)** cho lần nộp mới, đồng thời reset `plagiarismRate`, `plagiarismFile`, `supervisorFeedback`, `reviewedAt` về `null` trên `ThesisFinalReport`. |

---

## 5. Nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Phía Frontend (`Frontend/Lecturer` & `Frontend/Student`) — **Không có lỗi**
- Tại `Frontend/Lecturer/src/features/lecturer/report_check/components/ReportCheckModals.tsx` (`ReportHistoryModal`, dòng 551–555 & 637–735):
  - Frontend gọi `GET /report/{publicId}` và render trực tiếp mảng `detailQuery.data?.histories ?? []` do Backend trả về.
  - Frontend chỉ đánh số thứ tự hiển thị `const submitNumber = histories.length - idx` dựa trên số phần tử trong mảng `histories` của Backend, hoàn toàn không tự sinh thêm phần tử ở phía client.

### 5.2. Phía Backend (`tlu_gpms_system`) — **Nguyên nhân trực tiếp**
Trong `ThesisReportServiceImpl.java` (dòng 186–214), phương thức `submitFinalReport(MultipartFile file)` hiện đang viết như sau:

```java
ThesisFinalReport targetReport = existingReport != null
        ? existingReport
        : ThesisFinalReport.builder()
                .thesisTopic(topic)
                .supervisor(topic.getLecturer())
                .deadline(deadline)
                .build();

if (targetReport.getSupervisor() == null) {
    targetReport.setSupervisor(topic.getLecturer());
}
if (targetReport.getDeadline() == null) {
    targetReport.setDeadline(deadline);
}

targetReport.setFinalReportFile(fileUrl);
targetReport.setStatus(FinalReportStatus.PENDING);
targetReport.setSubmittedAt(now);
ThesisFinalReport persistedReport = thesisFinalReportRepository.save(targetReport);
ThesisFinalReport historyReport = persistedReport != null ? persistedReport : targetReport;

// LỖI Ở ĐÂY: Luôn luôn tạo bản ghi ThesisFinalReportHistory mới mà không kiểm tra
// xem targetReport trước đó có đang ở trạng thái PENDING hay không!
ThesisFinalReportHistory history = ThesisFinalReportHistory.builder()
        .finalReport(historyReport)
        .finalHistoryFile(fileUrl)
        .status(FinalReportStatus.PENDING)
        .submittedAt(now)
        .build();
thesisFinalReportHistoryRepository.save(history);
```

So sánh với `ThesisOutlineServiceImpl.submitOutline(...)` (dòng 143–205) của module Đề cương — nơi nghiệp vụ này đã được xử lý đúng:
- `ThesisOutlineServiceImpl` kiểm tra `boolean isPendingBefore = targetOutline.getStatus() == OutlineStatus.PENDING;`:
  - Nếu `isPendingBefore == true`: tìm bản ghi lịch sử `PENDING` gần nhất (`findFirstByThesisOutlineIdAndStatusOrderBySubmittedAtDesc`) và **cập nhật đè file + thời gian nộp** trên bản ghi đó.
  - Nếu `isPendingBefore == false` (nộp lần đầu hoặc nộp lại sau `REQUEST_CHANGES`): reset kết quả chấm cũ trên bảng chính và **tạo bản ghi lịch sử mới**.
- Trong khi đó, `ThesisReportServiceImpl.submitFinalReport(...)` đã bỏ sót bước kiểm tra `isPendingBefore` này.

---

## 6. Đề xuất hướng xử lý phía Backend (Proposed Fix)

Cập nhật phương thức `submitFinalReport(MultipartFile file)` trong `src/main/java/com/example/tlu_gpms_system/features/report/service/impl/ThesisReportServiceImpl.java` (dòng 186–214) để đồng bộ hoàn toàn với quy tắc của `ThesisOutlineServiceImpl`:

```java
ThesisFinalReport targetReport = existingReport != null
        ? existingReport
        : ThesisFinalReport.builder()
                .thesisTopic(topic)
                .supervisor(topic.getLecturer())
                .deadline(deadline)
                .build();

if (targetReport.getSupervisor() == null) {
    targetReport.setSupervisor(topic.getLecturer());
}
if (targetReport.getDeadline() == null) {
    targetReport.setDeadline(deadline);
}

// Kiểm tra đơn trước khi nộp có đang ở trạng thái PENDING hay không
boolean isPendingBefore = targetReport.getStatus() == FinalReportStatus.PENDING;

// Nếu nộp lần đầu (status == null) hoặc nộp lại sau khi bị yêu cầu sửa (status == REQUEST_CHANGES),
// reset kết quả thẩm định cũ trên bản ghi báo cáo chính (lịch sử lượt cũ đã lưu trong ThesisFinalReportHistory)
if (!isPendingBefore) {
    targetReport.setPlagiarismRate(null);
    targetReport.setPlagiarismFile(null);
    targetReport.setSupervisorFeedback(null);
    targetReport.setReviewedAt(null);
}

targetReport.setFinalReportFile(fileUrl);
targetReport.setStatus(FinalReportStatus.PENDING);
targetReport.setSubmittedAt(now);
ThesisFinalReport persistedReport = thesisFinalReportRepository.save(targetReport);
ThesisFinalReport historyReport = persistedReport != null ? persistedReport : targetReport;

// Nếu nộp lại khi đơn đang PENDING -> cập nhật ngay trên bản ghi lịch sử PENDING hiện tại
// Nếu nộp lần đầu hoặc nộp lại sau REQUEST_CHANGES -> tạo bản ghi lịch sử mới
if (isPendingBefore && historyReport.getId() != null) {
    Optional<ThesisFinalReportHistory> pendingHistoryOpt = thesisFinalReportHistoryRepository
            .findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(
                    historyReport.getId(),
                    FinalReportStatus.PENDING
            );
    if (pendingHistoryOpt.isPresent()) {
        ThesisFinalReportHistory pendingHistory = pendingHistoryOpt.get();
        pendingHistory.setFinalHistoryFile(fileUrl);
        pendingHistory.setSubmittedAt(now);
        thesisFinalReportHistoryRepository.save(pendingHistory);
    } else {
        ThesisFinalReportHistory history = ThesisFinalReportHistory.builder()
                .finalReport(historyReport)
                .finalHistoryFile(fileUrl)
                .status(FinalReportStatus.PENDING)
                .submittedAt(now)
                .build();
        thesisFinalReportHistoryRepository.save(history);
    }
} else {
    ThesisFinalReportHistory history = ThesisFinalReportHistory.builder()
            .finalReport(historyReport)
            .finalHistoryFile(fileUrl)
            .status(FinalReportStatus.PENDING)
            .submittedAt(now)
            .build();
    thesisFinalReportHistoryRepository.save(history);
}
```

> **Lưu ý thuận lợi**: Phương thức `findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc(Long finalReportId, FinalReportStatus status)` **đã có sẵn** trong `ThesisFinalReportHistoryRepository.java` (dòng 18–21), nên không cần viết thêm câu truy vấn mới trong Repository.

---

## 7. Kiểm thử xác nhận sau khi sửa (Verification Checklist)
1. **Unit Test (`ThesisReportServiceImplTest.java`)**:
   - Bổ sung test case khi `existingReport.getStatus() == FinalReportStatus.PENDING`: gọi `submitFinalReport` phải cập nhật `pendingHistory` hiện có (`finalHistoryFile`, `submittedAt`) thông qua `findFirstByFinalReportIdAndStatusOrderBySubmittedAtDescIdDesc`, không tạo dòng lịch sử mới.
   - Kiểm tra `UTC412_submitFinalReport_resubmitAfterRequestChanges_updateAndAddHistory`: khi `existingReport.getStatus() == FinalReportStatus.REQUEST_CHANGES`, gọi `submitFinalReport` tạo bản ghi `ThesisFinalReportHistory` mới và xóa `plagiarismRate`, `plagiarismFile`, `supervisorFeedback`, `reviewedAt` cũ trên `ThesisFinalReport`.
2. **Kiểm thử tích hợp FE – BE**:
   - Sinh viên nộp báo cáo lần đầu $\rightarrow$ Lịch sử hiển thị `Lần 1 (Đã nộp, chờ nhận xét)`.
   - Sinh viên nộp lại file mới khi vẫn đang `PENDING` $\rightarrow$ Lịch sử vẫn chỉ có `Lần 1 (Đã nộp, chờ nhận xét)` với file và thời gian nộp mới nhất.
   - GVHD chấm `REQUEST_CHANGES` $\rightarrow$ `Lần 1` chuyển sang `Yêu cầu chỉnh sửa` kèm tỷ lệ đạo văn và nhận xét.
   - Sinh viên nộp lại bản sửa $\rightarrow$ Lịch sử tạo thêm `Lần 2 (Đã nộp, chờ nhận xét)`, giữ nguyên `Lần 1 (Yêu cầu chỉnh sửa)`.
