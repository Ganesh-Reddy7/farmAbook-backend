package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.identity.dto.PhotoDTO;
import com.farmabook.farmAbook.identity.entity.UserPhoto;
import com.farmabook.farmAbook.identity.repository.UserPhotoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserPhotoService {

    private final UserPhotoRepository photoRepository;

    public UserPhotoService(UserPhotoRepository photoRepository) {
        this.photoRepository = photoRepository;
    }

    /** Null when the user has no photo. */
    @Transactional(readOnly = true)
    public PhotoDTO getPhoto(UUID userId) {
        return photoRepository.findById(userId)
                .map(photo -> new PhotoDTO(Base64Image.encode(photo.getImage())))
                .orElse(null);
    }

    /** Returns false when the text is not a JPEG or PNG picture. */
    @Transactional
    public boolean savePhoto(UUID userId, String base64) {
        byte[] image = Base64Image.decode(base64).orElse(null);
        if (image == null) return false;
        UserPhoto photo = photoRepository.findById(userId).orElseGet(UserPhoto::new);
        photo.setUserId(userId);
        photo.setImage(image);
        photoRepository.save(photo);
        return true;
    }

    @Transactional
    public void deletePhoto(UUID userId) {
        photoRepository.findById(userId).ifPresent(photoRepository::delete);
    }
}
