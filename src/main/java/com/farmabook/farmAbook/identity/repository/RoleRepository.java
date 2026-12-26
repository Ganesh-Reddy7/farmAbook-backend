package com.farmabook.farmAbook.identity.repository;

import com.farmabook.farmAbook.identity.entity.Role;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {
    Optional<Role> findByName(String name);
    List<Role> findByNameNotInOrderByIdAsc(Collection<String> names);
}