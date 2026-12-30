package com.farmabook.farmAbook.booking.service;

import com.farmabook.farmAbook.booking.dto.DocumentDTO;
import com.farmabook.farmAbook.booking.dto.OfferingDecisionDTO;
import com.farmabook.farmAbook.booking.dto.OfferingReviewDTO;
import com.farmabook.farmAbook.booking.dto.PageDTO;
import com.farmabook.farmAbook.booking.entity.ServiceOffering;
import com.farmabook.farmAbook.booking.entity.ServiceProvider;
import com.farmabook.farmAbook.booking.entity.ServiceWork;
import com.farmabook.farmAbook.booking.enums.OfferingStatus;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;
import com.farmabook.farmAbook.booking.repository.ServiceDocumentRepository;
import com.farmabook.farmAbook.booking.repository.ServiceOfferingRepository;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/** Admins decide which services farmers see. */
@Service
public class ServiceAdminService {

    private final ServiceOfferingRepository offeringRepository;
    private final OfferingLock offeringLock;
    private final ServiceDocumentRepository documentRepository;
    private final ServiceCatalog catalog;
    private final ServiceNotices notices;

    public ServiceAdminService(ServiceOfferingRepository offeringRepository, OfferingLock offeringLock,
                               ServiceDocumentRepository documentRepository, ServiceCatalog catalog, ServiceNotices notices) {
        this.offeringRepository = offeringRepository;
        this.offeringLock = offeringLock;
        this.documentRepository = documentRepository;
        this.catalog = catalog;
        this.notices = notices;
    }

    @Transactional(readOnly = true)
    public PageDTO<OfferingReviewDTO> getOfferings(OfferingStatus status, int page) {
        Map<String, ServiceWork> works = catalog.works();
        return PageDTO.of(offeringRepository.findByStatusOrderBySubmittedAtAsc(status, PageRequest.of(page, 20)), o -> {
            ServiceProvider p = o.getProvider();
            return new OfferingReviewDTO(o.getId(), o.getType().getCode(), o.getType().getName().text(),
                    o.getType().getLicence().text(), o.getLicenceNumber(), p.getName(), p.getPhone(), p.getAbout(),
                    p.getBase().getPincode(), p.getBase().getPlace(), p.getBase().getDistrict(), p.getRadiusKm(),
                    o.getMachines(), ServiceCatalog.pricesOf(o, works), o.getStatus(), o.getStatusNote(),
                    o.getJobsDone(), o.getSubmittedAt());
        });
    }

    @Transactional(readOnly = true)
    public DocumentDTO getDocument(UUID offeringId) {
        return documentRepository.findById(offeringId).map(d -> new DocumentDTO(Base64Image.encode(d.getImage())))
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
    }

    /** The photo of the document is deleted with the decision. */
    @Transactional
    public void decide(UUID offeringId, OfferingDecisionDTO dto) {
        ServiceOffering offering = offeringLock.lock(offeringId);
        boolean fits = switch (dto.status()) {
            case APPROVED -> offering.getStatus() == OfferingStatus.PENDING || offering.getStatus() == OfferingStatus.STOPPED;
            case REJECTED -> offering.getStatus() == OfferingStatus.PENDING;
            case STOPPED -> offering.getStatus() == OfferingStatus.APPROVED;
            case PENDING -> false;
        };
        if (!fits) throw new BusinessRuleException("This service has changed in the meantime");
        boolean approved = dto.status() == OfferingStatus.APPROVED;
        if (!approved && (dto.note() == null || dto.note().isBlank())) {
            throw new BusinessRuleException("Please give a reason");
        }
        offering.setStatus(dto.status());
        offering.setStatusNote(approved ? null : dto.note().trim());
        documentRepository.deleteById(offeringId);
        notices.aboutService(switch (dto.status()) {
            case APPROVED -> ServiceEventType.SERVICE_APPROVED;
            case REJECTED -> ServiceEventType.SERVICE_REJECTED;
            default -> ServiceEventType.SERVICE_STOPPED;
        }, offering);
    }
}
