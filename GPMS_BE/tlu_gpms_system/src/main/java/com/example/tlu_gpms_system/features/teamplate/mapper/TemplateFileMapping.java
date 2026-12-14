package com.example.tlu_gpms_system.features.teamplate.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.teamplate.dto.response.TemplateFileResponse;
import com.example.tlu_gpms_system.features.teamplate.entity.File;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.Locale;

@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface TemplateFileMapping {

    @Mapping(target = "fileTypeName", expression = "java(file.getFileType() != null ? file.getFileType().getDescription() : null)")
    @Mapping(target = "fileSizeText", source = "fileSize", qualifiedByName = "formatFileSize")
    // Bản ghi cũ (trước khi có cột updated_at) thì lấy created_at
    @Mapping(target = "updatedAt", expression = "java(file.getUpdatedAt() != null ? file.getUpdatedAt() : file.getCreatedAt())")
    @Mapping(target = "uploadedByName", source = "uploadedBy", qualifiedByName = "mapUploaderName")
    TemplateFileResponse toResponse(File file);

    // Đổi số bytes sang chuỗi dễ đọc: 512 B, 12.5 KB, 1.25 MB...
    @Named("formatFileSize")
    default String formatFileSize(Long bytes) {
        if (bytes == null) {
            return null;
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        String[] units = {"KB", "MB", "GB"};
        double size = bytes;
        int unitIndex = -1;
        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }
        return String.format(Locale.US, "%.2f %s", size, units[unitIndex]);
    }

    // Họ tên đầy đủ: firstName là Họ, lastName là Tên
    @Named("mapUploaderName")
    default String mapUploaderName(Account account) {
        if (account == null) {
            return null;
        }
        String firstName = account.getFirstName() != null ? account.getFirstName().trim() : "";
        String lastName = account.getLastName() != null ? account.getLastName().trim() : "";
        String fullName = (firstName + " " + lastName).trim();
        return fullName.isEmpty() ? null : fullName;
    }
}
