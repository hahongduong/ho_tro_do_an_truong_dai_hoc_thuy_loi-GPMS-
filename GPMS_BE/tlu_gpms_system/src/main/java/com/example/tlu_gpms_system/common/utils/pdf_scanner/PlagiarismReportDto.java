package com.example.tlu_gpms_system.common.utils.pdf_scanner;

import java.util.List;

public record PlagiarismReportDto(
        String documentName,          // VD: 64KTPM3_2251172405_LuongThiThuyLien
        String extractedStudentId,    // VD: 2251172405 (Tự động tách từ tên tài liệu)
        Double similarityScore,       // VD: 9.0 (%)
        String checkedPages,          // VD: 120/120 trang
        List<String> topSources,      // VD: [123docz.net, tailieu.vn, arxiv.org]
        String extractionMethod       // "PDFBOX_REGEX" hoặc "GEMINI_VISION_FALLBACK"
) {}