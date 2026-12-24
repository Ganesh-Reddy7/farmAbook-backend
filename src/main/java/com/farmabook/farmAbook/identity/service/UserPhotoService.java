package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.identity.dto.PhotoDTO;
import com.farmabook.farmAbook.identity.entity.UserPhoto;
import com.farmabook.farmAbook.identity.repository.UserPhotoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Base64;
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
                .map(photo -> new PhotoDTO(Base64.getEncoder().encodeToString(photo.getImage())))
                .orElse(null);
    }

    /** Returns false when the text is not a JPEG or PNG picture. */
    @Transactional
    public boolean savePhoto(UUID userId, String base64) {
        byte[] image;
        try {
            image = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (!isJpeg(image) && !isPng(image)) return false;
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

    private boolean isJpeg(byte[] b) {
        return b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
    }

    private boolean isPng(byte[] b) {
        return b.length > 4 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }
}
