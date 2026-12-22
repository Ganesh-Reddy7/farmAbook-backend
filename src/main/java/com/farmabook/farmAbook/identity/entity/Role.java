package com.farmabook.farmAbook.identity.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@Data
@Entity
@Table(
        name = "roles",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_roles_uuid", columnNames = "role_id"),
                @UniqueConstraint(name = "uk_roles_name", columnNames = "name")
        }
)
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @UuidGenerator
    @Column(name = "role_id", updatable = false, nullable = false, unique = true)
    private UUID roleId;

    @Column(nullable = false, unique = true)
    private String name; // e.g. "FARMER", "ADMIN", "CUSTOMER"
}