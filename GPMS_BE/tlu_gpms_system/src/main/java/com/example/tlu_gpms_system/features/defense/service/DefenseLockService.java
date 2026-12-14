package com.example.tlu_gpms_system.features.defense.service;

import java.util.Set;
import java.util.Collection;
import java.util.UUID;

/**
 * Khóa dòng (SELECT ... FOR UPDATE) để các thao tác ghi đồng thời trên Hội đồng / sinh viên bảo vệ chạy lần lượt.
 * Không phải API: chỉ được gọi từ service khác, không gắn @PreAuthorize.
 *
 * Quy ước bắt buộc cho nơi gọi:
 * - Method ngoài cùng đặt isolation = READ_COMMITTED, để các lần đọc sau khi có khóa thấy dữ liệu mới nhất đã commit.
 * - Gọi TRƯỚC khi nạp bất kỳ entity nào liên quan (Hội đồng, phân công, đề tài, phiếu chấm). Entity đã nằm trong
 *   persistence context sẽ không được đọc lại, dù đã khóa.
 * - Thứ tự khóa: defense_council -> defense_assignment (id tăng dần) -> evaluation_sheet / thesis_score.
 * - Không tìm thấy đối tượng thì bỏ qua: nơi gọi tự tra cứu và báo đúng mã lỗi *_NOT_FOUND.
 */
public interface DefenseLockService {

    /** Khóa Hội đồng (thao tác chỉ đổi thông tin Hội đồng, ca bảo vệ, danh sách sinh viên). */
    void lockCouncil(UUID councilPublicId);

    /** Khóa Hội đồng và mọi sinh viên của Hội đồng (thao tác phải chặn cả việc chấm đang diễn ra). */
    void lockCouncilWithAssignments(UUID councilPublicId);

    /** Như lockCouncilWithAssignments, tra Hội đồng theo ca bảo vệ. */
    void lockCouncilWithAssignmentsBySession(UUID sessionPublicId);

    /**
     * Đổi ngày chung: khóa mọi Hội đồng của học kỳ rồi tới sinh viên của các Hội đồng thuộc ngành.
     * Phải khóa cả học kỳ vì ca được dời còn bị kiểm tra trùng với Hội đồng của ngành khác.
     */
    void lockSemesterForMajorReschedule(Long semesterId, Long majorId);

    /** Sửa 1 Hội đồng: khóa mọi Hội đồng của học kỳ rồi tới sinh viên của Hội đồng đó. */
    void lockSemesterForCouncilUpdate(UUID councilPublicId);

    /** Xếp ca: khóa mọi Hội đồng của học kỳ (kiểm tra trùng lịch giữa các Hội đồng) rồi tới sinh viên. */
    void lockSemesterForSlot(UUID defenseAssignmentPublicId);

    /**
     * Chuyển sinh viên: khóa Hội đồng đích và các Hội đồng nguồn (id tăng dần) rồi tới các sinh viên.
     *
     * @return id các Hội đồng đã khóa; nơi gọi phải từ chối sinh viên đang thuộc Hội đồng ngoài tập này
     *         (vừa bị người khác chuyển đi trong lúc chờ khóa)
     */
    Set<Long> lockForTransfer(UUID targetCouncilPublicId, Collection<UUID> defenseAssignmentPublicIds);

    /** Khóa Hội đồng rồi tới 1 sinh viên (thao tác trên sinh viên có đọc / ghi dữ liệu chung của Hội đồng). */
    void lockCouncilAndAssignment(UUID defenseAssignmentPublicId);

    /** Khóa 1 sinh viên (chấm điểm, biên bản, phản biện). */
    void lockAssignment(UUID defenseAssignmentPublicId);

    /** Đặt lịch phản biện: khóa mọi sinh viên mà giảng viên đó phản biện (chặn 2 lịch trùng giờ đặt cùng lúc). */
    void lockExaminerSchedule(UUID examinerAssignmentPublicId);

    /** Khóa sinh viên theo suất phản biện. */
    void lockAssignmentByExaminerAssignment(UUID examinerAssignmentPublicId);

    /** Khóa sinh viên theo đề tài; đề tài chưa được gán Hội đồng thì bỏ qua. */
    void lockAssignmentByTopic(UUID thesisTopicPublicId);

    /** Khóa sinh viên theo phiếu chấm; đề tài của phiếu chưa được gán Hội đồng thì bỏ qua. */
    void lockAssignmentByEvaluationSheet(UUID evaluationSheetPublicId);
}
