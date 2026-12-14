package com.example.tlu_gpms_system.features.advisor.service.helper;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.advisor.dto.response.SemesterAdvisorResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Ghi danh sách Giảng viên hướng dẫn (GVHD) trong học kỳ ra file Excel .xlsx bằng Apache POI.
 * 10 cột theo chuẩn API Contract:
 * STT, Mã GV, Học vị, Họ và tên, Email, Đơn vị / Bộ môn, Hạn mức tối đa, Đã phân công, Còn lại, Trạng thái.
 */
public final class AdvisorExcelWriter {

    private static final String SHEET_NAME = "Danh sách GVHD";
    private static final List<String> HEADERS = List.of(
            "STT",
            "Mã GV",
            "Học vị",
            "Họ và tên",
            "Email",
            "Đơn vị / Bộ môn",
            "Hạn mức tối đa",
            "Đã phân công",
            "Còn lại",
            "Trạng thái"
    );

    // Độ rộng cố định từng cột (ký tự x 256)
    private static final int[] COLUMN_WIDTHS = {6, 14, 12, 26, 30, 28, 16, 14, 12, 16};

    private AdvisorExcelWriter() {
    }

    public static byte[] write(List<SemesterAdvisorResponse> advisors) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(SHEET_NAME);

            // 1. Tạo styles
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            setBorders(headerStyle);

            CellStyle textStyle = workbook.createCellStyle();
            setBorders(textStyle);
            textStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle centerStyle = workbook.createCellStyle();
            setBorders(centerStyle);
            centerStyle.setAlignment(HorizontalAlignment.CENTER);
            centerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle numberStyle = workbook.createCellStyle();
            setBorders(numberStyle);
            numberStyle.setAlignment(HorizontalAlignment.RIGHT);
            numberStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            // 2. Ghi Header
            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(25);
            for (int i = 0; i < HEADERS.size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS.get(i));
                cell.setCellStyle(headerStyle);
            }

            // 3. Ghi dữ liệu từng dòng
            int rowIdx = 1;
            for (SemesterAdvisorResponse item : advisors) {
                Row row = sheet.createRow(rowIdx);
                row.setHeightInPoints(20);

                int max = item.getMaxStudents() != null ? item.getMaxStudents() : 0;
                int current = item.getCurrentStudents() != null ? item.getCurrentStudents() : 0;
                int remaining = Math.max(0, max - current);

                String dept = item.getMajorName() != null && !item.getMajorName().isBlank()
                        ? item.getMajorName()
                        : (item.getOrganization() != null ? item.getOrganization() : "Bộ môn");

                String status = "ACTIVE".equalsIgnoreCase(item.getStatus()) || "Hoạt động".equalsIgnoreCase(item.getStatus())
                        ? "Đang hướng dẫn"
                        : "Tạm dừng";

                // STT
                Cell c0 = row.createCell(0);
                c0.setCellValue(rowIdx);
                c0.setCellStyle(centerStyle);

                // Mã GV
                Cell c1 = row.createCell(1);
                c1.setCellValue(item.getTeacherCode() != null ? item.getTeacherCode() : "");
                c1.setCellStyle(centerStyle);

                // Học vị
                Cell c2 = row.createCell(2);
                c2.setCellValue(item.getAcademicTitle() != null ? item.getAcademicTitle() : "");
                c2.setCellStyle(centerStyle);

                // Họ và tên
                Cell c3 = row.createCell(3);
                c3.setCellValue(item.getName() != null ? item.getName() : "");
                c3.setCellStyle(textStyle);

                // Email
                Cell c4 = row.createCell(4);
                c4.setCellValue(item.getEmail() != null ? item.getEmail() : "");
                c4.setCellStyle(textStyle);

                // Đơn vị / Bộ môn
                Cell c5 = row.createCell(5);
                c5.setCellValue(dept);
                c5.setCellStyle(textStyle);

                // Hạn mức tối đa
                Cell c6 = row.createCell(6);
                c6.setCellValue(max);
                c6.setCellStyle(numberStyle);

                // Đã phân công
                Cell c7 = row.createCell(7);
                c7.setCellValue(current);
                c7.setCellStyle(numberStyle);

                // Còn lại
                Cell c8 = row.createCell(8);
                c8.setCellValue(remaining);
                c8.setCellStyle(numberStyle);

                // Trạng thái
                Cell c9 = row.createCell(9);
                c9.setCellValue(status);
                c9.setCellStyle(centerStyle);

                rowIdx++;
            }

            // 4. Set column widths
            for (int i = 0; i < COLUMN_WIDTHS.length; i++) {
                sheet.setColumnWidth(i, COLUMN_WIDTHS[i] * 256);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_EXPORT_FAIL);
        }
    }

    private static void setBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}

