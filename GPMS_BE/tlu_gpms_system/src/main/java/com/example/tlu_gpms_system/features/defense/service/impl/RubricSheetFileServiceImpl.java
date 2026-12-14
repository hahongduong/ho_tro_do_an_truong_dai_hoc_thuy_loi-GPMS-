package com.example.tlu_gpms_system.features.defense.service.impl;

import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryFunction;
import com.example.tlu_gpms_system.common.utils.cloudinary.CloudinaryUploadResult;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.defense.service.RubricSheetFileService;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetData;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetDocxWriter;
import com.example.tlu_gpms_system.features.defense.service.helper.RubricSheetFile;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheet;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.score_config.dto.response.EvaluationSheetDetailResponse;
import com.example.tlu_gpms_system.features.score_config.entity.EvaluationTemplate;
import com.example.tlu_gpms_system.features.score_config.enums.EvaluationType;
import com.example.tlu_gpms_system.features.score_config.service.EvaluationSheetManageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;

@Slf4j
@Service
@RequiredArgsConstructor
public class RubricSheetFileServiceImpl implements RubricSheetFileService {

    private static final String SHEET_FILE_FOLDER = "gpms/evaluation-sheet";

    private final EvaluationSheetManageService evaluationSheetService;
    private final CloudinaryFunction cloudinaryFunction;

    @Override
    @Transactional(readOnly = true)
    public RubricSheetFile render(EvaluationTemplate template, EvaluationSheet sheet, Teacher evaluator,
                                  ThesisTopic topic, String question1, String question2) {
        EvaluationSheetDetailResponse detail = evaluationSheetService.getSheetDetail(template, sheet);
        Student student = topic.getStudent();
        boolean submitted = sheet != null && sheet.getStatus() == EvaluationSheetStatus.SUBMITTED;

        RubricSheetData data = RubricSheetData.builder()
                .type(detail.getType())
                .evaluatorName(fullName(evaluator.getAccount()))
                .evaluatorOrganization(evaluator.getOrganization())
                .studentName(fullName(student.getAccount()))
                .studentCode(student.getStudentCode())
                .majorName(student.getMajor() != null ? student.getMajor().getName() : null)
                .className(student.getClassName())
                .topicName(topic.getName())
                .generalComment(detail.getGeneralComment())
                .question1(question1)
                .question2(question2)
                .groups(detail.getGroups())
                // Phiếu nháp chưa có tổng điểm chính thức
                .totalScore(submitted ? sheet.getTotalScore() : null)
                .signedDate(submitted && sheet.getSubmittedAt() != null
                        ? sheet.getSubmittedAt().toLocalDate() : LocalDate.now())
                .build();

        return new RubricSheetFile(fileName(detail.getType(), student.getStudentCode()),
                RubricSheetDocxWriter.write(data));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void storeSubmittedSheetFile(EvaluationSheet sheet, Teacher evaluator, ThesisTopic topic,
                                        String question1, String question2) {
        if (sheet == null || sheet.getStatus() != EvaluationSheetStatus.SUBMITTED) {
            return;
        }
        CloudinaryUploadResult uploaded;
        String fileName;
        try {
            RubricSheetFile file = render(sheet.getTemplate(), sheet, evaluator, topic, question1, question2);
            fileName = file.fileName();
            uploaded = cloudinaryFunction.uploadFile(file.content(), fileName, SHEET_FILE_FOLDER);
        } catch (RuntimeException ex) {
            // Không làm mất điểm vừa chấm chỉ vì lỗi sinh / upload file; người chấm vẫn xuất lại được qua API export
            log.warn("Không lưu được file phiếu chấm Rubric cho phiếu {}: {}", sheet.getPublicId(), ex.getMessage());
            // File cũ mang điểm cũ: gỡ liên kết để không ai tải nhầm (vẫn xuất lại được bằng API export)
            String staleFile = evaluationSheetService.replaceSheetFile(sheet.getId(), null, null, null);
            registerCleanup(null, staleFile);
            return;
        }

        String oldPublicId = evaluationSheetService.replaceSheetFile(
                sheet.getId(), uploaded.url(), fileName, uploaded.publicId());
        registerCleanup(uploaded.publicId(), oldPublicId);
    }

    // Commit thành công: xóa file cũ; rollback: xóa file vừa upload để không để rác trên Cloudinary
    private void registerCleanup(String newPublicId, String oldPublicId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteQuietly(oldPublicId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    deleteQuietly(oldPublicId);
                } else {
                    deleteQuietly(newPublicId);
                }
            }
        });
    }

    private void deleteQuietly(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        try {
            cloudinaryFunction.deleteFile(publicId);
        } catch (RuntimeException ex) {
            log.warn("Không xóa được file phiếu chấm trên Cloudinary: {}", publicId);
        }
    }

    private String fileName(EvaluationType type, String studentCode) {
        String suffix = type == EvaluationType.EXAMINER ? "GVPB" : "TVHĐ";
        return "Phiếu chấm tóm tắt Rubric - " + suffix + " - " + (studentCode != null ? studentCode : "") + ".docx";
    }

    private String fullName(Account account) {
        if (account == null) {
            return "";
        }
        String first = account.getFirstName() != null ? account.getFirstName() : "";
        String last = account.getLastName() != null ? account.getLastName() : "";
        return (first + " " + last).trim();
    }
}
