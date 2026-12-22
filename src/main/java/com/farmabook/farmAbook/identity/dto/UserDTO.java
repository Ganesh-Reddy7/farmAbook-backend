package com.farmabook.farmAbook.identity.dto;

import lombok.Data;

import java.util.Set;
import java.util.UUID;

@Data
public class UserDTO {
    private String username;
    private String phone;
    private UUID userId;
    private String email;
    private String password;  // needed for registration
    private Set<String> roles;   // replaces single "role" String
}
