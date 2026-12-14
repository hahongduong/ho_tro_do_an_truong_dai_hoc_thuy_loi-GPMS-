package com.example.tlu_gpms_system.features.timeline.constant;

import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

import java.util.List;

/**
 * 5 giai đoạn trên thanh tiến trình của sinh viên, theo đúng thứ tự hiển thị.
 * Mỗi giai đoạn gom một hoặc nhiều mốc thời hạn chung của khoa (DeadlineCodeConstants):
 * bắt đầu = startDate sớm nhất, kết thúc = endDate muộn nhất trong các mốc đó.
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum StudentTimelineStage {

    ADVISOR_REGISTRATION("Đăng ký giảng viên hướng dẫn",
            List.of(DeadlineCodeConstants.DANG_KY_GVHD)),

    OUTLINE("Làm đề cương",
            List.of(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG)),

    THESIS("Làm đồ án",
            List.of(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI)),

    REVIEW("Phản biện",
            List.of(DeadlineCodeConstants.PHAN_CONG_GVPB, DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET)),

    DEFENSE("Bảo vệ đồ án",
            List.of(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE, DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE));

    String title;
    List<String> deadlineCodes;

    StudentTimelineStage(String title, List<String> deadlineCodes) {
        this.title = title;
        this.deadlineCodes = deadlineCodes;
    }
}
