package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.shop.dto.NewShopNoticesDTO;
import com.farmabook.farmAbook.shop.dto.ShopNoticeDTO;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopEnquiry;
import com.farmabook.farmAbook.shop.entity.ShopEvent;
import com.farmabook.farmAbook.shop.entity.ShopLicence;
import com.farmabook.farmAbook.shop.entity.ShopOrder;
import com.farmabook.farmAbook.shop.entity.ShopProduct;
import com.farmabook.farmAbook.shop.enums.ShopEventType;
import com.farmabook.farmAbook.shop.enums.ShopSide;
import com.farmabook.farmAbook.shop.repository.ShopEventRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Keeps the steps of orders and enquiries and tells the other side about them. */
@Service
public class ShopNotices {

    private final ShopEventRepository eventRepository;

    public ShopNotices(ShopEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    void toShop(ShopEventType type, ShopOrder order) {
        save(type, order.getShop(), order.getShop().getOwnerId(), order.getFarmerName(), titleOf(order),
                order.getId(), null, null);
    }

    void toFarmer(ShopEventType type, ShopOrder order) {
        save(type, order.getShop(), order.getFarmerId(), order.getShop().getName(), titleOf(order), order.getId(),
                null, null);
    }

    void toShop(ShopEventType type, ShopEnquiry enquiry) {
        ShopProduct product = enquiry.getProduct();
        save(type, product.getShop(), product.getShop().getOwnerId(), enquiry.getFarmerName(), product.getName(), null,
                enquiry.getId(), product.getId());
    }

    void toFarmer(ShopEventType type, ShopEnquiry enquiry) {
        ShopProduct product = enquiry.getProduct();
        save(type, product.getShop(), enquiry.getFarmerId(), product.getShop().getName(), product.getName(), null,
                enquiry.getId(), product.getId());
    }

    void aboutProduct(ShopEventType type, ShopProduct product) {
        save(type, product.getShop(), product.getShop().getOwnerId(), null, product.getName(), null, null,
                product.getId());
    }

    void aboutLicence(ShopEventType type, ShopLicence licence) {
        save(type, licence.getShop(), licence.getShop().getOwnerId(), null, licence.getNumber(), null, null, null);
    }

    private static String titleOf(ShopOrder order) {
        return order.getLines().get(0).getName();
    }

    private void save(ShopEventType type, Shop shop, UUID recipient, String person, String title, UUID orderId,
                      UUID enquiryId, UUID productId) {
        ShopEvent event = new ShopEvent();
        event.setType(type);
        event.setShop(shop);
        event.setRecipientId(recipient);
        event.setPerson(person);
        event.setTitle(title);
        event.setOrderId(orderId);
        event.setEnquiryId(enquiryId);
        event.setProductId(productId);
        eventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public PageDTO<ShopNoticeDTO> getMine(UUID userId, int page) {
        return PageDTO.of(eventRepository.findByRecipientIdOrderByCreatedAtDesc(userId, PageRequest.of(page, 30)),
                ShopNotices::toDTO);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        eventRepository.markAllRead(userId);
    }

    /** Without a time only tells the phone where to begin. */
    @Transactional(readOnly = true)
    public NewShopNoticesDTO getNew(UUID userId, LocalDateTime since) {
        LocalDateTime until = LocalDateTime.now();
        List<ShopEvent> events = since == null ? List.of()
                : eventRepository.findByRecipientIdAndIsReadFalseAndCreatedAtAfterOrderByCreatedAtDesc(userId, since);
        return new NewShopNoticesDTO(events.isEmpty() ? null : toDTO(events.get(0)), events.size(), until);
    }

    long countUnread(UUID userId) {
        return eventRepository.countByRecipientIdAndIsReadFalse(userId);
    }

    private static ShopNoticeDTO toDTO(ShopEvent e) {
        return new ShopNoticeDTO(e.getId(), e.getType(),
                e.getRecipientId().equals(e.getShop().getOwnerId()) ? ShopSide.SHOP : ShopSide.FARMER, e.getOrderId(),
                e.getEnquiryId(), e.getProductId(), e.getTitle(), e.getPerson(), e.getIsRead(), e.getCreatedAt());
    }
}
