package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.identity.dto.RoleOptionDTO;
import com.farmabook.farmAbook.identity.repository.RoleRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class RoleService {

    private final RoleRepository roleRepository;

    public RoleService(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    // Roles a user may pick at signup — ADMIN is never offered
    @Transactional(readOnly = true)
    public List<RoleOptionDTO> getSignupRoles() {
        return roleRepository.findByNameNotOrderByIdAsc("ADMIN")
                .stream()
                .map(role -> new RoleOptionDTO(role.getRoleId(), role.getName()))
                .collect(Collectors.toList());
    }
}
