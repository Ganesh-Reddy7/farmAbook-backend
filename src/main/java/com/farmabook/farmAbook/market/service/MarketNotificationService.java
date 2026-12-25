package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.market.dto.NotificationDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.entity.MarketNotification;
import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.enums.NotificationType;
import com.farmabook.farmAbook.market.repository.MarketNotificationRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/** Notifications inside the app. Other channels (push, SMS, email) can be added here. */
@Service
public class MarketNotificationService {

    private final MarketNotificationRepository notificationRepository;
    private final CropNameService cropNameService;

    public MarketNotificationService(MarketNotificationRepository notificationRepository, CropNameService cropNameService) {
        this.notificationRepository = notificationRepository;
        this.cropNameService = cropNameService;
    }

    public void aboutOrder(UUID userId, NotificationType type, MarketOrder order, String person, BigDecimal amount) {
        save(userId, type, order, null, order.getCrop(), person, amount);
    }

    public void aboutListing(UUID userId, NotificationType type, MarketListing listing, String person, BigDecimal amount) {
        save(userId, type, null, listing, listing.getCrop(), person, amount);
    }

    public void aboutProfile(UUID userId, NotificationType type) {
        save(userId, type, null, null, null, null, null);
    }

    private void save(UUID userId, NotificationType type, MarketOrder order, MarketListing listing, CropMetaData crop,
                      String person, BigDecimal amount) {
        MarketNotification notification = new MarketNotification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setOrderId(order == null ? null : order.getId());
        notification.setListingId(listing == null ? null : listing.getId());
        notification.setCrop(crop);
        notification.setPerson(person);
        notification.setAmount(amount);
        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public PageDTO<NotificationDTO> getMine(UUID userId, int page) {
        return PageDTO.of(notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page, 30)),
                this::toDTO);
    }

    @Transactional(readOnly = true)
    public long countUnread(UUID userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    @Transactional
    public void markAllRead(UUID userId) {
        notificationRepository.markAllRead(userId);
    }

    private NotificationDTO toDTO(MarketNotification n) {
        CropMetaData crop = n.getCrop();
        return new NotificationDTO(n.getId(), n.getType(), n.getOrderId(), n.getListingId(),
                crop == null ? null : crop.getCropName(),
                crop == null ? null : cropNameService.displayName(crop, null),
                n.getPerson(), n.getAmount(), n.getIsRead(), n.getCreatedAt());
    }
}
