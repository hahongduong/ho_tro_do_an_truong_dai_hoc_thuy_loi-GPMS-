package com.example.tlu_gpms_system.features.account.service.helper.student;

import com.example.tlu_gpms_system.features.account.entity.Student;
import com.example.tlu_gpms_system.features.outline.enums.ThesisStage;
import com.example.tlu_gpms_system.features.outline.entity.ThesisTopic;
import com.example.tlu_gpms_system.features.outline.enums.TopicStatus;
import com.example.tlu_gpms_system.features.semester.entity.Semester;

import java.util.List;

// Quy tắc với đề tài (thesis_topic) của sinh viên khi thêm vào / xóa khỏi học kỳ
public final class StudentTopicRules {

    private StudentTopicRules() {
    }

    // Đề tài vẫn ở trạng thái lúc vừa thêm vào kỳ: Giai đoạn 1, đang làm, chưa có GVHD / đồng hướng dẫn / tên đề tài / đơn
    public static boolean isUntouched(ThesisTopic topic) {
        return topic.getCurrentStage() == ThesisStage.STAGE_1_REGISTERING_ADVISOR
                && topic.getStatus() == TopicStatus.IN_PROGRESS
                && topic.getLecturer() == null
                && topic.getCoLecturer() == null
                && topic.getAdvisorRegistration() == null
                && (topic.getName() == null || topic.getName().isBlank());
    }

    // Đề tài mới của sinh viên trong học kỳ: IN_PROGRESS, Giai đoạn 1 (giá trị mặc định của entity)
    public static ThesisTopic newTopic(Student student, Semester semester) {
        return ThesisTopic.builder()
                .student(student)
                .semester(semester)
                .build();
    }

    // Đề tài bị đình chỉ hoặc đã hủy: không còn hiệu lực, được phép khôi phục / làm lại
    public static boolean isStopped(ThesisTopic topic) {
        return topic.getStatus() == TopicStatus.DISQUALIFIED || topic.getStatus() == TopicStatus.CANCELLED;
    }

    // Đề tài đang làm dở (chưa hoàn thành, chưa bị đình chỉ / hủy)
    public static boolean isActive(ThesisTopic topic) {
        return topic.getStatus() != TopicStatus.COMPLETED && !isStopped(topic);
    }

    // Message cho dòng sinh viên đã có được lưu, VD "Đã thêm sinh viên vào học kỳ. Đã cập nhật: Lớp"
    public static String savedMessage(TopicAction topicAction, List<String> changedFields) {
        String changes = changedFields.isEmpty() ? null : "Đã cập nhật: " + String.join(", ", changedFields);
        String topicMessage = switch (topicAction) {
            case CREATE -> "Đã thêm sinh viên vào học kỳ";
            case RESTORE -> "Đã khôi phục đồ án của sinh viên trong học kỳ";
            case KEEP -> null;
        };
        if (topicMessage == null) {
            return changes;
        }
        return changes == null ? topicMessage : topicMessage + ". " + changes;
    }

    // Việc cần làm với đề tài của sinh viên đã có trong học kỳ được chọn
    public enum TopicAction {
        KEEP, // Đang làm đồ án trong kỳ: giữ nguyên
        CREATE, // Chưa có đề tài trong kỳ: thêm mới từ Giai đoạn 1
        RESTORE // Bị đình chỉ / đã hủy trong kỳ: khôi phục về IN_PROGRESS
    }
}
