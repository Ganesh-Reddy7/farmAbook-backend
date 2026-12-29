package com.farmabook.farmAbook.farmer.controller;

import com.farmabook.farmAbook.identity.repository.EndedLoginRepository;
import com.farmabook.farmAbook.identity.service.LoginService;
import com.farmabook.farmAbook.catalog.location.entity.District;
import com.farmabook.farmAbook.catalog.location.entity.State;
import com.farmabook.farmAbook.catalog.location.entity.SubDistrict;
import com.farmabook.farmAbook.catalog.location.entity.Village;
import com.farmabook.farmAbook.catalog.location.repository.VillageRepository;
import com.farmabook.farmAbook.common.config.SecurityBeans;
import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.farmer.entity.Farmer;
import com.farmabook.farmAbook.farmer.repository.FarmerRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.farmer.service.FarmerProfileCalculator;
import com.farmabook.farmAbook.farmer.service.FarmerService;
import com.farmabook.farmAbook.identity.controller.UserController;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.RoleRepository;
import com.farmabook.farmAbook.identity.entity.UserPhoto;
import com.farmabook.farmAbook.identity.repository.UserPhotoRepository;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.identity.repository.UserRoleRepository;
import com.farmabook.farmAbook.identity.service.LoginAttemptService;
import com.farmabook.farmAbook.identity.service.ProfileCompletionService;
import com.farmabook.farmAbook.identity.service.UserPhotoService;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.land.repository.ParcelRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A user reads and changes their own account, password and farmer details. */
@WebMvcTest({UserController.class, FarmerController.class})
@Import({SecurityConfig.class, SecurityBeans.class, JwtAuthenticationFilter.class, JwtUtil.class,
        UserService.class, LoginService.class, UserPhotoService.class, FarmerService.class, FarmerProfileCalculator.class,
        FarmerAccessService.class})
class MyProfileApiTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID VILLAGE = UUID.randomUUID();
    private static final String PASSWORD = "old-password";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private PasswordEncoder passwordEncoder;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private EndedLoginRepository endedLoginRepository;
    @MockitoBean private UserPhotoRepository photoRepository;
    @MockitoBean private FarmerRepository farmerRepository;
    @MockitoBean private RoleRepository roleRepository;
    @MockitoBean private UserRoleRepository userRoleRepository;
    @MockitoBean private LoginAttemptService loginAttemptService;
    @MockitoBean private ProfileCompletionService profileCompletionService;
    @MockitoBean private VillageRepository villageRepository;
    @MockitoBean private ParcelRepository parcelRepository;

    private User user;
    private Farmer farmer;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setUserId(ME);
        user.setUsername("Ramesh");
        user.setPhone("9000000000");
        user.setEmail("ramesh@example.com");
        user.setIsEmailVerified(true);
        user.setPassword(passwordEncoder.encode(PASSWORD));
        farmer = new Farmer();
        farmer.setId(1L);
        farmer.setName("Ramesh");
        farmer.setPhoneNumber("9000000000");
        farmer.setAadhaarNumber("123412341234");
        when(userRepository.findByUserId(ME)).thenReturn(Optional.of(user));
        when(farmerRepository.findByUser_UserId(ME)).thenReturn(Optional.of(farmer));
        when(farmerRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private ResultActions send(HttpMethod method, String path, String body) throws Exception {
        return mockMvc.perform(request(method, path)
                .header("Authorization", "Bearer " + jwtUtil.generateToken(ME.toString(), Set.of("FARMER"), 5))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions changePassword(String current, String next) throws Exception {
        return send(HttpMethod.POST, "/api/users/me/password",
                "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next));
    }

    @ParameterizedTest
    @CsvSource({"GET,/api/users/me", "PATCH,/api/users/me", "POST,/api/users/me/password",
            "POST,/api/users/me/close",
            "GET,/api/users/me/photo", "PUT,/api/users/me/photo", "DELETE,/api/users/me/photo",
            "GET,/api/farmers/me", "PATCH,/api/farmers/me"})
    void needsLogin(String method, String path) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), path)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void accountNeverContainsThePassword() throws Exception {
        send(HttpMethod.GET, "/api/users/me", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response.username").value("Ramesh"))
                .andExpect(jsonPath("$.response.password").doesNotExist());
    }

    @Test
    void changesNameAndEmail() throws Exception {
        send(HttpMethod.PATCH, "/api/users/me", "{\"username\":\" Ramesh K \",\"email\":\"new@example.com\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response.username").value("Ramesh K"))
                .andExpect(jsonPath("$.response.isEmailVerified").value(false));
        assertThat(farmer.getName()).isEqualTo("Ramesh K");
        assertThat(user.getEmail()).isEqualTo("new@example.com");
    }

    @Test
    void sameEmailStaysVerified() throws Exception {
        send(HttpMethod.PATCH, "/api/users/me", "{\"username\":\"R\",\"email\":\"ramesh@example.com\"}")
                .andExpect(jsonPath("$.response.isEmailVerified").value(true));
    }

    @Test
    void refusesAnEmailOfSomeoneElse() throws Exception {
        User other = new User();
        other.setUserId(UUID.randomUUID());
        when(userRepository.findByEmail("taken@example.com")).thenReturn(Optional.of(other));
        send(HttpMethod.PATCH, "/api/users/me", "{\"username\":\"New\",\"email\":\"taken@example.com\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This email is already registered"));
        assertThat(user.getUsername()).isEqualTo("Ramesh");
    }

    @Test
    void changesThePassword() throws Exception {
        changePassword(PASSWORD, "new-password").andExpect(status().isOk())
                .andExpect(jsonPath("$.response.token").isNotEmpty());
        assertThat(passwordEncoder.matches("new-password", user.getPassword())).isTrue();
        assertThat(user.getPasswordChangedAt()).isNotNull();
    }

    @Test
    void wrongCurrentPasswordChangesNothingAndCounts() throws Exception {
        String before = user.getPassword();
        changePassword("not-this-one", "new-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("INVALID_CREDENTIALS"));
        assertThat(user.getPassword()).isEqualTo(before);
        verify(loginAttemptService).recordFailure("9000000000");
    }

    @Test
    void newPasswordMustBeLongEnoughAndDifferent() throws Exception {
        changePassword(PASSWORD, "short").andExpect(status().isBadRequest());
        changePassword(PASSWORD, PASSWORD).andExpect(status().isConflict());
    }

    @Test
    void closingNeedsThePasswordAndKeepsTheUser() throws Exception {
        send(HttpMethod.POST, "/api/users/me/close", "{\"password\":\"wrong\"}")
                .andExpect(status().isUnauthorized());
        assertThat(user.getIsActive()).isTrue();
        send(HttpMethod.POST, "/api/users/me/close", "{\"password\":\"%s\"}".formatted(PASSWORD))
                .andExpect(status().isOk());
        assertThat(user.getIsActive()).isFalse();
        verify(userRepository, never()).delete(any());
    }

    @Test
    void savesAndReturnsAPhoto() throws Exception {
        String jpeg = Base64.getEncoder().encodeToString(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2});
        send(HttpMethod.GET, "/api/users/me/photo", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response").isEmpty());
        send(HttpMethod.PUT, "/api/users/me/photo", "{\"image\":\"%s\"}".formatted(jpeg))
                .andExpect(status().isOk());

        ArgumentCaptor<UserPhoto> saved = ArgumentCaptor.forClass(UserPhoto.class);
        verify(photoRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(ME);
        when(photoRepository.findById(ME)).thenReturn(Optional.of(saved.getValue()));
        send(HttpMethod.GET, "/api/users/me/photo", "")
                .andExpect(jsonPath("$.response.image").value(jpeg));
    }

    @ParameterizedTest
    @ValueSource(strings = {"aGVsbG8gd29ybGQ=", "not base64!", ""})
    void refusesWhatIsNotAPicture(String image) throws Exception {
        send(HttpMethod.PUT, "/api/users/me/photo", "{\"image\":\"%s\"}".formatted(image))
                .andExpect(status().isBadRequest());
        verify(photoRepository, never()).save(any());
    }

    @Test
    void farmerDetailsMaskTheAadhaarNumber() throws Exception {
        String body = send(HttpMethod.GET, "/api/farmers/me", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response.maskedAadhaar").value("XXXX XXXX 1234"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("123412341234");
    }

    @Test
    void updatesOnlyTheFieldsThatWereSent() throws Exception {
        State state = new State();
        state.setNameEn("Telangana");
        District district = new District();
        district.setNameEn("Rangareddy");
        district.setState(state);
        SubDistrict subDistrict = new SubDistrict();
        subDistrict.setNameEn("Shadnagar");
        subDistrict.setDistrict(district);
        Village village = new Village();
        village.setId(VILLAGE);
        village.setNameEn("Kothur");
        village.setSubDistrict(subDistrict);
        when(villageRepository.findById(VILLAGE)).thenReturn(Optional.of(village));

        send(HttpMethod.PATCH, "/api/farmers/me",
                "{\"pincode\":\"509216\",\"gender\":\"FEMALE\",\"villageId\":\"%s\"}".formatted(VILLAGE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response.stateName").value("Telangana"))
                .andExpect(jsonPath("$.response.districtName").value("Rangareddy"))
                // everything except date of birth and farm size: 9 of 11
                .andExpect(jsonPath("$.response.profileSetupPercentage").value(82));
        assertThat(farmer.getAadhaarNumber()).isEqualTo("123412341234");
    }

    @Test
    void refusesAnAadhaarNumberOfSomeoneElse() throws Exception {
        when(farmerRepository.existsByAadhaarNumberAndIdNot("999988887777", 1L)).thenReturn(true);
        send(HttpMethod.PATCH, "/api/farmers/me", "{\"aadhaarNumber\":\"999988887777\"}")
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"pincode\":\"12\"}", "{\"aadhaarNumber\":\"12\"}", "{\"farmSizeInAcres\":0}",
            "{\"dateOfBirth\":\"2999-01-01\"}"})
    void rejectsInvalidDetails(String body) throws Exception {
        send(HttpMethod.PATCH, "/api/farmers/me", body).andExpect(status().isBadRequest());
    }
}
