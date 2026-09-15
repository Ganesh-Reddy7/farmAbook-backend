package com.farmabook.farmAbook.profilecompletion.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class RoleProfileStatusDTO {
    private String roleType;
    private boolean profileComplete;
    private String incompleteAction; // null if complete; e.g. "COMPLETE_FARMER_PROFILE" if not
}
