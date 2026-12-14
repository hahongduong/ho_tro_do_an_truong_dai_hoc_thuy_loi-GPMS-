package com.example.tlu_gpms_system.common.utils.file;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;

/**
 * Tiện ích kiểm tra file tài liệu tải lên dùng chung cho GĐ 3 và GĐ 4
 * (đề cương, phiếu theo dõi tiến độ, báo cáo cuối kỳ, báo cáo kiểm tra trùng lặp).
 */
public final class DocumentFileValidator {

    /**
     * Dung lượng tối đa cho phép: nhỏ hơn 10 MB (tương thích giới hạn lưu trữ Cloudinary).
     */
    public static final long MAX_DOCUMENT_FILE_SIZE_BYTES = 10L * 1024 * 1024;

    /**
     * Danh sách phần mở rộng tài liệu được phép tải lên.
     */
    public static final Set<String> ALLOWED_DOCUMENT_EXTENSIONS = Set.of("doc", "docx", "pdf");

    private DocumentFileValidator() {
    }

    /**
     * Kiểm tra file tài liệu không rỗng, có tên file gốc hợp lệ, đúng định dạng (.doc, .docx, .pdf)
     * và dung lượng nhỏ hơn 10 MB trước khi upload lên Cloudinary.
     */
    public static void validateDocumentFile(
            MultipartFile file,
            ErrorCode emptyError,
            ErrorCode invalidFormatError,
            ErrorCode tooLargeError
    ) {
        if (file == null || file.isEmpty()
                || file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()) {
            throw new AppException(emptyError);
        }

        String originalName = file.getOriginalFilename().trim();
        int slashIndex = Math.max(originalName.lastIndexOf('/'), originalName.lastIndexOf('\\'));
        String fileNameOnly = slashIndex >= 0 ? originalName.substring(slashIndex + 1).trim() : originalName;
        if (fileNameOnly.isEmpty()) {
            throw new AppException(emptyError);
        }

        int dotIndex = fileNameOnly.lastIndexOf('.');
        String extension = (dotIndex > 0 && dotIndex < fileNameOnly.length() - 1)
                ? fileNameOnly.substring(dotIndex + 1).toLowerCase(Locale.ROOT)
                : "";
        if (!ALLOWED_DOCUMENT_EXTENSIONS.contains(extension)) {
            throw new AppException(invalidFormatError);
        }

        if (file.getSize() >= MAX_DOCUMENT_FILE_SIZE_BYTES) {
            throw new AppException(tooLargeError);
        }
    }
}

