package com.example.tlu_gpms_system.features.defense.service.helper;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse.CriteriaDto;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse.CriteriaGroupDto;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.TableRowAlign;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGrid;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Sinh phiếu chấm tóm tắt Rubric (.docx) theo mẫu của Khoa CNTT:
 * "4. Phiếu chấm tóm tắt Rubric - GVPB" (EXAMINER) và "5. Phiếu chấm tóm tắt Rubric - TVHĐ" (COUNCIL).
 *
 * Bảng tiêu chí dựng động từ Rubric của học kỳ (nhóm -> tiêu chí), nên đổi Rubric không cần sửa mẫu.
 * Cột "Điểm đánh giá" quy về điểm tối đa của tiêu chí: điểm chấm (thang 10) * trọng số / 100.
 */
public final class RubricSheetDocxWriter {

    private static final String FONT = "Times New Roman";
    private static final int FONT_SIZE = 13;
    private static final int TABLE_FONT_SIZE = 12;

    // Khổ A4, lề giống file mẫu (đơn vị twip)
    private static final long PAGE_WIDTH = 11907;
    private static final long PAGE_HEIGHT = 16840;
    private static final long MARGIN_TOP = 709;
    private static final long MARGIN_BOTTOM = 426;
    private static final long MARGIN_LEFT = 1418;
    private static final long MARGIN_RIGHT = 1134;

    // Độ rộng cột bảng tiêu chí: Tiêu chí | Trọng số | Điểm tối đa | Điểm đánh giá (tổng = vùng in 9355)
    private static final long[] SCORE_COLUMNS = {5600, 1150, 1150, 1455};
    private static final long[] HEADER_COLUMNS = {3900, 5455};

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TEN = BigDecimal.TEN;

    // Tên nhóm / tiêu chí đã tự đánh số (vd "1.", "2.1", "1.4.") thì không đánh số lại
    private static final Pattern NUMBERED = Pattern.compile("^\\d+(\\.\\d+)*\\.?\\s.*");

    private RubricSheetDocxWriter() {
    }

