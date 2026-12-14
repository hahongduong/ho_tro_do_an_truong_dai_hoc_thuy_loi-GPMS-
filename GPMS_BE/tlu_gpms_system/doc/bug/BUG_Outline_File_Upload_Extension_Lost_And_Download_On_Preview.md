# Báo Cáo Lỗi (Bug Report): File Đề Cương Bị Mất Đuôi Định Dạng Khi Upload Lên Cloudinary, Bị Đổi Tên Dính UUID Và Bị Ép Tải Xuống Khi Xem Trực Tiếp

## 1. Thông tin chung
- **Phân hệ**: Quản lý Đề cương (`outline`) & Tiện ích lưu trữ Cloudinary (`common.utils.cloudinary`)
- **Màn hình bị ảnh hưởng (FE)**:
  - **Portal Sinh viên (`Frontend/Student`)**:
    - `src/features/outline_management/pages/StudentOutlinePage.tsx` (Bảng **Lịch sử nộp đề cương** — cột **Tên tệp**)
    - `src/features/outline_management/pages/StudentOutlinePreviewPage.tsx` (Màn hình xem trước đề cương)
  - **Portal Giảng viên (`Frontend/Lecturer`)**:
    - `src/features/lecturer/outline_review/components/OutlineReviewModals.tsx` (Modal Lịch sử nộp đề cương)
    - `src/features/lecturer/outline_review/components/OutlineClassroomPreviewModal.tsx` (Màn hình xem trước của giảng viên)
- **Thành phần liên quan (BE — `tlu_gpms_system`)**:
  - `src/main/java/com/example/tlu_gpms_system/common/utils/cloudinary/impl/CloudinaryService.java` (Các phương thức `uploadFile`, `generatePublicValue`, `getFileName`)
  - `src/main/java/com/example/tlu_gpms_system/features/outline/service/impl/ThesisOutlineServiceImpl.java` (Phương thức `submitOutline`, dòng 123: `cloudinaryFunction.uploadFile(file)`)
  - `src/main/java/com/example/tlu_gpms_system/features/outline/entity/ThesisOutline.java` & `ThesisOutlineHistory.java` (Chỉ lưu `outlineFile`/`outlineHistoryFile` là chuỗi URL Cloudinary, chưa lưu `fileName` gốc)
  - `src/main/java/com/example/tlu_gpms_system/features/outline/dto/response/ThesisOutlineResponse.java` & `ThesisOutlineHistoryResponse.java`
- **Mức độ ưu tiên**: Nghiêm trọng – Cao (Làm hỏng định dạng file đề cương nộp lên hệ thống, file tải về máy bị mất đuôi `.docx` khiến Windows không nhận diện được phần mềm mở; không xem trước được tài liệu trên trình duyệt).

---

## 2. Mô tả lỗi (Summary)
Khi sinh viên thực hiện nộp đề cương đồ án tốt nghiệp với file hợp lệ (ví dụ: `63CNTT1_2151062704_Nguyễn Hồng Anh.docx`):
1. **File bị mất phần mở rộng (extension) và bị đổi tên dính UUID**:
   - Khi sinh viên nộp file `63CNTT1_2151062704_Nguyễn Hồng Anh.docx`, trên bảng lịch sử nộp đề cương của cả sinh viên và giảng viên, tên file lại hiển thị thành:
     `b8209cf9-5abb-4b6b-8e8c-601b3a2f28ff_63CNTT1_2151062704_Nguyễn Hồng Anh` (bị gán chuỗi UUID ở đầu và **hoàn toàn mất đuôi `.docx`**).
2. **File tải về máy tính là file trắng không có định dạng**:
   - Do URL Cloudinary không có đuôi file, khi người dùng tải file về máy, Windows nhận file không có phần mở rộng (chỉ có tên không đuôi), người dùng phải tự đổi tên thủ công thêm `.docx` thì Microsoft Word mới mở được.
3. **Bấm vào icon con mắt xem đề cương thì bị trình duyệt ép tải xuống**:
   - Do file trên Cloudinary được lưu dưới dạng `raw` không có extension, Cloudinary trả về header `Content-Type: application/octet-stream` kèm `Content-Disposition: attachment`.
   - Trình duyệt web khi truy cập link này bắt buộc phải tải file về máy (Download) thay vì hiển thị nội dung tài liệu. Đồng thời các trình xem tài liệu trực tuyến (Google Docs Viewer / Microsoft Office Viewer) cũng không thể phân giải file vì URL không chứa đuôi định dạng file hợp lệ.

