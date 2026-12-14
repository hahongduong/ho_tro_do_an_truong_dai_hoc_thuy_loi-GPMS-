package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.entity.DefenseCouncil;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Giữ lịch bảo vệ nhất quán: trùng lịch giữa các Hội đồng và dời ca khi Hội đồng đổi ngày / giờ.
 * Không phải API: chỉ được gọi từ service khác, không gắn @PreAuthorize.
 * Nơi gọi phải khóa mọi Hội đồng của học kỳ trước (DefenseLockService) để 2 thao tác không cùng lọt qua kiểm tra.
 */
public interface DefenseScheduleGuardService {

    /** Hội đồng đã đổi ngày / giờ (council đã mang giá trị mới), oldStart là giờ bắt đầu trước khi đổi. */
    record CouncilTimeChange(DefenseCouncil council, LocalDateTime oldStart) {
    }

    /**
     * Chặn ca chồng giờ với ca của Hội đồng KHÁC mà trùng phòng hoặc có chung thành viên Hội đồng.
     */
    void requireNoCrossCouncilConflict(DefenseCouncil council, LocalDateTime start, LocalDateTime end, String room);

    /**
     * Đổi ngày thì dời ca bảo vệ chưa hoàn tất theo đúng số ngày, giữ nguyên giờ, rồi kiểm tra mọi ca vẫn nằm trong
     * khung Hội đồng, không trùng lịch. Vi phạm thì ném lỗi (nơi gọi rollback toàn bộ).
     * Ca được dời thì báo sinh viên và thành viên Hội đồng.
     */
    void moveSchedules(List<CouncilTimeChange> changes);

    /**
     * Hội đồng đã đổi phòng (council.location mang giá trị mới): mọi sinh viên chưa bảo vệ xong dùng phòng mới,
     * kể cả ca đã xếp. Ca đã xếp không được trùng phòng với ca của Hội đồng khác (vi phạm thì ném lỗi, nơi gọi rollback).
     * Sinh viên có ca đã xếp bị đổi phòng thì được thông báo.
     */
    void applyCouncilRoom(DefenseCouncil council);
}
