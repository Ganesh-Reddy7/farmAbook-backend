package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.common.exception.AccountDisabledException;
import com.farmabook.farmAbook.common.exception.BadCredentialsException;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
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
import com.farmabook.farmAbook.tractor.service.TractorClientService;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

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
    private JwtUtil jwtUtil;
    @Autowired
    private TractorClientService tractorClientService;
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
        if ("ADMIN".equals(requestedRole)) {
            throw new AccessDeniedException("Cannot register with the ADMIN role");
        }

        if (userRepository.existsByPhone(dto.getPhone())) {
            throw new RuntimeException("Phone number already registered: " + dto.getPhone());
        }
        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new RuntimeException("Email already registered: " + dto.getEmail());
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
            Farmer farmer = farmerService.createInitialFarmerProfile(savedUser);
            tractorClientService.ensureSystemClients(farmer, savedUser);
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
            farmerRepository.findByUser_UserId(userId).orElseGet(() -> {
                Farmer farmer = new Farmer();
                farmer.setUser(user);
                farmer.setName(user.getUsername());
                farmer.setPhoneNumber(user.getPhone());
                Farmer saved = farmerRepository.save(farmer);
                tractorClientService.ensureSystemClients(saved, user);
                return saved;
            });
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

        String token = jwtUtil.generateToken(user.getUserId().toString(), user.getRoleNames(), 60);
        List<RoleProfileStatusDTO> profileStatus = profileCompletionService.getStatusForUser(user);

        SignupResponseDTO userDTO = mapToDTO(user);
        farmerRepository.findByUser_UserId(user.getUserId())
                .ifPresent(farmer -> userDTO.setLegacyFarmerId(farmer.getId()));

        return new AuthResponse(token, userDTO, profileStatus);
    }

    public List<SignupResponseDTO> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public SignupResponseDTO getUserById(UUID id) {
        return mapToDTO(findUserByUuid(id));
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