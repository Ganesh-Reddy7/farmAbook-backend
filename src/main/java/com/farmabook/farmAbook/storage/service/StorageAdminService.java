package com.farmabook.farmAbook.storage.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.storage.dto.StorageDecisionDTO;
import com.farmabook.farmAbook.storage.dto.StoragePictureDTO;
import com.farmabook.farmAbook.storage.dto.StorageReviewItemDTO;
import com.farmabook.farmAbook.storage.entity.Storage;
import com.farmabook.farmAbook.storage.enums.StorageEventType;
import com.farmabook.farmAbook.storage.enums.StorageStatus;
import com.farmabook.farmAbook.storage.repository.StorageDocumentRepository;
import com.farmabook.farmAbook.storage.repository.StorageRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Admins decide which storages farmers see. */
@Service
public class StorageAdminService {

    private final StorageRepository storageRepository;
    private final StorageDocumentRepository documentRepository;
    private final StorageLock storageLock;
    private final StorageService storageService;
    private final StorageNotices notices;

    public StorageAdminService(StorageRepository storageRepository, StorageDocumentRepository documentRepository,
                               StorageLock storageLock, StorageService storageService, StorageNotices notices) {
        this.storageRepository = storageRepository;
        this.documentRepository = documentRepository;
        this.storageLock = storageLock;
        this.storageService = storageService;
        this.notices = notices;
    }

    @Transactional(readOnly = true)
    public PageDTO<StorageReviewItemDTO> getStorages(StorageStatus status, int page) {
        return PageDTO.of(storageRepository.findByStatusOrderBySubmittedAtAsc(status, PageRequest.of(page, 20)),
                s -> new StorageReviewItemDTO(storageService.toDetail(s, true, null), s.getType().getLicence().text(),
                        s.getSubmittedAt()));
    }

    @Transactional(readOnly = true)
    public StoragePictureDTO getDocument(UUID storageId) {
        return documentRepository.findById(storageId).map(d -> new StoragePictureDTO(Base64Image.encode(d.getImage())))
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
    }

    /** The photo of the document is deleted with the decision. */
    @Transactional
    public void decide(UUID storageId, StorageDecisionDTO dto) {
        Storage storage = storageLock.lock(storageId);
        boolean fits = switch (dto.status()) {
            case APPROVED -> storage.getStatus() == StorageStatus.PENDING || storage.getStatus() == StorageStatus.STOPPED;
            case REJECTED -> storage.getStatus() == StorageStatus.PENDING;
            case STOPPED -> storage.getStatus() == StorageStatus.APPROVED;
            case PENDING -> false;
        };
        if (!fits) throw new BusinessRuleException("This storage has changed in the meantime");
        String note = StorageMapper.trimmed(dto.note());
        boolean approved = dto.status() == StorageStatus.APPROVED;
        if (!approved && note == null) throw new BusinessRuleException("Please give a reason");
        storage.setStatus(dto.status());
        storage.setStatusNote(approved ? null : note);
        documentRepository.deleteById(storageId);
        notices.aboutStorage(switch (dto.status()) {
            case APPROVED -> StorageEventType.STORAGE_APPROVED;
            case REJECTED -> StorageEventType.STORAGE_REJECTED;
            default -> StorageEventType.STORAGE_STOPPED;
        }, storage);
    }
}
