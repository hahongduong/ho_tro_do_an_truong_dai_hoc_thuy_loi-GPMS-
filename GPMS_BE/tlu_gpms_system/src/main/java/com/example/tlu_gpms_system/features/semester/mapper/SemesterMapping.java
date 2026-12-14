package com.example.tlu_gpms_system.features.semester.mapper;

import com.example.tlu_gpms_system.common.enums.SemesterStatus;
import com.example.tlu_gpms_system.features.semester.dto.response.SemesterResponse;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.List;

@Mapper(componentModel = "spring")
public interface SemesterMapping {

    @Mapping(target = "id", source = "publicId")
    @Mapping(target = "publicId", source = "publicId")
    @Mapping(target = "statusCode", source = "semester", qualifiedByName = "mapStatusCode")
    @Mapping(target = "status", source = "semester", qualifiedByName = "mapStatusDescription")
    @Mapping(target = "isOngoing", ignore = true)
    SemesterResponse toResponse(Semester semester);

    List<SemesterResponse> toListResponse(List<Semester> semesters);

    @Named("mapStatusCode")
    default SemesterStatus mapStatusCode(Semester semester) {
        if (semester == null) {
            return null;
        }
        if (semester.getStatus() != null) {
            return semester.getStatus();
        }
        return semester.calculateStatus();
    }

    @Named("mapStatusDescription")
    default String mapStatusDescription(Semester semester) {
        if (semester == null) {
            return null;
        }
        SemesterStatus effectiveStatus = semester.getStatus() != null ? semester.getStatus() : semester.calculateStatus();
        return effectiveStatus != null ? effectiveStatus.getDescription() : null;
    }
}
