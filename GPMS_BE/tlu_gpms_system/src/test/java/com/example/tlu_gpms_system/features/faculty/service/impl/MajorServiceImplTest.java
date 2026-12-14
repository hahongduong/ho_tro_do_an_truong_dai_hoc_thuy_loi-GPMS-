package com.example.tlu_gpms_system.features.faculty.service.impl;

import com.example.tlu_gpms_system.common.enums.ActiveStatus;
import com.example.tlu_gpms_system.common.enums.Role;
import com.example.tlu_gpms_system.configuration.exception.AppException;
import com.example.tlu_gpms_system.configuration.exception.ErrorCode;
import com.example.tlu_gpms_system.features.account.entity.Account;
import com.example.tlu_gpms_system.features.account.entity.Teacher;
import com.example.tlu_gpms_system.features.account.service.AccountQueryService;
import com.example.tlu_gpms_system.features.account.service.AccountRoleService;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorHeadRequest;
import com.example.tlu_gpms_system.features.faculty.dto.request.MajorUpdateRequest;
import com.example.tlu_gpms_system.features.faculty.dto.response.MajorResponse;
import com.example.tlu_gpms_system.features.faculty.entity.Faculty;
import com.example.tlu_gpms_system.features.faculty.entity.Major;
import com.example.tlu_gpms_system.features.faculty.mapper.MajorMapping;
import com.example.tlu_gpms_system.features.faculty.repository.MajorRepository;
import com.example.tlu_gpms_system.testreport.UnitTestCase;
import com.example.tlu_gpms_system.testreport.UnitTestCase.Type;
import com.example.tlu_gpms_system.testreport.UtcReportExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, UtcReportExtension.class})
class MajorServiceImplTest {

    private static final String TLU = "Trường Đại học Thủy lợi";
    private static final UUID UNKNOWN_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    @Mock
    private MajorRepository majorRepository;
    @Mock
    private AccountQueryService accountQueryService;
    @Mock
    private AccountRoleService accountRoleService;
    @Mock
    private MajorMapping majorMapping;

    @InjectMocks
    private MajorServiceImpl majorService;

    private Faculty faculty;
    private Major majorKtpm;
    private Major majorCntt;
    private Account accAn;
    private Account accBinh;
    private Teacher teacherAn;
    private Teacher teacherBinh;

