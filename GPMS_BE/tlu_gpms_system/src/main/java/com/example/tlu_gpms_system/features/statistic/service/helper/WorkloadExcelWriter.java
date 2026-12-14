package com.example.tlu_gpms_system.features.statistic.service.helper;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.statistic.dto.response.TeacherWorkloadResponse;
import com.example.tlu_gpms_system.features.statistic.dto.response.WorkloadAmountResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ghi thống kê giờ đồ án ra file .xlsx theo mẫu "Thong ke.xlsx":
 * sheet "Cả khoa" và mỗi ngành sinh viên một sheet.
 * Cột: STT, Email, Họ tên, Bộ môn, HĐA, CT, TK, UV, PB1, PB2, Tổng giờ.
 * Tổng giờ ghi bằng công thức để người dùng sửa số liệu trong Excel vẫn tự tính lại.
 */
public final class WorkloadExcelWriter {

    /** Một sheet cần ghi */
    public record SheetData(String sheetName, String title, List<TeacherWorkloadResponse> teachers) {
    }

    private static final String[] HEADERS = {
            "STT", "Email", "Họ tên", "Bộ môn", "HĐA", "CT", "TK", "UV", "PB1", "PB2", "Tổng giờ"
    };
    private static final int[] COLUMN_WIDTHS = {6, 30, 26, 14, 8, 8, 8, 8, 8, 8, 12};
    private static final int TITLE_ROW = 0;
    private static final int GROUP_ROW = 1;
    private static final int HEADER_ROW = 2;
    private static final int FIRST_DATA_ROW = 3;

    private WorkloadExcelWriter() {
    }

