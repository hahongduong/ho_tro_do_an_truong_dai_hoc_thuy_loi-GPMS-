package com.example.tlu_gpms_system.common.utils.pdf_scanner;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlagiarismReportExtractorService {

    private final ChatClient chatClient;

    // Các mẫu Regex bám sát báo cáo KiểmTraTàiLiệu
    private static final Pattern REPORT_TITLE_PATTERN = Pattern.compile("BÁO CÁO KIỂM TRA TRÙNG LẶP", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DOC_NAME_PATTERN = Pattern.compile("Tên tài liệu:\\s*([^\\r\\n]+)");
    private static final Pattern SCORE_HEADER_PATTERN = Pattern.compile("Điểm trùng lặp:\\s*(\\d+(?:[.,]\\d+)?)");
    private static final Pattern SCORE_RING_PATTERN = Pattern.compile("Có\\s+(\\d+(?:[.,]\\d+)?)%\\s+nội dung trùng lặp");
    private static final Pattern PAGES_PATTERN = Pattern.compile("Các trang kiểm tra:\\s*([^\\r\\n]+)");
    private static final Pattern SOURCES_PATTERN = Pattern.compile("Nguồn trùng lặp tiêu biểu\\s*[\\r\\n]+([^\\r\\n]+)");
    private static final Pattern STUDENT_ID_PATTERN = Pattern.compile("(?<!\\d)(\\d{10})(?!\\d)");

    /**
     * HÀM NGHIỆP VỤ CHÍNH: Kiểm tra khắt khe báo cáo PDF so với số liệu GVHD nhập
     *
     * file               File PDF GVHD tải lên
     * lecturerInputScore Tỷ lệ % trùng lặp do GVHD tự nhập trên Form
     * expectedStudentId  Mã sinh viên của đồ án lấy từ DB tham chiếu đến sinh viên giáo viên duyệt/từ chối
     */
    public PlagiarismReportDto verifyAndValidateStrict(
            MultipartFile file,
            Double lecturerInputScore,
            String expectedStudentId) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.PLAGIARISM_REPORT_FILE_REQUIRED);
        }
        if (lecturerInputScore == null || lecturerInputScore < 0 || lecturerInputScore > 100) {
            throw new AppException(ErrorCode.PLAGIARISM_RATE_INVALID);
        }

        // 1. Trích xuất dữ liệu từ trang 1 của PDF
        PlagiarismReportDto extracted = extractFirstPage(file);

        // 2. Kiểm tra xem có đọc được điểm trùng lặp hợp lệ không
        if (extracted.similarityScore() == null) {
            throw new AppException(ErrorCode.PLAGIARISM_REPORT_DATA_NOT_FOUND);
        }

        // 3. ĐỐI CHIẾU NGẶT NGHÈO 1: So khớp tỷ lệ % GVHD nhập với tỷ lệ % trong PDF (sai số < 0.01)
        if (Math.abs(extracted.similarityScore() - lecturerInputScore) >= 0.01) {
            throw new AppException(ErrorCode.PLAGIARISM_SCORE_MISMATCH);
        }

        // 4. KIỂM TRA NGƯỠNG TRÙNG LẶP (Tối đa 35% theo quy định)
        if (extracted.similarityScore() > 35.0) {
            throw new AppException(ErrorCode.PLAGIARISM_RATE_EXCEEDED);
        }

        // 5. ĐỐI CHIẾU NGẶT NGHÈO 2 (Chống nộp nhầm file của SV khác): Kiểm tra Mã SV nếu tên file có chứa Mã SV
       // 1. Bắt buộc tham số expectedStudentId truyền vào không được null hoặc rỗng
        if (expectedStudentId == null || expectedStudentId.isBlank()) {
            throw new AppException(ErrorCode.EXPECTED_STUDENT_ID_REQUIRED);
        }

        // 2. Bắt buộc trong file báo cáo PDF cũng phải trích xuất được Mã sinh viên (từ dòng Tên tài liệu)
        if (extracted.extractedStudentId() == null || extracted.extractedStudentId().isBlank()) {
            throw new AppException(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_NOT_FOUND);
        }

        // 3. Đối chiếu 1-1 giữa Mã sinh viên trên PDF và Mã sinh viên truyền vào
        if (!expectedStudentId.strip().equals(extracted.extractedStudentId())) {
            throw new AppException(ErrorCode.PLAGIARISM_REPORT_STUDENT_ID_MISMATCH);
        }

        return extracted;
    }

    public PlagiarismReportDto extractFirstPage(MultipartFile file) throws IOException {
        byte[] pdfBytes = file.getBytes();

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            if (document.getNumberOfPages() == 0) {
                throw new AppException(ErrorCode.PDF_FILE_EMPTY);
            }

            // BƯỚC 1: Dùng PDFBox chỉ trích xuất văn bản ở TRANG 1
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(1);
            stripper.setSortByPosition(true);
            String page1Text = stripper.getText(document);

            log.debug("Text trích xuất từ trang 1:\n{}", page1Text);

            // Thử bóc tách bằng Regex trước
            Optional<PlagiarismReportDto> regexResult = parseWithRegex(page1Text);
            if (regexResult.isPresent()) {
                log.info("Trích xuất thành công bằng PDFBox + Regex!");
                return regexResult.get();
            }

            // BƯỚC 2 (FALLBACK): Nếu file là PDF scan/ảnh chụp, chuyển trang 1 thành ảnh và gọi Gemini Vision
            log.warn("Không tìm thấy text layer hợp lệ. Chuyển sang chế độ Gemini AI Fallback...");
            return extractWithGeminiVision(document);
        }
    }

    /**
     * Luồng 1: Bóc tách siêu tốc bằng Regex + Kiểm tra tính toàn vẹn nội bộ của PDF
     */
    private Optional<PlagiarismReportDto> parseWithRegex(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }

        // Bắt buộc phải có tiêu đề "BÁO CÁO KIỂM TRA TRÙNG LẶP" để chống nộp file PDF rác
        if (!REPORT_TITLE_PATTERN.matcher(text).find()) {
            return Optional.empty();
        }

        String docName = extractSingleGroup(DOC_NAME_PATTERN, text);
        String scoreHeaderStr = extractSingleGroup(SCORE_HEADER_PATTERN, text);
        String scoreRingStr = extractSingleGroup(SCORE_RING_PATTERN, text);
        String checkedPages = extractSingleGroup(PAGES_PATTERN, text);
        String rawSources = extractSingleGroup(SOURCES_PATTERN, text);

        Double scoreHeader = scoreHeaderStr != null ? Double.parseDouble(scoreHeaderStr.replace(",", ".")) : null;
        Double scoreRing = scoreRingStr != null ? Double.parseDouble(scoreRingStr.replace(",", ".")) : null;

        // KIỂM TRA CHỐNG GIẢ MẠO PDF: Nếu cả 2 vị trí đều có điểm nhưng lại lệch nhau -> Báo lỗi ngay!
        if (scoreHeader != null && scoreRing != null && Math.abs(scoreHeader - scoreRing) >= 0.01) {
            throw new AppException(ErrorCode.PLAGIARISM_REPORT_INTERNAL_INCONSISTENCY);
        }

        Double finalScore = scoreRing != null ? scoreRing : scoreHeader;
        if (finalScore == null) {
            return Optional.empty(); // Không khớp mẫu -> Đẩy xuống Fallback AI
        }

        String studentId = extractSingleGroup(STUDENT_ID_PATTERN, docName != null ? docName : "");

        List<String> sources = new ArrayList<>();
        if (rawSources != null && !rawSources.isBlank()) {
            sources = Arrays.stream(rawSources.strip().split("[\\s\\u00A0]+"))
                    .map(String::strip)
                    .filter(s -> s.contains("."))
                    .toList();
        }

        return Optional.of(new PlagiarismReportDto(
                docName,
                studentId,
                finalScore,
                checkedPages,
                sources,
                "PDFBOX_REGEX"
        ));
    }

    /**
     * Luồng 2: Render trang 1 ra ảnh PNG và gọi Gemini 2.5 Flash khi gặp PDF dạng ảnh
     */
    private PlagiarismReportDto extractWithGeminiVision(PDDocument document) throws IOException {
        PDFRenderer renderer = new PDFRenderer(document);
        BufferedImage pageImage = renderer.renderImageWithDPI(0, 150, ImageType.RGB);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(pageImage, "png", baos);
        ByteArrayResource imageResource = new ByteArrayResource(baos.toByteArray());

        String prompt = """
                Kiểm tra ảnh trang đầu tiên của báo cáo kiểm tra trùng lặp này và trích xuất thông tin.
                Nếu đây KHÔNG PHẢI là trang báo cáo kiểm tra trùng lặp hợp lệ, hãy trả về similarityScore là null.
                Trích xuất mã sinh viên 10 chữ số nằm trong tên tài liệu (ví dụ: 64KTPM3_2251172405_LuongThiThuyLien -> 2251172405).
                Đặt trường extractionMethod là "GEMINI_VISION_FALLBACK".
                """;

        PlagiarismReportDto aiResult;
        try {
            // Gọi ChatClient đính kèm ảnh và tự động map thẳng sang PlagiarismReportDto
            aiResult = chatClient.prompt()
                    .user(u -> u.text(prompt)
                            .media(MimeTypeUtils.IMAGE_PNG, imageResource))
                    .call()
                    .entity(PlagiarismReportDto.class);
        } catch (Exception e) {
            log.error("Lỗi khi gọi AI Vision: ", e);
            throw new AppException(ErrorCode.AI_SERVICE_TIMEOUT);
        }

        if (aiResult == null) {
            throw new AppException(ErrorCode.PLAGIARISM_REPORT_DATA_NOT_FOUND);
        }

        // Chuẩn hóa lại dữ liệu phòng trường hợp AI quên cắt mã SV hoặc dư khoảng trắng ở nguồn trùng lặp
        String studentId = aiResult.extractedStudentId();
        if ((studentId == null || studentId.isBlank()) && aiResult.documentName() != null) {
            studentId = extractSingleGroup(STUDENT_ID_PATTERN, aiResult.documentName());
        }

        List<String> cleanedSources = aiResult.topSources() != null
                ? aiResult.topSources().stream().map(String::strip).filter(s -> s.contains(".")).toList()
                : List.of();

        return new PlagiarismReportDto(
                aiResult.documentName(),
                studentId,
                aiResult.similarityScore(),
                aiResult.checkedPages(),
                cleanedSources,
                "GEMINI_VISION_FALLBACK"
        );
    }

    private String extractSingleGroup(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1).strip() : null;
    }
}