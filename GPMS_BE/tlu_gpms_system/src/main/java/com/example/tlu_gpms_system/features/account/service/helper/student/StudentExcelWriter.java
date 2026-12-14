package com.example.tlu_gpms_system.features.account.service.helper.student;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.dto.response.StudentResponse;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

// Ghi danh sách sinh viên (cùng các cột với bảng danh sách trên màn hình) ra file .xlsx
public final class StudentExcelWriter {

    private static final String SHEET_NAME = "Danh sách sinh viên";
    private static final List<String> HEADERS = List.of("STT", "Mã sinh viên", "Họ tên", "Lớp", "Khóa", "Ngành",
            "Tên đề tài", "Giáo viên hướng dẫn", "Giáo viên đồng hướng dẫn", "Trạng thái", "Trạng thái tài khoản");
    // Độ rộng cột cố định (đơn vị 1/256 ký tự), không dùng autoSizeColumn vì chậm và cần font hệ thống
    private static final int[] COLUMN_WIDTHS = {6, 14, 26, 12, 8, 26, 40, 30, 30, 30, 20};

    private StudentExcelWriter() {
    }

    public static byte[] write(List<StudentResponse> students) {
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

    // Mọi ô ghi dạng text (trừ STT) để giữ nguyên mã sinh viên, không bị Excel đổi sang số
    private static void writeRow(Row row, int index, StudentResponse student) {
        row.createCell(0).setCellValue(index);
        List<String> values = List.of(
                nullToEmpty(student.getStudentCode()),
                nullToEmpty(student.getName()),
                nullToEmpty(student.getClassName()),
                nullToEmpty(student.getBatch()),
                nullToEmpty(student.getMajorName()),
                nullToEmpty(student.getTopicName()),
                nullToEmpty(student.getLecturerName()),
                nullToEmpty(student.getCoLecturerName()),
                nullToEmpty(student.getStatusLabel()),
                Boolean.TRUE.equals(student.getAccountStatus()) ? "Đang hoạt động" : "Bị khóa");
        for (int i = 0; i < values.size(); i++) {
            row.createCell(i + 1).setCellValue(values.get(i));
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
