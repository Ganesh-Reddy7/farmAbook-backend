package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.identity.dto.PasswordChangeDTO;
import com.farmabook.farmAbook.identity.dto.AccountUpdateDTO;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.exception.AccountDisabledException;
import com.farmabook.farmAbook.common.exception.BadCredentialsException;
import com.farmabook.farmAbook.common.exception.DuplicateResourceException;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerService;
import com.farmabook.farmAbook.identity.dto.AuthResponse;
import com.farmabook.farmAbook.identity.dto.RoleProfileStatusDTO;
import com.farmabook.farmAbook.identity.dto.SignupRequestDTO;
import com.farmabook.farmAbook.identity.dto.SignupResponseDTO;
import com.farmabook.farmAbook.identity.dto.UserRoleResponseDTO;
import com.farmabook.farmAbook.identity.entity.Role;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.entity.UserRole;
import com.farmabook.farmAbook.identity.repository.RoleRepository;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.identity.repository.UserRoleRepository;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private FarmerRepository farmerRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private UserRoleRepository userRoleRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private LoginService loginService;
    @Autowired
    private LoginAttemptService loginAttemptService;
    @Autowired
    private ProfileCompletionService profileCompletionService;
    @Autowired
    private FarmerService farmerService;

    // Convert Entity → DTO
    private SignupResponseDTO mapToDTO(User user) {
        SignupResponseDTO dto = new SignupResponseDTO();
        dto.setId(user.getUserId());
        dto.setUsername(user.getUsername());
        dto.setPhone(user.getPhone());
        dto.setEmail(user.getEmail());
        dto.setRoles(user.getRoleNames());

        dto.setUserRoles(
                user.getUserRoles().stream()
                        .map(ur -> new UserRoleResponseDTO(
                                ur.getUserRoleId(),
                                ur.getRole().getRoleId(),
                                ur.getRole().getName()
                        ))
                        .collect(Collectors.toList())
        );

        dto.setIsPhoneVerified(user.getIsPhoneVerified());
        dto.setIsEmailVerified(user.getIsEmailVerified());
        dto.setCreatedAt(user.getCreatedAt());
        return dto;
    }

    // Central lookup — reused by every method that needs the entity by UUID
    public User findUserByUuid(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id " + id));
    }

    // Create User
    public SignupResponseDTO createUser(SignupRequestDTO dto) {
        String requestedRole = (dto.getRoleType() != null && !dto.getRoleType().isBlank())
                ? dto.getRoleType().toUpperCase()
                : "FARMER";

        // Registration is public — checked before anything is saved
        if (Role.isStaff(requestedRole)) {
            throw new AccessDeniedException("Cannot register with a staff role");
        }

        if (userRepository.existsByPhone(dto.getPhone())) {
            throw new DuplicateResourceException("This mobile number is already registered");
        }
        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new DuplicateResourceException("This email is already registered");
        }

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));

        User savedUser = userRepository.save(user);

        assignRole(savedUser, requestedRole);

        // In UserService.createUser, replace the inline Farmer creation with:
        if ("FARMER".equals(requestedRole)) {
            farmerService.createInitialFarmerProfile(savedUser);
        }

        return mapToDTO(savedUser);
    }

    // Assign a role to a user (idempotent)
    public void assignRole(User user, String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new RuntimeException("Unknown role: " + roleName));

        if (userRoleRepository.existsByUser_UserIdAndRole_RoleId(user.getUserId(), role.getRoleId())) {
            return; // already has this role
        }

        UserRole userRole = new UserRole();
        userRole.setUser(user);
        userRole.setRole(role);
        userRoleRepository.save(userRole);
    }

    @Transactional
    public SignupResponseDTO assignRoleToUser(UUID userId, String roleType) {
        User user = findUserByUuid(userId);
        String role = roleType.toUpperCase();
        boolean alreadyHasRole = user.getRoleNames().contains(role);
        assignRole(user, role); // existing method — idempotent, no-op if already assigned
        // Role-specific onboarding side effects
        if (!alreadyHasRole && "FARMER".equals(role)) {
            farmerRepository.findByUser_UserId(userId).orElseGet(() -> farmerService.createInitialFarmerProfile(user));
        }
        // Future: else if ("VENDOR".equals(role)) { create VendorProfile similarly }

        return mapToDTO(userRepository.findByUserId(userId).orElseThrow());
    }

    @Transactional
    public AuthResponse login(String phone, String password) {
        loginAttemptService.checkNotLocked(phone);

        User user = userRepository.findByPhone(phone)
                .orElseThrow(() -> {
                    loginAttemptService.recordFailure(phone);
                    return new BadCredentialsException("Invalid phone or password");
                });

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new AccountDisabledException("This account has been disabled");
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            loginAttemptService.recordFailure(phone);
            throw new BadCredentialsException("Invalid phone or password");
        }

        loginAttemptService.recordSuccess(phone);

        String token = loginService.start(user);
        List<RoleProfileStatusDTO> profileStatus = profileCompletionService.getStatusForUser(user);

        SignupResponseDTO userDTO = mapToDTO(user);
        farmerRepository.findByUser_UserId(user.getUserId())
                .ifPresent(farmer -> userDTO.setLegacyFarmerId(farmer.getId()));

        return new AuthResponse(token, userDTO, profileStatus);
    }

    private User requireUser(UUID userId) {
        return userRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Transactional
    public SignupResponseDTO getMyAccount(UUID userId) {
        return mapToDTO(requireUser(userId));
    }

    @Transactional
    public SignupResponseDTO updateMyAccount(UUID userId, AccountUpdateDTO dto) {
        User user = requireUser(userId);
        String name = dto.getUsername().trim();
        String email = dto.getEmail().trim();

        if (!email.equals(user.getEmail())) {
            // Changing only upper and lower case finds the user's own row, which is fine
            boolean taken = userRepository.findByEmail(email)
                    .filter(other -> !other.getUserId().equals(userId))
                    .isPresent();
            if (taken) {
                throw new DuplicateResourceException("This email is already registered");
            }
            user.setEmail(email);
            user.setIsEmailVerified(false);
        }
        user.setUsername(name);
        // The farmer has a copy of the name
        farmerRepository.findByUser_UserId(userId).ifPresent(farmer -> farmer.setName(name));
        return mapToDTO(user);
    }

    // Wrong passwords count towards the same lock as failed logins
    private void checkPassword(User user, String password) {
        loginAttemptService.checkNotLocked(user.getPhone());
        if (!passwordEncoder.matches(password, user.getPassword())) {
            loginAttemptService.recordFailure(user.getPhone());
            throw new BadCredentialsException("Current password is wrong");
        }
    }

    // Stops the login and keeps every record, so it can be undone by setting is_active again
    @Transactional
    public void closeAccount(UUID userId, String password) {
        User user = requireUser(userId);
        checkPassword(user, password);
        user.setIsActive(false);
    }

    /** Ends all logins of the user. The phone that changed the password goes on with the returned one. */
    @Transactional
    public String changePassword(UUID userId, PasswordChangeDTO dto, UUID loginId) {
        User user = requireUser(userId);
        checkPassword(user, dto.getCurrentPassword());
        if (dto.getNewPassword().equals(dto.getCurrentPassword())) {
            throw new DuplicateResourceException("Please choose a password you are not using now");
        }
        loginAttemptService.recordSuccess(user.getPhone());
        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        user.setPasswordChangedAt(Instant.now());
        return loginService.renew(userId, loginId);
    }

    public List<SignupResponseDTO> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public SignupResponseDTO getUserById(UUID id) {
        return mapToDTO(requireUser(id));
    }

    // Replaces old single-role update: now adds a role rather than overwriting
    public SignupResponseDTO addUserRole(UUID id, String newRole) {
        User user = findUserByUuid(id);
        assignRole(user, newRole.toUpperCase());
        return mapToDTO(user);
    }

    public void deleteUser(UUID id) {
        User user = findUserByUuid(id); // throws with clear message if missing
        userRepository.deleteById(user.getUserId());
    }
}