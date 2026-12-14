package com.example.tlu_gpms_system.features.outline.controller;

import com.example.tlu_gpms_system.common.dto.APIResponse;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleReviewRequest;
import com.example.tlu_gpms_system.features.outline.dto.request.TopicTitleSubmitRequest;
import com.example.tlu_gpms_system.features.outline.dto.response.StudentTopicOverviewResponse;
import com.example.tlu_gpms_system.features.outline.dto.response.TopicTitleHistoryResponse;
import com.example.tlu_gpms_system.features.outline.enums.TopicTitleChangeStatus;
import com.example.tlu_gpms_system.features.outline.service.TopicTitleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class TopicTitleController {

        private final TopicTitleService topicTitleService;

        /**
         * Sinh viên nộp tên đề tài chính thức lần đầu (khi ở STAGE_1_ADVISOR_ASSIGNED,
         * có kiểm tra Deadline)
         */
        @PostMapping("/topic/confirm-title")
        public APIResponse<Void> confirmInitialTitle(@Valid @RequestBody TopicTitleSubmitRequest request) {
                topicTitleService.confirmInitialTitle(request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message("Gửi tên đề tài chính thức thành công")
                                .build();
        }

        /**
         * Sinh viên nộp yêu cầu đổi tên đề tài (khi >= STAGE_2_TOPIC_CONFIRMED, áp dụng
         * chung hạn nộp đề cương SV_CHINH_SUA_NOP_LAI_DE_CUONG)
         */
        @PostMapping("/topic/change-title")
        public APIResponse<Void> requestChangeTitle(@Valid @RequestBody TopicTitleSubmitRequest request) {
                topicTitleService.requestChangeTitle(request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message("Gửi yêu cầu đổi tên đề tài thành công")
                                .build();
        }

        /**
         * Sinh viên xem thông tin đề tài hiện tại và toàn bộ lịch sử nộp/đổi tên của
         * mình trong kỳ
         */
        @GetMapping("/topic/my-title-history")
        public APIResponse<StudentTopicOverviewResponse> getMyTopicAndHistory(
                        @RequestParam(name = "semesterId", required = false) UUID semesterId) {
                StudentTopicOverviewResponse response = topicTitleService.getMyTopicAndHistory(semesterId);
                return APIResponse.<StudentTopicOverviewResponse>builder()
                                .code(1000)
                                .data(response)
                                .build();
        }

        /**
         * Giảng viên xem danh sách các yêu cầu tên đề tài của các sinh viên mình hướng
         * dẫn (chính hoặc phụ)
         */
        @GetMapping("/topic/title-request")
        public APIResponse<List<TopicTitleHistoryResponse>> getRequestsForSupervisor(
                        @RequestParam(name = "semesterId", required = false) UUID semesterId,
                        @RequestParam(name = "status", required = false) TopicTitleChangeStatus status) {
                List<TopicTitleHistoryResponse> responses = topicTitleService.getRequestsForSupervisor(semesterId,
                                status);
                return APIResponse.<List<TopicTitleHistoryResponse>>builder()
                                .code(1000)
                                .data(responses)
                                .build();
        }

        /**
         * Giảng viên xem toàn bộ lịch sử thay đổi tên của 1 đề tài cụ thể
         */
        @GetMapping("/topic/{topicPublicId}/title-history")
        public APIResponse<List<TopicTitleHistoryResponse>> getTopicHistoryForSupervisor(
                        @PathVariable UUID topicPublicId) {
                List<TopicTitleHistoryResponse> responses = topicTitleService
                                .getTopicHistoryForSupervisor(topicPublicId);
                return APIResponse.<List<TopicTitleHistoryResponse>>builder()
                                .code(1000)
                                .data(responses)
                                .build();
        }

        /**
         * Giảng viên hướng dẫn chính duyệt hoặc từ chối yêu cầu tên đề tài (GVHD phụ
         * chỉ có quyền xem)
         */
        @PutMapping("/topic/title-request/{publicId}/review")
        public APIResponse<Void> reviewTopicTitle(
                        @PathVariable UUID publicId,
                        @Valid @RequestBody TopicTitleReviewRequest request) {
                topicTitleService.reviewTopicTitle(publicId, request);
                return APIResponse.<Void>builder()
                                .code(1000)
                                .message("Xử lý yêu cầu tên đề tài thành công")
                                .build();
        }
}