    @BeforeEach
    void setUp() {
        faculty = Faculty.builder().id(5L).code("CNTT").name("Khoa Công nghệ thông tin").build();
        majorKtpm = Major.builder()
                .id(1L)
                .publicId(UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .code("KTPM")
                .name("Kỹ thuật phần mềm")
                .status(ActiveStatus.ACTIVE)
                .faculty(faculty)
                .build();
        majorCntt = Major.builder()
                .id(2L)
                .publicId(UUID.fromString("22222222-2222-2222-2222-222222222222"))
                .code("CNTT")
                .name("Công nghệ thông tin")
                .status(ActiveStatus.ACTIVE)
                .faculty(faculty)
                .build();

        accAn = Account.builder().id(100L).email("an.nv@tlu.edu.vn").firstName("Nguyễn Văn").lastName("An").status(true).build();
        accBinh = Account.builder().id(101L).email("binh.tt@tlu.edu.vn").firstName("Trần Thị").lastName("Bình").status(true).build();
        teacherAn = Teacher.builder()
                .id(200L).publicId(UUID.fromString("00000000-0000-0000-0000-000000000200"))
                .teacherCode("GV001").organization(TLU).major(majorKtpm).account(accAn).build();
        teacherBinh = Teacher.builder()
                .id(201L).publicId(UUID.fromString("00000000-0000-0000-0000-000000000201"))
                .teacherCode("GV002").organization(TLU).major(null).account(accBinh).build();
    }

    // ===== getAllMajors =====

    // getAllMajors()
    @Test
    @UnitTestCase(id = "UTC001", method = "getAllMajors", type = Type.NORMAL,
            precondition = "The system has 2 majors: Kỹ thuật phần mềm (code KTPM) and Công nghệ thông tin (code CNTT)",
            input = "N/A",
            returns = "The returned list contains 2 majors: \"Kỹ thuật phần mềm\" and \"Công nghệ thông tin\"")
    void UTC001_getAllMajors_hasMajors_returnList() {
        given(majorRepository.findAllMajors()).willReturn(List.of(
                new MajorResponse(majorKtpm.getPublicId(), "KTPM", "Kỹ thuật phần mềm"),
                new MajorResponse(majorCntt.getPublicId(), "CNTT", "Công nghệ thông tin")));

        List<MajorResponse> result = majorService.getAllMajors();

        assertThat(result).extracting(MajorResponse::getName)
                .containsExactly("Kỹ thuật phần mềm", "Công nghệ thông tin");
    }

    // getAllMajors()
    @Test
    @UnitTestCase(id = "UTC002", method = "getAllMajors", type = Type.BOUNDARY,
            precondition = "The system has no major",
            input = "N/A",
            returns = "The returned list is empty")
    void UTC002_getAllMajors_noMajor_returnEmptyList() {
        given(majorRepository.findAllMajors()).willReturn(List.of());

        assertThat(majorService.getAllMajors()).isEmpty();
    }

    // ===== getAllMajorEntities =====

    // getAllMajorEntities()
    @Test
    @UnitTestCase(id = "UTC003", method = "getAllMajorEntities", type = Type.NORMAL,
            precondition = "The system has 2 majors: Kỹ thuật phần mềm and Công nghệ thông tin",
            input = "N/A",
            returns = "The returned list contains the 2 majors: Kỹ thuật phần mềm and Công nghệ thông tin")
    void UTC003_getAllMajorEntities_hasMajors_returnAll() {
        given(majorRepository.findAll()).willReturn(List.of(majorKtpm, majorCntt));

        assertThat(majorService.getAllMajorEntities()).containsExactly(majorKtpm, majorCntt);
    }

    // getAllMajorEntities()
    @Test
    @UnitTestCase(id = "UTC004", method = "getAllMajorEntities", type = Type.BOUNDARY,
            precondition = "The system has no major",
            input = "N/A",
            returns = "The returned list is empty")
    void UTC004_getAllMajorEntities_noMajor_returnEmptyList() {
        given(majorRepository.findAll()).willReturn(List.of());

        assertThat(majorService.getAllMajorEntities()).isEmpty();
    }

    // ===== getById =====

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC005", method = "getById", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm is headed by lecturer Nguyễn Văn An, who has a lecturer profile",
            input = "id = public identifier of major Kỹ thuật phần mềm",
            returns = "The major details are returned: code KTPM, name \"Kỹ thuật phần mềm\", head \"Nguyễn Văn An\", together with the lecturer identifiers of the head")
    void UTC005_getById_byPublicIdWithHead_returnDetailWithHeadTeacher() {
        majorKtpm.setHead(accAn);
        MajorResponse mapped = MajorResponse.builder()
                .publicId(majorKtpm.getPublicId()).code("KTPM").name("Kỹ thuật phần mềm")
                .headAccountId(100L).headFullName("Nguyễn Văn An")
                .build();
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));
        given(majorMapping.toResponse(majorKtpm)).willReturn(mapped);
        given(accountQueryService.findTeacherByAccountId(eq(100L))).willReturn(Optional.of(teacherAn));

        MajorResponse result = majorService.getById(majorKtpm.getPublicId().toString());

        assertThat(result.getCode()).isEqualTo("KTPM");
        assertThat(result.getName()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(result.getHeadFullName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getHeadTeacherId()).isEqualTo(200L);
        assertThat(result.getHeadTeacherPublicId()).isEqualTo(teacherAn.getPublicId());
    }

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC006", method = "getById", type = Type.NORMAL,
            precondition = "Major Công nghệ thông tin has no head",
            input = "id = \"2\" (internal number of major Công nghệ thông tin)",
            returns = "The major details are returned: code CNTT, name \"Công nghệ thông tin\", without head information")
    void UTC006_getById_byNumericIdNoHead_returnDetailWithoutHead() {
        MajorResponse mapped = MajorResponse.builder()
                .publicId(majorCntt.getPublicId()).code("CNTT").name("Công nghệ thông tin").build();
        given(majorRepository.findById(eq(2L))).willReturn(Optional.of(majorCntt));
        given(majorMapping.toResponse(majorCntt)).willReturn(mapped);

        MajorResponse result = majorService.getById("2");

        assertThat(result.getCode()).isEqualTo("CNTT");
        assertThat(result.getName()).isEqualTo("Công nghệ thông tin");
        assertThat(result.getHeadAccountId()).isNull();
        assertThat(result.getHeadTeacherId()).isNull();
        assertThat(result.getHeadTeacherPublicId()).isNull();
        verifyNoInteractions(accountQueryService);
    }

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC007", method = "getById", type = Type.BOUNDARY,
            precondition = "Major Kỹ thuật phần mềm is headed by the account of Nguyễn Văn An, who has no lecturer profile",
            input = "id = public identifier of major Kỹ thuật phần mềm",
            returns = "The major details are returned with head \"Nguyễn Văn An\" but without lecturer identifiers of the head")
    void UTC007_getById_headWithoutTeacherProfile_returnDetailWithoutHeadTeacher() {
        majorKtpm.setHead(accAn);
        MajorResponse mapped = MajorResponse.builder()
                .publicId(majorKtpm.getPublicId()).code("KTPM").name("Kỹ thuật phần mềm")
                .headAccountId(100L).headFullName("Nguyễn Văn An")
                .build();
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));
        given(majorMapping.toResponse(majorKtpm)).willReturn(mapped);
        given(accountQueryService.findTeacherByAccountId(eq(100L))).willReturn(Optional.empty());

        MajorResponse result = majorService.getById(majorKtpm.getPublicId().toString());

        assertThat(result.getHeadFullName()).isEqualTo("Nguyễn Văn An");
        assertThat(result.getHeadTeacherId()).isNull();
        assertThat(result.getHeadTeacherPublicId()).isNull();
    }

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC008", method = "getById", type = Type.ABNORMAL,
            input = "id = \"   \"",
            exception = "Ngành học không tồn tại")
    void UTC008_getById_blankId_throwAppException() {
        assertThatThrownBy(() -> majorService.getById("   "))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
        verifyNoInteractions(majorRepository);
    }

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC009", method = "getById", type = Type.ABNORMAL,
            input = "id = \"abc\" (neither an identifier nor a number)",
            exception = "Ngành học không tồn tại")
    void UTC009_getById_invalidFormatId_throwAppException() {
        assertThatThrownBy(() -> majorService.getById("abc"))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
        verifyNoInteractions(majorRepository);
    }

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC010", method = "getById", type = Type.ABNORMAL,
            precondition = "No major has the given public identifier",
            input = "id = non-existent public identifier of a major",
            exception = "Ngành học không tồn tại")
    void UTC010_getById_publicIdNotFound_throwAppException() {
        given(majorRepository.findByPublicId(eq(UNKNOWN_ID))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.getById(UNKNOWN_ID.toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
    }

    // getById(String id)
    @Test
    @UnitTestCase(id = "UTC011", method = "getById", type = Type.ABNORMAL,
            precondition = "No major has the internal number 999",
            input = "id = \"999\"",
            exception = "Ngành học không tồn tại")
    void UTC011_getById_numericIdNotFound_throwAppException() {
        given(majorRepository.findById(eq(999L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.getById("999"))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
    }

    // ===== update =====

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC012", method = "update", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm (code KTPM, active) belongs to Khoa Công nghệ thông tin; no other major in the faculty uses the name \"Công nghệ phần mềm\" and no other major uses the code \"SE\"",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {code: \" SE \", name: \"  Công nghệ phần mềm \", status: Không hoạt động, no head selected}",
            returns = "The major is saved with code \"SE\", name \"Công nghệ phần mềm\" (surrounding spaces removed) and status Không hoạt động; the head of the major is not changed")
    void UTC012_update_validChanges_saveTrimmedValues() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .code(" SE ").name("  Công nghệ phần mềm ").status(ActiveStatus.INACTIVE).build();
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));
        given(majorRepository.existsByNameAndFacultyAndIdNot(eq("Công nghệ phần mềm"), eq(faculty), eq(1L))).willReturn(false);
        given(majorRepository.existsByCodeAndIdNot(eq("SE"), eq(1L))).willReturn(false);

        majorService.update(majorKtpm.getPublicId().toString(), request);

        assertThat(majorKtpm.getCode()).isEqualTo("SE");
        assertThat(majorKtpm.getName()).isEqualTo("Công nghệ phần mềm");
        assertThat(majorKtpm.getStatus()).isEqualTo(ActiveStatus.INACTIVE);
        verify(majorRepository).save(majorKtpm);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountQueryService, accountRoleService);
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC013", method = "update", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has no head; lecturer Trần Thị Bình works at Trường Đại học Thủy lợi, has an active account and has no major yet",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: Hoạt động, headAccountId: account of lecturer Trần Thị Bình}",
            returns = "The major is saved and Trần Thị Bình becomes the head: the lecturer is assigned to the major Kỹ thuật phần mềm and receives the Trưởng ngành role")
    void UTC013_update_withHeadAccountId_saveAndAssignHead() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .name("Kỹ thuật phần mềm").status(ActiveStatus.ACTIVE).headAccountId(101L).build();
        stubMajorLookupAndNoDuplicate(majorKtpm, "Kỹ thuật phần mềm");
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(false);

        majorService.update(majorKtpm.getPublicId().toString(), request);

        verify(majorRepository).save(majorKtpm);
        verify(accountRoleService).updateTeacherMajor(eq(101L), eq(majorKtpm));
        verify(accountRoleService).grantRole(eq(101L), eq(Role.HEAD_OF_MAJOR));
        verify(accountRoleService, never()).revokeRole(anyLong(), any());
        assertThat(majorKtpm.getHead()).isSameAs(accBinh);
        verify(majorRepository).saveAndFlush(majorKtpm);
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC014", method = "update", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has no head; lecturer Trần Thị Bình works at Trường Đại học Thủy lợi, has an active account and has no major yet",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: Hoạt động, headTeacherId: lecturer Trần Thị Bình}",
            returns = "The major is saved and Trần Thị Bình becomes the head of the major and receives the Trưởng ngành role")
    void UTC014_update_withHeadTeacherId_resolveAccountAndAssignHead() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .name("Kỹ thuật phần mềm").status(ActiveStatus.ACTIVE).headTeacherId(201L).build();
        stubMajorLookupAndNoDuplicate(majorKtpm, "Kỹ thuật phần mềm");
        given(accountQueryService.findTeacherById(eq(201L))).willReturn(Optional.of(teacherBinh));
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(false);

        majorService.update(majorKtpm.getPublicId().toString(), request);

        verify(majorRepository).save(majorKtpm);
        verify(accountRoleService).grantRole(eq(101L), eq(Role.HEAD_OF_MAJOR));
        assertThat(majorKtpm.getHead()).isSameAs(accBinh);
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC015", method = "update", type = Type.BOUNDARY,
            precondition = "Major Kỹ thuật phần mềm (code KTPM, active) exists",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {code: \"   \", name: \" Kỹ thuật phần mềm \", status: null, no head selected}",
            returns = "The major is saved: the code stays \"KTPM\" (a code containing only spaces is ignored), the name is \"Kỹ thuật phần mềm\" and the status stays Hoạt động")
    void UTC015_update_blankCodeAndNullStatus_keepCodeAndStatus() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .code("   ").name(" Kỹ thuật phần mềm ").status(null).build();
        stubMajorLookupAndNoDuplicate(majorKtpm, "Kỹ thuật phần mềm");

        majorService.update(majorKtpm.getPublicId().toString(), request);

        assertThat(majorKtpm.getCode()).isEqualTo("KTPM");
        assertThat(majorKtpm.getName()).isEqualTo("Kỹ thuật phần mềm");
        assertThat(majorKtpm.getStatus()).isEqualTo(ActiveStatus.ACTIVE);
        verify(majorRepository).save(majorKtpm);
        verify(majorRepository, never()).existsByCodeAndIdNot(any(), anyLong());
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC016", method = "update", type = Type.ABNORMAL,
            precondition = "No major has the given public identifier",
            input = "id = non-existent public identifier of a major\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: Hoạt động}",
            exception = "Ngành học không tồn tại")
    void UTC016_update_majorNotFound_throwAppException() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .name("Kỹ thuật phần mềm").status(ActiveStatus.ACTIVE).build();
        given(majorRepository.findByPublicId(eq(UNKNOWN_ID))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.update(UNKNOWN_ID.toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
        verify(majorRepository, never()).save(any());
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC017", method = "update", type = Type.ABNORMAL,
            precondition = "Another major in Khoa Công nghệ thông tin is already named \"Công nghệ thông tin\"",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {name: \" Công nghệ thông tin \", status: Hoạt động}",
            exception = "Tên ngành đã tồn tại trong cùng một khoa")
    void UTC017_update_nameExistsInFaculty_throwAppException() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .name(" Công nghệ thông tin ").status(ActiveStatus.ACTIVE).build();
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));
        given(majorRepository.existsByNameAndFacultyAndIdNot(eq("Công nghệ thông tin"), eq(faculty), eq(1L))).willReturn(true);

        assertThatThrownBy(() -> majorService.update(majorKtpm.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tên ngành đã tồn tại trong cùng một khoa")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NAME_EXIST_IN_FACULTY);
        verify(majorRepository, never()).save(any());
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC018", method = "update", type = Type.ABNORMAL,
            precondition = "Another major already uses the code \"CNTT\"",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {code: \" CNTT \", name: \"Kỹ thuật phần mềm\", status: Hoạt động}",
            exception = "Mã ngành đã tồn tại trong hệ thống")
    void UTC018_update_codeExists_throwAppException() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .code(" CNTT ").name("Kỹ thuật phần mềm").status(ActiveStatus.ACTIVE).build();
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));
        given(majorRepository.existsByNameAndFacultyAndIdNot(eq("Kỹ thuật phần mềm"), eq(faculty), eq(1L))).willReturn(false);
        given(majorRepository.existsByCodeAndIdNot(eq("CNTT"), eq(1L))).willReturn(true);

        assertThatThrownBy(() -> majorService.update(majorKtpm.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Mã ngành đã tồn tại trong hệ thống")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_CODE_EXIST);
        assertThat(majorKtpm.getCode()).isEqualTo("KTPM");
        verify(majorRepository, never()).save(any());
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC019", method = "update", type = Type.ABNORMAL,
            precondition = "No lecturer has the selected lecturer identifier",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: Hoạt động, headTeacherId: non-existent lecturer}",
            exception = "Không tìm thấy thông tin giảng viên")
    void UTC019_update_headTeacherNotFound_throwAppException() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .name("Kỹ thuật phần mềm").status(ActiveStatus.ACTIVE).headTeacherId(999L).build();
        stubMajorLookupAndNoDuplicate(majorKtpm, "Kỹ thuật phần mềm");
        given(accountQueryService.findTeacherById(eq(999L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.update(majorKtpm.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Không tìm thấy thông tin giảng viên")
                .extracting("errorCode").isEqualTo(ErrorCode.TEACHER_NOT_FOUND);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountRoleService);
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC020", method = "update", type = Type.ABNORMAL,
            precondition = "The selected lecturer record is not linked to any account",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: Hoạt động, headTeacherId: lecturer without account}",
            exception = "Tài khoản được chọn làm Trưởng ngành không tồn tại")
    void UTC020_update_headTeacherWithoutAccount_throwAppException() {
        Teacher noAccount = Teacher.builder().id(300L).teacherCode("GV300").organization(TLU).account(null).build();
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .name("Kỹ thuật phần mềm").status(ActiveStatus.ACTIVE).headTeacherId(300L).build();
        stubMajorLookupAndNoDuplicate(majorKtpm, "Kỹ thuật phần mềm");
        given(accountQueryService.findTeacherById(eq(300L))).willReturn(Optional.of(noAccount));

        assertThatThrownBy(() -> majorService.update(majorKtpm.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản được chọn làm Trưởng ngành không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.HEAD_OF_MAJOR_NOT_FOUND);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountRoleService);
    }

    // update(String id, MajorUpdateRequest request)
    @Test
    @UnitTestCase(id = "UTC021", method = "update", type = Type.BOUNDARY,
            precondition = "Major Kỹ thuật phần mềm has no head; lecturer Trần Thị Bình is eligible to be a head",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {name: \"Kỹ thuật phần mềm\", status: Hoạt động, headAccountId: account of lecturer Trần Thị Bình, headTeacherId: another lecturer}",
            returns = "When both an account and a lecturer are selected, the account is used: Trần Thị Bình becomes the head of the major")
    void UTC021_update_bothHeadAccountAndTeacher_accountTakesPriority() {
        MajorUpdateRequest request = MajorUpdateRequest.builder()
                .name("Kỹ thuật phần mềm").status(ActiveStatus.ACTIVE).headAccountId(101L).headTeacherId(999L).build();
        stubMajorLookupAndNoDuplicate(majorKtpm, "Kỹ thuật phần mềm");
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(false);

        majorService.update(majorKtpm.getPublicId().toString(), request);

        assertThat(majorKtpm.getHead()).isSameAs(accBinh);
        verify(accountQueryService, never()).findTeacherById(anyLong());
        verify(accountRoleService).grantRole(eq(101L), eq(Role.HEAD_OF_MAJOR));
    }

    // ===== delete =====

    // delete(String id)
    @Test
    @UnitTestCase(id = "UTC022", method = "delete", type = Type.NORMAL,
            precondition = "Major Công nghệ thông tin has no student and no lecturer",
            input = "id = public identifier of major Công nghệ thông tin",
            returns = "The major is deleted")
    void UTC022_delete_majorWithoutData_deleteMajor() {
        given(majorRepository.findByPublicId(eq(majorCntt.getPublicId()))).willReturn(Optional.of(majorCntt));
        given(accountQueryService.existsStudentOrTeacherInMajor(majorCntt)).willReturn(false);

        majorService.delete(majorCntt.getPublicId().toString());

        verify(majorRepository).delete(majorCntt);
        verify(majorRepository).flush();
    }

    // delete(String id)
    @Test
    @UnitTestCase(id = "UTC023", method = "delete", type = Type.ABNORMAL,
            precondition = "Major Kỹ thuật phần mềm still has students or lecturers (including inactive ones)",
            input = "id = public identifier of major Kỹ thuật phần mềm",
            exception = "Không thể xóa ngành vì vẫn còn sinh viên hoặc giảng viên thuộc ngành này")
    void UTC023_delete_majorHasStudentOrTeacher_throwAppException() {
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));
        given(accountQueryService.existsStudentOrTeacherInMajor(majorKtpm)).willReturn(true);

        assertThatThrownBy(() -> majorService.delete(majorKtpm.getPublicId().toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể xóa ngành vì vẫn còn sinh viên hoặc giảng viên thuộc ngành này")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_CANNOT_BE_DELETED);
        verify(majorRepository, never()).delete(any());
    }

    // delete(String id)
    @Test
    @UnitTestCase(id = "UTC024", method = "delete", type = Type.ABNORMAL,
            precondition = "Major Công nghệ thông tin has no student and no lecturer, but other data in the system still refers to it so it cannot be removed from the database",
            input = "id = public identifier of major Công nghệ thông tin",
            exception = "Không thể xóa ngành vì vẫn còn sinh viên hoặc giảng viên thuộc ngành này")
    void UTC024_delete_foreignKeyViolation_throwAppException() {
        given(majorRepository.findByPublicId(eq(majorCntt.getPublicId()))).willReturn(Optional.of(majorCntt));
        given(accountQueryService.existsStudentOrTeacherInMajor(majorCntt)).willReturn(false);
        willThrow(new DataIntegrityViolationException("foreign key constraint fails"))
                .given(majorRepository).delete(majorCntt);

        assertThatThrownBy(() -> majorService.delete(majorCntt.getPublicId().toString()))
                .isInstanceOf(AppException.class)
                .hasMessage("Không thể xóa ngành vì vẫn còn sinh viên hoặc giảng viên thuộc ngành này")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_CANNOT_BE_DELETED);
    }

    // delete(String id)
    @Test
    @UnitTestCase(id = "UTC025", method = "delete", type = Type.ABNORMAL,
            precondition = "No major has the internal number 999",
            input = "id = \"999\"",
            exception = "Ngành học không tồn tại")
    void UTC025_delete_majorNotFound_throwAppException() {
        given(majorRepository.findById(eq(999L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.delete("999"))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
        verifyNoInteractions(accountQueryService);
        verify(majorRepository, never()).delete(any());
    }

    // ===== assignHead =====

    // assignHead(String id, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC026", method = "assignHead", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has no head; lecturer Trần Thị Bình works at Trường Đại học Thủy lợi, has an active account and has no major yet",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {accountId: account of lecturer Trần Thị Bình, teacherId: null}",
            returns = "Trần Thị Bình becomes the head of the major Kỹ thuật phần mềm: the lecturer is assigned to this major and receives the Trưởng ngành role")
    void UTC026_assignHead_byAccountId_assignHead() {
        MajorHeadRequest request = MajorHeadRequest.builder().accountId(101L).build();
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(false);

        majorService.assignHead(majorKtpm.getPublicId().toString(), request);

        assertThat(majorKtpm.getHead()).isSameAs(accBinh);
        verify(accountRoleService).updateTeacherMajor(eq(101L), eq(majorKtpm));
        verify(accountRoleService).grantRole(eq(101L), eq(Role.HEAD_OF_MAJOR));
        verify(majorRepository).saveAndFlush(majorKtpm);
    }

    // assignHead(String id, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC027", method = "assignHead", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has no head; lecturer Trần Thị Bình works at Trường Đại học Thủy lợi, has an active account and has no major yet",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {accountId: null, teacherId: lecturer Trần Thị Bình}",
            returns = "Trần Thị Bình becomes the head of the major Kỹ thuật phần mềm and receives the Trưởng ngành role")
    void UTC027_assignHead_byTeacherId_assignHead() {
        MajorHeadRequest request = MajorHeadRequest.builder().teacherId(201L).build();
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));
        given(accountQueryService.findTeacherById(eq(201L))).willReturn(Optional.of(teacherBinh));
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(false);

        majorService.assignHead(majorKtpm.getPublicId().toString(), request);

        assertThat(majorKtpm.getHead()).isSameAs(accBinh);
        verify(accountRoleService).grantRole(eq(101L), eq(Role.HEAD_OF_MAJOR));
    }

    // assignHead(String id, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC028", method = "assignHead", type = Type.ABNORMAL,
            precondition = "Major Kỹ thuật phần mềm exists",
            input = "id = public identifier of major Kỹ thuật phần mềm\n" +
                    "request = {accountId: null, teacherId: null}",
            exception = "Tài khoản Trưởng ngành không được để trống")
    void UTC028_assignHead_noAccountAndNoTeacher_throwAppException() {
        MajorHeadRequest request = MajorHeadRequest.builder().build();
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));

        assertThatThrownBy(() -> majorService.assignHead(majorKtpm.getPublicId().toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản Trưởng ngành không được để trống")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_HEAD_ACCOUNT_NULL);
        verifyNoInteractions(accountRoleService);
        verify(majorRepository, never()).saveAndFlush(any());
    }

    // assignHead(String id, MajorHeadRequest request)
    @Test
    @UnitTestCase(id = "UTC029", method = "assignHead", type = Type.ABNORMAL,
            precondition = "No major has the given public identifier",
            input = "id = non-existent public identifier of a major\n" +
                    "request = {accountId: account of lecturer Trần Thị Bình, teacherId: null}",
            exception = "Ngành học không tồn tại")
    void UTC029_assignHead_majorNotFound_throwAppException() {
        MajorHeadRequest request = MajorHeadRequest.builder().accountId(101L).build();
        given(majorRepository.findByPublicId(eq(UNKNOWN_ID))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.assignHead(UNKNOWN_ID.toString(), request))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
        verifyNoInteractions(accountRoleService);
    }

    // ===== assignHeadToMajor =====

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC030", method = "assignHeadToMajor", type = Type.BOUNDARY,
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = null",
            returns = "Nothing happens: the head of the major is not changed and no role is granted or revoked")
    void UTC030_assignHeadToMajor_nullAccountId_doNothing() {
        majorService.assignHeadToMajor(majorKtpm, null);

        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountQueryService, accountRoleService, majorRepository);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC031", method = "assignHeadToMajor", type = Type.BOUNDARY,
            precondition = "Lecturer Trần Thị Bình is already the head of major Kỹ thuật phần mềm",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account of lecturer Trần Thị Bình",
            returns = "Nothing happens: the head of the major stays Trần Thị Bình and no role is granted or revoked")
    void UTC031_assignHeadToMajor_sameHead_doNothing() {
        majorKtpm.setHead(accBinh);

        majorService.assignHeadToMajor(majorKtpm, 101L);

        assertThat(majorKtpm.getHead()).isSameAs(accBinh);
        verifyNoInteractions(accountQueryService, accountRoleService, majorRepository);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC032", method = "assignHeadToMajor", type = Type.ABNORMAL,
            precondition = "No account has the selected account identifier",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = non-existent account",
            exception = "Tài khoản được chọn làm Trưởng ngành không tồn tại")
    void UTC032_assignHeadToMajor_accountNotFound_throwAppException() {
        given(accountQueryService.findAccountById(eq(999L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.assignHeadToMajor(majorKtpm, 999L))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản được chọn làm Trưởng ngành không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.HEAD_OF_MAJOR_NOT_FOUND);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountRoleService);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC033", method = "assignHeadToMajor", type = Type.ABNORMAL,
            precondition = "The selected account exists but has no lecturer profile",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account without lecturer profile",
            exception = "Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
    void UTC033_assignHeadToMajor_accountWithoutTeacherProfile_throwAppException() {
        given(accountQueryService.findAccountById(eq(101L))).willReturn(Optional.of(accBinh));
        given(accountQueryService.findTeacherByAccountId(eq(101L))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.assignHeadToMajor(majorKtpm, 101L))
                .isInstanceOf(AppException.class)
                .hasMessage("Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_NOT_ELIGIBLE_HEAD_OF_MAJOR);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountRoleService);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC034", method = "assignHeadToMajor", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình works at Trường Đại học Thủy lợi but her account is locked",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account of lecturer Trần Thị Bình",
            exception = "Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
    void UTC034_assignHeadToMajor_inactiveAccount_throwAppException() {
        accBinh.setStatus(false);
        stubEligibleHeadCandidate(teacherBinh);

        assertThatThrownBy(() -> majorService.assignHeadToMajor(majorKtpm, 101L))
                .isInstanceOf(AppException.class)
                .hasMessage("Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_NOT_ELIGIBLE_HEAD_OF_MAJOR);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountRoleService);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC035", method = "assignHeadToMajor", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình has an active account but works at Trường Đại học Bách khoa Hà Nội (external lecturer)",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account of lecturer Trần Thị Bình",
            exception = "Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
    void UTC035_assignHeadToMajor_externalTeacher_throwAppException() {
        teacherBinh.setOrganization("Trường Đại học Bách khoa Hà Nội");
        stubEligibleHeadCandidate(teacherBinh);

        assertThatThrownBy(() -> majorService.assignHeadToMajor(majorKtpm, 101L))
                .isInstanceOf(AppException.class)
                .hasMessage("Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_NOT_ELIGIBLE_HEAD_OF_MAJOR);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountRoleService);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC036", method = "assignHeadToMajor", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình has an active account at Trường Đại học Thủy lợi but belongs to the major Công nghệ thông tin",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account of lecturer Trần Thị Bình",
            exception = "Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
    void UTC036_assignHeadToMajor_teacherOfOtherMajor_throwAppException() {
        teacherBinh.setMajor(majorCntt);
        stubEligibleHeadCandidate(teacherBinh);

        assertThatThrownBy(() -> majorService.assignHeadToMajor(majorKtpm, 101L))
                .isInstanceOf(AppException.class)
                .hasMessage("Trưởng ngành phải là giáo viên trong trường thuộc ngành này và tài khoản đang hoạt động")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_NOT_ELIGIBLE_HEAD_OF_MAJOR);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountRoleService);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC037", method = "assignHeadToMajor", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình is eligible but is already the head of another major",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account of lecturer Trần Thị Bình",
            exception = "Tài khoản này đang là Trưởng ngành của ngành khác")
    void UTC037_assignHeadToMajor_alreadyHeadOfOtherMajor_throwAppException() {
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(true);

        assertThatThrownBy(() -> majorService.assignHeadToMajor(majorKtpm, 101L))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản này đang là Trưởng ngành của ngành khác")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_ALREADY_HEAD_OF_OTHER_MAJOR);
        assertThat(majorKtpm.getHead()).isNull();
        verifyNoInteractions(accountRoleService);
        verify(majorRepository, never()).saveAndFlush(any());
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC038", method = "assignHeadToMajor", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has no head; lecturer Trần Thị Bình works at Trường Đại học Thủy lợi, has an active account, has no major yet and is not a head of any major",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account of lecturer Trần Thị Bình",
            returns = "Trần Thị Bình is assigned to the major Kỹ thuật phần mềm, receives the Trưởng ngành role and becomes the head of the major; no role is taken away from anyone")
    void UTC038_assignHeadToMajor_teacherWithoutMajor_assignMajorAndGrantRole() {
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(false);

        majorService.assignHeadToMajor(majorKtpm, 101L);

        verify(accountRoleService).updateTeacherMajor(eq(101L), eq(majorKtpm));
        verify(accountRoleService).grantRole(eq(101L), eq(Role.HEAD_OF_MAJOR));
        verify(accountRoleService, never()).revokeRole(anyLong(), any());
        assertThat(majorKtpm.getHead()).isSameAs(accBinh);
        verify(majorRepository).saveAndFlush(majorKtpm);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC039", method = "assignHeadToMajor", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm is headed by Nguyễn Văn An; lecturer Trần Thị Bình belongs to the same major, works at Trường Đại học Thủy lợi and has an active account",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account of lecturer Trần Thị Bình",
            returns = "The Trưởng ngành role is taken away from Nguyễn Văn An and given to Trần Thị Bình, who becomes the head of the major; her major is not changed")
    void UTC039_assignHeadToMajor_replaceOldHead_revokeOldAndGrantNew() {
        majorKtpm.setHead(accAn);
        teacherBinh.setMajor(majorKtpm);
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(false);

        majorService.assignHeadToMajor(majorKtpm, 101L);

        verify(accountRoleService, never()).updateTeacherMajor(anyLong(), any());
        verify(accountRoleService).revokeRole(eq(100L), eq(Role.HEAD_OF_MAJOR));
        verify(accountRoleService).grantRole(eq(101L), eq(Role.HEAD_OF_MAJOR));
        assertThat(majorKtpm.getHead()).isSameAs(accBinh);
        verify(majorRepository).saveAndFlush(majorKtpm);
    }

    // assignHeadToMajor(Major major, Long accountId)
    @Test
    @UnitTestCase(id = "UTC040", method = "assignHeadToMajor", type = Type.ABNORMAL,
            precondition = "Lecturer Trần Thị Bình is eligible, but at the moment of saving she has just been made head of another major by someone else",
            input = "major = Kỹ thuật phần mềm\n" +
                    "accountId = account of lecturer Trần Thị Bình",
            exception = "Tài khoản này đang là Trưởng ngành của ngành khác")
    void UTC040_assignHeadToMajor_uniqueViolationOnSave_throwAppException() {
        stubEligibleHeadCandidate(teacherBinh);
        given(majorRepository.existsByHeadIdAndIdNot(eq(101L), eq(1L))).willReturn(false);
        willThrow(new DataIntegrityViolationException("duplicate head_account_id"))
                .given(majorRepository).saveAndFlush(majorKtpm);

        assertThatThrownBy(() -> majorService.assignHeadToMajor(majorKtpm, 101L))
                .isInstanceOf(AppException.class)
                .hasMessage("Tài khoản này đang là Trưởng ngành của ngành khác")
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_ALREADY_HEAD_OF_OTHER_MAJOR);
    }

    // ===== getMajorEntity =====

    // getMajorEntity(String idStr)
    @Test
    @UnitTestCase(id = "UTC041", method = "getMajorEntity", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm exists",
            input = "idStr = public identifier of major Kỹ thuật phần mềm",
            returns = "Major Kỹ thuật phần mềm (code KTPM) is returned")
    void UTC041_getMajorEntity_existingMajor_returnMajor() {
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));

        Major result = majorService.getMajorEntity(majorKtpm.getPublicId().toString());

        assertThat(result).isSameAs(majorKtpm);
        assertThat(result.getCode()).isEqualTo("KTPM");
    }

    // getMajorEntity(String idStr)
    @Test
    @UnitTestCase(id = "UTC042", method = "getMajorEntity", type = Type.ABNORMAL,
            input = "idStr = null",
            exception = "Ngành học không tồn tại")
    void UTC042_getMajorEntity_nullId_throwAppException() {
        assertThatThrownBy(() -> majorService.getMajorEntity(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
        verifyNoInteractions(majorRepository);
    }

    // ===== getMajorEntityByIdOrCode =====

    // getMajorEntityByIdOrCode(String idOrCode)
    @Test
    @UnitTestCase(id = "UTC043", method = "getMajorEntityByIdOrCode", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm exists",
            input = "idOrCode = public identifier of major Kỹ thuật phần mềm",
            returns = "Major Kỹ thuật phần mềm (code KTPM) is returned")
    void UTC043_getMajorEntityByIdOrCode_publicId_returnMajor() {
        given(majorRepository.findByPublicId(eq(majorKtpm.getPublicId()))).willReturn(Optional.of(majorKtpm));

        Major result = majorService.getMajorEntityByIdOrCode(majorKtpm.getPublicId().toString());

        assertThat(result).isSameAs(majorKtpm);
        verify(majorRepository, never()).findByCode(any());
    }

    // getMajorEntityByIdOrCode(String idOrCode)
    @Test
    @UnitTestCase(id = "UTC044", method = "getMajorEntityByIdOrCode", type = Type.NORMAL,
            precondition = "Major Kỹ thuật phần mềm has the code KTPM",
            input = "idOrCode = \" KTPM \"",
            returns = "Major Kỹ thuật phần mềm (code KTPM) is returned (surrounding spaces are ignored)")
    void UTC044_getMajorEntityByIdOrCode_majorCode_returnMajor() {
        given(majorRepository.findByCode(eq("KTPM"))).willReturn(Optional.of(majorKtpm));

        Major result = majorService.getMajorEntityByIdOrCode(" KTPM ");

        assertThat(result).isSameAs(majorKtpm);
        assertThat(result.getName()).isEqualTo("Kỹ thuật phần mềm");
    }

    // getMajorEntityByIdOrCode(String idOrCode)
    @Test
    @UnitTestCase(id = "UTC045", method = "getMajorEntityByIdOrCode", type = Type.ABNORMAL,
            input = "idOrCode = \"   \"",
            exception = "Ngành học không tồn tại")
    void UTC045_getMajorEntityByIdOrCode_blankValue_throwAppException() {
        assertThatThrownBy(() -> majorService.getMajorEntityByIdOrCode("   "))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
        verifyNoInteractions(majorRepository);
    }

    // getMajorEntityByIdOrCode(String idOrCode)
    @Test
    @UnitTestCase(id = "UTC046", method = "getMajorEntityByIdOrCode", type = Type.ABNORMAL,
            precondition = "No major has the code XXX",
            input = "idOrCode = \"XXX\"",
            exception = "Ngành học không tồn tại")
    void UTC046_getMajorEntityByIdOrCode_unknownCode_throwAppException() {
        given(majorRepository.findByCode(eq("XXX"))).willReturn(Optional.empty());

        assertThatThrownBy(() -> majorService.getMajorEntityByIdOrCode("XXX"))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
    }

    // ===== Helper =====

    // Ngành tồn tại và tên mới không trùng trong khoa
    private void stubMajorLookupAndNoDuplicate(Major major, String trimmedName) {
        given(majorRepository.findByPublicId(eq(major.getPublicId()))).willReturn(Optional.of(major));
        given(majorRepository.existsByNameAndFacultyAndIdNot(eq(trimmedName), eq(faculty), eq(major.getId())))
                .willReturn(false);
    }

    // Tài khoản của giáo viên tồn tại và tra được hồ sơ giáo viên
    private void stubEligibleHeadCandidate(Teacher teacher) {
        Long accountId = teacher.getAccount().getId();
        given(accountQueryService.findAccountById(eq(accountId))).willReturn(Optional.of(teacher.getAccount()));
        given(accountQueryService.findTeacherByAccountId(eq(accountId))).willReturn(Optional.of(teacher));
    }

    // getMajorEntityByIdOrCode(String idOrCode)
    @Test
    @UnitTestCase(id = "UTC047", method = "getMajorEntityByIdOrCode", type = Type.ABNORMAL,
            input = "idOrCode = null",
            exception = "Ngành học không tồn tại")
    void UTC047_getMajorEntityByIdOrCode_nullValue_throwAppException() {
        assertThatThrownBy(() -> majorService.getMajorEntityByIdOrCode(null))
                .isInstanceOf(AppException.class)
                .hasMessage("Ngành học không tồn tại")
                .extracting("errorCode").isEqualTo(ErrorCode.MAJOR_NOT_FOUND);
        verifyNoInteractions(majorRepository);
    }
}
