package com.example.tlu_gpms_system.features.account.service.helper.teacher;

import com.example.tlu_gpms_system.common.utils.excel.ExcelUtils;
import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// Kiểm tra mức toàn file và đọc các dòng dữ liệu (đã chuẩn hóa) từ file mẫu import giáo viên
// Hỗ trợ cả trường hợp Họ tên chung 1 ô hoặc tách riêng 2 ô (Họ đệm + Tên)
public final class TeacherExcelReader {

    private static final int HEADER_ROW = 0;

    private TeacherExcelReader() {
    }

    public static List<TeacherRowData> read(MultipartFile file) {
        try (Workbook workbook = ExcelUtils.openXlsx(file)) {
            Sheet sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
            if (sheet == null) {
                throw new AppException(ErrorCode.FILE_NO_DATA);
            }
            DataFormatter formatter = new DataFormatter();
            Row headerRow = sheet.getRow(HEADER_ROW);
            if (headerRow == null) {
                throw new AppException(ErrorCode.FILE_HEADER_INVALID);
            }

            int lastCellNum = headerRow.getLastCellNum();
            if (lastCellNum < 0) {
                throw new AppException(ErrorCode.FILE_HEADER_INVALID);
            }

            // Nhận diện các cột động từ dòng tiêu đề
            int colTeacherCode = -1;
            int colEmail = -1;
            int colPhone = -1;
            int colOrg = -1;
            int colMajor = -1;
            int colLastNamePrefix = -1;
            int colFirstName = -1;
            int colFullName = -1;
            int colAcademicTitle = -1;

            for (int c = 0; c < lastCellNum; c++) {
                Cell cell = headerRow.getCell(c);
                String rawText = ExcelUtils.readCellAsText(cell, formatter);
                String key = TextNormalizer.toLowerKey(rawText);
                if (key.isEmpty()) continue;

                // Nếu có cột amount -> sai cấu trúc tiêu đề theo đặc tả addLecturer_TBM
                if (key.contains("amount")) {
                    throw new AppException(ErrorCode.FILE_HEADER_INVALID);
                }

                if (key.contains("mã giảng viên") || key.contains("mã gv") || key.contains("mã số")
                        || key.contains("teacher code") || key.equals("mã") || key.contains("code")) {
                    colTeacherCode = c;
                } else if (key.contains("email") || key.contains("mail")) {
                    colEmail = c;
                } else if (key.contains("điện thoại") || key.contains("sđt") || key.contains("sdt") || key.equals("phone")) {
                    colPhone = c;
                } else if (key.contains("đơn vị") || key.contains("cơ quan") || key.contains("trường") || key.contains("nơi công tác") || key.contains("organization")) {
                    colOrg = c;
                } else if (key.contains("ngành") || key.contains("bộ môn") || key.contains("khoa") || key.contains("major")) {
                    colMajor = c;
                } else if (key.contains("học hàm") || key.contains("học vị") || key.contains("chức danh") || key.equals("title") || key.contains("academic title")) {
                    colAcademicTitle = c;
                } else if (key.contains("họ và tên đệm") || key.contains("họ và đệm") || key.contains("họ đệm")
                        || key.equals("họ") || key.equals("họ tên đệm") || key.contains("last name")) {
                    colLastNamePrefix = c;
                } else if (key.equals("tên") || key.equals("tên gọi") || key.startsWith("tên ") || key.equals("first name")) {
                    colFirstName = c;
                } else if (!key.contains("đệm") && (key.contains("họ và tên") || key.contains("họ tên")
                        || key.contains("giảng viên") || key.contains("tên gv") || key.equals("full name"))) {
                    colFullName = c;
                }
            }

            if (colLastNamePrefix == -1 && colFullName != -1 && colFirstName != -1) {
                colLastNamePrefix = colFullName;
                colFullName = -1;
            }

            // Tiêu đề hợp lệ khi có Email và (Họ đệm + Tên HOẶC Họ và tên chung 1 ô)
            boolean hasName = (colLastNamePrefix != -1 && colFirstName != -1) || (colFullName != -1);
            if (colEmail == -1 || !hasName) {
                // Kiểm tra xem có khớp đúng định dạng 6 cột chuẩn TeacherColumn không
                TeacherColumn[] columns = TeacherColumn.values();
                boolean fallbackValid = lastCellNum >= columns.length;
                if (fallbackValid) {
                    for (int i = 0; i < columns.length; i++) {
                        String text = formatter.formatCellValue(headerRow.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL));
                        if (text == null || !columns[i].matchesHeader(text)) {
                            fallbackValid = false;
                            break;
                        }
                    }
                }
                if (!fallbackValid) {
                    throw new AppException(ErrorCode.FILE_HEADER_INVALID);
                }
                colTeacherCode = TeacherColumn.TEACHER_CODE.ordinal();
                colLastNamePrefix = TeacherColumn.FIRST_NAME.ordinal();
                colFirstName = TeacherColumn.LAST_NAME.ordinal();
                colEmail = TeacherColumn.EMAIL.ordinal();
                colPhone = TeacherColumn.PHONE.ordinal();
                colOrg = TeacherColumn.ORGANIZATION.ordinal();
                colMajor = TeacherColumn.MAJOR.ordinal();
                colAcademicTitle = TeacherColumn.ACADEMIC_TITLE.ordinal();
            }

            int requiredCols = Math.max(lastCellNum, 6);
            if (ExcelUtils.hasMergedCells(sheet, Math.min(requiredCols, 6))) {
                throw new AppException(ErrorCode.FILE_MERGED_CELLS);
            }

            List<TeacherRowData> rows = new ArrayList<>();
            for (int i = HEADER_ROW + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;

                int rowCellCount = Math.max(row.getLastCellNum(), requiredCols);
                List<String> cells = ExcelUtils.readRow(row, rowCellCount, formatter);
                if (ExcelUtils.isBlankRow(cells)) {
                    continue;
                }

                // Trích xuất các trường
                String teacherCode = (colTeacherCode >= 0 && colTeacherCode < cells.size()) ? cells.get(colTeacherCode).trim() : "";
                String email = (colEmail >= 0 && colEmail < cells.size()) ? cells.get(colEmail).trim() : "";
                String phone = (colPhone >= 0 && colPhone < cells.size()) ? cells.get(colPhone).trim() : "";
                String org = (colOrg >= 0 && colOrg < cells.size()) ? cells.get(colOrg).trim() : "";
                String major = (colMajor >= 0 && colMajor < cells.size()) ? cells.get(colMajor).trim() : "";

                String firstName;
                String lastName;
                String title = (colAcademicTitle >= 0 && colAcademicTitle < cells.size()) ? cells.get(colAcademicTitle).trim() : null;

                if (colLastNamePrefix >= 0 && colFirstName >= 0) {
                    firstName = (colLastNamePrefix < cells.size()) ? cells.get(colLastNamePrefix).trim() : "";
                    lastName = (colFirstName < cells.size()) ? cells.get(colFirstName).trim() : "";
                } else if (colFullName >= 0) {
                    String rawFullName = (colFullName < cells.size()) ? cells.get(colFullName).trim() : "";
                    String[] nameParts = TeacherRowData.splitName(rawFullName);
                    firstName = nameParts[0];
                    lastName = nameParts[1];
                    if ((title == null || title.isBlank()) && nameParts.length > 2 && !nameParts[2].isBlank()) {
                        title = nameParts[2];
                    }
                } else {
                    firstName = "";
                    lastName = "";
                }

                rows.add(new TeacherRowData(i + 1, teacherCode, firstName, lastName, email, phone, org, major, title, null, null));
            }

            if (rows.isEmpty()) {
                throw new AppException(ErrorCode.FILE_NO_DATA);
            }
            return rows;
        } catch (IOException e) {
            throw new AppException(ErrorCode.FILE_INVALID_FORMAT);
        }
    }
}
