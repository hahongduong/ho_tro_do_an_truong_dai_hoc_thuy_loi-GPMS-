package com.example.tlu_gpms_system.features.advisor.service.helper;

import com.example.tlu_gpms_system.common.utils.excel.ExcelUtils;
import com.example.tlu_gpms_system.common.utils.excel.TextNormalizer;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Helper đọc và trích xuất dữ liệu từ file Excel phân công GVHD.
 * Hỗ trợ nhận diện cột động từ tiêu đề (header):
 * - Họ tên chung 1 ô hoặc tách riêng 2 ô (Họ đệm + Tên).
 * - Tự động nhận diện cột Email, Mã GV, Số lượng SV tối đa, Đơn vị công tác, SĐT, Ngành.
 */
public final class AdvisorExcelReader {

    private static final String XLSX_EXTENSION = ".xlsx";
    private static final int HEADER_ROW = 0;

    private AdvisorExcelReader() {
    }

    public static List<AdvisorRowData> read(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.FILE_EXCEL_EMPTY);
        }

        String fileName = file.getOriginalFilename();
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(XLSX_EXTENSION)) {
            throw new AppException(ErrorCode.INVALID_EXCEL_FORMAT);
        }

        try (InputStream inputStream = FileMagic.prepareToCheckMagic(file.getInputStream())) {
            if (FileMagic.valueOf(inputStream) != FileMagic.OOXML) {
                throw new AppException(ErrorCode.INVALID_EXCEL_FORMAT);
            }
            try (Workbook workbook = new XSSFWorkbook(inputStream)) {
                Sheet sheet = workbook.getNumberOfSheets() == 0 ? null : workbook.getSheetAt(0);
                if (sheet == null) {
                    throw new AppException(ErrorCode.FILE_EXCEL_EMPTY);
                }

                DataFormatter formatter = new DataFormatter();

                // 1. Tìm dòng tiêu đề (thường là dòng 0)
                int headerRowIndex = HEADER_ROW;
                Row headerRow = sheet.getRow(headerRowIndex);
                if (headerRow == null && sheet.getLastRowNum() > 0) {
                    for (int r = 0; r <= Math.min(5, sheet.getLastRowNum()); r++) {
                        if (sheet.getRow(r) != null) {
                            headerRow = sheet.getRow(r);
                            headerRowIndex = r;
                            break;
                        }
                    }
                }

                // 2. Nhận diện các cột động từ dòng tiêu đề
                int colEmail = -1;
                int colTeacherCode = -1;
                int colAcademicTitle = -1;
                int colFullName = -1;
                int colLastNamePrefix = -1;
                int colFirstName = -1;
                int colQuota = -1;
                int colOrg = -1;
                int colPhone = -1;
                int colMajor = -1;

                int lastCellNum = headerRow != null ? headerRow.getLastCellNum() : 0;
                if (headerRow != null) {
                    for (int c = 0; c < lastCellNum; c++) {
                        Cell cell = headerRow.getCell(c);
                        String rawText = ExcelUtils.readCellAsText(cell, formatter);
                        String key = TextNormalizer.toLowerKey(rawText);
                        if (key.isEmpty()) continue;

                        if (key.contains("email") || key.contains("mail")) {
                            colEmail = c;
                        } else if (key.contains("mã gv") || key.contains("mã giảng viên") || key.contains("mã số")
                                || key.equals("mã") || key.contains("teacher code") || key.contains("code")) {
                            colTeacherCode = c;
                        } else if (key.contains("học hàm") || key.contains("học vị") || key.contains("chức danh")
                                || key.contains("academic title") || key.equals("title")) {
                            colAcademicTitle = c;
                        } else if (key.contains("họ và tên đệm") || key.contains("họ và đệm") || key.contains("họ đệm")
                                || key.equals("họ") || key.equals("họ tên đệm") || key.contains("last name")) {
                            colLastNamePrefix = c;
                        } else if (key.equals("tên") || key.equals("tên gọi") || key.startsWith("tên ") || key.equals("first name")) {
                            colFirstName = c;
                        } else if (!key.contains("đệm") && (key.contains("họ và tên") || key.contains("họ tên")
                                || key.contains("giảng viên") || key.contains("tên gv") || key.equals("full name"))) {
                            colFullName = c;
                        } else if (key.contains("hạn mức") || key.contains("tối đa") || key.contains("số lượng")
                                || key.contains("quota") || key.contains("chỉ tiêu") || key.contains("max")) {
                            colQuota = c;
                        } else if (key.contains("đơn vị") || key.contains("cơ quan") || key.contains("trường")
                                || key.contains("nơi công tác") || key.contains("organization")) {
                            colOrg = c;
                        } else if (key.contains("điện thoại") || key.contains("sđt") || key.contains("sdt") || key.equals("phone")) {
                            colPhone = c;
                        } else if (key.contains("bộ môn") || key.contains("ngành") || key.contains("khoa") || key.contains("major")) {
                            colMajor = c;
                        }
                    }
                }

                if (colLastNamePrefix == -1 && colFullName != -1 && colFirstName != -1) {
                    colLastNamePrefix = colFullName;
                    colFullName = -1;
                }

                // Ánh xạ mặc định nếu tiêu đề hoàn toàn không nhận diện được bất kỳ cột nào
                if (colEmail == -1 && colFullName == -1 && colLastNamePrefix == -1) {
                    colTeacherCode = 1;
                    colFullName = 2;
                    colEmail = 3;
                    colQuota = 4;
                }

                List<AdvisorRowData> rows = new ArrayList<>();
                int maxCols = Math.max(lastCellNum, 10);

                for (int i = headerRowIndex + 1; i <= sheet.getLastRowNum(); i++) {
                    Row row = sheet.getRow(i);
                    if (row == null) continue;

                    int rowCols = Math.max(Math.max(row.getLastCellNum(), maxCols), 10);
                    List<String> cells = ExcelUtils.readRow(row, rowCols, formatter);
                    if (ExcelUtils.isBlankRow(cells)) {
                        continue;
                    }

                    // 1. Email
                    String email = (colEmail >= 0 && colEmail < cells.size()) ? cells.get(colEmail).trim() : "";
                    if (email.isEmpty() || !email.contains("@")) {
                        for (String cellVal : cells) {
                            if (cellVal != null && cellVal.contains("@") && cellVal.matches(AdvisorTitleHelper.EMAIL_PATTERN)) {
                                email = cellVal.trim();
                                break;
                            }
                        }
                    }

                    // 2. Họ và tên: hỗ trợ cả 2 trường hợp (tên chung 1 ô hoặc tách thành 2 ô)
                    String lastNamePrefix = (colLastNamePrefix >= 0 && colLastNamePrefix < cells.size()) ? cells.get(colLastNamePrefix).trim() : "";
                    String firstNamePart = (colFirstName >= 0 && colFirstName < cells.size()) ? cells.get(colFirstName).trim() : "";
                    String singleFullName = (colFullName >= 0 && colFullName < cells.size()) ? cells.get(colFullName).trim() : "";

                    String fullName;
                    String firstName = null;
                    String lastName = null;

                    if (!lastNamePrefix.isEmpty() || !firstNamePart.isEmpty()) {
                        fullName = (lastNamePrefix + " " + firstNamePart).trim();
                        firstName = AdvisorTitleHelper.removeAcademicTitle(lastNamePrefix);
                        lastName = firstNamePart;
                    } else if (!singleFullName.isEmpty()) {
                        fullName = singleFullName;
                        String cleanName = AdvisorTitleHelper.removeAcademicTitle(singleFullName);
                        String[] parts = AdvisorTitleHelper.splitName(cleanName, email);
                        firstName = parts[0];
                        lastName = parts[1];
                    } else {
                        fullName = "";
                    }

                    // 3. Mã GV
                    String teacherCode = (colTeacherCode >= 0 && colTeacherCode < cells.size()) ? cells.get(colTeacherCode).trim() : "";
                    if (!teacherCode.isEmpty() && (teacherCode.equalsIgnoreCase(lastName) || teacherCode.equalsIgnoreCase(firstName))) {
                        teacherCode = "";
                    }

                    // 4. Học hàm / Học vị
                    String academicTitle = (colAcademicTitle >= 0 && colAcademicTitle < cells.size()) ? cells.get(colAcademicTitle).trim() : "";
                    if (academicTitle.isEmpty()) {
                        if (!singleFullName.isEmpty()) {
                            academicTitle = AdvisorTitleHelper.extractAcademicTitle(singleFullName);
                        } else if (!lastNamePrefix.isEmpty()) {
                            academicTitle = AdvisorTitleHelper.extractAcademicTitle(lastNamePrefix);
                        }
                    }
                    if (academicTitle == null) {
                        academicTitle = "";
                    }

                    // 5. Số lượng SV tối đa
                    Integer maxStudents = null;
                    String quotaStr = (colQuota >= 0 && colQuota < cells.size()) ? cells.get(colQuota).trim() : "";
                    if (!quotaStr.isEmpty()) {
                        try {
                            if (quotaStr.contains(".")) {
                                quotaStr = quotaStr.substring(0, quotaStr.indexOf('.'));
                            }
                            maxStudents = Integer.parseInt(quotaStr);
                        } catch (NumberFormatException ignored) {
                        }
                    }

                    // 6. Đơn vị công tác, SĐT, Ngành
                    String organization = (colOrg >= 0 && colOrg < cells.size()) ? cells.get(colOrg).trim() : null;
                    String phone = (colPhone >= 0 && colPhone < cells.size()) ? cells.get(colPhone).trim() : null;
                    String major = (colMajor >= 0 && colMajor < cells.size()) ? cells.get(colMajor).trim() : null;

                    rows.add(AdvisorRowData.builder()
                            .rowNumber(i + 1)
                            .teacherCode(teacherCode)
                            .academicTitle(academicTitle)
                            .fullName(fullName)
                            .firstName(firstName)
                            .lastName(lastName)
                            .email(email)
                            .phone(phone)
                            .maxStudents(maxStudents)
                            .organization(organization)
                            .major(major)
                            .build());
                }

                if (rows.isEmpty()) {
                    throw new AppException(ErrorCode.FILE_EXCEL_EMPTY);
                }
                return rows;
            }
        } catch (AppException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new AppException(ErrorCode.INVALID_EXCEL_FORMAT);
        }
    }
}
