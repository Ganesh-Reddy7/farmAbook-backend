package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.identity.service.UserService;
import com.farmabook.farmAbook.shop.dto.LicenceDTO;
import com.farmabook.farmAbook.shop.dto.LicenceRequestDTO;
import com.farmabook.farmAbook.shop.dto.MyShopDTO;
import com.farmabook.farmAbook.shop.dto.ShopCardDTO;
import com.farmabook.farmAbook.shop.dto.ShopCategoryDTO;
import com.farmabook.farmAbook.shop.dto.ShopDetailDTO;
import com.farmabook.farmAbook.shop.dto.ShopRequestDTO;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopLicence;
import com.farmabook.farmAbook.shop.entity.ShopLicenceDocument;
import com.farmabook.farmAbook.shop.entity.ShopLicenceType;
import com.farmabook.farmAbook.shop.enums.LicenceStatus;
import com.farmabook.farmAbook.shop.repository.ShopCategoryRepository;
import com.farmabook.farmAbook.shop.repository.ShopLicenceDocumentRepository;
import com.farmabook.farmAbook.shop.repository.ShopLicenceRepository;
import com.farmabook.farmAbook.shop.repository.ShopLicenceTypeRepository;
import com.farmabook.farmAbook.shop.repository.ShopRatingRepository;
import com.farmabook.farmAbook.shop.repository.ShopRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Shops and their licences. */
@Service
public class ShopService {

    /** Also given to farmers who open a shop. */
    public static final String ROLE = "SHOP_OWNER";
    private static final int PAGE = 20;

    private final ShopRepository shopRepository;
    private final ShopCategoryRepository categoryRepository;
    private final ShopLicenceTypeRepository licenceTypeRepository;
    private final ShopLicenceRepository licenceRepository;
    private final ShopLicenceDocumentRepository documentRepository;
    private final ShopRatingRepository ratingRepository;
    private final ShopLock shopLock;
    private final PincodeService pincodeService;
    private final UserRepository userRepository;
    private final UserService userService;

    public ShopService(ShopRepository shopRepository, ShopCategoryRepository categoryRepository,
                       ShopLicenceTypeRepository licenceTypeRepository, ShopLicenceRepository licenceRepository,
                       ShopLicenceDocumentRepository documentRepository, ShopRatingRepository ratingRepository,
                       ShopLock shopLock, PincodeService pincodeService, UserRepository userRepository,
                       UserService userService) {
        this.shopRepository = shopRepository;
        this.categoryRepository = categoryRepository;
        this.licenceTypeRepository = licenceTypeRepository;
        this.licenceRepository = licenceRepository;
        this.documentRepository = documentRepository;
        this.ratingRepository = ratingRepository;
        this.shopLock = shopLock;
        this.pincodeService = pincodeService;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<ShopCategoryDTO> getCategories() {
        return categoryRepository.findByIsActiveTrueOrderByPosition().stream()
                .map(c -> new ShopCategoryDTO(c.getCode(), c.getName().text(), c.getLicenceCode(), c.getHasExpiry(),
                        c.getIsPoison(), c.getByEnquiry())).toList();
    }

    /** Shops within so many kilometres that have something to sell, the nearest first. */
    @Transactional
    public PageDTO<ShopCardDTO> search(String pincode, int radius, String category, String text, int page) {
        pincodeService.require(pincode);
        List<ShopRepository.Nearby> found = shopRepository.findNearby(pincode, radius, category,
                ShopMapper.trimmed(text), ShopClock.today(), PAGE + 1, Math.max(page, 0) * PAGE);
        List<ShopRepository.Nearby> shown = found.stream().limit(PAGE).toList();
        Map<UUID, Shop> shops = shopRepository.findByIdIn(shown.stream().map(ShopRepository.Nearby::getId).toList())
                .stream().collect(Collectors.toMap(Shop::getId, Function.identity()));
        return new PageDTO<>(shown.stream().map(n -> ShopMapper.toCard(shops.get(n.getId()),
                (int) Math.round(n.getDistance()), List.of(n.getCategories().split(",")))).toList(), found.size() > PAGE);
    }

    /** @param pincode where the user is, for the distance, optional */
    @Transactional
    public ShopDetailDTO getDetail(UUID userId, UUID shopId, String pincode) {
        Shop shop = shopRepository.findById(shopId).orElseThrow(() -> new ResourceNotFoundException("Shop not found"));
        return toDetail(shop, userId, pincode);
    }

    ShopDetailDTO toDetail(Shop s, UUID userId, String pincode) {
        Integer distance = pincodeService.find(pincode).map(p -> (int) Math.round(p.distanceTo(s.getPincode())))
                .orElse(null);
        return new ShopDetailDTO(ShopMapper.toCard(s, distance, List.of()), s.getOwnerId().equals(userId), s.getAbout(),
                s.getPhone(), s.getPincode().getPincode(), s.getPlace(), s.getOpensAt(), s.getClosesAt(),
                s.getClosedWeekday(), s.getDeliveryCharge(), s.getFreeFrom(),
                licenceRepository.findByShop_Id(s.getId()).stream().filter(ShopLicences::isActive)
                        .sorted(Comparator.comparing(l -> l.getType().getPosition()))
                        .map(l -> new ShopDetailDTO.Licence(l.getType().getName().text(), l.getNumber())).toList(),
                ratingRepository.findTop20ByShopIdOrderByCreatedAtDesc(s.getId()).stream()
                        .map(r -> new ShopDetailDTO.Review(r.getFarmerName(), r.getStars(), r.getComment(),
                                r.getCreatedAt())).toList());
    }

    // The own shop ------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public MyShopDTO getMine(UUID userId) {
        Shop shop = shopRepository.findByOwnerId(userId).orElse(null);
        Map<String, ShopLicence> sent = shop == null ? Map.of() : licenceRepository.findByShop_Id(shop.getId()).stream()
                .collect(Collectors.toMap(l -> l.getType().getCode(), Function.identity()));
        return new MyShopDTO(shop == null ? null : toDetail(shop, userId, null),
                licenceTypeRepository.findAllByOrderByPosition().stream()
                        .map(t -> toDTO(t, sent.get(t.getCode()))).toList());
    }

