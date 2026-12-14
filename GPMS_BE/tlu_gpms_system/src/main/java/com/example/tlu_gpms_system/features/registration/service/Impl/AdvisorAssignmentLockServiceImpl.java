package com.example.tlu_gpms_system.features.registration.service.impl;

import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScope;
import com.example.tlu_gpms_system.features.faculty.service.scope.MajorScopeResolver;
import com.example.tlu_gpms_system.features.registration.repository.AdvisorAssignmentLockRepository;
import com.example.tlu_gpms_system.features.registration.service.AdvisorAssignmentLockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdvisorAssignmentLockServiceImpl implements AdvisorAssignmentLockService {

    private final AdvisorAssignmentLockRepository lockRepository;
    private final MajorScopeResolver majorScopeResolver;

    @Override
    @Transactional(readOnly = true)
    public boolean isLocked(Long semesterId, Long majorId) {
        if (semesterId == null || majorId == null) {
            return false;
        }
        return lockRepository.existsBySemesterIdAndMajorId(semesterId, majorId);
    }

    @Override
    @Transactional(readOnly = true)
    public void requireNotLocked(Long semesterId, Major major) {
        if (major != null && isLocked(semesterId, major.getId())) {
            throw new AppException(ErrorCode.ASSIGNMENT_ALREADY_LOCKED);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isLockedForCurrentScope(Long semesterId) {
        MajorScope scope = majorScopeResolver.current();
        if (semesterId == null || scope.all() || scope.majorIds().isEmpty()) {
            return false;
        }
        return lockRepository.existsBySemesterIdAndMajorIdIn(semesterId, scope.majorIds());
    }
}
