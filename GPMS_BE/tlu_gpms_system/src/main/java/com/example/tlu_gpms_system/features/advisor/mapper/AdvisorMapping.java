package com.example.tlu_gpms_system.features.advisor.mapper;

import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.advisor.dto.request.AdvisorTitleQuotaDTO;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import com.example.tlu_gpms_system.features.advisor.entity.AdvisorTitleQuota;
import com.example.tlu_gpms_system.features.advisor.entity.SemesterAdvisor;
import com.example.tlu_gpms_system.features.advisor.service.helper.AdvisorTitleHelper;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

/**
 * Mapper MapStruct chuyển đổi giữa các Entity và DTO trong module Giảng viên hướng dẫn (Advisor).
 */
@Mapper(componentModel = "spring", nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface AdvisorMapping {

    /**
     * Chuyển đổi thực thể phân công {@link SemesterAdvisor} sang DTO phản hồi {@link SemesterAdvisorResponse}.
     * Bao gồm thông tin giảng viên, học hàm học vị, phân loại nội bộ/ngoài trường và người phân công.
     *
     * @param semesterAdvisor Thực thể phân công GVHD
     * @return DTO phản hồi chi tiết
     */
    @Mapping(target = "id", source = "id")
    @Mapping(target = "publicId", source = "publicId")
    @Mapping(target = "teacherId", source = "teacher.id")
    @Mapping(target = "teacherPublicId", source = "teacher.publicId")
    @Mapping(target = "teacherCode", source = "teacher", qualifiedByName = "mapTeacherCode")
    @Mapping(target = "name", source = "teacher", qualifiedByName = "mapTeacherName")
    @Mapping(target = "fullNameWithTitle", source = "teacher", qualifiedByName = "mapTeacherFullNameWithTitle")
    @Mapping(target = "displayName", source = "teacher", qualifiedByName = "mapTeacherFullNameWithTitle")
    @Mapping(target = "academicTitleId", source = "teacher.academicTitle.id")
    @Mapping(target = "academicTitle", source = "teacher", qualifiedByName = "mapAcademicTitleAbbr")
    @Mapping(target = "academicTitleName", source = "teacher.academicTitle.name")
    @Mapping(target = "email", source = "teacher.account.email")
    @Mapping(target = "phone", source = "teacher.account.phone")
    @Mapping(target = "organization", source = "teacher.organization")
    @Mapping(target = "majorName", source = "teacher.major.name")
    @Mapping(target = "isInternal", source = "teacher", qualifiedByName = "mapIsInternal")
    @Mapping(target = "unitType", source = "teacher", qualifiedByName = "mapUnitType")
    @Mapping(target = "maxStudents", source = "maxStudents")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "currentStudents", ignore = true)
    @Mapping(target = "pendingRegistrations", ignore = true)
    @Mapping(target = "assignedByName", source = "assignedBy", qualifiedByName = "mapAssignedByName")
    @Mapping(target = "createdAt", source = "createdAt")
    SemesterAdvisorResponse toResponse(SemesterAdvisor semesterAdvisor);

    /**
     * Chuyển đổi danh sách thực thể {@link SemesterAdvisor} sang danh sách DTO {@link SemesterAdvisorResponse}.
     *
     * @param list Danh sách thực thể phân công
     * @return Danh sách DTO phản hồi
     */
    List<SemesterAdvisorResponse> toListResponse(List<SemesterAdvisor> list);

    /**
     * Chuyển đổi thực thể định mức {@link AdvisorTitleQuota} sang DTO {@link AdvisorTitleQuotaDTO}.
     *
     * @param quota Thực thể định mức theo chức danh
     * @return DTO định mức
     */
    @Mapping(target = "academicTitleId", source = "academicTitleRef.id")
    @Mapping(target = "majorId", source = "major.id")
    @Mapping(target = "majorName", source = "major.name")
    AdvisorTitleQuotaDTO toQuotaDTO(AdvisorTitleQuota quota);

    /**
     * Chuyển đổi danh sách thực thể định mức sang danh sách DTO.
     *
     * @param quotas Danh sách thực thể định mức
     * @return Danh sách DTO định mức
     */
    List<AdvisorTitleQuotaDTO> toListQuotaDTO(List<AdvisorTitleQuota> quotas);

    /**
     * Tạo mới thực thể {@link AdvisorTitleQuota} từ DTO {@link AdvisorTitleQuotaDTO}.
     *
     * @param dto DTO định mức
     * @return Thực thể định mức mới
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "semester", ignore = true)
    @Mapping(target = "major", ignore = true)
    @Mapping(target = "academicTitleRef", ignore = true)
    AdvisorTitleQuota toQuotaEntity(AdvisorTitleQuotaDTO dto);

    /**
     * Cập nhật các trường dữ liệu của thực thể {@link AdvisorTitleQuota} từ DTO.
     *
     * @param entity Thực thể cần cập nhật
     * @param dto    DTO chứa dữ liệu mới
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "semester", ignore = true)
    @Mapping(target = "major", ignore = true)
    @Mapping(target = "academicTitleRef", ignore = true)
    void updateQuotaEntity(@MappingTarget AdvisorTitleQuota entity, AdvisorTitleQuotaDTO dto);

    /**
     * Ghép họ và tên giảng viên từ tài khoản liên kết (Account).
     *
     * @param teacher Thực thể giảng viên
     * @return Họ tên đầy đủ (firstName + lastName)
     */
    @Named("mapTeacherName")
    default String mapTeacherName(Teacher teacher) {
        if (teacher == null || teacher.getAccount() == null) {
            return null;
        }
        String firstName = teacher.getAccount().getFirstName();
        String lastName = teacher.getAccount().getLastName();
        if (firstName != null && !firstName.isBlank() && lastName != null && !lastName.isBlank()) {
            return (firstName.trim() + " " + lastName.trim()).trim();
        } else if (lastName != null && !lastName.isBlank()) {
            return lastName.trim();
        } else if (firstName != null && !firstName.isBlank()) {
            return firstName.trim();
        }
        return null;
    }

    /**
     * Lấy tên viết tắt của học hàm / học vị của giảng viên (ví dụ: "ThS.", "TS.").
     *
     * @param teacher Thực thể giảng viên
     * @return Chuỗi viết tắt chức danh
     */
    @Named("mapAcademicTitleAbbr")
    default String mapAcademicTitleAbbr(Teacher teacher) {
        if (teacher == null) return null;
        if (teacher.getAcademicTitle() != null && teacher.getAcademicTitle().getAbbreviation() != null) {
            return teacher.getAcademicTitle().getAbbreviation();
        }
        return null;
    }

    /**
     * Ghép chức danh cùng họ tên giảng viên (ví dụ: "TS. Nguyễn Văn A").
     *
     * @param teacher Thực thể giảng viên
     * @return Họ tên kèm học vị
     */
    @Named("mapTeacherFullNameWithTitle")
    default String mapTeacherFullNameWithTitle(Teacher teacher) {
        if (teacher == null) return null;
        String name = mapTeacherName(teacher);
        String titleAbbr = mapAcademicTitleAbbr(teacher);
        if (titleAbbr != null && !titleAbbr.isBlank()) {
            return (titleAbbr.trim() + " " + (name != null ? name : "")).trim();
        }
        return name;
    }

    /**
     * Kiểm tra giảng viên có thuộc nội bộ TLU hay không (dựa trên tổ chức hoặc đuôi email).
     *
     * @param teacher Thực thể giảng viên
     * @return true nếu là giảng viên nội bộ TLU, ngược lại false
     */
    @Named("mapIsInternal")
    default Boolean mapIsInternal(Teacher teacher) {
        if (teacher == null) return null;
        return AdvisorTitleHelper.isInternalTeacher(teacher);
    }

    /**
     * Ánh xạ loại đơn vị của giảng viên ("INTERNAL" cho trong trường, "EXTERNAL" cho ngoài trường).
     *
     * @param teacher Thực thể giảng viên
     * @return "INTERNAL" hoặc "EXTERNAL"
     */
    @Named("mapUnitType")
    default String mapUnitType(Teacher teacher) {
        Boolean isInternal = mapIsInternal(teacher);
        if (isInternal == null) return null;
        return Boolean.TRUE.equals(isInternal) ? "INTERNAL" : "EXTERNAL";
    }

    /**
     * Lấy họ tên hoặc email của người thực hiện phân công (assignedBy).
     *
     * @param assignedBy Tài khoản người phân công
     * @return Họ tên hoặc email của người phân công
     */
    @Named("mapAssignedByName")
    default String mapAssignedByName(Account assignedBy) {
        if (assignedBy == null) return null;
        String firstName = assignedBy.getFirstName();
        String lastName = assignedBy.getLastName();
        String name = ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
        if (!name.isBlank()) {
            return name;
        }
        return assignedBy.getEmail();
    }

    @Named("mapTeacherCode")
    default String mapTeacherCode(Teacher teacher) {
        if (teacher == null) return null;
        if (teacher.getTeacherCode() != null && !teacher.getTeacherCode().isBlank()) {
            return teacher.getTeacherCode();
        }
        if (teacher.getId() != null) {
            return String.format("GV%03d", teacher.getId());
        }
        return null;
    }
}
