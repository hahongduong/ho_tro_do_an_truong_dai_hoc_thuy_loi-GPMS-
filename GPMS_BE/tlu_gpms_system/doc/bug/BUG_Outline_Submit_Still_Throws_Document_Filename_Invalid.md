# Tài liệu mô tả lỗi (Bug & Verification Guide): `POST /outline/submit` vẫn trả lỗi `DOCUMENT_FILE_NAME_INVALID` (`Tenlop_MaSV_HoVaTen`) dù mã nguồn BE & FE đã gỡ bỏ

## 1. Thông tin chung
- **Phân hệ**: Nộp đề cương & Upload tài liệu (Giai đoạn 2–4) — Phía Sinh viên & Giảng viên
- **Endpoint bị ảnh hưởng trực tiếp khi kiểm tra**:
  - `POST /outline/submit` — `ThesisOutlineController.submitOutline(...)` → `ThesisOutlineServiceImpl.submitOutline(...)`
  - Ngoài ra các API dùng chung `DocumentFileValidator.validateDocumentFile(...)` / `PlagiarismReportExtractorService.verifyAndValidateStrict(...)` cũng chịu ảnh hưởng tương tự nếu server chưa build & restart lại:
    - `POST /report/submit`
    - `POST /report/progress-report`
    - `PUT /report/{publicId}/review`
    - `POST /defense-revision/{revisionPublicId}/submission`
- **File liên quan phía FE (`Frontend/Student`)**:
  - `Frontend/Student/src/features/outline_management/services/outline.service.ts`
  - `Frontend/Student/src/features/outline_management/components/SubmitOutlineFileModal.tsx`
  - `Frontend/Student/src/features/outline_management/hooks/useOutlineManagement.ts`
  - `Frontend/Student/src/features/outline_management/utils/outlineDeadline.ts`
- **File liên quan phía BE (`tlu_gpms_system`)**:
  - `src/main/java/com/example/tlu_gpms_system/configuration/exception/ErrorCode.java` (`DOCUMENT_FILE_NAME_INVALID`, dòng 487–488)
  - `src/main/java/com/example/tlu_gpms_system/common/utils/file/DocumentFileValidator.java`
  - `src/main/java/com/example/tlu_gpms_system/common/utils/pdf_scanner/PlagiarismReportExtractorService.java`
  - `src/main/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisOutlineServiceImpl.java`
  - `src/main/java/com/example/tlu_gpms_system/features/report/service/impl/ThesisReportServiceImpl.java`
- **Kết luận nguồn gốc lỗi**: **Lỗi phía Backend runtime (server BE đang chạy bản build cũ chưa restart & chưa compile lại sau khi sửa source, đồng thời bộ test BE vẫn còn giữ assertion cũ). Phía Frontend không còn kiểm tra quy chuẩn tên file.**

---

## 2. Hiện tượng thực tế

Sau khi cả FE và BE đã cập nhật theo thông báo bỏ kiểm tra tên file `Tenlop_MaSV_HoVaTen`:
- Sinh viên mở modal **Tải lên tệp đề cương** (`SubmitOutlineFileModal`), chọn file có tên tự do (không theo mẫu `Tenlop_MaSV_HoVaTen.<ext>`, ví dụ `decuong.pdf`).
- FE cho phép chọn file và hiển thị trạng thái *"Sẵn sàng để nộp"* (không báo lỗi validate phía client).
- Khi bấm **Nộp đề cương** (`POST /outline/submit`), hệ thống vẫn hiển thị thông báo lỗi:
  > `"Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)"`

---

## 3. Chứng minh không phải lỗi Frontend (`Frontend/Student/src/features/outline_management`)

