package com.brotherselectronics.orderregistration.identity.services;

import com.brotherselectronics.orderregistration.identity.dtos.SystemUserCreateRequestDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserRequestDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserResponseDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserUpdateRequestDTO;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.Role;
import com.brotherselectronics.orderregistration.identity.mappers.SystemUserMapper;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import com.brotherselectronics.orderregistration.shared.exceptions.KeyAlreadyExistsException;
import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import lombok.SneakyThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;
import java.util.Set;

import static com.brotherselectronics.orderregistration.testsutils.GenericFactory.buildObjectOfAnyType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
// Boot 4 no longer initializes @Mock/@InjectMocks in Spring tests; MockitoExtension does.
// LENIENT keeps the previous behavior, where unused stubs did not fail the test.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SystemUserServiceTest {

    private SystemUserService service;

    @Mock
    private UserRepository repository;

    @Autowired
    private SystemUserMapper mapper;

    @Mock
    private MyUserDetailService userDetailService;

    @Autowired
    private PasswordEncoder encoder;

    @BeforeEach
    void setup() {
        service = new SystemUserService(repository, mapper, userDetailService, encoder);
    }

    @Test
    void wasDefined() {
        assertThat(service).isNotNull();
    }

    @Test
    void merge() {
    }

    @Test
    void ignoreAttributes() {
    }

    @Test
    void findAll() {
    }

    @Test
    void findById() {
    }

    @Test
    @SneakyThrows
    void save() {
        var user = SystemUser.Factory.customer("elcio", "elcio");
        when(repository.findById(anyString())).thenReturn(Optional.of(user));

        var dto = buildObjectOfAnyType(SystemUserUpdateRequestDTO.class);
        SystemUserResponseDTO update = service.update((SystemUserRequestDTO) dto, user.getId());
        assertThat(update).isNotNull();
    }

    @Test
    @SneakyThrows
    void update_whenPasswordIsBlank_thenKeepsCurrentPassword() {
        var user = SystemUser.Factory.customer("elcio", "current-hash");
        when(repository.findById(user.getId())).thenReturn(Optional.of(user));

        var dto = new SystemUserUpdateRequestDTO();
        dto.setAuthorities(Set.of(Role.ADMIN));
        service.update(dto, user.getId());

        assertThat(user.getPassword()).isEqualTo("current-hash");
        assertThat(user.getAuthorities()).extracting("authority").containsExactly(Role.ADMIN.name());
    }

    @Test
    @SneakyThrows
    void update_whenPasswordIsInformed_thenEncodesItAndKeepsAuthoritiesWhenAbsent() {
        var user = SystemUser.Factory.customer("elcio", "current-hash");
        when(repository.findById(user.getId())).thenReturn(Optional.of(user));

        var dto = new SystemUserUpdateRequestDTO();
        dto.setPassword("new-password");
        service.update(dto, user.getId());

        assertThat(encoder.matches("new-password", user.getPassword())).isTrue();
        assertThat(user.getAuthorities()).extracting("authority").containsExactly(Role.CUSTOMER.name());
    }

    @Test
    void update_whenTheOnlyAdminLosesTheRole_thenConflictAndNothingIsSaved() {
        var admin = SystemUser.Factory.buildAdmin("boss", "password-123");
        when(repository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(repository.countAdmins()).thenReturn(1L);
        var dto = new SystemUserUpdateRequestDTO();
        dto.setAuthorities(Set.of(Role.CUSTOMER));

        assertThatThrownBy(() -> service.update(dto, admin.getId()))
                .isInstanceOf(com.brotherselectronics.orderregistration.shared.exceptions.ConflictException.class);
        verify(repository, never()).save(any());
        assertThat(admin.getAuthorities()).extracting("authority").containsExactly(Role.ADMIN.name());
    }

    @Test
    void update_whenAnotherAdminStays_thenTheRoleCanGo() {
        var admin = SystemUser.Factory.buildAdmin("boss", "password-123");
        when(repository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(repository.countAdmins()).thenReturn(2L);
        var dto = new SystemUserUpdateRequestDTO();
        dto.setAuthorities(Set.of(Role.CUSTOMER));

        service.update(dto, admin.getId());

        verify(repository).save(admin);
        assertThat(admin.getAuthorities()).extracting("authority").containsExactly(Role.CUSTOMER.name());
    }

    @Test
    void update_whenTheOnlyAdminKeepsTheRole_thenItIsSaved() {
        var admin = SystemUser.Factory.buildAdmin("boss", "password-123");
        when(repository.findById(admin.getId())).thenReturn(Optional.of(admin));
        var dto = new SystemUserUpdateRequestDTO();
        dto.setAuthorities(Set.of(Role.ADMIN, Role.CUSTOMER));

        service.update(dto, admin.getId());

        verify(repository).save(admin);
    }

    @Test
    void update_whenUserDoesNotExist_thenThrowNotFoundException() {
        when(repository.findById(anyString())).thenReturn(Optional.empty());
        var dto = new SystemUserUpdateRequestDTO();
        assertThatThrownBy(() -> service.update(dto, "missing")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void delete_whenUserExists_thenDeletesIt() {
        var user = SystemUser.Factory.customer("elcio", "elcio");
        when(repository.findById(user.getId())).thenReturn(Optional.of(user));
        service.delete(user.getId());
        verify(repository).delete(user);
    }

    @Test
    void delete_whenItIsTheOnlyAdmin_thenConflictAndNothingIsDeleted() {
        var admin = SystemUser.Factory.buildAdmin("boss", "password-123");
        when(repository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(repository.countAdmins()).thenReturn(1L);
        assertThatThrownBy(() -> service.delete(admin.getId()))
                .isInstanceOf(com.brotherselectronics.orderregistration.shared.exceptions.ConflictException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void delete_whenThereIsAnotherAdmin_thenDeletesIt() {
        var admin = SystemUser.Factory.buildAdmin("boss", "password-123");
        when(repository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(repository.countAdmins()).thenReturn(2L);
        service.delete(admin.getId());
        verify(repository).delete(admin);
    }

    @Test
    void delete_whenUserDoesNotExist_thenThrowNotFoundException() {
        when(repository.findById(anyString())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.delete("missing")).isInstanceOf(NotFoundException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void save_whenUsernameAlreadyExists_thenThrowKeyAlreadyExistsException() {
        var dto = new SystemUserCreateRequestDTO();
        dto.setUsername("elcio");
        dto.setPassword("elcio");
        when(repository.save(any())).thenThrow(new DuplicateKeyException("dup"));
        assertThatThrownBy(() -> service.save(dto)).isInstanceOf(KeyAlreadyExistsException.class);
    }

    @Test
    void getLoggedUser() {
    }
}