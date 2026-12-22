package com.farmabook.farmAbook.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class RoleOptionDTO {
    private UUID roleUUID;
    private String roleName;
}