Đã kiểm tra toàn bộ thư mục `Frontend/Student/src/features/outline_management`:
1. **`outline.service.ts` (`validateOutlineFile`, dòng 18–34)**:
   - Hàm `isValidDocumentFileName` đã bị xóa hoàn toàn.
   - `validateOutlineFile` hiện chỉ kiểm tra 3 điều kiện:
     1. File rỗng / chưa chọn (`!file || file.size === 0 || !file.name.trim()`).
     2. Phần mở rộng nằm trong `['doc', 'docx', 'pdf']`.
     3. Dung lượng `< 10 MB` (`OUTLINE_MAX_FILE_SIZE_BYTES`).
2. **`SubmitOutlineFileModal.tsx`**:
   - Chỉ gọi `validateOutlineFile(f)` khi chọn file; khi bấm **Nộp đề cương**, component gọi thẳng `onSubmitFile({ file: selectedFile })` → `outlineService.submitOutline` (`POST /outline/submit`).
   - Phần UI cũng đã xóa dòng yêu cầu `Tenlop_MaSV_HoVaTen.pdf`.
3. **`useOutlineManagement.ts` (`useSubmitOutline`) & `outlineDeadline.ts` (`getOutlineSubmitErrorMessage`)**:
   - Toàn bộ `Frontend/Student/src` không còn bất kỳ chuỗi literal nào chứa `"Tên file không đúng định dạng"`.
   - Khi `POST /outline/submit` thất bại, `useSubmitOutline.onError` gọi `toast.error(getOutlineSubmitErrorMessage(error))`, và `getOutlineSubmitErrorMessage` rơi vào nhánh `default: return error.message || ...`.
   - Như vậy, thông báo `"Tên file không đúng định dạng! Vui lòng đổi tên file theo định dạng Tenlop_MaSV_HoVaTen (VD: DHKTPM17A_22110001_NguyenVanAn.pdf)"` chính xác là `message` của `ErrorCode.DOCUMENT_FILE_NAME_INVALID` (`4000`) do Backend (`http://localhost:8080`) trả về.

---

## 4. Phân tích nguyên nhân gốc rễ phía Backend (`tlu_gpms_system`)

### 4.1. Tiến trình BE đang chạy trên cổng `8080` là bản cũ (chưa compile lại & chưa restart)
Kiểm tra thực tế môi trường đang chạy vào thời điểm `2026-11-30 00:54`:
- FE (`Frontend/Student/.env.local`) gọi tới `VITE_API_BASE_URL=http://localhost:8080`.
- Tiến trình Java đang lắng nghe cổng `8080` (`com.example.tlu_gpms_system.TluGpmsSystemApplication`, PID `29064`, chạy classpath `target/classes` từ IntelliJ) được khởi chạy lúc **`2026-11-30 00:03:50`**.
- Trong `pom.xml`, Backend **không** sử dụng `spring-boot-devtools`, nên JVM không tự động nạp lại bytecode khi file `.java`/`.class` thay đổi.
- Trong khi đó, các file sửa bỏ `validateDocumentFileName(...)` trong working tree BE (`DocumentFileValidator.java`, `PlagiarismReportExtractorService.java`, `ThesisOutlineServiceImpl.java`, `ThesisReportServiceImpl.java`) chưa được commit và có thời điểm chỉnh sửa là **`2026-11-30 00:37:15`**, còn các file `.class` trong `target/classes/` được biên dịch lúc **`2026-11-30 00:36:00` – `00:36:03`**:
  - JVM PID `29064` (khởi chạy lúc `00:03:50`) vẫn đang thực thi **bytecode cũ trước `00:36:00`** — phiên bản vẫn còn gọi `PlagiarismReportExtractorService.validateDocumentFileName(file)` bên trong `DocumentFileValidator.validateDocumentFile(...)` và `ThesisOutlineServiceImpl.submitOutline(...)`, dẫn đến ném `AppException(ErrorCode.DOCUMENT_FILE_NAME_INVALID)`.
  - Ngoài ra, timestamp `.java` (`00:37:15`) mới hơn timestamp `.class` (`00:36:03`), nên nếu chỉ restart mà không rebuild lại toàn bộ module cũng có nguy cơ lệch bytecode với source hiện tại.

