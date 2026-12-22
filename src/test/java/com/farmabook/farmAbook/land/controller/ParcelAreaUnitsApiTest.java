package com.farmabook.farmAbook.land.controller;

import com.farmabook.farmAbook.common.config.SecurityConfig;
import com.farmabook.farmAbook.common.security.JwtAuthenticationFilter;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.land.enums.AreaUnit;
import com.farmabook.farmAbook.land.service.ParcelService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ParcelController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
class ParcelAreaUnitsApiTest {

    @Autowired private MockMvc mvc;
    @MockitoBean private ParcelService parcelService;

    @Test
    void returnsTheUnitCodesToASignedInUser() throws Exception {
        when(parcelService.getAreaUnits("3")).thenReturn(List.of(AreaUnit.ACRE, AreaUnit.KANAL));
        var user = new UsernamePasswordAuthenticationToken(UUID.randomUUID(), null, List.of());
        mvc.perform(get("/api/parcels/area-units").param("stateCode", "3").with(authentication(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response[1]").value("KANAL"));
    }

    @Test
    void needsLogin() throws Exception {
        mvc.perform(get("/api/parcels/area-units").param("stateCode", "3"))
                .andExpect(status().is4xxClientError());
    }
}
