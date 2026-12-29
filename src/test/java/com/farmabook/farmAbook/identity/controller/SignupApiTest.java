package com.farmabook.farmAbook.identity.controller;

import com.farmabook.farmAbook.identity.service.LoginService;
import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.exception.DuplicateResourceException;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.identity.dto.SignupResponseDTO;
import com.farmabook.farmAbook.identity.entity.Role;
import com.farmabook.farmAbook.identity.repository.RoleRepository;
import com.farmabook.farmAbook.identity.service.RoleService;
import com.farmabook.farmAbook.identity.service.UserPhotoService;
import com.farmabook.farmAbook.identity.service.UserService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({RoleController.class, UserController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class, RoleService.class})
class SignupApiTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private RoleRepository roleRepository;
    @MockitoBean private UserService userService;
    @MockitoBean private LoginService loginService;
    @MockitoBean private UserPhotoService userPhotoService;

    @Test
    void rolesArePublicAndMatchTheAppContract() throws Exception {
        Role farmer = new Role();
        farmer.setRoleId(UUID.randomUUID());
        farmer.setName("FARMER");
        when(roleRepository.findByNameNotInOrderByIdAsc(Role.STAFF)).thenReturn(List.of(farmer));

        mockMvc.perform(get("/api/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value(true))
                .andExpect(jsonPath("$.response[0].roleName").value("FARMER"))
                .andExpect(jsonPath("$.response[0].roleUUID").value(farmer.getRoleId().toString()));
    }

    @Test
    void onlyReadingRolesIsPublic() throws Exception {
        mockMvc.perform(post("/api/roles")).andExpect(status().isForbidden());
    }

    @Test
    void registerRejectsShortPassword() throws Exception {
        mockMvc.perform(register("short12"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
        verify(userService, never()).createUser(any());
    }

    @Test
    void registerAcceptsValidRequest() throws Exception {
        when(userService.createUser(any())).thenReturn(new SignupResponseDTO());
        mockMvc.perform(register("longer-1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value(true));
    }

    @Test
    void registerSaysWhenThePhoneIsTaken() throws Exception {
        when(userService.createUser(any()))
                .thenThrow(new DuplicateResourceException("This mobile number is already registered"));
        mockMvc.perform(register("longer-1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.result").value(false))
                .andExpect(jsonPath("$.message").value("This mobile number is already registered"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder register(String password) {
        return post("/api/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"Test Farmer","phone":"9000000000","email":"farmer@example.com",
                         "password":"%s","roleType":"FARMER"}
                        """.formatted(password));
    }
}