### 4.2. Các điểm tồn đọng liên quan trong source & test BE cần kiểm tra
1. **`ErrorCode.java` (dòng 487–488)**:
   - `DOCUMENT_FILE_NAME_INVALID(4000, "Tên file không đúng định dạng! ...")` vẫn còn trong enum. Nếu có bất kỳ file hoặc bản build nào còn tham chiếu tới nó, BE sẽ trả đúng thông báo lỗi này.
2. **Các test cũ của BE vẫn đang kiểm tra & kỳ vọng `ErrorCode.DOCUMENT_FILE_NAME_INVALID` sẽ bị ném ra** (nếu chạy `mvn test` / CI sẽ fail với code mới):
   - `src/test/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisOutlineServiceImplTest.java` (dòng 630–641)
   - `src/test/java/com/example/tlu_gpms_system/features/outline/controller/NopDeCuongIntegrationTest.java` (dòng 902–922)
   - `src/test/java/com/example/tlu_gpms_system/features/report/service/impl/ThesisReportServiceImplTest.java` (dòng 736–749, 981–989)
   - `src/test/java/com/example/tlu_gpms_system/features/report/controller/NopBaoCaoIntegrationTest.java` (dòng 974–993)
   - `src/test/java/com/example/tlu_gpms_system/features/report/controller/NopPhieuTheoDoiIntegrationTest.java` (dòng 934–954)
   - `src/test/java/com/example/tlu_gpms_system/features/report/controller/DuyetBaoCaoIntegrationTest.java` (dòng 1225–1244)

---

## 5. Hướng dẫn khắc phục & kiểm tra cho team Backend

1. **Clean, Rebuild & Restart lại server Backend**:
   - Dừng hoàn toàn tiến trình `TluGpmsSystemApplication` đang chiếm cổng `8080` (PID cũ chạy từ trước khi sửa code).
   - Build lại sạch để đảm bảo `target/classes` đồng bộ 100% với source mới nhất (`mvn clean compile` hoặc **Build → Rebuild Project** trong IntelliJ), sau đó khởi chạy lại `TluGpmsSystemApplication`.
2. **Xác nhận không còn lời gọi kiểm tra tên file `Tenlop_MaSV_HoVaTen` ở toàn bộ codebase BE**:
   - Tìm kiếm `DOCUMENT_FILE_NAME_INVALID` và `validateDocumentFileName` trong `src/main/java`: đảm bảo không còn bất kỳ `throw new AppException(ErrorCode.DOCUMENT_FILE_NAME_INVALID)` nào ở mọi service/validator.
3. **Cập nhật các test BE bị lỗi thời**:
   - Cập nhật các test case tại `ThesisOutlineServiceImplTest`, `NopDeCuongIntegrationTest`, `ThesisReportServiceImplTest`, `NopBaoCaoIntegrationTest`, `NopPhieuTheoDoiIntegrationTest`, `DuyetBaoCaoIntegrationTest` từ "reject tên file không theo `Tenlop_MaSV_HoVaTen`" sang "chấp nhận tên file tự do (ví dụ `decuong.pdf`, `BaoCaoFinal.docx`, `PhieuTheoDoi.pdf`, `BaoCaoDaoVan.pdf`)".
4. **Test lại API thực tế sau khi restart**:
   - Gửi `POST /outline/submit` với file tên tự do (ví dụ `decuong.pdf`, hợp lệ về định dạng `.pdf`/`.doc`/`.docx` và `< 10 MB`) khi đề tài đang ở `STAGE_2_TOPIC_CONFIRMED` và hạn nộp đang `OPEN` → kỳ vọng HTTP `200`, `code = 1000`, `"Nộp đề cương thành công"`.
   - Kiểm tra tương tự với `POST /report/submit`, `POST /report/progress-report`, `PUT /report/{publicId}/review`, `POST /defense-revision/{revisionPublicId}/submission`.
