package com.farmabook.farmAbook.identity.repository;

import com.farmabook.farmAbook.identity.entity.UserPhoto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UserPhotoRepository extends JpaRepository<UserPhoto, UUID> {
}
