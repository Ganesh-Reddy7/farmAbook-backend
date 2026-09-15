package com.farmabook.farmAbook.dto;

import com.farmabook.farmAbook.profilecompletion.dto.RoleProfileStatusDTO;
import lombok.Data;

import java.util.List;

@Data
public class AuthResponse {
    private String token;
    private SignupResponseDTO user;
    private List<RoleProfileStatusDTO> profileStatus; // one entry per role the user holds


    public AuthResponse(String token, SignupResponseDTO user , List<RoleProfileStatusDTO> profileStatus) {
        this.token = token;
        this.user = user;
        this.profileStatus = profileStatus;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public SignupResponseDTO getUser() { return user; }
    public void setUser(SignupResponseDTO user) { this.user = user; }
}
