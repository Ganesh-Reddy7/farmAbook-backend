package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.shop.dto.ProductCardDTO;
import com.farmabook.farmAbook.shop.dto.ShopCardDTO;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopProduct;
import com.farmabook.farmAbook.shop.repository.ShopPhotoRepository;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Shops and products for lists, with the first photo of a product. */
@Component
class ShopMapper {

    private final ShopPhotoRepository photoRepository;
    private final ShopLicences licences;

    ShopMapper(ShopPhotoRepository photoRepository, ShopLicences licences) {
        this.photoRepository = photoRepository;
        this.licences = licences;
    }

    List<ProductCardDTO> toCards(List<ShopProduct> products, Map<UUID, Integer> distances) {
        if (products.isEmpty()) return List.of();
        Map<UUID, UUID> photos = photoRepository.findInfo(products.stream().map(ShopProduct::getId).toList()).stream()
                .collect(Collectors.toMap(ShopPhotoRepository.Info::getProductId, ShopPhotoRepository.Info::getId,
                        (first, next) -> first));
        Map<UUID, Set<String>> active = new HashMap<>();
        return products.stream().map(p -> toCard(p, distances.get(p.getId()), photos.get(p.getId()),
                active.computeIfAbsent(p.getShop().getId(), licences::activeOf))).toList();
    }

    ProductCardDTO toCard(ShopProduct product, Integer distanceKm) {
        Map<UUID, Integer> distances = new HashMap<>();
        distances.put(product.getId(), distanceKm);
        return toCards(List.of(product), distances).get(0);
    }

    private static ProductCardDTO toCard(ShopProduct p, Integer distanceKm, UUID photoId, Set<String> active) {
        Shop s = p.getShop();
        return new ProductCardDTO(p.getId(), p.getCategory().getCode(), p.getCategory().getName().text(), p.getName(),
                p.getBrand(), p.getPack(), p.getMrp(), p.getPrice(), p.getStock(), p.getPickupOnly(), p.getExpiresOn(),
                p.getLabelColour(), photoId, p.getStatus(), ShopLicences.covers(active, p.getCategory()), s.getId(),
                s.getName(), region(s.getPincode()), distanceKm, s.getRating(), s.getRatingCount());
    }

    static ShopCardDTO toCard(Shop s, Integer distanceKm, List<String> categories) {
        return new ShopCardDTO(s.getId(), s.getName(), region(s.getPincode()), distanceKm, categories,
                s.getDeliveryKm() == null ? null : (int) s.getDeliveryKm(), s.getRating(), s.getRatingCount(),
                s.getIsOpen());
    }

    static String region(Pincode pincode) {
        return pincode.getPlace() + ", " + pincode.getDistrict();
    }

    static String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    static byte[] decode(String image) {
        return Base64Image.decode(image)
                .orElseThrow(() -> new BusinessRuleException("Please choose a JPEG or PNG picture"));
    }
}
