package com.example.tlu_gpms_system.features.deadline.service.impl;

import java.time.format.DateTimeFormatter;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineBatchUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.DeadlineItemUpdateRequest;
import com.example.tlu_gpms_system.features.deadline.dto.request.InitSemesterDeadlinesRequest;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineResponse;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStage;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineStatus;
import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import com.example.tlu_gpms_system.features.deadline.entity.SemesterDeadline;
import com.example.tlu_gpms_system.features.deadline.mapper.DeadlineMapping;
import com.example.tlu_gpms_system.features.deadline.repository.DeadlineTemplateRepository;
import com.example.tlu_gpms_system.features.deadline.repository.SemesterDeadlineRepository;
import com.example.tlu_gpms_system.features.deadline.service.SemesterDeadlineService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Service Implementation xử lý toàn bộ logic nghiệp vụ của kế hoạch và mốc thời hạn (Deadline) đồ án.
 * Tuân thủ quy chuẩn dự án:
 * - Transactional đặt ở cấp method (readOnly = true cho hàm đọc, rollbackFor = Exception.class cho hàm ghi)
 * - Giao tiếp với các feature khác qua Service Interface (SemesterService), không inject Repository chéo
 * - Phân quyền rõ ràng qua @PreAuthorize
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SemesterDeadlineServiceImpl implements SemesterDeadlineService {

    private static final DateTimeFormatter SEQUENCE_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    SemesterDeadlineRepository semesterDeadlineRepository;
    DeadlineTemplateRepository deadlineTemplateRepository;
    SemesterService semesterService;
    DeadlineMapping deadlineMapping;

    /**
     * Lấy danh sách toàn bộ các mốc thời hạn theo học kỳ, gom nhóm theo 3 giai đoạn
     * (Giao nhận, Thực hiện, Đánh giá). Mọi mốc áp dụng chung cả khoa.
     */
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR', 'SUPERVISOR', 'STUDENT') or hasAuthority('VIEW_SCHEDULE')")
    public DeadlineGroupedResponse getDeadlines(String semesterIdStr) {
        // 1. Xác thực và lấy thực thể học kỳ qua SemesterService (hỗ trợ cả UUID lẫn Long ID)
        Semester semester = semesterService.resolveSemesterEntity(semesterIdStr);

        // Đảm bảo danh mục template mẫu luôn sẵn sàng
        ensureTemplatesExist();

        // 2. Lấy toàn bộ danh mục template chuẩn của trường
        List<DeadlineTemplate> templates = deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc();

        // 3. Lấy các mốc thực tế ĐÃ ĐƯỢC THIẾT LẬP NGÀY và lưu trong DB của học kỳ này,
        // gom theo templateId (nếu dữ liệu cũ còn trùng thì giữ bản ghi đầu tiên)
        Map<Long, SemesterDeadline> savedMap = new HashMap<>();
        for (SemesterDeadline sd : semesterDeadlineRepository.findAllBySemesterId(semester.getId())) {
            savedMap.putIfAbsent(sd.getTemplate().getId(), sd);
        }

        // 4. Kết hợp: Luôn hiển thị đầy đủ các mốc theo template thông qua DeadlineMapping.
        // - Nếu mốc đã được lưu trong DB: lấy ngày và publicId từ DB.
        // - Nếu mốc chưa được set ngày: hiển thị từ template với ngày = null (chưa lưu vào DB).
        List<DeadlineResponse> dtoList = templates.stream()
                .map(t -> deadlineMapping.toResponse(t, savedMap.get(t.getId())))
                .toList();

        // 5. Gom nhóm thành 3 danh sách riêng biệt phục vụ trực tiếp cho 3 Tabs giao diện thông qua mapper
        return deadlineMapping.toGroupedResponse(dtoList);
    }

    /**
     * Cập nhật hoặc lưu mới thời gian cho các mốc sự kiện của học kỳ.
     * Khi mốc được thiết lập ngày thì mới được ghi vào bảng semester_deadlines.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAnyRole('ADMIN', 'HEAD_OF_MAJOR') or hasAuthority('UPDATE_SCHEDULE')")
    public void batchUpdateDeadlines(DeadlineBatchUpdateRequest request) {
        // 1. Kiểm tra học kỳ tồn tại
        Semester semester = semesterService.resolveSemesterEntity(request.getSemesterId().toString());

        // 2. Kiểm tra tính hợp lệ của khoảng thời gian:
        // - startDate <= endDate
        // - cả startDate và endDate phải nằm trong [ngày bắt đầu, ngày kết thúc] của học kỳ
        for (DeadlineItemUpdateRequest item : request.getDeadlines()) {
            if (item.getStartDate() != null && item.getEndDate() != null) {
                if (item.getStartDate().isAfter(item.getEndDate())) {
                    throw new AppException(ErrorCode.DEADLINE_INVALID_DATE_RANGE);
                }
            }
            if (isOutsideSemester(item.getStartDate(), semester) || isOutsideSemester(item.getEndDate(), semester)) {
                throw new AppException(ErrorCode.DEADLINE_OUT_OF_SEMESTER_RANGE);
            }
        }

        LocalDateTime now = LocalDateTime.now();
        List<SemesterDeadline> toSave = new ArrayList<>();
        // Các mốc đã lưu của học kỳ trước khi áp request, dùng kiểm tra thứ tự giữa các mốc liền nhau
        List<SemesterDeadline> existing = semesterDeadlineRepository.findAllBySemesterId(semester.getId());
        // Giữ giờ cũ trước khi vòng lặp bên dưới ghi giờ mới vào entity
        Map<Long, LocalDateTime> oldStarts = new HashMap<>();
        Map<Long, LocalDateTime> oldEnds = new HashMap<>();
        for (SemesterDeadline d : existing) {
            oldStarts.putIfAbsent(d.getTemplate().getId(), d.getStartDate());
            oldEnds.putIfAbsent(d.getTemplate().getId(), d.getEndDate());
        }

        for (DeadlineItemUpdateRequest item : request.getDeadlines()) {
            SemesterDeadline deadline = null;

            // 1. Tìm bản ghi hiện có theo deadlineId (nếu đã từng lưu)
            if (item.getDeadlineId() != null) {
                deadline = semesterDeadlineRepository.findByPublicId(item.getDeadlineId()).orElse(null);
            }

            // 2. Nếu chưa từng lưu, tìm theo Template để tạo mới
            if (deadline == null) {
                UUID searchTemplatePublicId = item.getTemplateId() != null ? item.getTemplateId() : item.getDeadlineId();
                if (searchTemplatePublicId == null) {
                    throw new AppException(ErrorCode.DEADLINE_NOT_FOUND);
                }

                DeadlineTemplate template = deadlineTemplateRepository.findByPublicId(searchTemplatePublicId)
                        .orElseThrow(() -> new AppException(ErrorCode.DEADLINE_TEMPLATE_NOT_FOUND));

                // Kiểm tra xem học kỳ đã có bản ghi cho mốc này chưa (tránh trùng lặp)
                deadline = semesterDeadlineRepository
                        .findFirstBySemesterIdAndTemplateIdOrderByIdAsc(semester.getId(), template.getId())
                        .orElse(null);

                if (deadline == null) {
                    deadline = SemesterDeadline.builder()
                            .semester(semester)
                            .template(template)
                            .build();
                }
            }

            // Kiểm tra bảo mật logic: mốc này có đúng thuộc học kỳ đang chỉnh sửa không
            if (deadline.getSemester() != null && !deadline.getSemester().getId().equals(semester.getId())) {
                throw new AppException(ErrorCode.DEADLINE_SEMESTER_MISMATCH);
            }

            // Chỉ được để trống giờ kết thúc khi mốc chưa từng có: xóa giờ đã lưu sẽ mở lại các phần đã khóa.
            // Mốc đầu chuỗi luôn phải nhập đủ.
            if (item.getEndDate() == null
                    && (deadline.getEndDate() != null || isFirstMilestone(deadline.getTemplate()))) {
                throw new AppException(ErrorCode.END_DATE_REQUIRED);
            }

            deadline.setStartDate(item.getStartDate());
            deadline.setEndDate(item.getEndDate());

            if (item.getStatus() != null) {
                deadline.setStatus(item.getStatus());
            } else {
                if (item.getStartDate() == null || now.isBefore(item.getStartDate())) {
                    deadline.setStatus(DeadlineStatus.NOT_STARTED);
                } else if (deadline.isEndedAt(now)) {
                    deadline.setStatus(DeadlineStatus.COMPLETED);
                } else {
                    deadline.setStatus(DeadlineStatus.IN_PROGRESS);
                }
            }

            toSave.add(deadline);
        }

        requireSequentialMilestones(existing, toSave, oldStarts, oldEnds);

        // Lưu vào cơ sở dữ liệu (chỉ lưu những mốc được set ngày)
        semesterDeadlineRepository.saveAll(toSave);
    }

    private boolean isFirstMilestone(DeadlineTemplate template) {
        return template.getStage() == DeadlineStage.GIAO_NHAN && Integer.valueOf(1).equals(template.getOrderIndex());
    }

    /**
     * Các mốc là 1 chuỗi liên tục (Giao nhận -> Thực hiện -> Đánh giá, trong giai đoạn theo orderIndex):
     * mốc sau không được bắt đầu sớm hơn giờ kết thúc gần nhất còn giá trị ở phía trước (được bằng).
     * Mốc ở giữa chưa đặt giờ kết thúc không làm đứt chuỗi.
     * Xét trên dữ liệu sau khi áp cả batch, và chỉ xét cặp mà lần lưu này đổi giờ kết thúc của mốc trước
     * hoặc giờ bắt đầu của mốc sau, để dữ liệu cũ sai ở chỗ khác không chặn việc lưu.
     */
    private void requireSequentialMilestones(List<SemesterDeadline> existing, List<SemesterDeadline> changed,
                                             Map<Long, LocalDateTime> oldStarts, Map<Long, LocalDateTime> oldEnds) {
        Map<Long, SemesterDeadline> merged = new HashMap<>();
        existing.forEach(d -> merged.putIfAbsent(d.getTemplate().getId(), d));
        changed.forEach(d -> merged.put(d.getTemplate().getId(), d));

        // Sắp theo thứ tự khai báo của giai đoạn (không theo tên lưu trong DB)
        List<DeadlineTemplate> chain = deadlineTemplateRepository.findAllByOrderByStageAscOrderIndexAsc().stream()
                .sorted(Comparator.comparing(DeadlineTemplate::getStage)
                        .thenComparing(DeadlineTemplate::getOrderIndex))
                .toList();

        // Mốc gần nhất phía trước đang có giờ kết thúc
        DeadlineTemplate previousTemplate = null;
        SemesterDeadline previous = null;
        for (DeadlineTemplate nextTemplate : chain) {
            SemesterDeadline next = merged.get(nextTemplate.getId());
            DeadlineTemplate anchorTemplate = previousTemplate;
            SemesterDeadline anchor = previous;
            if (next != null && next.getEndDate() != null) {
                previousTemplate = nextTemplate;
                previous = next;
            }
            if (anchor == null || next == null || next.getStartDate() == null) {
                continue;
            }
            if (Objects.equals(oldEnds.get(anchorTemplate.getId()), anchor.getEndDate())
                    && Objects.equals(oldStarts.get(nextTemplate.getId()), next.getStartDate())) {
                continue;
            }
            // So theo phút như trên giao diện (ô nhập giờ không có giây)
            if (next.getStartDate().truncatedTo(ChronoUnit.MINUTES)
                    .isBefore(anchor.getEndDate().truncatedTo(ChronoUnit.MINUTES))) {
                throw new AppException(ErrorCode.DEADLINE_SEQUENCE_INVALID, String.format(
                        "Thời gian bắt đầu của mốc \"%s\" (%s) không được sớm hơn thời gian kết thúc của mốc \"%s\" (%s)",
                        nextTemplate.getName(), next.getStartDate().format(SEQUENCE_TIME_FORMATTER),
                        anchorTemplate.getName(), anchor.getEndDate().format(SEQUENCE_TIME_FORMATTER)));
            }
        }
    }

    /**
     * Khởi tạo bộ mốc thời hạn mặc định cho học kỳ mới (nếu cần gọi thủ công qua admin).
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @PreAuthorize("hasAnyRole('HEAD_OF_MAJOR', 'ADMIN') or hasAuthority('CREATE_SCHEDULE')")
    public void initSemesterDeadlines(InitSemesterDeadlinesRequest request) {
        ensureTemplatesExist();
    }

    /**
     * Kiểm tra thời điểm có nằm ngoài khoảng ngày của học kỳ không (so theo ngày, tính cả 2 đầu mút).
     * Thời điểm null thì bỏ qua.
     */
    private boolean isOutsideSemester(LocalDateTime time, Semester semester) {
        if (time == null) {
            return false;
        }
        LocalDate date = time.toLocalDate();
        return (semester.getStartDate() != null && date.isBefore(semester.getStartDate()))
                || (semester.getEndDate() != null && date.isAfter(semester.getEndDate()));
    }

    /**
     * Đảm bảo danh mục 9 khuôn mẫu sự kiện chuẩn luôn tồn tại trong DB.
     * Tự động khởi tạo nếu bảng deadline_templates đang trống.
     */
    private void ensureTemplatesExist() {
        if (deadlineTemplateRepository.count() > 0) {
            return;
        }

        List<DeadlineTemplate> defaultTemplates = List.of(
                DeadlineTemplate.builder().name("Đăng kí giáo viên hướng dẫn").code("DANG_KY_GVHD").stage(DeadlineStage.GIAO_NHAN).orderIndex(1).description("Sinh viên đăng ký nguyện vọng giảng viên hướng dẫn").build(),
                DeadlineTemplate.builder().name("Hạn TBM chốt & gửi danh sách GVHD dự kiến").code("TBM_CHOT_DS_GVHD_DU_KIEN").stage(DeadlineStage.GIAO_NHAN).orderIndex(2).description("Trưởng bộ môn rà soát, chốt và gửi danh sách phân công GVHD dự kiến").build(),
                DeadlineTemplate.builder().name("Hạn sinh viên chỉnh sửa & nộp lại đề cương").code("SV_CHINH_SUA_NOP_LAI_DE_CUONG").stage(DeadlineStage.GIAO_NHAN).orderIndex(3).description("Sinh viên hoàn thiện và nộp lại đề cương chi tiết sau khi góp ý").build(),
                DeadlineTemplate.builder().name("Hạn nộp báo cáo ĐATN & Phiếu theo dõi").code("NOP_BAO_CAO_VA_PHIEU_THEO_DOI").stage(DeadlineStage.THUC_HIEN).orderIndex(1).description("Nộp báo cáo đồ án tốt nghiệp định kỳ và phiếu theo dõi tiến độ").build(),
                DeadlineTemplate.builder().name("Thành lập hội đồng").code("THANH_LAP_HOI_DONG").stage(DeadlineStage.DANH_GIA).orderIndex(1).description("Trưởng bộ môn ra quyết định và thành lập các hội đồng chấm bảo vệ").build(),
                DeadlineTemplate.builder().name("Phân công gvpb").code("PHAN_CONG_GVPB").stage(DeadlineStage.DANH_GIA).orderIndex(2).description("Phân công giảng viên phản biện cho từng đồ án tốt nghiệp").build(),
                DeadlineTemplate.builder().name("Hạn nộp phiếu chấm phản biện").code("GVPB_NOP_BAN_MEM_NHAN_XET").stage(DeadlineStage.DANH_GIA).orderIndex(3).description("Giảng viên phản biện nộp phiếu nhận xét và chấm điểm phản biện").build(),
                DeadlineTemplate.builder().name("Thời gian tổ chức Hội đồng chấm bảo vệ ĐATN").code("TO_CHUC_HOI_DONG_BAO_VE").stage(DeadlineStage.DANH_GIA).orderIndex(4).description("Tổ chức các buổi lễ bảo vệ đồ án tốt nghiệp trước Hội đồng").build(),
                DeadlineTemplate.builder().name("Hoàn thiện báo cáo cần nộp lại").code("HOAN_THIEN_HO_SO_SAU_BAO_VE").stage(DeadlineStage.DANH_GIA).orderIndex(5).description("Sinh viên chỉnh sửa báo cáo theo góp ý của Hội đồng và nộp lại").build()
        );

        deadlineTemplateRepository.saveAll(defaultTemplates);
    }
}

