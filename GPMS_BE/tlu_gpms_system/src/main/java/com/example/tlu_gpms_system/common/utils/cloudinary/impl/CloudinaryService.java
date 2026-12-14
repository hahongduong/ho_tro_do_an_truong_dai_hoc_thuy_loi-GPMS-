package com.example.tlu_gpms_system.common.utils.cloudinary.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;

import java.io.IOException;
import java.text.Normalizer;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class CloudinaryService implements CloudinaryFunction {

    private final Cloudinary cloudinary;

    @Override
    public String uploadImage(MultipartFile file) {
        if (file.getOriginalFilename() == null) {
            throw new IllegalArgumentException("File name không được để trống");
        }
        // Lấy tên file
        String publicValue = generatePublicValue(file.getOriginalFilename());
        try {
            Map uploadResult = cloudinary.uploader()
                    .upload(file.getBytes(), ObjectUtils.asMap("public_id", publicValue));
            return uploadResult.get("secure_url").toString();
        } catch(IOException e) {
            deleteImage(publicValue);
            throw new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL);
        }
    }

    @Override
    public String uploadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.FILE_EMPTY);
        }
        String originalFilename = StringUtils.isBlank(file.getOriginalFilename()) ? "file" : file.getOriginalFilename();
        String publicValue = generateRawPublicValue(originalFilename);
        try {
            // Dùng resource_type=auto để hỗ trợ upload tài liệu đề cương/báo cáo (PDF, DOCX...) lên Cloudinary
            Map uploadResult = cloudinary.uploader()
                    .upload(file.getBytes(), ObjectUtils.asMap("public_id", publicValue, "resource_type", "auto"));
            return uploadResult.get("secure_url").toString();
        } catch (IOException | RuntimeException e) {
            log.error("Upload file lên Cloudinary thất bại: {}", e.getMessage());
            throw new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL);
        }
    }

    @Override
    public boolean deleteImage(String publicId) {
        try {
            Map result = cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
            // Cloudinary trả về {"result":"ok"} nếu xóa thành công
            return "ok".equals(result.get("result"));
        } catch (IOException e) {
            throw new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL);
        }
    }

    /**
     * Upload tài liệu dạng "raw" để nhận mọi định dạng (docx, xlsx, pptx, zip...);
     * kiểu "image" mặc định của uploadImage sẽ bị Cloudinary từ chối với các file này.
     * Với "raw", public_id phải giữ đuôi file để link tải về đúng định dạng.
     */
    @Override
    public CloudinaryUploadResult uploadFile(MultipartFile file, String folder) {
        if (file.getOriginalFilename() == null) {
            throw new IllegalArgumentException("File name không được để trống");
        }
        try {
            return uploadRaw(file.getBytes(), file.getOriginalFilename(), folder);
        } catch (IOException e) {
            log.error("Đọc file upload thất bại: {}", e.getMessage());
            throw new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL);
        }
    }

    @Override
    public CloudinaryUploadResult uploadFile(byte[] content, String fileName, String folder) {
        if (content == null || content.length == 0) {
            throw new AppException(ErrorCode.FILE_EMPTY);
        }
        return uploadRaw(content, StringUtils.isBlank(fileName) ? "file" : fileName, folder);
    }

    private CloudinaryUploadResult uploadRaw(byte[] content, String fileName, String folder) {
        String publicValue = generateRawPublicValue(fileName);
        try {
            Map uploadResult = cloudinary.uploader().upload(content, ObjectUtils.asMap(
                    "public_id", publicValue,
                    "folder", folder,
                    "resource_type", "raw"));
            Object bytes = uploadResult.get("bytes");
            return new CloudinaryUploadResult(
                    uploadResult.get("secure_url").toString(),
                    uploadResult.get("public_id").toString(),
                    bytes instanceof Number number ? number.longValue() : (long) content.length);
        } catch (Exception e) {
            // Cloudinary ném RuntimeException khi API trả lỗi (quá dung lượng, sai cấu hình...), IOException khi đọc file
            log.error("Upload tài liệu lên Cloudinary thất bại: {}", e.getMessage());
            throw new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL);
        }
    }

    @Override
    public boolean deleteFile(String publicId) {
        try {
            Map result = cloudinary.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", "raw"));
            return "ok".equals(result.get("result"));
        } catch (Exception e) {
            throw new AppException(ErrorCode.CLOUDINARY_SERVICE_FAIL);
        }
    }

    // Tạo public_id cho file raw: <uuid>_<tên không dấu>.<đuôi>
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
        return extension.isEmpty() ? publicValue : publicValue + "." + extension;
    }

    public String generatePublicValue(String originalName) {
        String fileName = getFileName(originalName)[0];
        return StringUtils.join(UUID.randomUUID().toString(), "_", fileName);
    }

    public String[] getFileName(String originalName) {
        return originalName.split("\\.");
    }
}
