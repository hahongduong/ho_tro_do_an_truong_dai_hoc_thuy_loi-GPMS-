package com.example.tlu_gpms_system.features.timeline.service.impl;

import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineGroupedResponse;
import com.example.tlu_gpms_system.features.deadline.dto.response.DeadlineResponse;
import com.example.tlu_gpms_system.features.deadline.service.SemesterDeadlineService;
import com.example.tlu_gpms_system.features.semester.entity.Semester;
import com.example.tlu_gpms_system.features.semester.service.SemesterService;
import com.example.tlu_gpms_system.features.timeline.constant.StudentTimelineStage;
import com.example.tlu_gpms_system.features.timeline.dto.response.StudentTimelineResponse;
import com.example.tlu_gpms_system.features.timeline.dto.response.StudentTimelineStageResponse;
import com.example.tlu_gpms_system.features.timeline.service.StudentTimelineService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class StudentTimelineServiceImpl implements StudentTimelineService {

    SemesterService semesterService;
    SemesterDeadlineService semesterDeadlineService;

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('STUDENT')")
    public StudentTimelineResponse getCurrentTimeline() {
        Optional<Semester> currentSemester = semesterService.findCurrentSemesterEntity();

        // Chưa có học kỳ hiện tại: vẫn trả đủ 5 giai đoạn (chưa thiết lập), đứng ở giai đoạn đầu
        Map<String, DeadlineResponse> deadlineByCode = currentSemester
                .map(semester -> toDeadlineByCode(
                        semesterDeadlineService.getDeadlines(semester.getPublicId().toString())))
                .orElse(Map.of());

        List<StudentTimelineStageResponse> stages = Arrays.stream(StudentTimelineStage.values())
                .map(stage -> toStageResponse(stage, deadlineByCode))
                .toList();

        return StudentTimelineResponse.builder()
                .semesterId(currentSemester.map(Semester::getPublicId).orElse(null))
                .semesterName(currentSemester.map(Semester::getName).orElse(null))
                .currentStageIndex(findCurrentStageIndex(stages, LocalDateTime.now()))
                .stages(stages)
                .build();
    }

    private Map<String, DeadlineResponse> toDeadlineByCode(DeadlineGroupedResponse grouped) {
        return Stream.of(grouped.getGiaoNhanDeadlines(), grouped.getThucHienDeadlines(), grouped.getDanhGiaDeadlines())
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .filter(deadline -> deadline.getCode() != null)
                .collect(Collectors.toMap(DeadlineResponse::getCode, Function.identity(), (first, second) -> first));
    }

    private StudentTimelineStageResponse toStageResponse(StudentTimelineStage stage,
                                                         Map<String, DeadlineResponse> deadlineByCode) {
        List<DeadlineResponse> deadlines = stage.getDeadlineCodes().stream()
                .map(deadlineByCode::get)
                .filter(Objects::nonNull)
                .toList();

        LocalDateTime startDate = deadlines.stream()
                .map(DeadlineResponse::getStartDate)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null);
        LocalDateTime endDate = deadlines.stream()
                .map(DeadlineResponse::getEndDate)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);

        return StudentTimelineStageResponse.builder()
                .code(stage)
                .title(stage.getTitle())
                .startDate(startDate)
                .endDate(endDate)
                .build();
    }

    /**
     * Giai đoạn cuối cùng đã đến ngày bắt đầu. Giai đoạn chưa thiết lập ngày hoặc chưa tới ngày
     * thì sinh viên vẫn ở giai đoạn trước (kể cả khoảng trống giữa hai giai đoạn).
     */
    private int findCurrentStageIndex(List<StudentTimelineStageResponse> stages, LocalDateTime now) {
        int currentIndex = 0;
        for (int i = 0; i < stages.size(); i++) {
            LocalDateTime startDate = stages.get(i).getStartDate();
            if (startDate != null && !now.isBefore(startDate)) {
                currentIndex = i;
            }
        }
        return currentIndex;
    }
}