---

## 3. Các bước tái hiện (Steps to Reproduce)
1. **Sinh viên** đăng nhập vào portal `Frontend/Student`, truy cập trang **Đề cương** (`/student/outline`).
2. Bấm nút **TẢI TỆP LÊN**, chọn một file đề cương hợp lệ có tên đúng chuẩn: `63CNTT1_2151062704_Nguyễn Hồng Anh.docx` (dung lượng < 10 MB).
3. Bấm **Nộp đề cương** (`POST /outline/submit`).
4. Quan sát bảng **Lịch sử nộp đề cương** ở cột **Tên tệp**:
   - Tên tệp hiển thị có dạng: `b8209cf9-5abb-4b6b-8e8c-601b3a2f28ff_63CNTT1_2151062704_Nguyễn Hồng Anh` (mất `.docx`).
5. Kiểm tra giá trị trường `outlineFile` trong response của `GET /outline/my-outline`:
   `https://res.cloudinary.com/<cloud>/raw/upload/v.../b8209cf9-5abb-4b6b-8e8c-601b3a2f28ff_63CNTT1_2151062704_Nguyễn Hồng Anh` (URL không có đuôi `.docx`).
6. Click vào link hoặc icon con mắt xem tệp: Trình duyệt tự động download file không có đuôi định dạng về máy.

---

## 4. Kết quả thực tế vs. Kết quả mong đợi

| Tiêu chí | Kết quả thực tế (Actual Result) | Kết quả mong đợi (Expected Result) |
|---|---|---|
| **Định dạng file trên Cloudinary** | `public_id` bị cắt mất đuôi file: `b8209cf9-..._63CNTT1_2151062704_Nguyễn Hồng Anh` (không có `.docx` hoặc `.pdf`). | `public_id` giữ nguyên phần mở rộng của file gốc: `b8209cf9-..._63CNTT1_2151062704_NguyenHongAnh.docx`. |
| **URL lưu trong database (`outline_file`)** | `https://res.cloudinary.com/.../raw/upload/v.../uuid_TenFile` (không có đuôi file). | `https://res.cloudinary.com/.../raw/upload/v.../uuid_TenFile.docx` (có đầy đủ đuôi định dạng file). |
| **Tên file khi tải về máy** | File không có phần mở rộng (`.docx`), Windows không biết mở bằng phần mềm nào. | File giữ nguyên định dạng `.docx`, mở trực tiếp bằng Microsoft Word bình thường. |
| **Tên file hiển thị trên UI** | Dính tiền tố UUID dài ngoặc: `b8209cf9-5abb-4b6b-8e8c-601b3a2f28ff_...`. | Tên file gọn gàng: `63CNTT1_2151062704_Nguyễn Hồng Anh.docx`. |
| **Hành vi khi xem tài liệu (icon con mắt)** | Bị Cloudinary ép tải xuống máy (Download) do header `application/octet-stream`. | Trình duyệt xem được trực tiếp nội dung tài liệu (PDF inline hoặc qua trình xem tài liệu trực tuyến). |

---

## 5. Nguyên nhân gốc rễ (Root Cause Analysis)

### 5.1. Cắt cụt phần mở rộng (extension) trong `CloudinaryService.java`
Tại `CloudinaryService.java`, phương thức `uploadFile(MultipartFile file)` (dòng 45–60) đang được `ThesisOutlineServiceImpl.submitOutline` gọi:
```java
@Override
public String uploadFile(MultipartFile file) {
    if (file == null || file.isEmpty()) {
        throw new AppException(ErrorCode.FILE_EMPTY);
    }
    String originalFilename = StringUtils.isBlank(file.getOriginalFilename()) ? "file" : file.getOriginalFilename();
    String publicValue = generatePublicValue(originalFilename); // <-- LỖI TẠI ĐÂY
    try {
        Map uploadResult = cloudinary.uploader()
                .upload(file.getBytes(), ObjectUtils.asMap("public_id", publicValue, "resource_type", "auto"));
        return uploadResult.get("secure_url").toString();
    } catch (IOException | RuntimeException e) {
        log.error("Upload file lên Cloudinary thất bại: {}", e.getMessage());
        throw new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL);
    }
}
```

