package com.example.tlu_gpms_system.features.teamplate.service.impl;

import com.example.tlu_gpms_system.common.dto.PageResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.service.AuthenticationService;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileCreationRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.request.TemplateFileUpdateRequest;
import com.example.tlu_gpms_system.features.teamplate.dto.response.TemplateFileResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.File;
import com.example.tlu_gpms_system.features.teamplate.mapper.TemplateFileMapping;
import com.example.tlu_gpms_system.features.teamplate.repository.FileRepository;
import com.example.tlu_gpms_system.features.teamplate.service.TemplateFileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateFileServiceImpl implements TemplateFileService {

    // Thư mục chứa tài liệu của Trưởng bộ môn trên Cloudinary
    private static final String CLOUDINARY_FOLDER = "gpms/templates";

    // Các định dạng tài liệu được phép tải lên
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "zip", "rar");

    // Loại tài liệu được hiển thị ở danh sách của sinh viên; các loại khác bị ẩn
    private static final Set<FileType> SHARED_TYPES =
            EnumSet.of(FileType.OUTLINE, FileType.FINAL_REPORT, FileType.DEFENSE_PRESENTATION);

    private final FileRepository fileRepository;
    private final TemplateFileMapping templateFileMapping;
    private final CloudinaryFunction cloudinaryFunction;
    // Feature account: lấy tài khoản đang đăng nhập làm người tải lên
    private final AuthenticationService authenticationService;

    @Override
    @Transactional(readOnly = true)
    // Danh sách đầy đủ (gồm cả loại nội bộ như phiếu nhận xét) chỉ dành cho cán bộ; sinh viên dùng /template/shared
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR', 'SECRETARY', 'CHAIRPERSON', 'COUNCIL_MEMBER', "
            + "'SUPERVISOR', 'EXAMINER', 'COMMENTING_LECTURER')")
    public PageResponse<TemplateFileResponse> getAll(String keyword, FileType fileType, Pageable pageable) {
        return PageResponse.from(fileRepository.search(normalizeKeyword(keyword), fileType, pageable)
                .map(templateFileMapping::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TemplateFileResponse> getVisibleTemplates(String keyword, FileType fileType, Pageable pageable) {
        // Lọc theo loại không được hiển thị thì chắc chắn rỗng, không cần truy vấn DB
        if (fileType != null && !SHARED_TYPES.contains(fileType)) {
            return PageResponse.from(Page.<TemplateFileResponse>empty(pageable));
        }
        return PageResponse.from(fileRepository
                .searchInTypes(normalizeKeyword(keyword), fileType, SHARED_TYPES, pageable)
                .map(templateFileMapping::toResponse));
    }

    // Từ khóa rỗng / toàn khoảng trắng coi như không lọc
    private String normalizeKeyword(String keyword) {
        return (keyword == null || keyword.isBlank()) ? null : keyword.trim();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void create(MultipartFile file, TemplateFileCreationRequest request) {
        validateFile(file);
        Account currentAccount = authenticationService.getAccountInfo();

        CloudinaryUploadResult uploaded = cloudinaryFunction.uploadFile(file, CLOUDINARY_FOLDER);
        File entity = File.builder()
                .fileName(resolveFileName(request.getFileName(), file))
                .fileUrl(uploaded.url())
                .publicValue(uploaded.publicId())
                .fileSize(uploaded.bytes())
                .fileType(request.getFileType())
                .uploadedBy(currentAccount)
                .build();
        saveOrRollbackUpload(entity, uploaded);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void update(UUID publicId, MultipartFile file, TemplateFileUpdateRequest request) {
        File entity = fileRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.TEMPLATE_FILE_NOT_FOUND));

        boolean hasNewFile = file != null && !file.isEmpty();
        if (hasNewFile) {
            validateFile(file);
        }
        if (request != null && request.getFileType() != null) {
            entity.setFileType(request.getFileType());
        }
        String newName = request != null ? request.getFileName() : null;
        if (newName != null && !newName.isBlank()) {
            entity.setFileName(newName.trim());
        } else if (hasNewFile) {
            // Thay file mà không đặt tên mới thì lấy theo tên file vừa tải lên
            entity.setFileName(resolveFileName(null, file));
        }

        if (!hasNewFile) {
            fileRepository.save(entity);
            return;
        }

        // File cũ vẫn giữ trên Cloudinary (đồng bộ với quy tắc xóa: chỉ xóa bản ghi DB)
        CloudinaryUploadResult uploaded = cloudinaryFunction.uploadFile(file, CLOUDINARY_FOLDER);
        entity.setFileUrl(uploaded.url());
        entity.setPublicValue(uploaded.publicId());
        entity.setFileSize(uploaded.bytes());
        entity.setUploadedBy(authenticationService.getAccountInfo());
        saveOrRollbackUpload(entity, uploaded);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasRole('HEAD_OF_MAJOR')")
    public void delete(UUID publicId) {
        File entity = fileRepository.findByPublicId(publicId)
                .orElseThrow(() -> new AppException(ErrorCode.TEMPLATE_FILE_NOT_FOUND));
        // Chỉ xóa bản ghi trong DB, file trên Cloudinary được giữ lại
        fileRepository.delete(entity);
    }

    // Lưu DB; nếu lỗi thì xóa file vừa upload để không để rác trên Cloudinary
    private void saveOrRollbackUpload(File entity, CloudinaryUploadResult uploaded) {
        try {
            fileRepository.saveAndFlush(entity);
        } catch (RuntimeException e) {
            try {
                cloudinaryFunction.deleteFile(uploaded.publicId());
            } catch (RuntimeException cleanupError) {
                log.warn("Không xóa được file Cloudinary {} sau khi lưu DB thất bại", uploaded.publicId());
            }
            throw e;
        }
    }

    // Kiểm tra file không rỗng và đúng định dạng cho phép
    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getOriginalFilename() == null
                || file.getOriginalFilename().isBlank()) {
            throw new AppException(ErrorCode.TEMPLATE_FILE_EMPTY);
        }
        String originalName = file.getOriginalFilename();
        int dotIndex = originalName.lastIndexOf('.');
        String extension = dotIndex > 0 ? originalName.substring(dotIndex + 1).toLowerCase() : "";
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new AppException(ErrorCode.TEMPLATE_FILE_EXTENSION_INVALID);
        }
    }

    // Tên hiển thị: ưu tiên tên người dùng nhập, không có thì lấy tên file gốc
    private String resolveFileName(String requestedName, MultipartFile file) {
        if (requestedName != null && !requestedName.isBlank()) {
            return requestedName.trim();
        }
        String originalName = file.getOriginalFilename().trim();
        return originalName.length() > 255 ? originalName.substring(0, 255) : originalName;
    }
}