    public static byte[] write(RubricSheetData data) {
        boolean examiner = data.getType() == EvaluationType.EXAMINER;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            setupPage(doc);
            writeHeader(doc);

            paragraph(doc, ParagraphAlignment.CENTER, 240, 0).createRun();
            styled(paragraph(doc, ParagraphAlignment.CENTER, 0, 0), "RUBRIC ĐÁNH GIÁ ĐỒ ÁN TỐT NGHIỆP", true, false, 14);
            styled(paragraph(doc, ParagraphAlignment.CENTER, 0, 120),
                    examiner ? "DÀNH CHO CÁN BỘ ĐỌC PHẢN BIỆN" : "DÀNH CHO THÀNH VIÊN HỘI ĐỒNG CHẤM ĐỒ ÁN",
                    true, false, 14);

            labelValue(doc, examiner ? "Họ và tên cán bộ phản biện: " : "Họ và tên cán bộ chấm: ", data.getEvaluatorName());
            labelValue(doc, "Đơn vị công tác: ", data.getEvaluatorOrganization());
            labelValue(doc, "Họ và tên sinh viên: ", data.getStudentName());
            XWPFParagraph studentLine = paragraph(doc, ParagraphAlignment.LEFT, 0, 60);
            styled(studentLine, "Mã sinh viên: ", false, false, FONT_SIZE);
            styled(studentLine, nz(data.getStudentCode()) + "     ", true, false, FONT_SIZE);
            styled(studentLine, "Ngành học: ", false, false, FONT_SIZE);
            styled(studentLine, nz(data.getMajorName()) + "     ", true, false, FONT_SIZE);
            styled(studentLine, "Lớp: ", false, false, FONT_SIZE);
            styled(studentLine, nz(data.getClassName()), true, false, FONT_SIZE);
            labelValue(doc, "Tên đề tài: ", data.getTopicName());

            styled(paragraph(doc, ParagraphAlignment.LEFT, 60, 0), "Nhận xét: ", true, false, FONT_SIZE);
            styled(paragraph(doc, ParagraphAlignment.BOTH, 0, 60),
                    "Nêu rõ ưu, nhược điểm và những nội dung cần chỉnh sửa trong đồ án, câu hỏi (nếu có).",
                    false, true, FONT_SIZE);
            multiline(paragraph(doc, ParagraphAlignment.BOTH, 0, 60), data.getGeneralComment());
            if (examiner) {
                labelValue(doc, "Câu hỏi 1: ", data.getQuestion1());
                labelValue(doc, "Câu hỏi 2: ", data.getQuestion2());
            }

            writeScoreTable(doc, data);
            writeNotes(doc, examiner);
            writeSignature(doc, data);

            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new AppException(ErrorCode.SYSTEM_ERROR);
        }
    }

    // =========================================================================
    // CÁC PHẦN CỦA PHIẾU
    // =========================================================================

    private static void setupPage(XWPFDocument doc) {
        CTSectPr sect = doc.getDocument().getBody().isSetSectPr()
                ? doc.getDocument().getBody().getSectPr()
                : doc.getDocument().getBody().addNewSectPr();
        CTPageSz size = sect.isSetPgSz() ? sect.getPgSz() : sect.addNewPgSz();
        size.setW(BigInteger.valueOf(PAGE_WIDTH));
        size.setH(BigInteger.valueOf(PAGE_HEIGHT));
        CTPageMar margin = sect.isSetPgMar() ? sect.getPgMar() : sect.addNewPgMar();
        margin.setTop(BigInteger.valueOf(MARGIN_TOP));
        margin.setBottom(BigInteger.valueOf(MARGIN_BOTTOM));
        margin.setLeft(BigInteger.valueOf(MARGIN_LEFT));
        margin.setRight(BigInteger.valueOf(MARGIN_RIGHT));
    }

    // Quốc hiệu: trái tên trường / khoa, phải Cộng hòa XHCN Việt Nam (bảng không viền)
    private static void writeHeader(XWPFDocument doc) {
        XWPFTable table = createTable(doc, 1, HEADER_COLUMNS);
        removeBorders(table);
        XWPFTableCell left = table.getRow(0).getCell(0);
        styled(cellParagraph(left, ParagraphAlignment.CENTER), "TRƯỜNG ĐẠI HỌC THỦY LỢI", false, false, FONT_SIZE);
        styled(newCellParagraph(left, ParagraphAlignment.CENTER), "KHOA CÔNG NGHỆ THÔNG TIN", true, false, FONT_SIZE);
        styled(newCellParagraph(left, ParagraphAlignment.CENTER), "―――――――", false, false, 10);

        XWPFTableCell right = table.getRow(0).getCell(1);
        styled(cellParagraph(right, ParagraphAlignment.CENTER), "CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM", true, false, FONT_SIZE);
        styled(newCellParagraph(right, ParagraphAlignment.CENTER), "Độc lập - Tự do - Hạnh phúc", true, false, FONT_SIZE);
        styled(newCellParagraph(right, ParagraphAlignment.CENTER), "―――――――――――――", false, false, 10);
    }

    private static void writeScoreTable(XWPFDocument doc, RubricSheetData data) {
        paragraph(doc, ParagraphAlignment.LEFT, 60, 0).createRun();
        List<CriteriaGroupDto> groups = data.getGroups() != null ? data.getGroups() : List.of();
        XWPFTable table = createTable(doc, 1, SCORE_COLUMNS);
        table.setTableAlignment(TableRowAlign.CENTER);

        XWPFTableRow header = table.getRow(0);
        String[] titles = {"Tiêu chí đánh giá", "Trọng số", "Điểm tối đa", "Điểm đánh giá"};
        for (int i = 0; i < titles.length; i++) {
            styled(cellParagraph(header.getCell(i), ParagraphAlignment.CENTER), titles[i], true, false, TABLE_FONT_SIZE);
            header.getCell(i).setVerticalAlignment(XWPFTableCell.XWPFVertAlign.CENTER);
        }

        BigDecimal totalWeight = BigDecimal.ZERO;
        for (int g = 0; g < groups.size(); g++) {
            CriteriaGroupDto group = groups.get(g);
            List<CriteriaDto> criteria = group.getCriteria() != null ? group.getCriteria() : List.of();
            String groupNo = String.valueOf(g + 1);

            BigDecimal groupWeight = BigDecimal.ZERO;
            BigDecimal groupScore = BigDecimal.ZERO;
            boolean groupScored = !criteria.isEmpty();
            for (CriteriaDto c : criteria) {
                groupWeight = groupWeight.add(nzWeight(c.getWeight()));
                BigDecimal point = criteriaPoint(c);
                if (point == null) {
                    groupScored = false;
                } else {
                    groupScore = groupScore.add(point);
                }
            }
            totalWeight = totalWeight.add(groupWeight);

            // Nhóm chỉ có 1 tiêu chí trùng tên nhóm (vd "Sự cần thiết") -> gộp thành 1 dòng
            boolean single = criteria.size() == 1 && sameName(criteria.get(0).getName(), group.getName());
            addScoreRow(table, numbered(groupNo + ".", group.getName()), groupWeight,
                    groupScored ? groupScore : null, true);
            if (single) {
                continue;
            }
            for (int i = 0; i < criteria.size(); i++) {
                CriteriaDto c = criteria.get(i);
                addScoreRow(table, numbered(groupNo + "." + (i + 1), c.getName()), nzWeight(c.getWeight()),
                        criteriaPoint(c), false);
            }
        }

        XWPFTableRow total = table.createRow();
        styled(cellParagraph(total.getCell(0), ParagraphAlignment.CENTER), "TỔNG", true, false, TABLE_FONT_SIZE);
        styled(cellParagraph(total.getCell(1), ParagraphAlignment.CENTER), percent(totalWeight), true, false, TABLE_FONT_SIZE);
        styled(cellParagraph(total.getCell(2), ParagraphAlignment.CENTER),
                number(totalWeight.divide(TEN, 2, RoundingMode.HALF_UP)), true, false, TABLE_FONT_SIZE);
        styled(cellParagraph(total.getCell(3), ParagraphAlignment.CENTER),
                data.getTotalScore() != null ? number(data.getTotalScore().setScale(1, RoundingMode.HALF_UP)) : "",
                true, false, TABLE_FONT_SIZE);
    }

    private static void addScoreRow(XWPFTable table, String name, BigDecimal weight, BigDecimal point, boolean bold) {
        XWPFTableRow row = table.createRow();
        styled(cellParagraph(row.getCell(0), ParagraphAlignment.LEFT), name, bold, false, TABLE_FONT_SIZE);
        styled(cellParagraph(row.getCell(1), ParagraphAlignment.CENTER), percent(weight), bold, false, TABLE_FONT_SIZE);
        styled(cellParagraph(row.getCell(2), ParagraphAlignment.CENTER),
                number(weight.divide(TEN, 2, RoundingMode.HALF_UP)), bold, false, TABLE_FONT_SIZE);
        styled(cellParagraph(row.getCell(3), ParagraphAlignment.CENTER), point != null ? number(point) : "",
                bold, false, TABLE_FONT_SIZE);
        for (XWPFTableCell cell : row.getTableCells()) {
            cell.setVerticalAlignment(XWPFTableCell.XWPFVertAlign.CENTER);
        }
    }

    private static void writeNotes(XWPFDocument doc, boolean examiner) {
        styled(paragraph(doc, ParagraphAlignment.LEFT, 120, 0), "Lưu ý: ", true, true, FONT_SIZE);
        styled(paragraph(doc, ParagraphAlignment.BOTH, 0, 0),
                "- Điểm chấm làm tròn đến một chữ số thập phân", false, true, FONT_SIZE);
        styled(paragraph(doc, ParagraphAlignment.BOTH, 0, 0),
                "- Chi tiết các tiêu chí chấm được tham chiếu bảng Rubric đánh giá đồ án tốt nghiệp dành cho "
                        + (examiner ? "cán bộ phản biện" : "thành viên Hội đồng chấm đồ án"),
                false, true, FONT_SIZE);
    }

    // Chữ ký: căn bên phải như file mẫu
    private static void writeSignature(XWPFDocument doc, RubricSheetData data) {
        paragraph(doc, ParagraphAlignment.LEFT, 120, 0).createRun();
        XWPFTable table = createTable(doc, 1, HEADER_COLUMNS);
        removeBorders(table);
        XWPFTableCell right = table.getRow(0).getCell(1);
        LocalDate date = data.getSignedDate() != null ? data.getSignedDate() : LocalDate.now();
        styled(cellParagraph(right, ParagraphAlignment.CENTER),
                String.format("Ngày %02d tháng %02d năm %d", date.getDayOfMonth(), date.getMonthValue(), date.getYear()),
                false, true, FONT_SIZE);
        styled(newCellParagraph(right, ParagraphAlignment.CENTER), "KÝ TÊN", true, false, FONT_SIZE);
        for (int i = 0; i < 3; i++) {
            newCellParagraph(right, ParagraphAlignment.CENTER).createRun();
        }
        styled(newCellParagraph(right, ParagraphAlignment.CENTER), nz(data.getEvaluatorName()), true, false, FONT_SIZE);
    }

    // =========================================================================
    // HELPER POI
    // =========================================================================

    private static XWPFTable createTable(XWPFDocument doc, int rows, long[] widths) {
        XWPFTable table = doc.createTable(rows, widths.length);
        long total = 0;
        for (long w : widths) {
            total += w;
        }
        CTTblWidth tblWidth = table.getCTTbl().getTblPr().isSetTblW()
                ? table.getCTTbl().getTblPr().getTblW()
                : table.getCTTbl().getTblPr().addNewTblW();
        tblWidth.setType(STTblWidth.DXA);
        tblWidth.setW(BigInteger.valueOf(total));

        CTTblGrid grid = table.getCTTbl().getTblGrid() != null
                ? table.getCTTbl().getTblGrid()
                : table.getCTTbl().addNewTblGrid();
        while (grid.sizeOfGridColArray() > 0) {
            grid.removeGridCol(0);
        }
        for (long w : widths) {
            grid.addNewGridCol().setW(BigInteger.valueOf(w));
        }
        for (XWPFTableRow row : table.getRows()) {
            applyCellWidths(row, widths);
        }
        return table;
    }

    // Dòng mới tạo bằng createRow() copy số ô của dòng đầu; gán lại độ rộng cho chắc
    private static void applyCellWidths(XWPFTableRow row, long[] widths) {
        List<XWPFTableCell> cells = row.getTableCells();
        for (int i = 0; i < cells.size() && i < widths.length; i++) {
            CTTcPr pr = cells.get(i).getCTTc().isSetTcPr() ? cells.get(i).getCTTc().getTcPr() : cells.get(i).getCTTc().addNewTcPr();
            CTTblWidth w = pr.isSetTcW() ? pr.getTcW() : pr.addNewTcW();
            w.setType(STTblWidth.DXA);
            w.setW(BigInteger.valueOf(widths[i]));
        }
    }

    private static void removeBorders(XWPFTable table) {
        table.setTopBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "auto");
        table.setBottomBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "auto");
        table.setLeftBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "auto");
        table.setRightBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "auto");
        table.setInsideHBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "auto");
        table.setInsideVBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "auto");
    }

    private static XWPFParagraph paragraph(XWPFDocument doc, ParagraphAlignment align, int before, int after) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(align);
        p.setSpacingBefore(before);
        p.setSpacingAfter(after);
        return p;
    }

    // Đoạn sẵn có của ô (ô mới luôn có 1 đoạn rỗng)
    private static XWPFParagraph cellParagraph(XWPFTableCell cell, ParagraphAlignment align) {
        XWPFParagraph p = cell.getParagraphs().isEmpty() ? cell.addParagraph() : cell.getParagraphs().get(0);
        p.setAlignment(align);
        p.setSpacingBefore(20);
        p.setSpacingAfter(20);
        return p;
    }

    private static XWPFParagraph newCellParagraph(XWPFTableCell cell, ParagraphAlignment align) {
        XWPFParagraph p = cell.addParagraph();
        p.setAlignment(align);
        p.setSpacingBefore(0);
        p.setSpacingAfter(0);
        return p;
    }

    private static XWPFRun styled(XWPFParagraph p, String text, boolean bold, boolean italic, int size) {
        XWPFRun run = p.createRun();
        run.setFontFamily(FONT);
        run.setFontSize(size);
        run.setBold(bold);
        run.setItalic(italic);
        run.setText(nz(text));
        return run;
    }

    private static void labelValue(XWPFDocument doc, String label, String value) {
        XWPFParagraph p = paragraph(doc, ParagraphAlignment.LEFT, 0, 60);
        styled(p, label, false, false, FONT_SIZE);
        multiline(p, value, true);
    }

    private static void multiline(XWPFParagraph p, String text) {
        multiline(p, text, false);
    }

    // Giữ xuống dòng trong nội dung người dùng nhập (nhận xét, câu hỏi)
    private static void multiline(XWPFParagraph p, String text, boolean bold) {
        String[] lines = nz(text).split("\\r?\\n", -1);
        XWPFRun run = p.createRun();
        run.setFontFamily(FONT);
        run.setFontSize(FONT_SIZE);
        run.setBold(bold);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                run.addBreak();
            }
            run.setText(lines[i], i);
        }
    }

    // =========================================================================
    // HELPER ĐỊNH DẠNG SỐ
    // =========================================================================

    // Điểm quy đổi của tiêu chí = điểm chấm (thang 10) * trọng số / 100; null khi chưa chấm
    private static BigDecimal criteriaPoint(CriteriaDto c) {
        if (c.getScore() == null) {
            return null;
        }
        return c.getScore().multiply(nzWeight(c.getWeight())).divide(HUNDRED, 3, RoundingMode.HALF_UP);
    }

    private static BigDecimal nzWeight(BigDecimal weight) {
        return weight != null ? weight : BigDecimal.ZERO;
    }

    // Định dạng số kiểu Việt Nam: bỏ số 0 thừa, dấu phẩy thập phân (0,5 / 3,5 / 10)
    private static String number(BigDecimal value) {
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0);
        }
        return stripped.toPlainString().replace('.', ',');
    }

    private static String percent(BigDecimal weight) {
        return number(weight) + "%";
    }

    private static String numbered(String no, String name) {
        String value = nz(name).trim();
        return NUMBERED.matcher(value).matches() ? value : no + " " + value;
    }

    private static boolean sameName(String a, String b) {
        return nz(a).trim().equalsIgnoreCase(nz(b).trim());
    }

    private static String nz(String value) {
        return value != null ? value : "";
    }
}
