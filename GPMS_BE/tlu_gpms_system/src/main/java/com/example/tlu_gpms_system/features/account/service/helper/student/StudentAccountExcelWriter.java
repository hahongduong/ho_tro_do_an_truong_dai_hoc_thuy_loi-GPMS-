package com.example.tlu_gpms_system.features.account.service.helper.student;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.response.StudentAccountResponse;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

// Ghi danh sách tài khoản sinh viên (cùng các cột với bảng trên màn hình Admin quản lý tài khoản) ra file .xlsx
public final class StudentAccountExcelWriter {

    private static final String SHEET_NAME = "Tài khoản sinh viên";
    private static final List<String> HEADERS = List.of("STT", "Mã sinh viên", "Họ tên", "Email", "Lớp", "Khóa",
            "Ngành", "Trạng thái tài khoản");
    // Độ rộng cột cố định (đơn vị 1/256 ký tự), không dùng autoSizeColumn vì chậm và cần font hệ thống
    private static final int[] COLUMN_WIDTHS = {6, 14, 26, 30, 12, 8, 26, 20};

    private StudentAccountExcelWriter() {
    }

    public static byte[] write(List<StudentAccountResponse> students) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(SHEET_NAME);
            writeHeader(workbook, sheet);
            for (int i = 0; i < students.size(); i++) {
                writeRow(sheet.createRow(i + 1), i + 1, students.get(i));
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

    private static void writeHeader(Workbook workbook, Sheet sheet) {
        Font bold = workbook.createFont();
        bold.setBold(true);
        CellStyle style = workbook.createCellStyle();
        style.setFont(bold);
        Row header = sheet.createRow(0);
        for (int i = 0; i < HEADERS.size(); i++) {
            header.createCell(i).setCellValue(HEADERS.get(i));
            header.getCell(i).setCellStyle(style);
        }
    }

    // Mọi ô ghi dạng text (trừ STT) để giữ nguyên mã sinh viên, không bị Excel đổi sang số.
    // Nhãn trạng thái giống bộ lọc trên màn hình Admin (Hoạt động / Không hoạt động)
    private static void writeRow(Row row, int index, StudentAccountResponse student) {
        row.createCell(0).setCellValue(index);
        List<String> values = List.of(
                nullToEmpty(student.getStudentCode()),
                nullToEmpty(student.getName()),
                nullToEmpty(student.getEmail()),
                nullToEmpty(student.getClassName()),
                nullToEmpty(student.getBatch()),
                nullToEmpty(student.getMajorName()),
                Boolean.TRUE.equals(student.getAccountStatus()) ? "Hoạt động" : "Không hoạt động");
        for (int i = 0; i < values.size(); i++) {
            row.createCell(i + 1).setCellValue(values.get(i));
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
