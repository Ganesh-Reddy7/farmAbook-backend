package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.shop.dto.EnquiryAnswerDTO;
import com.farmabook.farmAbook.shop.dto.EnquiryDTO;
import com.farmabook.farmAbook.shop.dto.EnquiryOrderDTO;
import com.farmabook.farmAbook.shop.dto.EnquiryRequestDTO;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopEnquiry;
import com.farmabook.farmAbook.shop.entity.ShopProduct;
import com.farmabook.farmAbook.shop.enums.EnquiryStatus;
import com.farmabook.farmAbook.shop.enums.ShopEventType;
import com.farmabook.farmAbook.shop.enums.ShopSide;
import com.farmabook.farmAbook.shop.repository.ShopEnquiryRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Farmers ask for the price of a machine, the shop answers, and the farmer can order at that price. */
@Service
public class ShopEnquiryService {

    static final int DAYS_TO_ANSWER = 7;
    private static final int LONGEST_OFFER = 90;
    private static final int MOST_OPEN = 10;
    private static final int PAGE = 20;
    private static final List<EnquiryStatus> GOING_ON = List.of(EnquiryStatus.OPEN, EnquiryStatus.ANSWERED);
    private static final String CHANGED = "This enquiry has changed in the meantime";

    private final ShopEnquiryRepository enquiryRepository;
    private final ShopOrderService orderService;
    private final ProductService productService;
    private final ShopLicences licences;
    private final ShopLock shopLock;
    private final ShopMapper mapper;
    private final ShopNotices notices;
    private final FarmerAccessService farmerAccessService;

    public ShopEnquiryService(ShopEnquiryRepository enquiryRepository, ShopOrderService orderService,
                              ProductService productService, ShopLicences licences, ShopLock shopLock, ShopMapper mapper,
                              ShopNotices notices, FarmerAccessService farmerAccessService) {
        this.enquiryRepository = enquiryRepository;
        this.orderService = orderService;
        this.productService = productService;
        this.licences = licences;
        this.shopLock = shopLock;
        this.mapper = mapper;
        this.notices = notices;
        this.farmerAccessService = farmerAccessService;
    }

    /** The latest first. */
    @Transactional(readOnly = true)
    public PageDTO<EnquiryDTO> getMine(UUID userId, ShopSide side, List<EnquiryStatus> status, int page) {
        List<EnquiryStatus> wanted = status == null || status.isEmpty() ? List.of(EnquiryStatus.values()) : status;
        Pageable pageable = PageRequest.of(page, PAGE, Sort.by(Sort.Direction.DESC, "enquiryNo"));
        return PageDTO.of(side == ShopSide.FARMER
                ? enquiryRepository.findByFarmerIdAndStatusIn(userId, wanted, pageable)
                : enquiryRepository.findByProduct_Shop_OwnerIdAndStatusIn(userId, wanted, pageable), e -> toDTO(e, side));
    }

    @Transactional(readOnly = true)
    public EnquiryDTO getOne(UUID userId, UUID enquiryId) {
        ShopEnquiry enquiry = enquiryRepository.findById(enquiryId)
                .orElseThrow(() -> new ResourceNotFoundException("Enquiry not found"));
        return toDTO(enquiry, sideOf(userId, enquiry));
    }

    /** Answers with the id of the new enquiry. */
    @Transactional
    public UUID ask(UUID userId, UUID productId, EnquiryRequestDTO dto) {
        User farmer = farmerAccessService.requireFarmer(userId).getUser();
        ShopProduct product = shopLock.lockProduct(productId);
        if (product.getShop().getOwnerId().equals(userId)) throw new BusinessRuleException("This is your own shop");
        boolean licensed = ShopLicences.covers(licences.activeOf(product.getShop().getId()), product.getCategory());
        if (!product.getCategory().getByEnquiry() || !productService.isOrderable(product, licensed)) {
            throw new BusinessRuleException("This product cannot be ordered now");
        }
        if (enquiryRepository.existsByProduct_IdAndFarmerIdAndStatusIn(productId, userId, GOING_ON)) {
            throw new BusinessRuleException("You already asked for this price");
        }
        if (enquiryRepository.countByFarmerIdAndStatus(userId, EnquiryStatus.OPEN) >= MOST_OPEN) {
            throw new BusinessRuleException("You have too many open requests");
        }
        ShopEnquiry enquiry = new ShopEnquiry();
        enquiry.setEnquiryNo(enquiryRepository.nextNumber());
        enquiry.setProduct(product);
        enquiry.setFarmerId(userId);
        enquiry.setFarmerName(farmer.getUsername());
        enquiry.setFarmerPhone(farmer.getPhone());
        enquiry.setQuantity(dto.quantity());
        enquiry.setNeedsLoan(dto.needsLoan());
        enquiry.setGivesOld(dto.givesOld());
        enquiry.setMessage(ShopMapper.trimmed(dto.message()));
        enquiryRepository.save(enquiry);
        notices.toShop(ShopEventType.ENQUIRED, enquiry);
        return enquiry.getId();
    }

