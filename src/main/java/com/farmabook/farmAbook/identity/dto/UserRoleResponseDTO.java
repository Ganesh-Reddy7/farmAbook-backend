package com.farmabook.farmAbook.identity.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class UserRoleResponseDTO {
    private UUID userRoleId; // the grant record's own id
    private UUID roleId;
    private String roleName;
}