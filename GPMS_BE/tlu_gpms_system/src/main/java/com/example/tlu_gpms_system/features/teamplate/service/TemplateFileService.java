package com.example.tlu_gpms_system.features.teamplate.service;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileCreationRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileUpdateRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.response.TemplateFileResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Quản lý tài liệu (biểu mẫu, hướng dẫn...) của Trưởng bộ môn, lưu trữ trên Cloudinary.
 */
public interface TemplateFileService {

    // Danh sách tài liệu: lọc tùy chọn theo tên và loại
    PageResponse<TemplateFileResponse> getAll(String keyword, FileType fileType, Pageable pageable);

    // Danh sách tài liệu cho sinh viên: chỉ gồm OUTLINE, FINAL_REPORT, DEFENSE_PRESENTATION
    PageResponse<TemplateFileResponse> getVisibleTemplates(String keyword, FileType fileType, Pageable pageable);

    // Tải tài liệu mới lên Cloudinary và lưu thông tin
    void create(MultipartFile file, TemplateFileCreationRequest request);

    // Đổi tên / loại và (tùy chọn) thay file mới
    void update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request);

    // Xóa bản ghi tài liệu trong DB (giữ nguyên file trên Cloudinary)
    void delete(UUID publicId);
}
