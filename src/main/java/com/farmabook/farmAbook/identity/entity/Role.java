package com.farmabook.farmAbook.identity.entity;

import java.util.Locale;
import java.util.Set;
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

    /** Given by an administrator in the database. Nobody can choose them. */
    public static final Set<String> STAFF = Set.of("ADMIN", "QUALITY_INSPECTOR");

    public static boolean isStaff(String name) {
        return name != null && STAFF.contains(name.toUpperCase(Locale.ROOT));
    }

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