    public static byte[] write(List<SheetData> sheets) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Styles styles = new Styles(workbook);
            Set<String> usedNames = new HashSet<>();
            for (SheetData data : sheets) {
                writeSheet(workbook, styles, uniqueSheetName(data.sheetName(), usedNames), data);
            }
            // Tính sẵn giá trị công thức để trình xem file không có bộ tính toán vẫn thấy số
            workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
            workbook.setForceFormulaRecalculation(true);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_EXPORT_FAIL);
        }
    }

    private static void writeSheet(Workbook workbook, Styles styles, String sheetName, SheetData data) {
        Sheet sheet = workbook.createSheet(sheetName);

        // Dòng tiêu đề
        Row titleRow = sheet.createRow(TITLE_ROW);
        titleRow.setHeightInPoints(24);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue(data.title());
        titleCell.setCellStyle(styles.title);
        sheet.addMergedRegion(new CellRangeAddress(TITLE_ROW, TITLE_ROW, 0, HEADERS.length - 1));

        // Dòng nhóm cột: "Số giờ HĐ" trên CT-TK-UV, "Phản biện" trên PB1-PB2
        Row groupRow = sheet.createRow(GROUP_ROW);
        Row headerRow = sheet.createRow(HEADER_ROW);
        headerRow.setHeightInPoints(22);
        for (int i = 0; i < HEADERS.length; i++) {
            groupRow.createCell(i).setCellStyle(styles.header);
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(HEADERS[i]);
            cell.setCellStyle(styles.header);
        }
        groupRow.getCell(5).setCellValue("Số giờ HĐ");
        groupRow.getCell(8).setCellValue("Phản biện");
        sheet.addMergedRegion(new CellRangeAddress(GROUP_ROW, GROUP_ROW, 5, 7));
        sheet.addMergedRegion(new CellRangeAddress(GROUP_ROW, GROUP_ROW, 8, 9));
        // Các cột không thuộc nhóm gộp dọc 2 dòng tiêu đề
        for (int col : new int[]{0, 1, 2, 3, 4, 10}) {
            groupRow.getCell(col).setCellValue(HEADERS[col]);
            sheet.addMergedRegion(new CellRangeAddress(GROUP_ROW, HEADER_ROW, col, col));
        }

        // Dữ liệu
        int rowIdx = FIRST_DATA_ROW;
        int stt = 1;
        for (TeacherWorkloadResponse teacher : data.teachers()) {
            Row row = sheet.createRow(rowIdx);
            WorkloadAmountResponse w = teacher.getWorkload();
            setNumber(row, 0, stt++, styles.center);
            setText(row, 1, teacher.getEmail(), styles.text);
            setText(row, 2, teacher.getFullName(), styles.text);
            setText(row, 3, teacher.getDepartmentCode() != null
                    ? teacher.getDepartmentCode() : teacher.getDepartmentName(), styles.center);
            setNumber(row, 4, w.getSupervisedCount(), styles.number);
            setNumber(row, 5, w.getChairpersonCount(), styles.number);
            setNumber(row, 6, w.getSecretaryCount(), styles.number);
            setNumber(row, 7, w.getCouncilMemberCount(), styles.number);
            setNumber(row, 8, w.getExaminer1Count(), styles.number);
            setNumber(row, 9, w.getExaminer2Count(), styles.number);
            Cell total = row.createCell(10);
            total.setCellFormula(totalFormula(rowIdx + 1));
            total.setCellStyle(styles.decimal);
            rowIdx++;
        }

        // Dòng tổng cộng
        Row sumRow = sheet.createRow(rowIdx);
        Cell label = sumRow.createCell(0);
        label.setCellValue("Tổng cộng");
        label.setCellStyle(styles.totalLabel);
        for (int col = 1; col <= 3; col++) {
            sumRow.createCell(col).setCellStyle(styles.totalLabel);
        }
        sheet.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, 0, 3));
        for (int col = 4; col < HEADERS.length; col++) {
            Cell cell = sumRow.createCell(col);
            String letter = String.valueOf((char) ('A' + col));
            if (rowIdx > FIRST_DATA_ROW) {
                cell.setCellFormula("SUM(" + letter + (FIRST_DATA_ROW + 1) + ":" + letter + rowIdx + ")");
            } else {
                cell.setCellValue(0);
            }
            cell.setCellStyle(col == 10 ? styles.totalDecimal : styles.totalNumber);
        }

        // Ghi chú công thức
        Row noteRow = sheet.createRow(rowIdx + 2);
        noteRow.createCell(0).setCellValue(
                "Tổng giờ = HĐA x 14 + CT x 0.3 + TK x 0.3 + UV x 0.25 + (PB1 + PB2) x 1.5");

        for (int i = 0; i < COLUMN_WIDTHS.length; i++) {
            sheet.setColumnWidth(i, COLUMN_WIDTHS[i] * 256);
        }
        sheet.createFreezePane(0, FIRST_DATA_ROW);
    }

    // Công thức giống file mẫu, excelRow tính từ 1
    private static String totalFormula(int excelRow) {
        int r = excelRow;
        return "E" + r + "*14+F" + r + "*0.3+G" + r + "*0.3+H" + r + "*0.25+(I" + r + "+J" + r + ")*1.5";
    }

    private static void setText(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value != null ? value : "");
        cell.setCellStyle(style);
    }

    private static void setNumber(Row row, int col, double value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    // Tên sheet hợp lệ (<= 31 ký tự, bỏ ký tự cấm) và không trùng
    private static String uniqueSheetName(String raw, Set<String> used) {
        String base = WorkbookUtil.createSafeSheetName(raw == null || raw.isBlank() ? "Sheet" : raw);
        String name = base;
        int i = 2;
        while (used.contains(name.toLowerCase())) {
            String suffix = " (" + i++ + ")";
            name = base.substring(0, Math.min(base.length(), 31 - suffix.length())) + suffix;
        }
        used.add(name.toLowerCase());
        return name;
    }

    /** Bộ style dùng chung cho mọi sheet (POI giới hạn số style trong một workbook) */
    private static final class Styles {
        final CellStyle title;
        final CellStyle header;
        final CellStyle text;
        final CellStyle center;
        final CellStyle number;
        final CellStyle decimal;
        final CellStyle totalLabel;
        final CellStyle totalNumber;
        final CellStyle totalDecimal;

        Styles(Workbook workbook) {
            DataFormat format = workbook.createDataFormat();

            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            title = workbook.createCellStyle();
            title.setFont(titleFont);
            title.setAlignment(HorizontalAlignment.CENTER);
            title.setVerticalAlignment(VerticalAlignment.CENTER);

            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            header = bordered(workbook);
            header.setFont(headerFont);
            header.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            header.setAlignment(HorizontalAlignment.CENTER);

            text = bordered(workbook);

            center = bordered(workbook);
            center.setAlignment(HorizontalAlignment.CENTER);

            number = bordered(workbook);
            number.setAlignment(HorizontalAlignment.RIGHT);

            decimal = bordered(workbook);
            decimal.setAlignment(HorizontalAlignment.RIGHT);
            decimal.setDataFormat(format.getFormat("General"));

            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            totalLabel = bordered(workbook);
            totalLabel.setFont(boldFont);
            totalLabel.setAlignment(HorizontalAlignment.CENTER);
            totalLabel.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            totalLabel.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            totalNumber = bordered(workbook);
            totalNumber.cloneStyleFrom(totalLabel);
            totalNumber.setAlignment(HorizontalAlignment.RIGHT);

            totalDecimal = bordered(workbook);
            totalDecimal.cloneStyleFrom(totalNumber);
            totalDecimal.setDataFormat(format.getFormat("General"));
        }

        private static CellStyle bordered(Workbook workbook) {
            CellStyle style = workbook.createCellStyle();
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            return style;
        }
    }
}
