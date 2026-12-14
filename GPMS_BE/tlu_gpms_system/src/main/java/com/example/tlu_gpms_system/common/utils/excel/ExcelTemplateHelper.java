package com.example.tlu_gpms_system.common.utils.excel;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Utility helper tạo các file Excel mẫu (.xlsx) phục vụ chức năng Import
 * và xuất báo cáo dữ liệu định dạng .xlsx theo chuẩn Apache POI.
 */
public final class ExcelTemplateHelper {

    private ExcelTemplateHelper() {
    }

    /**
     * Tạo file mẫu Excel Import Sinh viên (8 cột).
     * Cột: Mã sinh viên, Họ, Tên, Email, Số điện thoại, Khóa, Lớp, Ngành
     */
    public static byte[] generateStudentImportTemplate() {
        List<String> headers = List.of(
                "Mã sinh viên",
                "Họ",
                "Tên",
                "Email",
                "Số điện thoại",
                "Khóa",
                "Lớp",
                "Ngành"
        );

        List<List<String>> sampleRows = List.of(
                List.of("2051060001", "Nguyễn Văn", "An", "annv@e.tlu.edu.vn", "0987654321", "K62", "62TH1", "Công nghệ thông tin"),
                List.of("2051060002", "Trần Thị", "Bình", "binhtt@e.tlu.edu.vn", "0912345678", "K62", "62PM1", "Kỹ thuật phần mềm")
        );

        int[] columnWidths = {16, 20, 14, 28, 16, 10, 14, 26};
        return createSimpleWorkbook("Mẫu import sinh viên", headers, sampleRows, columnWidths);
    }

    /**
     * Tạo file mẫu Excel Import Giảng viên (8 cột).
     * Cột: Mã giảng viên, Họ và tên đệm, Tên, Email, Số điện thoại, Đơn vị công tác, Ngành, Học hàm/Học vị
     */
    public static byte[] generateTeacherImportTemplate() {
        List<String> headers = List.of(
                "Mã giảng viên",
                "Họ và tên đệm",
                "Tên",
                "Email",
                "Số điện thoại",
                "Đơn vị công tác",
                "Ngành",
                "Học hàm/Học vị"
        );

        List<List<String>> sampleRows = List.of(
                List.of("GV001", "Nguyễn Văn", "Bình", "binhnv@tlu.edu.vn", "0912345678", "Trường Đại học Thủy lợi", "Công nghệ thông tin", "TS."),
                List.of("GV002", "Trần Thị", "Mai", "maitt@gmail.com", "0987654321", "Đại học Bách Khoa Hà Nội", "Kỹ thuật phần mềm", "ThS.")
        );

        int[] columnWidths = {16, 22, 14, 28, 16, 30, 26, 18};
        return createSimpleWorkbook("Mẫu import giảng viên", headers, sampleRows, columnWidths);
    }

    /**
     * Tạo file mẫu Excel Import Giảng viên hướng dẫn (GVHD).
     * Cột: STT, Mã giảng viên, Học hàm/Học vị, Họ và tên, Email, Số điện thoại, Đơn vị công tác, Ngành, Số lượng SV tối đa
     */
    public static byte[] generateSupervisorImportTemplate() {
        List<String> headers = List.of(
                "STT",
                "Mã giảng viên",
                "Học hàm/Học vị",
                "Họ và tên",
                "Email",
                "Số điện thoại",
                "Đơn vị công tác",
                "Ngành",
                "Số lượng SV tối đa"
        );

        List<List<String>> sampleRows = List.of(
                List.of("1", "GV001", "TS.", "Nguyễn Văn Bình", "binhnv@tlu.edu.vn", "0912345678", "Trường Đại học Thủy lợi", "Công nghệ thông tin", "5"),
                List.of("2", "GV002", "ThS.", "Trần Thị Mai", "maitt@gmail.com", "0987654321", "Đại học Bách Khoa Hà Nội", "Kỹ thuật phần mềm", "3")
        );

        int[] columnWidths = {8, 16, 18, 24, 28, 16, 30, 26, 20};
        return createSimpleWorkbook("Mẫu import GVHD", headers, sampleRows, columnWidths);
    }

    private static byte[] createSimpleWorkbook(
            String sheetName,
            List<String> headers,
            List<List<String>> sampleRows,
            int[] columnWidths
    ) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(sheetName);

            // Header Style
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

            // Row Data Style
            CellStyle dataStyle = workbook.createCellStyle();
            setBorders(dataStyle);
            dataStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            // Ghi dòng tiêu đề
            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(26);
            for (int i = 0; i < headers.size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers.get(i));
                cell.setCellStyle(headerStyle);
            }

            // Ghi các dòng mẫu (dữ liệu mẫu minh họa)
            int rowIdx = 1;
            for (List<String> rowData : sampleRows) {
                Row row = sheet.createRow(rowIdx++);
                row.setHeightInPoints(20);
                for (int c = 0; c < rowData.size(); c++) {
                    Cell cell = row.createCell(c);
                    cell.setCellValue(rowData.get(c));
                    cell.setCellStyle(dataStyle);
                }
            }

            // Cấu hình độ rộng cột
            for (int i = 0; i < columnWidths.length && i < headers.size(); i++) {
                sheet.setColumnWidth(i, columnWidths[i] * 256);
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

