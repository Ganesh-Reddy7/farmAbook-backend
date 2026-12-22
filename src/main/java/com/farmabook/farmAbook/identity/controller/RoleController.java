package com.farmabook.farmAbook.identity.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.identity.dto.RoleOptionDTO;
import com.farmabook.farmAbook.identity.service.RoleService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    // Public — used by the signup screen
    @GetMapping
    public ResponseEntity<ApiResponse<List<RoleOptionDTO>>> getSignupRoles() {
        return ApiResponseUtil.success("Roles fetched successfully", roleService.getSignupRoles());
    }
}
