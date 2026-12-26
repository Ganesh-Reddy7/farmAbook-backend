package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.common.exception.DuplicateResourceException;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerService;
import com.farmabook.farmAbook.identity.dto.AuthResponse;
import com.farmabook.farmAbook.identity.dto.SignupRequestDTO;
import com.farmabook.farmAbook.identity.dto.SignupResponseDTO;
import com.farmabook.farmAbook.identity.entity.Role;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.entity.UserRole;
import com.farmabook.farmAbook.identity.repository.RoleRepository;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.identity.repository.UserRoleRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private FarmerService farmerService;
    @Mock private FarmerRepository farmerRepository;
    @Mock private JwtUtil jwtUtil;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private ProfileCompletionService profileCompletionService;

    @InjectMocks private UserService userService;

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "admin", "Admin", "QUALITY_INSPECTOR", "quality_inspector"})
    void createUserRejectsAdminRoleWithoutSaving(String roleType) {
        SignupRequestDTO dto = signupRequest(roleType);

        assertThatThrownBy(() -> userService.createUser(dto))
                .isInstanceOf(AccessDeniedException.class);

        verify(userRepository, never()).save(any());
        verify(userRoleRepository, never()).save(any());
    }

    @Test
    void createUserRejectsTakenPhoneOrEmailWithoutSaving() {
        SignupRequestDTO dto = signupRequest(null);

        when(userRepository.existsByEmail(dto.getEmail())).thenReturn(true);
        assertThatThrownBy(() -> userService.createUser(dto))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("This email is already registered");

        when(userRepository.existsByPhone(dto.getPhone())).thenReturn(true);
        assertThatThrownBy(() -> userService.createUser(dto))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("This mobile number is already registered");

        verify(userRepository, never()).save(any());
    }

    @Test
    void createUserStillRegistersFarmerByDefault() {
        Role farmerRole = new Role();
        farmerRole.setName("FARMER");
        when(roleRepository.findByName("FARMER")).thenReturn(Optional.of(farmerRole));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        SignupResponseDTO result = userService.createUser(signupRequest(null));

        assertThat(result.getPhone()).isEqualTo("9000000000");
        verify(userRoleRepository).save(any(UserRole.class));
        verify(farmerService).createInitialFarmerProfile(any(User.class));
    }

    @Test
    void loginReturnsLegacyFarmerId() {
        User user = loginUser();
        Farmer farmer = new Farmer();
        farmer.setId(42L);
        when(farmerRepository.findByUser_UserId(user.getUserId())).thenReturn(Optional.of(farmer));

        AuthResponse response = userService.login("9000000000", "test-password");

        assertThat(response.getUser().getLegacyFarmerId()).isEqualTo(42L);
    }

    @Test
    void loginStillWorksForUserWithoutFarmerProfile() {
        User user = loginUser();
        when(farmerRepository.findByUser_UserId(user.getUserId())).thenReturn(Optional.empty());

        AuthResponse response = userService.login("9000000000", "test-password");

        assertThat(response.getUser().getLegacyFarmerId()).isNull();
    }

    private User loginUser() {
        User user = new User();
        user.setUserId(UUID.randomUUID());
        user.setPhone("9000000000");
        user.setPassword("hash");
        when(userRepository.findByPhone("9000000000")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("test-password", "hash")).thenReturn(true);
        return user;
    }

    private SignupRequestDTO signupRequest(String roleType) {
        SignupRequestDTO dto = new SignupRequestDTO();
        dto.setUsername("Test Farmer");
        dto.setPhone("9000000000");
        dto.setEmail("farmer@example.com");
        dto.setPassword("test-password");
        dto.setRoleType(roleType);
        return dto;
    }
}
