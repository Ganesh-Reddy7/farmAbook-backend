package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.identity.repository.UserRepository;
import com.farmabook.farmAbook.shop.dto.ProductCardDTO;
import com.farmabook.farmAbook.shop.dto.ProductDetailDTO;
import com.farmabook.farmAbook.shop.dto.ProductRequestDTO;
import com.farmabook.farmAbook.shop.dto.ShopDetailDTO;
import com.farmabook.farmAbook.shop.dto.ShopPictureDTO;
import com.farmabook.farmAbook.shop.dto.ShopReportDTO;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopCategory;
import com.farmabook.farmAbook.shop.entity.ShopPhoto;
import com.farmabook.farmAbook.shop.entity.ShopProduct;
import com.farmabook.farmAbook.shop.entity.ShopReport;
import com.farmabook.farmAbook.shop.enums.ProductSort;
import com.farmabook.farmAbook.shop.enums.ProductStatus;
import com.farmabook.farmAbook.shop.repository.ShopCategoryRepository;
import com.farmabook.farmAbook.shop.repository.ShopPhotoRepository;
import com.farmabook.farmAbook.shop.repository.ShopProductRepository;
import com.farmabook.farmAbook.shop.repository.ShopReportRepository;
import com.farmabook.farmAbook.shop.repository.ShopRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What shops sell, and how farmers find it. */
@Service
public class ProductService {

    private static final int PAGE = 20;
    private static final int MOST_PHOTOS = 5;
    private static final int MOST_PRODUCTS = 1000;

    private final ShopProductRepository productRepository;
    private final ShopCategoryRepository categoryRepository;
    private final ShopPhotoRepository photoRepository;
    private final ShopReportRepository reportRepository;
    private final ShopRepository shopRepository;
    private final ShopService shopService;
    private final ShopLock shopLock;
    private final ShopMapper mapper;
    private final PincodeService pincodeService;
    private final UserRepository userRepository;

    public ProductService(ShopProductRepository productRepository, ShopCategoryRepository categoryRepository,
                          ShopPhotoRepository photoRepository, ShopReportRepository reportRepository,
                          ShopRepository shopRepository, ShopService shopService, ShopLock shopLock, ShopMapper mapper,
                          PincodeService pincodeService, UserRepository userRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.photoRepository = photoRepository;
        this.reportRepository = reportRepository;
        this.shopRepository = shopRepository;
        this.shopService = shopService;
        this.shopLock = shopLock;
        this.mapper = mapper;
        this.pincodeService = pincodeService;
        this.userRepository = userRepository;
    }

    // Finding ----------------------------------------------------------------------------------

    /** @param delivered only what the shop brings to the PIN code */
    @Transactional
    public PageDTO<ProductCardDTO> search(String pincode, int radius, UUID shopId, String category, String text,
                                          boolean delivered, ProductSort sort, int page) {
        pincodeService.require(pincode);
        List<ShopProductRepository.Nearby> found = productRepository.findNearby(pincode, radius,
                shopId == null ? null : shopId.toString(), category, ShopMapper.trimmed(text), delivered, sort.name(),
                ShopClock.today(), PAGE + 1, Math.max(page, 0) * PAGE);
        Map<UUID, Integer> distances = new LinkedHashMap<>();
        found.stream().limit(PAGE).forEach(n -> distances.put(n.getId(), (int) Math.round(n.getDistance())));
        List<UUID> order = List.copyOf(distances.keySet());
        List<ShopProduct> products = productRepository.findByIdIn(order).stream()
                .sorted(Comparator.comparing(p -> order.indexOf(p.getId()))).toList();
        return new PageDTO<>(mapper.toCards(products, distances), found.size() > PAGE);
    }

    /** @param pincode where the user is, for the distance, optional */
    @Transactional
    public ProductDetailDTO getDetail(UUID userId, UUID productId, String pincode) {
        ShopProduct p = requireVisible(userId, productId);
        ShopDetailDTO shop = shopService.toDetail(p.getShop(), userId, pincode);
        ProductCardDTO card = mapper.toCard(p, shop.shop().distanceKm());
        return new ProductDetailDTO(card, shop.mine(), isOrderable(p, card.licensed()), p.getCategory().getByEnquiry(),
                p.getCategory().getIsPoison(), reportRepository.existsByProductIdAndReporterId(productId, userId),
                p.getComposition(), p.getDescription(), p.getUsedFor(), p.getRegistrationNo(),
                shop.mine() ? p.getStatusNote() : null,
                photoRepository.findInfo(List.of(productId)).stream().map(ShopPhotoRepository.Info::getId).toList(), shop);
    }

    /** Apart from the stock. */
    boolean isOrderable(ShopProduct p, boolean licensed) {
        return p.getStatus() == ProductStatus.ACTIVE && licensed && p.getShop().getIsOpen()
                && !p.isExpired(ShopClock.today())
                && userRepository.findByUserId(p.getShop().getOwnerId())
                .filter(u -> Boolean.TRUE.equals(u.getIsActive())).isPresent();
    }

    @Transactional(readOnly = true)
    public ShopPictureDTO getPhoto(UUID userId, UUID photoId, boolean admin) {
        ShopPhoto photo = photoRepository.findById(photoId)
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found"));
        if (!admin) requireVisible(userId, photo.getProductId());
        return new ShopPictureDTO(Base64Image.encode(photo.getImage()));
    }

