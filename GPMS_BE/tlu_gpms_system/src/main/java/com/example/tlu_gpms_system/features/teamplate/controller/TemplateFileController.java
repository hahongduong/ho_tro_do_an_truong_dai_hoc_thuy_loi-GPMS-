package com.example.tlu_gpms_system.features.teamplate.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileCreationRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileUpdateRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.response.TemplateFileResponse;
import com.example.tlu_gpms_system.features.teamplate.service.TemplateFileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * API quản lý tài liệu của Trưởng bộ môn (lưu trữ trên Cloudinary).
 * Phân quyền HEAD_OF_MAJOR đặt ở TemplateFileServiceImpl.
 */
@RestController
@RequiredArgsConstructor
public class TemplateFileController {

    private final TemplateFileService templateFileService;

    // Danh sách tài liệu cho TBM & Giáo viên
    @GetMapping("/template")
    public APIResponse<PageResponse<TemplateFileResponse>> getAll(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "fileType", required = false) FileType fileType,
            @PageableDefault(size = 10, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return APIResponse.<PageResponse<TemplateFileResponse>>builder()
                .code(1000)
                .data(templateFileService.getAll(keyword, fileType, pageable))
                .build();
    }

    // Danh sách tài liệu cho sinh viên
    @GetMapping("/template/shared")
    public APIResponse<PageResponse<TemplateFileResponse>> getVisibleTemplates(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "fileType", required = false) FileType fileType,
            @PageableDefault(size = 10, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return APIResponse.<PageResponse<TemplateFileResponse>>builder()
                .code(1000)
                .data(templateFileService.getVisibleTemplates(keyword, fileType, pageable))
                .build();
    }

    // Tải tài liệu mới: multipart gồm part "file" + các trường fileName (tùy chọn), fileType
    @PostMapping(value = "/template", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<Void> create(
            @RequestPart("file") MultipartFile file,
            @Valid @ModelAttribute TemplateFileCreationRequest request) {
        templateFileService.create(file, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Thêm mới tài liệu thành công")
                .build();
    }

    // Cập nhật tài liệu: đổi tên / loại, gửi kèm part "file" nếu muốn thay file mới
    @PutMapping(value = "/template/{publicId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public APIResponse<Void> update(
            @PathVariable("publicId") UUID publicId,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @Valid @ModelAttribute TemplateFileUpdateRequest request) {
        templateFileService.update(publicId, file, request);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Cập nhật tài liệu thành công")
                .build();
    }

    // Xóa tài liệu (chỉ xóa bản ghi DB)
    @DeleteMapping("/template/{publicId}")
    public APIResponse<Void> delete(@PathVariable("publicId") UUID publicId) {
        templateFileService.delete(publicId);
        return APIResponse.<Void>builder()
                .code(1000)
                .message("Xóa tài liệu thành công")
                .build();
    }
}
