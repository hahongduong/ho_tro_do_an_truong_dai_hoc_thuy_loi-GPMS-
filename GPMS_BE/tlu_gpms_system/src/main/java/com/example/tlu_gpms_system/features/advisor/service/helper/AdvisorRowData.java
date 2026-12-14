package com.example.tlu_gpms_system.features.advisor.service.helper;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

import java.util.List;

/**
 * Value object chứa dữ liệu 1 dòng đọc từ file Excel phân công GVHD.
 */
@Getter
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdvisorRowData {
    int rowNumber;
    String teacherCode;
    String academicTitle;
    String fullName;
    String firstName;
    String lastName;
    String email;
    String phone;
    Integer maxStudents;
    String organization;
    String major;

    public static AdvisorRowData fromCells(int rowNumber, List<String> cells) {
        String teacherCode = cells.size() > 1 ? cells.get(1) : "";
        String fullName = cells.size() > 2 ? cells.get(2) : "";
        String email = cells.size() > 3 ? cells.get(3) : "";
        Integer maxStudents = null;
        if (cells.size() > 4 && !cells.get(4).trim().isEmpty()) {
            try {
                String val = cells.get(4).trim();
                if (val.contains(".")) {
                    val = val.substring(0, val.indexOf('.'));
                }
                maxStudents = Integer.parseInt(val);
            } catch (NumberFormatException ignored) {
            }
        }
        return AdvisorRowData.builder()
                .rowNumber(rowNumber)
                .teacherCode(teacherCode)
                .fullName(fullName)
                .email(email)
                .maxStudents(maxStudents)
                .build();
    }
}
