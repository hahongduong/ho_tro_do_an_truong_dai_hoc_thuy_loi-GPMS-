package com.example.tlu_gpms_system.features.deadline.service;

import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.semester.entity.Semester;

import java.util.Optional;

/**
 * Service chuyên trách kiểm tra hạn (Deadline Checker) cho toàn bộ hệ thống.
 * Mọi mốc thời hạn áp dụng chung cả khoa (không thiết lập riêng theo ngành).
 * Cung cấp method riêng biệt cho từng mốc thời hạn.
 * Bất kỳ chức năng/feature nào cần kiểm tra thời hạn chỉ cần inject interface này và gọi method tương ứng.
 * 
 * Quy ước:
 * - Các hàm check...(): Kiểm tra thời hạn hiện tại. Nếu chưa thiết lập, chưa mở hoặc đã hết hạn -> ném AppException (Fail-fast).
 * - Các hàm is...Open(): Kiểm tra xem thời hạn có đang mở trong thời điểm hiện tại không -> trả về boolean (true/false).
 * - Các hàm get...Deadline(): Lấy thực thể SemesterDeadline tương ứng (nếu đã được thiết lập).
 */
public interface DeadlineCheckService {

    // =========================================================================
    // GIAI ĐOẠN 1: GIAO NHẬN ĐỒ ÁN (GLOBAL)
    // =========================================================================

    /**
     * Mốc 1: Đăng kí giáo viên hướng dẫn (Sinh viên đăng ký nguyện vọng GVHD)
     */
    void checkDangKyGvhd(Long semesterId);
    void checkDangKyGvhd(Semester semester);
    boolean isDangKyGvhdOpen(Long semesterId);
    boolean isDangKyGvhdOpen(Semester semester);
    Optional<SemesterDeadline> getDangKyGvhdDeadline(Long semesterId);

    /**
     * Mốc 2: Hạn TBM chốt & gửi danh sách GVHD dự kiến
     */
    void checkTbmChotDsGvhd(Long semesterId);
    void checkTbmChotDsGvhd(Semester semester);
    boolean isTbmChotDsGvhdOpen(Long semesterId);
    boolean isTbmChotDsGvhdOpen(Semester semester);
    Optional<SemesterDeadline> getTbmChotDsGvhdDeadline(Long semesterId);

    /**
     * Mốc 3: Hạn sinh viên chỉnh sửa & nộp lại đề cương
     * (dùng chung cho chốt tên lần đầu, đổi tên đề tài và nộp đề cương)
     */
    void checkSvNopDeCuong(Long semesterId);
    void checkSvNopDeCuong(Semester semester);
    boolean isSvNopDeCuongOpen(Long semesterId);
    boolean isSvNopDeCuongOpen(Semester semester);
    Optional<SemesterDeadline> getSvNopDeCuongDeadline(Long semesterId);

    // =========================================================================
    // GIAI ĐOẠN 2: THỰC HIỆN ĐỒ ÁN (GLOBAL)
    // =========================================================================

    /**
     * Mốc 4: Hạn nộp báo cáo ĐATN & Phiếu theo dõi tiến độ
     */
    void checkNopBaoCaoVaPhieuTheoDoi(Long semesterId);
    void checkNopBaoCaoVaPhieuTheoDoi(Semester semester);
    boolean isNopBaoCaoVaPhieuTheoDoiOpen(Long semesterId);
    boolean isNopBaoCaoVaPhieuTheoDoiOpen(Semester semester);
    Optional<SemesterDeadline> getNopBaoCaoVaPhieuTheoDoiDeadline(Long semesterId);

    // =========================================================================
    // GIAI ĐOẠN 3: ĐÁNH GIÁ ĐỒ ÁN (GLOBAL)
    // =========================================================================

    /**
     * Mốc 5: Thành lập hội đồng chấm bảo vệ
     */
    void checkThanhLapHoiDong(Long semesterId);
    void checkThanhLapHoiDong(Semester semester);
    boolean isThanhLapHoiDongOpen(Long semesterId);
    boolean isThanhLapHoiDongOpen(Semester semester);
    Optional<SemesterDeadline> getThanhLapHoiDongDeadline(Long semesterId);

    /**
     * Mốc 6: Phân công giảng viên phản biện (GVPB)
     */
    void checkPhanCongGvpb(Long semesterId);
    void checkPhanCongGvpb(Semester semester);
    boolean isPhanCongGvpbOpen(Long semesterId);
    boolean isPhanCongGvpbOpen(Semester semester);
    Optional<SemesterDeadline> getPhanCongGvpbDeadline(Long semesterId);

    /**
     * Mốc 7: Hạn nộp phiếu chấm phản biện
     */
    void checkGvpbNopNhanXet(Long semesterId);
    void checkGvpbNopNhanXet(Semester semester);
    boolean isGvpbNopNhanXetOpen(Long semesterId);
    boolean isGvpbNopNhanXetOpen(Semester semester);
    Optional<SemesterDeadline> getGvpbNopNhanXetDeadline(Long semesterId);

    /**
     * Mốc 8: Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN
     */
    void checkToChucHoiDongBaoVe(Long semesterId);
    void checkToChucHoiDongBaoVe(Semester semester);
    boolean isToChucHoiDongBaoVeOpen(Long semesterId);
    boolean isToChucHoiDongBaoVeOpen(Semester semester);
    Optional<SemesterDeadline> getToChucHoiDongBaoVeDeadline(Long semesterId);

    /**
     * Mốc 9: Hoàn thiện báo cáo cần nộp lại
     */
    void checkHoanThienHoSoSauBaoVe(Long semesterId);
    void checkHoanThienHoSoSauBaoVe(Semester semester);
    boolean isHoanThienHoSoSauBaoVeOpen(Long semesterId);
    boolean isHoanThienHoSoSauBaoVeOpen(Semester semester);
    Optional<SemesterDeadline> getHoanThienHoSoSauBaoVeDeadline(Long semesterId);

    // =========================================================================
    // PHƯƠNG THỨC GENERIC (DÙNG KHI CÓ MÃ CODE ĐỘNG)
    // =========================================================================

    /**
     * Kiểm tra thời hạn bất kỳ theo mã template code (ném ngoại lệ nếu chưa thiết lập hoặc hết hạn).
     */
    void checkDeadline(String templateCode, Long semesterId);

    /**
     * Chỉ kiểm tra hạn kết thúc của mốc: không kiểm tra giờ bắt đầu.
     * Mốc chưa thiết lập hoặc chưa đặt giờ kết thúc thì không chặn; có giờ kết thúc mà đã quá thì ném DEADLINE_EXPIRED.
     */
    void checkDeadlineEndOnly(String templateCode, Long semesterId);

    /**
     * Kiểm tra xem mốc thời hạn bất kỳ có đang mở tại thời điểm này không (trả về true/false).
     */
    boolean isDeadlineOpen(String templateCode, Long semesterId);

    /**
     * Lấy thực thể SemesterDeadline của một mốc thời hạn bất kỳ.
     */
    Optional<SemesterDeadline> getDeadline(String templateCode, Long semesterId);
}