Và hàm `generatePublicValue(String originalName)` (dòng 131–138):
```java
public String generatePublicValue(String originalName) {
    String fileName = getFileName(originalName)[0]; // <-- CẮT BỎ TOÀN BỘ PHẦN SAU DẤU CHẤM
    return StringUtils.join(UUID.randomUUID().toString(), "_", fileName);
}

public String[] getFileName(String originalName) {
    return originalName.split("\\."); // <-- Chỉ lấy phần tử [0], vứt bỏ extension
}
```

**Hệ quả của đoạn code trên**:
- Với file `63CNTT1_2151062704_Nguyễn Hồng Anh.docx`:
  + `getFileName(originalName)[0]` trả về `"63CNTT1_2151062704_Nguyễn Hồng Anh"` (mất hoàn toàn `.docx`).
  + `generatePublicValue` trả về: `b8209cf9-5abb-4b6b-8e8c-601b3a2f28ff_63CNTT1_2151062704_Nguyễn Hồng Anh`.
  + Gửi lên Cloudinary với `public_id = publicValue`.
  + Với Cloudinary, các file không phải ảnh (như `.docx`, `.doc`) khi upload với `resource_type: auto` sẽ được Cloudinary phân loại vào tài nguyên **`raw`**.
  + Đối với tài nguyên dạng `raw` trong Cloudinary, **`public_id` bắt buộc phải có phần mở rộng** (ví dụ `.docx`, `.pdf`). Nếu không có phần mở rộng, URL sinh ra sẽ không có phần mở rộng và Cloudinary sẽ phục vụ file đó với `Content-Type: application/octet-stream` kèm `Content-Disposition: attachment`.

### 5.2. Trong `CloudinaryService.java` đã có sẵn hàm `generateRawPublicValue` chuẩn nhưng chưa được dùng cho `uploadFile`
Ngay trong `CloudinaryService.java` (dòng 79–129), khi phát triển tính năng cho `TemplateFileServiceImpl`, tác giả đã viết riêng phương thức `uploadFile(MultipartFile file, String folder)` và hàm tạo public_id chuẩn cho file raw:
```java
public String generateRawPublicValue(String originalName) {
    int dotIndex = originalName.lastIndexOf('.');
    String baseName = dotIndex > 0 ? originalName.substring(0, dotIndex) : originalName;
    String extension = dotIndex > 0 ? originalName.substring(dotIndex + 1).toLowerCase() : "";

    String safeName = Normalizer.normalize(baseName, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .replace('đ', 'd').replace('Đ', 'D')
            .replaceAll("[^A-Za-z0-9_-]+", "_")
            .replaceAll("^_+|_+$", "");
    if (safeName.length() > 100) {
        safeName = safeName.substring(0, 100);
    }
    String publicValue = safeName.isEmpty()
            ? UUID.randomUUID().toString()
            : StringUtils.join(UUID.randomUUID().toString(), "_", safeName);
    return extension.isEmpty() ? publicValue : publicValue + "." + extension; // <-- CÓ GIỮ EXTENSION
}
```
Nhưng phương thức `uploadFile(MultipartFile file)` (chỉ có 1 tham số) dùng cho Đề cương (`ThesisOutlineServiceImpl`) và Báo cáo (`ThesisReportServiceImpl`) lại bị gọi nhầm sang `generatePublicValue` (hàm vốn chỉ dành cho ảnh `uploadImage`).

### 5.3. Entity `ThesisOutline` và `ThesisOutlineHistory` chưa lưu `fileName` gốc
- Hiện tại bảng `thesis_outline` và `thesis_outline_history` chỉ có cột `outline_file` / `outline_history_file` lưu URL Cloudinary.
- Do không có cột `fileName` (lưu tên file gốc lúc sinh viên nộp như `63CNTT1_2151062704_Nguyễn Hồng Anh.docx`), Frontend buộc phải bóc tách tên file từ URL Cloudinary bằng hàm `extractOutlineFileName(fileUrl)`. Khi URL bị dính UUID và mất đuôi file, Frontend không có nguồn dữ liệu nào khác để hiển thị đúng tên file gốc.