    private static LicenceDTO toDTO(ShopLicenceType type, ShopLicence l) {
        return l == null ? new LicenceDTO(type.getCode(), type.getName().text(), null, null, null, null, false)
                : new LicenceDTO(type.getCode(), type.getName().text(), l.getNumber(), l.getValidUntil(), l.getStatus(),
                l.getStatusNote(), ShopLicences.isActive(l));
    }

    /** The first time makes any user a shop owner. */
    @Transactional
    public void saveMine(UUID userId, ShopRequestDTO dto) {
        if (!dto.closesAt().isAfter(dto.opensAt())) throw new BusinessRuleException("It must close after it opens");
        Shop shop = shopRepository.findByOwnerId(userId).map(s -> shopLock.lock(s.getId())).orElseGet(() -> {
            User user = userRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            userService.assignRole(user, ROLE);
            Shop created = new Shop();
            created.setOwnerId(userId);
            return created;
        });
        boolean delivers = dto.deliveryKm() != null;
        shop.setName(dto.name().trim());
        shop.setPhone(dto.phone());
        shop.setAbout(ShopMapper.trimmed(dto.about()));
        shop.setPincode(pincodeService.require(dto.pincode()));
        shop.setPlace(dto.place().trim());
        shop.setOpensAt(dto.opensAt());
        shop.setClosesAt(dto.closesAt());
        shop.setClosedWeekday(dto.closedWeekday());
        shop.setDeliveryKm(dto.deliveryKm());
        shop.setDeliveryCharge(delivers ? dto.deliveryCharge() : null);
        shop.setFreeFrom(delivers && dto.deliveryCharge() != null ? dto.freeFrom() : null);
        shopRepository.save(shop);
    }

    /** Closing keeps all orders and only stops new ones. */
    @Transactional
    public void setOpen(UUID userId, boolean open) {
        lockMine(userId).setIsOpen(open);
    }

    /** A new or renewed licence. What was approved before still counts until an admin has decided. */
    @Transactional
    public void sendLicence(UUID userId, String typeCode, LicenceRequestDTO dto) {
        Shop shop = lockMine(userId);
        ShopLicenceType type = licenceTypeRepository.findById(typeCode)
                .orElseThrow(() -> new ResourceNotFoundException("Licence not found"));
        if (dto.validUntil() != null && dto.validUntil().isBefore(ShopClock.today())) {
            throw new BusinessRuleException("This licence is over");
        }
        ShopLicence licence = licenceRepository.findByShop_IdAndType_Code(shop.getId(), typeCode).orElseGet(() -> {
            ShopLicence created = new ShopLicence();
            created.setShop(shop);
            created.setType(type);
            return created;
        });
        if (licence.getStatus() == LicenceStatus.STOPPED) {
            throw new BusinessRuleException("An admin has stopped this licence. Please call the support");
        }
        licence.setNumber(dto.number().trim());
        licence.setValidUntil(dto.validUntil());
        licence.setStatus(LicenceStatus.PENDING);
        licence.setStatusNote(null);
        licence.setSubmittedAt(ShopClock.now());
        licenceRepository.save(licence);
        documentRepository.save(new ShopLicenceDocument(licence.getId(), ShopMapper.decode(dto.document())));
    }

    Shop lockMine(UUID userId) {
        return shopLock.lock(shopRepository.findByOwnerId(userId)
                .orElseThrow(() -> new BusinessRuleException("Please save your shop first")).getId());
    }
}
