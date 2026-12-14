package com.example.tlu_gpms_system.features.deadline.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.deadline.constant.DeadlineCodeConstants;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.deadline.service.DeadlineCheckService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Implementation của DeadlineCheckService.
 * Cung cấp giải pháp tập trung, an toàn và đồng nhất để kiểm tra hạn đồ án tốt nghiệp.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Transactional(readOnly = true)
public class DeadlineCheckServiceImpl implements DeadlineCheckService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("HH'h'mm dd/MM/yyyy");

    SemesterDeadlineRepository semesterDeadlineRepository;
    DeadlineTemplateRepository deadlineTemplateRepository;

    // =========================================================================
    // 1. MỐC: ĐĂNG KÍ GVHD (GLOBAL)
    // =========================================================================
    @Override
    public void checkDangKyGvhd(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.DANG_KY_GVHD, semesterId);
    }

    @Override
    public void checkDangKyGvhd(Semester semester) {
        checkDangKyGvhd(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isDangKyGvhdOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.DANG_KY_GVHD, semesterId);
    }

    @Override
    public boolean isDangKyGvhdOpen(Semester semester) {
        return isDangKyGvhdOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getDangKyGvhdDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.DANG_KY_GVHD, semesterId);
    }

    // =========================================================================
    // 2. MỐC: HẠN TBM CHỐT & GỬI DANH SÁCH GVHD DỰ KIẾN (GLOBAL)
    // =========================================================================
    @Override
    public void checkTbmChotDsGvhd(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.TBM_CHOT_DS_GVHD_DU_KIEN, semesterId);
    }

    @Override
    public void checkTbmChotDsGvhd(Semester semester) {
        checkTbmChotDsGvhd(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isTbmChotDsGvhdOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.TBM_CHOT_DS_GVHD_DU_KIEN, semesterId);
    }

    @Override
    public boolean isTbmChotDsGvhdOpen(Semester semester) {
        return isTbmChotDsGvhdOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getTbmChotDsGvhdDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.TBM_CHOT_DS_GVHD_DU_KIEN, semesterId);
    }

    // =========================================================================
    // 3. MỐC: HẠN SINH VIÊN CHỈNH SỬA & NỘP LẠI ĐỀ CƯƠNG (GLOBAL)
    // =========================================================================
    @Override
    public void checkSvNopDeCuong(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG, semesterId);
    }

    @Override
    public void checkSvNopDeCuong(Semester semester) {
        checkSvNopDeCuong(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isSvNopDeCuongOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG, semesterId);
    }

    @Override
    public boolean isSvNopDeCuongOpen(Semester semester) {
        return isSvNopDeCuongOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getSvNopDeCuongDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.SV_CHINH_SUA_NOP_LAI_DE_CUONG, semesterId);
    }

    // =========================================================================
    // 4. MỐC: HẠN NỘP BÁO CÁO ĐATN & PHIẾU THEO DÕI (GLOBAL)
    // =========================================================================
    @Override
    public void checkNopBaoCaoVaPhieuTheoDoi(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI, semesterId);
    }

    @Override
    public void checkNopBaoCaoVaPhieuTheoDoi(Semester semester) {
        checkNopBaoCaoVaPhieuTheoDoi(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isNopBaoCaoVaPhieuTheoDoiOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI, semesterId);
    }

    @Override
    public boolean isNopBaoCaoVaPhieuTheoDoiOpen(Semester semester) {
        return isNopBaoCaoVaPhieuTheoDoiOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getNopBaoCaoVaPhieuTheoDoiDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.NOP_BAO_CAO_VA_PHIEU_THEO_DOI, semesterId);
    }

    // =========================================================================
    // 5. MỐC: THÀNH LẬP HỘI ĐỒNG (GLOBAL)
    // =========================================================================
    @Override
    public void checkThanhLapHoiDong(Long semesterId) {
        // Thành lập hội đồng: không kiểm tra giờ bắt đầu, chỉ chặn khi đã quá giờ kết thúc (nếu có)
        checkDeadlineEndOnly(DeadlineCodeConstants.THANH_LAP_HOI_DONG, semesterId);
    }

    @Override
    public void checkThanhLapHoiDong(Semester semester) {
        checkThanhLapHoiDong(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isThanhLapHoiDongOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.THANH_LAP_HOI_DONG, semesterId);
    }

    @Override
    public boolean isThanhLapHoiDongOpen(Semester semester) {
        return isThanhLapHoiDongOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getThanhLapHoiDongDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.THANH_LAP_HOI_DONG, semesterId);
    }

    // =========================================================================
    // 6. MỐC: PHÂN CÔNG GVPB (GLOBAL)
    // =========================================================================
    @Override
    public void checkPhanCongGvpb(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.PHAN_CONG_GVPB, semesterId);
    }

    @Override
    public void checkPhanCongGvpb(Semester semester) {
        checkPhanCongGvpb(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isPhanCongGvpbOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.PHAN_CONG_GVPB, semesterId);
    }

    @Override
    public boolean isPhanCongGvpbOpen(Semester semester) {
        return isPhanCongGvpbOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getPhanCongGvpbDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.PHAN_CONG_GVPB, semesterId);
    }

    // =========================================================================
    // 7. MỐC: HẠN GVPB NỘP BẢN MỀM NHẬN XÉT PHẢN BIỆN (GLOBAL)
    // =========================================================================
    @Override
    public void checkGvpbNopNhanXet(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET, semesterId);
    }

    @Override
    public void checkGvpbNopNhanXet(Semester semester) {
        checkGvpbNopNhanXet(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isGvpbNopNhanXetOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET, semesterId);
    }

    @Override
    public boolean isGvpbNopNhanXetOpen(Semester semester) {
        return isGvpbNopNhanXetOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getGvpbNopNhanXetDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.GVPB_NOP_BAN_MEM_NHAN_XET, semesterId);
    }

    // =========================================================================
    // 8. MỐC: THỜI GIAN TỔ CHỨC HỘI ĐỒNG CHẤM BẢO VỆ ĐATN (GLOBAL)
    // =========================================================================
    @Override
    public void checkToChucHoiDongBaoVe(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE, semesterId);
    }

    @Override
    public void checkToChucHoiDongBaoVe(Semester semester) {
        checkToChucHoiDongBaoVe(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isToChucHoiDongBaoVeOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE, semesterId);
    }

    @Override
    public boolean isToChucHoiDongBaoVeOpen(Semester semester) {
        return isToChucHoiDongBaoVeOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getToChucHoiDongBaoVeDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.TO_CHUC_HOI_DONG_BAO_VE, semesterId);
    }

    // =========================================================================
    // 9. MỐC: HẠN HOÀN THIỆN HỒ SƠ SAU BẢO VỆ (GLOBAL)
    // =========================================================================
    @Override
    public void checkHoanThienHoSoSauBaoVe(Long semesterId) {
        checkDeadline(DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE, semesterId);
    }

    @Override
    public void checkHoanThienHoSoSauBaoVe(Semester semester) {
        checkHoanThienHoSoSauBaoVe(semester != null ? semester.getId() : null);
    }

    @Override
    public boolean isHoanThienHoSoSauBaoVeOpen(Long semesterId) {
        return isDeadlineOpen(DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE, semesterId);
    }

    @Override
    public boolean isHoanThienHoSoSauBaoVeOpen(Semester semester) {
        return isHoanThienHoSoSauBaoVeOpen(semester != null ? semester.getId() : null);
    }

    @Override
    public Optional<SemesterDeadline> getHoanThienHoSoSauBaoVeDeadline(Long semesterId) {
        return getDeadline(DeadlineCodeConstants.HOAN_THIEN_HO_SO_SAU_BAO_VE, semesterId);
    }

    // =========================================================================
    // CƠ CHẾ KIỂM TRA TẬP TRUNG (GENERIC CORE CHECK)
    // =========================================================================

    @Override
    public void checkDeadline(String templateCode, Long semesterId) {
        if (semesterId == null) {
            throw new AppException(ErrorCode.SEMESTER_NOT_FOUND, "Không tìm thấy thông tin học kỳ để kiểm tra thời hạn");
        }

        // Lấy thông tin khuôn mẫu template để có tên hiển thị thân thiện
        DeadlineTemplate template = deadlineTemplateRepository.findByCode(templateCode)
                .orElse(null);
        String milestoneName = (template != null) ? template.getName() : templateCode;

        // Lấy thời hạn thực tế đã lưu trong học kỳ
        Optional<SemesterDeadline> deadlineOpt = getDeadline(templateCode, semesterId);

        // Trường hợp 1: Mốc chưa được Trưởng bộ môn thiết lập (chưa lưu vào DB hoặc chưa có giờ bắt đầu)
        if (deadlineOpt.isEmpty() || deadlineOpt.get().getStartDate() == null) {
            throw new AppException(
                    ErrorCode.DEADLINE_NOT_CONFIGURED,
                    String.format("Thời hạn '%s' chưa được thiết lập cho học kỳ này", milestoneName)
            );
        }

        SemesterDeadline deadline = deadlineOpt.get();
        LocalDateTime now = LocalDateTime.now();

        // Trường hợp 2: Chưa đến thời điểm bắt đầu mở mốc
        if (now.isBefore(deadline.getStartDate())) {
            throw new AppException(
                    ErrorCode.DEADLINE_NOT_OPEN,
                    String.format("Thời hạn '%s' chưa bắt đầu (Thời gian mở: %s)",
                            milestoneName,
                            deadline.getStartDate().format(DATE_FORMATTER))
            );
        }

        // Trường hợp 3: Đã quá hạn kết thúc mốc (mốc chưa đặt giờ kết thúc thì không quá hạn)
        if (deadline.isEndedAt(now)) {
            throw new AppException(
                    ErrorCode.DEADLINE_EXPIRED,
                    String.format("Thời hạn '%s' đã kết thúc vào %s",
                            milestoneName,
                            deadline.getEndDate().format(DATE_FORMATTER))
            );
        }

        // Đã bắt đầu và chưa quá hạn -> Hợp lệ, cho phép tiếp tục thao tác
    }

    @Override
    public void checkDeadlineEndOnly(String templateCode, Long semesterId) {
        if (semesterId == null) {
            throw new AppException(ErrorCode.SEMESTER_NOT_FOUND, "Không tìm thấy thông tin học kỳ để kiểm tra thời hạn");
        }

        // Mốc chưa thiết lập hoặc chưa đặt giờ kết thúc -> không giới hạn, cho phép thao tác
        SemesterDeadline deadline = getDeadline(templateCode, semesterId).orElse(null);
        if (deadline == null || !deadline.isEndedAt(LocalDateTime.now())) {
            return;
        }

        String milestoneName = deadlineTemplateRepository.findByCode(templateCode)
                .map(DeadlineTemplate::getName)
                .orElse(templateCode);
        throw new AppException(
                ErrorCode.DEADLINE_EXPIRED,
                String.format("Thời hạn '%s' đã kết thúc vào %s",
                        milestoneName,
                        deadline.getEndDate().format(DATE_FORMATTER))
        );
    }

    @Override
    public boolean isDeadlineOpen(String templateCode, Long semesterId) {
        if (semesterId == null) {
            return false;
        }

        Optional<SemesterDeadline> deadlineOpt = getDeadline(templateCode, semesterId);
        return deadlineOpt.map(d -> d.isOpenAt(LocalDateTime.now())).orElse(false);
    }

    @Override
    public Optional<SemesterDeadline> getDeadline(String templateCode, Long semesterId) {
        if (semesterId == null) {
            return Optional.empty();
        }

        // Mốc chung cả khoa: mỗi (học kỳ, mốc) chỉ có một bản ghi; lấy bản ghi đầu nếu dữ liệu cũ còn trùng
        return semesterDeadlineRepository.findBySemesterIdAndTemplateCode(semesterId, templateCode)
                .stream()
                .findFirst();
    }
}

