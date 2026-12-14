package com.example.tlu_gpms_system.features.teamplate.repository;

import com.example.tlu_gpms_system.features.teamplate.entity.FileType;
import com.example.tlu_gpms_system.features.teamplate.entity.File;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FileRepository extends JpaRepository<File, Long> {

    Optional<File> findByPublicId(UUID publicId);

    // Danh sách tài liệu, lọc tùy chọn theo tên (không phân biệt hoa thường) và loại tài liệu.
    // Nạp sẵn người tải lên để tránh N+1 khi map họ tên.
    @EntityGraph(attributePaths = "uploadedBy")
    @Query("""
            SELECT f FROM File f
            WHERE (:keyword IS NULL OR LOWER(f.fileName) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:fileType IS NULL OR f.fileType = :fileType)
            """)
    Page<File> search(@Param("keyword") String keyword,
                      @Param("fileType") FileType fileType,
                      Pageable pageable);

    // Giống search nhưng chỉ lấy các loại tài liệu được phép hiển thị (dùng cho danh sách của sinh viên)
    @EntityGraph(attributePaths = "uploadedBy")
    @Query("""
            SELECT f FROM File f
            WHERE (:keyword IS NULL OR LOWER(f.fileName) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:fileType IS NULL OR f.fileType = :fileType)
              AND f.fileType IN :allowedTypes
            """)
    Page<File> searchInTypes(@Param("keyword") String keyword,
                             @Param("fileType") FileType fileType,
                             @Param("allowedTypes") Collection<FileType> allowedTypes,
                             Pageable pageable);
}
