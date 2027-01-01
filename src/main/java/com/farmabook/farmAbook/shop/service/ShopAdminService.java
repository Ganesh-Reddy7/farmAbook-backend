package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.shop.dto.LicenceDecisionDTO;
import com.farmabook.farmAbook.shop.dto.LicenceReviewDTO;
import com.farmabook.farmAbook.shop.dto.ProductDecisionDTO;
import com.farmabook.farmAbook.shop.dto.ReportedProductDTO;
import com.farmabook.farmAbook.shop.dto.ShopPictureDTO;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopLicence;
import com.farmabook.farmAbook.shop.entity.ShopProduct;
import com.farmabook.farmAbook.shop.entity.ShopReport;
import com.farmabook.farmAbook.shop.enums.LicenceStatus;
import com.farmabook.farmAbook.shop.enums.ProductDecision;
import com.farmabook.farmAbook.shop.enums.ProductStatus;
import com.farmabook.farmAbook.shop.enums.ShopEventType;
import com.farmabook.farmAbook.shop.repository.ShopLicenceDocumentRepository;
import com.farmabook.farmAbook.shop.repository.ShopLicenceRepository;
import com.farmabook.farmAbook.shop.repository.ShopProductRepository;
import com.farmabook.farmAbook.shop.repository.ShopReportRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Admins check licences and look at products that farmers reported. */
@Service
public class ShopAdminService {

    private static final int PAGE = 20;

    private final ShopLicenceRepository licenceRepository;
    private final ShopLicenceDocumentRepository documentRepository;
    private final ShopProductRepository productRepository;
    private final ShopReportRepository reportRepository;
    private final ShopLock shopLock;
    private final ShopMapper mapper;
    private final ShopNotices notices;

    public ShopAdminService(ShopLicenceRepository licenceRepository, ShopLicenceDocumentRepository documentRepository,
                            ShopProductRepository productRepository, ShopReportRepository reportRepository,
                            ShopLock shopLock, ShopMapper mapper, ShopNotices notices) {
        this.licenceRepository = licenceRepository;
        this.documentRepository = documentRepository;
        this.productRepository = productRepository;
        this.reportRepository = reportRepository;
        this.shopLock = shopLock;
        this.mapper = mapper;
        this.notices = notices;
    }

    @Transactional(readOnly = true)
    public PageDTO<LicenceReviewDTO> getLicences(LicenceStatus status, int page) {
        return PageDTO.of(licenceRepository.findByStatusOrderBySubmittedAtAsc(status, PageRequest.of(page, PAGE)), l -> {
            Shop s = l.getShop();
            return new LicenceReviewDTO(l.getId(), l.getType().getName().text(), l.getNumber(), l.getValidUntil(),
                    l.getStatus(), l.getStatusNote(), l.getSubmittedAt(), s.getName(), s.getPhone(), s.getPlace(),
                    ShopMapper.region(s.getPincode()));
        });
    }

    @Transactional(readOnly = true)
    public ShopPictureDTO getDocument(UUID licenceId) {
        return documentRepository.findById(licenceId).map(d -> new ShopPictureDTO(Base64Image.encode(d.getImage())))
                .orElseThrow(() -> new ResourceNotFoundException("Document not found"));
    }

    /** The photo of the document is deleted with the decision. */
    @Transactional
    public void decide(UUID licenceId, LicenceDecisionDTO dto) {
        ShopLicence licence = shopLock.lockLicence(licenceId);
        LicenceStatus before = licence.getStatus();
        boolean fits = switch (dto.status()) {
            case APPROVED -> before == LicenceStatus.PENDING || before == LicenceStatus.STOPPED;
            case REJECTED -> before == LicenceStatus.PENDING;
            case STOPPED -> before == LicenceStatus.APPROVED;
            case PENDING -> false;
        };
        if (!fits) throw new BusinessRuleException("This licence has changed in the meantime");
        String note = ShopMapper.trimmed(dto.note());
        boolean approved = dto.status() == LicenceStatus.APPROVED;
        if (!approved && note == null) throw new BusinessRuleException("Please give a reason");
        licence.setStatus(dto.status());
        licence.setStatusNote(approved ? null : note);
        if (approved) {
            licence.setActiveUntil(licence.getValidUntil() == null ? ShopLicence.NO_END : licence.getValidUntil());
        } else if (dto.status() == LicenceStatus.STOPPED) {
            licence.setActiveUntil(null);
        }
        documentRepository.deleteById(licenceId);
        notices.aboutLicence(switch (dto.status()) {
            case APPROVED -> ShopEventType.LICENCE_APPROVED;
            case REJECTED -> ShopEventType.LICENCE_REJECTED;
            default -> ShopEventType.LICENCE_STOPPED;
        }, licence);
    }

    /** Tells the owner once that a licence ends soon. */
    @Transactional
    public void remindOfEnd(UUID licenceId) {
        ShopLicence licence = shopLock.lockLicence(licenceId);
        if (licence.getValidUntil() == null || licence.getValidUntil().equals(licence.getEndTold())) return;
        licence.setEndTold(licence.getValidUntil());
        notices.aboutLicence(ShopEventType.LICENCE_ENDS, licence);
    }

    @Transactional(readOnly = true)
    public PageDTO<ReportedProductDTO> getProducts(boolean removed, int page) {
        Pageable pageable = PageRequest.of(page, PAGE, removed ? Sort.unsorted() : Sort.by("updatedAt", "id"));
        Page<ShopProduct> products = removed
                ? productRepository.findByStatusOrderByUpdatedAtDesc(ProductStatus.REMOVED, pageable)
                : productRepository.findReported(pageable);
        Map<UUID, List<ShopReport>> reports = reportRepository.findByProductIdInAndIsHandledFalseOrderByCreatedAt(
                products.map(ShopProduct::getId).getContent()).stream().collect(Collectors.groupingBy(ShopReport::getProductId));
        return PageDTO.of(products, p -> new ReportedProductDTO(mapper.toCard(p, null), p.getShop().getPhone(),
                p.getStatusNote(), reports.getOrDefault(p.getId(), List.of()).stream()
                .map(r -> new ReportedProductDTO.Report(r.getReason(), r.getNote(), r.getCreatedAt())).toList()));
    }

    /** Orders of a removed product go on, as the shop and the farmer agreed on them. */
    @Transactional
    public void decideProduct(UUID productId, ProductDecisionDTO dto) {
        ShopProduct product = shopLock.lockProduct(productId);
        boolean removed = product.getStatus() == ProductStatus.REMOVED;
        if (removed != (dto.decision() == ProductDecision.RESTORE)) {
            throw new BusinessRuleException("This product has changed in the meantime");
        }
        String note = ShopMapper.trimmed(dto.note());
        switch (dto.decision()) {
            case KEEP -> { }
            case REMOVE -> {
                if (note == null) throw new BusinessRuleException("Please give a reason");
                product.setStatus(ProductStatus.REMOVED);
                product.setStatusNote(note);
                notices.aboutProduct(ShopEventType.PRODUCT_REMOVED, product);
            }
            case RESTORE -> {
                product.setStatus(ProductStatus.ACTIVE);
                product.setStatusNote(null);
                notices.aboutProduct(ShopEventType.PRODUCT_RESTORED, product);
            }
        }
        reportRepository.markHandled(productId);
    }
}