    /** The shop can answer again with a better price until the farmer has ordered. */
    @Transactional
    public void answer(UUID userId, UUID enquiryId, EnquiryAnswerDTO dto) {
        ShopEnquiry enquiry = lockAs(ShopSide.SHOP, userId, enquiryId, GOING_ON);
        LocalDate today = ShopClock.today();
        if (dto.validUntil().isBefore(today) || dto.validUntil().isAfter(today.plusDays(LONGEST_OFFER))) {
            throw new BusinessRuleException("Please choose other days");
        }
        BigDecimal mrp = enquiry.getProduct().getMrp();
        if (mrp != null && dto.price().compareTo(mrp) > 0) {
            throw new BusinessRuleException("The price must not be higher than the MRP");
        }
        enquiry.setPrice(dto.price());
        enquiry.setValidUntil(dto.validUntil());
        enquiry.setAnswer(ShopMapper.trimmed(dto.answer()));
        enquiry.setStatus(EnquiryStatus.ANSWERED);
        notices.toFarmer(ShopEventType.ANSWERED, enquiry);
    }

    /** Answers with the id of the new order. */
    @Transactional
    public UUID order(UUID userId, UUID enquiryId, EnquiryOrderDTO dto) {
        ShopEnquiry enquiry = lockAs(ShopSide.FARMER, userId, enquiryId, List.of(EnquiryStatus.ANSWERED));
        if (enquiry.getValidUntil().isBefore(ShopClock.today())) throw new BusinessRuleException(CHANGED);
        UUID orderId = orderService.orderAnswered(enquiry, dto);
        enquiry.setStatus(EnquiryStatus.ORDERED);
        return orderId;
    }

    @Transactional
    public void close(UUID userId, UUID enquiryId) {
        ShopEnquiry enquiry = shopLock.lockEnquiry(enquiryId);
        ShopSide side = sideOf(userId, enquiry);
        if (!GOING_ON.contains(enquiry.getStatus())) throw new BusinessRuleException(CHANGED);
        enquiry.setStatus(EnquiryStatus.CLOSED);
        if (side == ShopSide.FARMER) notices.toShop(ShopEventType.ENQUIRY_CLOSED, enquiry);
        else notices.toFarmer(ShopEventType.ENQUIRY_CLOSED, enquiry);
    }

    /** For the job: nobody answered, or the farmer did not order in time. */
    @Transactional
    public void expire(UUID enquiryId) {
        ShopEnquiry enquiry = shopLock.lockEnquiry(enquiryId);
        boolean over = switch (enquiry.getStatus()) {
            case OPEN -> enquiry.getCreatedAt().isBefore(LocalDateTime.now().minusDays(DAYS_TO_ANSWER));
            case ANSWERED -> enquiry.getValidUntil().isBefore(ShopClock.today());
            default -> false;
        };
        if (!over) return;
        enquiry.setStatus(EnquiryStatus.EXPIRED);
        notices.toFarmer(ShopEventType.ENQUIRY_EXPIRED, enquiry);
    }

    private ShopEnquiry lockAs(ShopSide side, UUID userId, UUID enquiryId, List<EnquiryStatus> allowed) {
        ShopEnquiry enquiry = shopLock.lockEnquiry(enquiryId);
        if (sideOf(userId, enquiry) != side) throw new ResourceNotFoundException("Enquiry not found");
        if (!allowed.contains(enquiry.getStatus())) throw new BusinessRuleException(CHANGED);
        return enquiry;
    }

    private static ShopSide sideOf(UUID userId, ShopEnquiry enquiry) {
        if (enquiry.getFarmerId().equals(userId)) return ShopSide.FARMER;
        if (enquiry.getProduct().getShop().getOwnerId().equals(userId)) return ShopSide.SHOP;
        throw new ResourceNotFoundException("Enquiry not found");
    }

    private EnquiryDTO toDTO(ShopEnquiry e, ShopSide side) {
        Shop shop = e.getProduct().getShop();
        boolean seller = side == ShopSide.SHOP;
        return new EnquiryDTO(e.getId(), e.getEnquiryNo(), side, seller ? e.getFarmerName() : shop.getName(),
                seller ? e.getFarmerPhone() : shop.getPhone(), mapper.toCard(e.getProduct(), null), e.getQuantity(),
                e.getNeedsLoan(), e.getGivesOld(), e.getMessage(), e.getPrice(), e.getValidUntil(), e.getAnswer(),
                e.getStatus(), e.getCreatedAt());
    }
}
