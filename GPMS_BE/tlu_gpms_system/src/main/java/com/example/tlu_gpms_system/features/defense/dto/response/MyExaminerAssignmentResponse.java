package com.example.tlu_gpms_system.features.defense.dto.response;

import com.example.tlu_gpms_system.features.defense.enums.DefenseStatus;
import com.example.tlu_gpms_system.features.defense.enums.ExaminerDecision;
import com.example.tlu_gpms_system.features.grade_capstone.entity.EvaluationSheetStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * 1 sinh viên mà giảng viên đang đăng nhập được phân công phản biện.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MyExaminerAssignmentResponse {

    UUID examinerAssignmentPublicId;
    Integer examinerOrder;

    UUID councilPublicId;
    String councilCode;
    String councilName;
    UUID semesterPublicId;

    UUID defenseAssignmentPublicId;
    UUID thesisTopicPublicId;
    String studentCode;
    String studentName;
    String className;
    // Ngành học (ngành của Hội đồng) – hiển thị trên phiếu phản biện giống phiếu Hội đồng
    String majorName;
    String topicName;

    // Đơn vị công tác của chính GVPB đang đăng nhập (cùng nguồn với phiếu chấm .docx)
    String examinerOrganization;

    // Thông tin hướng dẫn của đề tài; null = chưa có dữ liệu
    String supervisorName;
    String coSupervisorName;
    BigDecimal advisorScore; // null khi GVPB chưa nộp phiếu của mình
    Double plagiarismRate; // % trùng lặp GVHD ghi nhận trên Báo cáo Final

    DefenseStatus defenseStatus;

    // Kết quả của chính GVPB đang đăng nhập
    ExaminerDecision decision;
    LocalDateTime decidedAt;
    EvaluationSheetStatus sheetStatus;
    BigDecimal sheetScore;

    // Kết quả chung của sinh viên
    BigDecimal examinerScore;
    Boolean examinerPassed;

    // Lịch phản biện của chính GVPB đang đăng nhập (lịch GVPB còn lại nằm trong coExaminer)
    LocalDate reviewDate;
    @JsonFormat(pattern = "HH:mm")
    LocalTime reviewStartTime;
    @JsonFormat(pattern = "HH:mm")
    LocalTime reviewEndTime;
    String reviewLocation;
    String reviewNote;
    LocalDateTime scheduledAt;

    String reviewFileUrl;
    String reviewFileName;

    // GVPB còn lại
    ExaminerSlotResponse coExaminer;

    // Khung tạo lịch phản biện = mốc GVPB_NOP_BAN_MEM_NHAN_XET
    LocalDateTime scheduleStartAt;
    LocalDateTime scheduleEndAt;
    boolean scheduleOpen;

    // Khung chấm / quyết định = [startDate, endDate] của mốc GVPB
    LocalDateTime gradingStartAt;
    LocalDateTime gradingCloseAt;
    boolean gradingOpen;

    // Còn được thay đổi lịch / quyết định / điểm không (chưa xếp ca bảo vệ, đề tài còn hiệu lực)
    boolean editable;
}
