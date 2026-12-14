package com.example.tlu_gpms_system.features.account.service.helper.teacher;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.response.TeacherResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Ghi danh sách giảng viên (màn Quản lý giảng viên, đã áp bộ lọc) ra file Excel .xlsx bằng Apache POI.
 * 10 cột: STT, Mã GV, Học hàm/Học vị, Họ và tên, Email, Số điện thoại, Đơn vị công tác, Ngành,
 * Trong/Ngoài trường, Trạng thái phân công.
 */
public final class TeacherExcelWriter {

    private static final String SHEET_NAME = "Danh sách giảng viên";
    private static final List<String> HEADERS = List.of(
            "STT",
            "Mã GV",
            "Học hàm/Học vị",
            "Họ và tên",
            "Email",
            "Số điện thoại",
            "Đơn vị công tác",
            "Ngành",
            "Trong/Ngoài trường",
            "Trạng thái phân công"
    );

    // Độ rộng cố định từng cột (ký tự x 256)
    private static final int[] COLUMN_WIDTHS = {6, 14, 14, 28, 32, 16, 32, 28, 18, 20};

    private TeacherExcelWriter() {
    }

    public static byte[] write(List<TeacherResponse> teachers) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(SHEET_NAME);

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

            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(25);
            for (int i = 0; i < HEADERS.size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS.get(i));
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (TeacherResponse t : teachers) {
                Row row = sheet.createRow(rowIdx);
                row.setHeightInPoints(20);

                Cell stt = row.createCell(0);
                stt.setCellValue(rowIdx);
                stt.setCellStyle(centerStyle);

                setText(row, 1, t.getTeacherCode(), centerStyle);
                setText(row, 2, t.getAcademicTitle(), centerStyle);
                setText(row, 3, t.getName(), textStyle);
                setText(row, 4, t.getEmail(), textStyle);
                setText(row, 5, t.getPhone(), centerStyle);
                setText(row, 6, t.getOrganization(), textStyle);
                setText(row, 7, t.getMajorName(), textStyle);
                setText(row, 8, Boolean.TRUE.equals(t.getIsInternal()) ? "Trong trường" : "Ngoài trường", centerStyle);
                setText(row, 9, Boolean.TRUE.equals(t.getIsAssigned()) ? "Đã phân công" : "Chưa phân công", centerStyle);

                rowIdx++;
            }

            for (int i = 0; i < COLUMN_WIDTHS.length; i++) {
                sheet.setColumnWidth(i, COLUMN_WIDTHS[i] * 256);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_EXPORT_FAIL);
        }
    }

    private static void setText(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value != null ? value : "");
        cell.setCellStyle(style);
    }

    private static void setBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}
