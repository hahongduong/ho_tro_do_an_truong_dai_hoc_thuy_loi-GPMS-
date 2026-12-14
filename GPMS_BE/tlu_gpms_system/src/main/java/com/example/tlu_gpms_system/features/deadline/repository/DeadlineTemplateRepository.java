package com.example.tlu_gpms_system.features.deadline.repository;

import com.example.tlu_gpms_system.features.deadline.entity.DeadlineTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository quản lý danh mục mốc thời hạn mẫu (DeadlineTemplate).
 */
@Repository
public interface DeadlineTemplateRepository extends JpaRepository<DeadlineTemplate, Long> {

    // Tìm template theo publicId UUID
    Optional<DeadlineTemplate> findByPublicId(UUID publicId);

    // Tìm template theo mã code duy nhất (VD: DANG_KY_GVHD, NOP_BAO_CAO_VA_PHIEU_THEO_DOI,...)
    Optional<DeadlineTemplate> findByCode(String code);

    // Lấy toàn bộ template sắp xếp theo thứ tự giai đoạn và thứ tự hiển thị
    List<DeadlineTemplate> findAllByOrderByStageAscOrderIndexAsc();
}

