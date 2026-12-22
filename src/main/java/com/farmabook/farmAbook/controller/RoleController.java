package com.farmabook.farmAbook.controller;

import com.farmabook.farmAbook.dto.ApiResponse;
import com.farmabook.farmAbook.dto.RoleOptionDTO;
import com.farmabook.farmAbook.service.RoleService;
import com.farmabook.farmAbook.util.ApiResponseUtil;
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
