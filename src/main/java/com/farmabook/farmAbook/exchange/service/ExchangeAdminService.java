package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.exchange.dto.ItemDecisionDTO;
import com.farmabook.farmAbook.exchange.dto.ItemReviewDTO;
import com.farmabook.farmAbook.exchange.dto.PhotoDataDTO;
import com.farmabook.farmAbook.exchange.entity.ExchangeItem;
import com.farmabook.farmAbook.exchange.entity.ExchangeReport;
import com.farmabook.farmAbook.exchange.enums.ExchangeEventType;
import com.farmabook.farmAbook.exchange.enums.ItemStatus;
import com.farmabook.farmAbook.exchange.repository.ExchangeItemRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangePhotoRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeReportRepository;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Items appear without a check, so admins look at what farmers report. */
@Service
public class ExchangeAdminService {

    private final ExchangeItemRepository itemRepository;
    private final ExchangeReportRepository reportRepository;
    private final UserRepository userRepository;
    private final ItemLock itemLock;
    private final ExchangePhotoRepository photoRepository;
    private final DealService dealService;
    private final ExchangeNotices notices;

    public ExchangeAdminService(ExchangeItemRepository itemRepository, ExchangeReportRepository reportRepository,
                                UserRepository userRepository, ItemLock itemLock,
                                ExchangePhotoRepository photoRepository, DealService dealService, ExchangeNotices notices) {
        this.itemRepository = itemRepository;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.itemLock = itemLock;
        this.photoRepository = photoRepository;
        this.dealService = dealService;
        this.notices = notices;
    }

    /** @param removed those that were removed, otherwise those with new reports */
    @Transactional(readOnly = true)
    public PageDTO<ItemReviewDTO> getItems(boolean removed, int page) {
        Pageable pageable = PageRequest.of(page, 20);
        Page<ExchangeItem> items = removed ? itemRepository.findByStatusOrderByUpdatedAtDesc(ItemStatus.REMOVED, pageable)
                : itemRepository.findReported(pageable);
        List<UUID> ids = items.getContent().stream().map(ExchangeItem::getId).toList();
        Map<UUID, List<UUID>> photos = ids.isEmpty() ? Map.of() : photoRepository.findInfo(ids).stream()
                .collect(Collectors.groupingBy(ExchangePhotoRepository.Info::getItemId,
                        Collectors.mapping(ExchangePhotoRepository.Info::getId, Collectors.toList())));
        Map<UUID, List<ItemReviewDTO.Report>> reports = reportRepository
                .findByItemIdInAndIsHandledFalseOrderByCreatedAt(ids).stream()
                .collect(Collectors.groupingBy(ExchangeReport::getItemId, Collectors.mapping(
                        r -> new ItemReviewDTO.Report(r.getReason(), r.getNote(), r.getCreatedAt()), Collectors.toList())));
        return PageDTO.of(items, i -> new ItemReviewDTO(ItemMapper.toDTO(i, null, null, 0), i.getDescription(),
                photos.getOrDefault(i.getId(), List.of()), i.getOwnerName(),
                userRepository.findByUserId(i.getOwnerId()).map(User::getPhone).orElse(null), i.getStatusNote(),
                reports.getOrDefault(i.getId(), List.of())));
    }

    /** Also of an item that others no longer see. */
    @Transactional(readOnly = true)
    public PhotoDataDTO getPhoto(UUID photoId) {
        return photoRepository.findById(photoId).map(p -> new PhotoDataDTO(Base64Image.encode(p.getImage())))
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found"));
    }

    @Transactional
    public void decide(UUID itemId, ItemDecisionDTO dto) {
        ExchangeItem item = itemLock.lock(itemId);
        boolean removed = item.getStatus() == ItemStatus.REMOVED;
        switch (dto.decision()) {
            case KEEP -> {
            }
            case REMOVE -> {
                if (removed) throw new BusinessRuleException("This item has changed in the meantime");
                String note = ItemService.trimmed(dto.note());
                if (note == null) throw new BusinessRuleException("Please give a reason");
                dealService.cancelAll(item);
                item.setStatus(ItemStatus.REMOVED);
                item.setStatusNote(note);
                notices.aboutItem(ExchangeEventType.ITEM_REMOVED, item);
            }
            case RESTORE -> {
                if (!removed) throw new BusinessRuleException("This item has changed in the meantime");
                item.setStatus(item.getQuantity() > 0 ? ItemStatus.ACTIVE : ItemStatus.CLOSED);
                item.setStatusNote(null);
                notices.aboutItem(ExchangeEventType.ITEM_RESTORED, item);
            }
        }
        reportRepository.markHandled(itemId);
    }
}