---

## 6. Đề xuất hướng xử lý phía Backend (Proposed Solution for Backend)

### 6.1. Sửa `CloudinaryService.java` để giữ nguyên extension của file khi upload (Bắt buộc)
Tại `CloudinaryService.java`, sửa lại phương thức `uploadFile(MultipartFile file)`:
Sử dụng `generateRawPublicValue(originalFilename)` thay vì `generatePublicValue(originalFilename)`:

```java
@Override
public String uploadFile(MultipartFile file) {
    if (file == null || file.isEmpty()) {
        throw new AppException(ErrorCode.FILE_EMPTY);
    }
    String originalFilename = StringUtils.isBlank(file.getOriginalFilename()) ? "file" : file.getOriginalFilename();
    // Dùng generateRawPublicValue để giữ nguyên đuôi file (.docx, .pdf, .doc) và làm sạch tên file an toàn
    String publicValue = generateRawPublicValue(originalFilename);
    try {
        Map uploadResult = cloudinary.uploader()
                .upload(file.getBytes(), ObjectUtils.asMap("public_id", publicValue, "resource_type", "auto"));
        return uploadResult.get("secure_url").toString();
    } catch (IOException | RuntimeException e) {
        log.error("Upload file lên Cloudinary thất bại: {}", e.getMessage());
        throw new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL);
    }
}
```

Khi sửa như trên:
- File `63CNTT1_2151062704_Nguyễn Hồng Anh.docx` sẽ được tạo `public_id` dạng:
  `<uuid>_63CNTT1_2151062704_NguyenHongAnh.docx`
- URL Cloudinary trả về:
  `https://res.cloudinary.com/<cloud>/raw/upload/v.../<uuid>_63CNTT1_2151062704_NguyenHongAnh.docx`
- File có đầy đủ đuôi `.docx`: Khi người dùng tải về máy, file được mở đúng bằng Microsoft Word.
- Khi xem trực tiếp trên trình duyệt hoặc qua Google Docs / Office Viewer, các viewer nhận diện được định dạng `.docx` và hiển thị nội dung tài liệu bình thường.

### 6.2. (Khuyến nghị nâng cấp) Lưu thêm trường `fileName` trong `ThesisOutline` và `ThesisOutlineHistory`
Tương tự như module `TemplateFile` (`File` entity có cột `fileName` lưu tên file gốc):
1. Thêm cột `file_name` trong `ThesisOutline.java` và `ThesisOutlineHistory.java`:
   ```java
   @Column(name = "file_name")
   String fileName;
   ```
2. Trong `ThesisOutlineServiceImpl.submitOutline`:
   ```java
   String originalFileName = file.getOriginalFilename();
   targetOutline.setFileName(originalFileName);
   ...
   history.setFileName(originalFileName);
   ```
3. Trả về `fileName` trong `ThesisOutlineResponse` và `ThesisOutlineHistoryResponse` để Frontend hiển thị trực tiếp `item.fileName` nguyên bản có dấu của sinh viên mà không cần trích xuất từ URL.

---

## 7. Các cập nhật tương ứng phía Frontend (Đã thực hiện)
1. **Lọc bỏ tiền tố UUID trong `extractOutlineFileName` (`outline.service.ts`)**:
   - Bổ sung regex tự động cắt bỏ tiền tố UUID (`/^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}_/`) khi hiển thị tên file từ URL Cloudinary, giúp tên file không còn bị dính chuỗi UUID xấu xí ở đầu.
2. **Chuyển nút xem file (icon con mắt) sang mở trang xem trước thay vì tải trực tiếp (`StudentOutlinePage.tsx`)**:
   - Nút con mắt `<Eye />` đã được chuyển hướng trỏ tới trang `/student/outline/preview?url=...&file=...` trong tab mới.
3. **Tích hợp trình xem tài liệu trực tuyến trong `StudentOutlinePreviewPage.tsx`**:
   - Nếu là file `.pdf`: hiển thị trực tiếp qua `iframe`.
   - Nếu là file `.docx` / `.doc`: nhúng qua trình xem tài liệu trực tuyến Google Docs Viewer, kèm nút tải xuống và mở link gốc nếu cần.
