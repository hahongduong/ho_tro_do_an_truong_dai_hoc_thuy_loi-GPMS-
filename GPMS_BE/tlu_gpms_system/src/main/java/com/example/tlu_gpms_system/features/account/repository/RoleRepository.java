package com.example.tlu_gpms_system.features.account.repository;
import com.example.tlu_gpms_system.features.account.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface RoleRepository extends JpaRepository<Role, String> {

    // Role có được gán permission này trong bảng role_permission không
    @Query("SELECT COUNT(p) > 0 FROM Role r JOIN r.permissions p " +
           "WHERE r.name = :roleName AND p.name = :permissionName")
    boolean existsPermission(@Param("roleName") String roleName, @Param("permissionName") String permissionName);
}
