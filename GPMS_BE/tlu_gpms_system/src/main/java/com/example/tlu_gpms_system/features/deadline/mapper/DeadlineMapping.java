package com.example.tlu_gpms_system.features.deadline.mapper;

import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineResponse;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.ArrayList;
import java.util.List;

@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface DeadlineMapping {

    /**
     * Map từ bản ghi SemesterDeadline đã lưu trong cơ sở dữ liệu sang DeadlineResponse
     */
    @Mapping(target = "deadlineId", source = "publicId")
    @Mapping(target = "templateId", source = "template.publicId")
    @Mapping(target = "name", source = "template.name")
    @Mapping(target = "code", source = "template.code")
    @Mapping(target = "stage", source = "template.stage")
    @Mapping(target = "orderIndex", source = "template.orderIndex")
    @Mapping(target = "description", source = "template.description")
    @Mapping(target = "startDate", source = "startDate")
    @Mapping(target = "endDate", source = "endDate")
    @Mapping(target = "status", source = "status")
    DeadlineResponse toResponse(SemesterDeadline semesterDeadline);

    /**
     * Map từ DeadlineTemplate khi mốc chưa được thiết lập ngày trong học kỳ (chưa ghi vào DB)
     */
    @Mapping(target = "deadlineId", source = "publicId")
    @Mapping(target = "templateId", source = "publicId")
    @Mapping(target = "startDate", ignore = true)
    @Mapping(target = "endDate", ignore = true)
    @Mapping(target = "status", expression = "java(com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus.NOT_STARTED)")
    DeadlineResponse toResponseFromTemplate(DeadlineTemplate template);

    /**
     * Map linh hoạt mốc thời hạn:
     * - Nếu đã có bản ghi SemesterDeadline trong DB: map trực tiếp từ entity đã lưu
     * - Nếu chưa có bản ghi: map từ DeadlineTemplate với ngày null
     */
    default DeadlineResponse toResponse(DeadlineTemplate template, SemesterDeadline savedDeadline) {
        if (savedDeadline != null) {
            return toResponse(savedDeadline);
        }
        return toResponseFromTemplate(template);
    }

    /**
     * Map danh sách SemesterDeadline sang danh sách DeadlineResponse
     */
    List<DeadlineResponse> toResponseList(List<SemesterDeadline> semesterDeadlines);

    /**
     * Gom nhóm danh sách DeadlineResponse thành 3 danh sách theo từng giai đoạn
     * phục vụ trực tiếp cho 3 Tabs trên giao diện
     */
    default DeadlineGroupedResponse toGroupedResponse(List<DeadlineResponse> dtoList) {
        List<DeadlineResponse> giaoNhan = new ArrayList<>();
        List<DeadlineResponse> thucHien = new ArrayList<>();
        List<DeadlineResponse> danhGia = new ArrayList<>();

        if (dtoList != null) {
            for (DeadlineResponse item : dtoList) {
                if (item.getStage() == DeadlineStage.GIAO_NHAN) {
                    giaoNhan.add(item);
                } else if (item.getStage() == DeadlineStage.THUC_HIEN) {
                    thucHien.add(item);
                } else if (item.getStage() == DeadlineStage.DANH_GIA) {
                    danhGia.add(item);
                }
            }
        }

        return DeadlineGroupedResponse.builder()
                .giaoNhanDeadlines(giaoNhan)
                .thucHienDeadlines(thucHien)
                .danhGiaDeadlines(danhGia)
                .build();
    }
}
