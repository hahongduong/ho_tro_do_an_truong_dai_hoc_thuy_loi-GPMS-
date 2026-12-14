package com.example.tlu_gpms_system.features.defense.service;

import com.example.tlu_gpms_system.features.defense.dto.request.AssignCouncilMembersRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.AssignStudentsRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.BatchCreateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateCouncilRequest;
import com.example.tlu_gpms_system.features.defense.dto.request.UpdateDefenseDateRequest;
import com.example.tlu_gpms_system.features.defense.dto.response.CouncilOverviewResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.DefenseCouncilResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.EligibleStudentTopicResponse;
import com.example.tlu_gpms_system.features.defense.dto.response.TeacherCandidateResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface DefenseCouncilService {

    CouncilOverviewResponse getCouncilOverview(String semesterId, String majorId);

    List<DefenseCouncilResponse> batchCreateCouncils(BatchCreateCouncilRequest request);

    DefenseCouncilResponse updateCouncil(UUID councilPublicId, UpdateCouncilRequest request);

    List<TeacherCandidateResponse> getCandidateTeachers(
            String semesterId,
            String majorId,
            String scope,
            boolean assignedOnly,
            String keyword
    );

    DefenseCouncilResponse assignCouncilMembers(UUID councilPublicId, AssignCouncilMembersRequest request);

    Page<EligibleStudentTopicResponse> getEligibleStudents(
            String semesterId,
            String majorId,
            boolean assigned,
            Pageable pageable
    );

    DefenseCouncilResponse assignStudentsToCouncil(
            UUID councilPublicId,
            AssignStudentsRequest request
    );

    void removeStudentAssignment(UUID councilPublicId, UUID assignmentPublicId);

    List<DefenseCouncilResponse> updateCommonDefenseDate(UpdateDefenseDateRequest request);

    void deleteCouncil(UUID councilPublicId);

    /** Chuyển nhiều sinh viên đã gán sang Hội đồng khác (tất cả hoặc không). */
    DefenseCouncilResponse transferAssignments(UUID targetCouncilPublicId,
            com.example.tlu_gpms_system.features.defense.dto.request.TransferAssignmentsRequest request);
}
