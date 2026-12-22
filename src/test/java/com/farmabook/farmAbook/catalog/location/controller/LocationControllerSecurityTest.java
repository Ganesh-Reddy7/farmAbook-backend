package com.farmabook.farmAbook.catalog.location.controller;

import com.farmabook.farmAbook.catalog.location.service.LocationService;
import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LocationController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
class LocationControllerSecurityTest {

    private static final String REFRESH_URL = "/api/locations/admin/locations/refresh-cache";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @MockitoBean private LocationService locationService;

    @Test
    void refreshCacheRejectsAnonymous() throws Exception {
        mockMvc.perform(post(REFRESH_URL)).andExpect(status().isForbidden());
        verify(locationService, never()).evictAllLocationCaches();
    }

    @Test
    void refreshCacheRejectsFarmer() throws Exception {
        mockMvc.perform(post(REFRESH_URL).header("Authorization", bearer("FARMER")))
                .andExpect(status().isForbidden());
        verify(locationService, never()).evictAllLocationCaches();
    }

    @Test
    void refreshCacheAllowsAdmin() throws Exception {
        mockMvc.perform(post(REFRESH_URL).header("Authorization", bearer("ADMIN")))
                .andExpect(status().isNoContent());
        verify(locationService).evictAllLocationCaches();
    }

    @Test
    void statesRemainPublic() throws Exception {
        mockMvc.perform(get("/api/locations/states")).andExpect(status().isOk());
    }

    private String bearer(String role) {
        return "Bearer " + jwtUtil.generateToken(UUID.randomUUID().toString(), Set.of(role), 5);
    }
}
