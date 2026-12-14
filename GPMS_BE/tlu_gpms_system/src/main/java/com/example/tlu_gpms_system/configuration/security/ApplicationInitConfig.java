package com.example.tlu_gpms_system.configuration.security;

import com.example.tlu_gpms_system.features.account.entity.AcademicTitle;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Role;
import com.example.tlu_gpms_system.features.account.repository.AcademicTitleRepository;
import com.example.tlu_gpms_system.features.account.repository.AccountRepository;
import com.example.tlu_gpms_system.features.account.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ApplicationInitConfig implements ApplicationRunner {
    private final AccountRepository accountRepository;
    private final RoleRepository roleRepository;
    private final AcademicTitleRepository academicTitleRepository;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        initRoles();
        initAdminAccount();
        initAcademicTitles();
    }

    private void initRoles() {
        for (com.example.tlu_gpms_system.common.enums.Role roleEnum : com.example.tlu_gpms_system.common.enums.Role.values()) {
            if (!roleRepository.existsById(roleEnum.name())) {
                Role role = new Role();
                role.setName(roleEnum.name());
                role.setDescription(getRoleDescription(roleEnum));
                roleRepository.save(role);
            }
        }
    }

    private String getRoleDescription(com.example.tlu_gpms_system.common.enums.Role roleEnum) {
        return switch (roleEnum) {
            case ADMIN -> "Quản trị viên";
            case HEAD_OF_MAJOR -> "Trưởng ngành";
            case SECRETARY -> "Thư ký";
            case CHAIRPERSON -> "Chủ tịch";
            case COUNCIL_MEMBER -> "Ủy viên";
            case SUPERVISOR -> "Giảng viên hướng dẫn";
            case EXAMINER -> "Giảng viên phản biện";
            case COMMENTING_LECTURER -> "Giảng viên nhận xét";
            case STUDENT -> "Sinh viên";
            case LECTURER -> "Giáo viên";
        };
    }

    private void initAdminAccount() {
        String adminEmail = "letrungduc10022004@gmail.com";
        if (!accountRepository.existsByEmail(adminEmail)) {
            List<Role> role = roleRepository.findAllById(List.of(com.example.tlu_gpms_system.common.enums.Role.ADMIN.name()));
            String phone = "031234568";
            if (!accountRepository.findAllByPhoneIn(List.of(phone)).isEmpty()) {
                phone = null;
            }
            Account user = Account.builder()
                    .email(adminEmail)
                    .status(true)
                    .firstName("Ad")
                    .lastName("min")
                    .phone(phone)
                    .roles(new HashSet<>(role))
                    .build();
            accountRepository.save(user);
        }
    }

    private void initAcademicTitles() {
        if (academicTitleRepository.count() == 0) {
            academicTitleRepository.saveAll(List.of(
                    AcademicTitle.builder().code("MASTER").name("Thạc sĩ").abbreviation("ThS.").sortOrder(1).build(),
                    AcademicTitle.builder().code("DOCTOR").name("Tiến sĩ").abbreviation("TS.").sortOrder(2).build(),
                    AcademicTitle.builder().code("ASSOCIATE_PROFESSOR").name("Phó Giáo sư").abbreviation("PGS.TS.").sortOrder(3).build(),
                    AcademicTitle.builder().code("PROFESSOR").name("Giáo sư").abbreviation("GS.TS.").sortOrder(4).build()
            ));
        }
    }
}