    /** Admins see it in their list. Every user can report a product once. */
    @Transactional
    public void report(UUID userId, UUID productId, ShopReportDTO dto) {
        ShopProduct product = requireVisible(userId, productId);
        if (product.getShop().getOwnerId().equals(userId)) throw new BusinessRuleException("This is your own product");
        if (reportRepository.existsByProductIdAndReporterId(productId, userId)) {
            throw new BusinessRuleException("You already reported this");
        }
        ShopReport report = new ShopReport();
        report.setProductId(productId);
        report.setReporterId(userId);
        report.setReason(dto.reason());
        report.setNote(ShopMapper.trimmed(dto.note()));
        reportRepository.save(report);
    }

    // Selling ----------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageDTO<ProductCardDTO> getMine(UUID userId, String category, String text, int page) {
        Shop shop = shopRepository.findByOwnerId(userId).orElse(null);
        if (shop == null) return new PageDTO<>(List.of(), false);
        Page<ShopProduct> products = productRepository.findOfShop(shop.getId(), category, ShopMapper.trimmed(text),
                PageRequest.of(page, PAGE, Sort.by("name", "id")));
        return new PageDTO<>(mapper.toCards(products.getContent(), Map.of()), products.hasNext());
    }

    /** Answers with the id of the new product. Farmers see it once its licence is approved. */
    @Transactional
    public UUID create(UUID userId, ProductRequestDTO dto) {
        Shop shop = shopService.lockMine(userId);
        if (productRepository.countByShop_IdAndStatusNot(shop.getId(), ProductStatus.CLOSED) >= MOST_PRODUCTS) {
            throw new BusinessRuleException("Your shop already has too many products");
        }
        ShopProduct product = new ShopProduct();
        product.setShop(shop);
        apply(product, dto);
        return productRepository.save(product).getId();
    }

    /** Orders keep their price. */
    @Transactional
    public void update(UUID userId, UUID productId, ProductRequestDTO dto) {
        apply(lockOwn(userId, productId), dto);
    }

    private void apply(ShopProduct p, ProductRequestDTO dto) {
        ShopCategory category = categoryRepository.findById(dto.categoryCode()).filter(ShopCategory::getIsActive)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (dto.price() == null && !category.getByEnquiry()) throw new BusinessRuleException("Please enter the price");
        if (dto.mrp() == null && category.getLicenceCode() != null) {
            throw new BusinessRuleException("Please enter the MRP");
        }
        if (dto.price() != null && dto.mrp() != null && dto.price().compareTo(dto.mrp()) > 0) {
            throw new BusinessRuleException("The price must not be higher than the MRP");
        }
        String registration = ShopMapper.trimmed(dto.registrationNo());
        if (category.getIsPoison() && (registration == null || dto.labelColour() == null)) {
            throw new BusinessRuleException("Please enter the registration number and the colour of the label");
        }
        if (category.getHasExpiry() && dto.expiresOn() == null) {
            throw new BusinessRuleException("Please enter the expiry date");
        }
        if (dto.expiresOn() != null && !dto.expiresOn().isAfter(ShopClock.today())) {
            throw new BusinessRuleException("This product has expired");
        }
        p.setCategory(category);
        p.setName(dto.name().trim());
        p.setBrand(ShopMapper.trimmed(dto.brand()));
        p.setComposition(ShopMapper.trimmed(dto.composition()));
        p.setDescription(ShopMapper.trimmed(dto.description()));
        p.setUsedFor(ShopMapper.trimmed(dto.usedFor()));
        p.setPack(dto.pack().trim());
        p.setMrp(dto.mrp());
        p.setPrice(dto.price());
        p.setStock(dto.stock());
        p.setPickupOnly(dto.pickupOnly());
        p.setExpiresOn(dto.expiresOn());
        p.setRegistrationNo(category.getIsPoison() ? registration : null);
        p.setLabelColour(category.getIsPoison() ? dto.labelColour() : null);
    }

    @Transactional
    public void setStock(UUID userId, UUID productId, int stock) {
        lockOwn(userId, productId).setStock(stock);
    }

    /** What an admin removed cannot be changed by the shop. */
    @Transactional
    public void setStatus(UUID userId, UUID productId, ProductStatus status) {
        ShopProduct product = lockOwn(userId, productId);
        if (product.getStatus() == ProductStatus.REMOVED || status == ProductStatus.REMOVED) {
            throw new BusinessRuleException("This product was removed by an admin");
        }
        product.setStatus(status);
    }

    @Transactional
    public UUID addPhoto(UUID userId, UUID productId, ShopPictureDTO dto) {
        lockOwn(userId, productId);
        if (photoRepository.countByProductId(productId) >= MOST_PHOTOS) {
            throw new BusinessRuleException("No more photos can be added");
        }
        ShopPhoto photo = new ShopPhoto();
        photo.setProductId(productId);
        photo.setImage(ShopMapper.decode(dto.image()));
        return photoRepository.save(photo).getId();
    }

    @Transactional
    public void deletePhoto(UUID userId, UUID productId, UUID photoId) {
        lockOwn(userId, productId);
        photoRepository.delete(photoRepository.findById(photoId).filter(p -> p.getProductId().equals(productId))
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found")));
    }

    // Shared -----------------------------------------------------------------------------------

    /** Others see active products, also when they cannot be ordered at the moment, as they may come from an old order. */
    private ShopProduct requireVisible(UUID userId, UUID productId) {
        return productRepository.findById(productId)
                .filter(p -> p.getStatus() == ProductStatus.ACTIVE
                        || p.getShop().getOwnerId().equals(userId) && p.getStatus() != ProductStatus.CLOSED)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private ShopProduct lockOwn(UUID userId, UUID productId) {
        ShopProduct product = shopLock.lockProduct(productId);
        if (!product.getShop().getOwnerId().equals(userId) || product.getStatus() == ProductStatus.CLOSED) {
            throw new ResourceNotFoundException("Product not found");
        }
        return product;
    }
}
