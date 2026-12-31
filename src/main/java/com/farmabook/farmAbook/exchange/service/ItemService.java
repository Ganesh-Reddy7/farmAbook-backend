package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.util.Base64Image;
import com.farmabook.farmAbook.exchange.dto.FreeDayDTO;
import com.farmabook.farmAbook.exchange.dto.ItemDTO;
import com.farmabook.farmAbook.exchange.dto.ItemDetailDTO;
import com.farmabook.farmAbook.exchange.dto.ItemRequestDTO;
import com.farmabook.farmAbook.exchange.dto.KindDTO;
import com.farmabook.farmAbook.exchange.dto.PhotoDataDTO;
import com.farmabook.farmAbook.exchange.dto.ReportRequestDTO;
import com.farmabook.farmAbook.exchange.dto.ReviewDTO;
import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.entity.ExchangeItem;
import com.farmabook.farmAbook.exchange.entity.ExchangeKind;
import com.farmabook.farmAbook.exchange.entity.ExchangePhoto;
import com.farmabook.farmAbook.exchange.entity.ExchangeReport;
import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.exchange.enums.DealType;
import com.farmabook.farmAbook.exchange.enums.ItemSort;
import com.farmabook.farmAbook.exchange.enums.ItemStatus;
import com.farmabook.farmAbook.exchange.repository.ExchangeDealRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeItemRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeKindRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangePhotoRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeRatingRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeReportRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** What farmers offer, and how others find it. */
@Service
public class ItemService {

    private static final int PAGE = 20;
    private static final int MOST_PHOTOS = 5;
    /** So that nobody fills the lists of all others. */
    private static final int MOST_ITEMS = 50;

    private final ExchangeItemRepository itemRepository;
    private final ExchangeKindRepository kindRepository;
    private final ExchangePhotoRepository photoRepository;
    private final ExchangeDealRepository dealRepository;
    private final ExchangeRatingRepository ratingRepository;
    private final ExchangeReportRepository reportRepository;
    private final ItemLock itemLock;
    private final ItemMapper mapper;
    private final DealService dealService;
    private final PincodeService pincodeService;
    private final FarmerAccessService farmerAccessService;

    public ItemService(ExchangeItemRepository itemRepository, ExchangeKindRepository kindRepository,
                       ExchangePhotoRepository photoRepository, ExchangeDealRepository dealRepository,
                       ExchangeRatingRepository ratingRepository, ExchangeReportRepository reportRepository,
                       ItemLock itemLock, ItemMapper mapper, DealService dealService, PincodeService pincodeService,
                       FarmerAccessService farmerAccessService) {
        this.itemRepository = itemRepository;
        this.kindRepository = kindRepository;
        this.photoRepository = photoRepository;
        this.dealRepository = dealRepository;
        this.ratingRepository = ratingRepository;
        this.reportRepository = reportRepository;
        this.itemLock = itemLock;
        this.mapper = mapper;
        this.dealService = dealService;
        this.pincodeService = pincodeService;
        this.farmerAccessService = farmerAccessService;
    }

    @Transactional(readOnly = true)
    public List<KindDTO> getKinds() {
        return kindRepository.findByIsActiveTrueOrderByPosition().stream()
                .map(k -> new KindDTO(k.getCode(), k.getName().text(), k.getNeedsPapers())).toList();
    }

    // Finding ----------------------------------------------------------------------------------

    /** What others offer within so many kilometres. Kind, type and text are optional. */
    @Transactional
    public PageDTO<ItemDTO> search(UUID userId, String pincode, int radius, String kind, DealType type, String text,
                                   ItemSort sort, int page) {
        pincodeService.require(pincode);
        Map<UUID, Double> distances = new HashMap<>();
        itemRepository.findNearby(userId, pincode, radius, kind, type == null ? null : type.name(), trimmed(text))
                .forEach(n -> distances.put(n.getId(), n.getDistance()));
        // There are few in one region, so they are sorted here and not in the database
        List<ExchangeItem> items = new ArrayList<>(itemRepository.findByIdIn(distances.keySet()));
        Comparator<ExchangeItem> nearest = Comparator
                .comparing((ExchangeItem i) -> Math.round(distances.get(i.getId())))
                .thenComparing(ExchangeItem::getCreatedAt, Comparator.reverseOrder()).thenComparing(ExchangeItem::getId);
        items.sort(switch (sort) {
            case NEAREST -> nearest;
            case NEWEST -> Comparator.comparing(ExchangeItem::getCreatedAt).reversed().thenComparing(nearest);
            case CHEAPEST -> Comparator.comparing((ExchangeItem i) -> priceOf(i, type)).thenComparing(nearest);
        });
        int from = Math.min(Math.max(page, 0) * PAGE, items.size());
        int to = Math.min(from + PAGE, items.size());
        List<ExchangeItem> shown = items.subList(from, to);
        Map<UUID, UUID> photos = mapper.firstPhotos(ids(shown));
        return new PageDTO<>(shown.stream().map(i -> ItemMapper.toDTO(
                i, (int) Math.round(distances.get(i.getId())), photos.get(i.getId()), 0)).toList(), to < items.size());
    }

    private static BigDecimal priceOf(ExchangeItem item, DealType type) {
        if (type == DealType.SALE) return item.getSalePrice();
        return item.getRentPrice() != null ? item.getRentPrice() : item.getSalePrice();
    }

    /** @param pincode where the user is, for the distance, optional */
    @Transactional
    public ItemDetailDTO getDetail(UUID userId, UUID itemId, String pincode) {
        ExchangeItem item = requireVisible(userId, itemId);
        boolean mine = item.getOwnerId().equals(userId);
        List<ExchangeDeal> open = dealRepository.findByItem_IdAndStatusIn(itemId, DealStatus.OPEN);
        List<UUID> photos = photoRepository.findInfo(List.of(itemId)).stream()
                .map(ExchangePhotoRepository.Info::getId).toList();
        Integer distance = mine ? null : pincodeService.find(pincode)
                .map(p -> (int) Math.round(p.distanceTo(item.getPincode()))).orElse(null);
        var rating = ratingRepository.findAverage(item.getOwnerId());
        return new ItemDetailDTO(
                ItemMapper.toDTO(item, distance, photos.isEmpty() ? null : photos.get(0),
                        mine ? open.stream().filter(d -> d.getStatus() == DealStatus.REQUESTED).count() : 0),
                mine, item.getKind().getNeedsPapers(), item.getDescription(), item.getBoughtYear(), item.getDeposit(),
                Math.max(0, new ItemCalendar(item.getQuantity(), open, ItemCalendar.today()).freeForSale()),
                item.getOwnerName(), stars(rating), rating.getCount(),
                ratingRepository.findTop10ByRatedIdOrderByCreatedAtDesc(item.getOwnerId()).stream()
                        .map(ReviewDTO::of).toList(),
                photos,
                open.stream().filter(d -> d.getTakerId().equals(userId)).map(ExchangeDeal::getId).findFirst().orElse(null),
                mine ? item.getPincode().getPincode() : null, mine ? item.getPlace() : null,
                mine ? item.getStatusNote() : null);
    }

    static BigDecimal stars(ExchangeRatingRepository.Average rating) {
        return rating.getStars() == null ? null : BigDecimal.valueOf(rating.getStars()).setScale(1, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public List<FreeDayDTO> getFreeDays(UUID userId, UUID itemId) {
        ExchangeItem item = requireVisible(userId, itemId);
        return dealService.calendarOf(item).days();
    }

    @Transactional(readOnly = true)
    public PhotoDataDTO getPhoto(UUID userId, UUID photoId) {
        ExchangePhoto photo = photoRepository.findById(photoId)
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found"));
        requireVisible(userId, photo.getItemId());
        return new PhotoDataDTO(Base64Image.encode(photo.getImage()));
    }

    // Offering ---------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageDTO<ItemDTO> getMine(UUID userId, List<ItemStatus> status, int page) {
        List<ItemStatus> wanted = status == null || status.isEmpty() ? List.of(ItemStatus.values()) : status;
        Page<ExchangeItem> items = itemRepository.findByOwnerIdAndStatusIn(userId, wanted,
                PageRequest.of(page, PAGE, Sort.by(Sort.Direction.DESC, "createdAt")));
        List<UUID> ids = ids(items.getContent());
        Map<UUID, UUID> photos = mapper.firstPhotos(ids);
        Map<UUID, Long> requests = ids.isEmpty() ? Map.of() : dealRepository.countRequests(ids).stream()
                .collect(Collectors.toMap(ExchangeDealRepository.Requests::getItemId, ExchangeDealRepository.Requests::getCount));
        return PageDTO.of(items, i -> ItemMapper.toDTO(
                i, null, photos.get(i.getId()), requests.getOrDefault(i.getId(), 0L)));
    }

    /** Answers with the id of the new item. */
    @Transactional
    public UUID create(UUID userId, ItemRequestDTO dto) {
        String name = farmerAccessService.requireFarmer(userId).getUser().getUsername();
        if (itemRepository.findByOwnerIdAndStatusIn(userId, List.of(ItemStatus.ACTIVE, ItemStatus.PAUSED),
                PageRequest.of(0, 1)).getTotalElements() >= MOST_ITEMS) {
            throw new BusinessRuleException("You already offer too many things");
        }
        ExchangeItem item = new ExchangeItem();
        item.setOwnerId(userId);
        item.setOwnerName(name);
        apply(item, dto);
        return itemRepository.save(item).getId();
    }

    /** Deals keep the price they were made with. */
    @Transactional
    public void update(UUID userId, UUID itemId, ItemRequestDTO dto) {
        ExchangeItem item = lockOwn(userId, itemId);
        requireOffered(item);
        if (new ItemCalendar(dto.quantity(), taking(itemId), ItemCalendar.today()).freeForSale() < 0) {
            throw new BusinessRuleException("More pieces are already promised to others");
        }
        apply(item, dto);
    }

    private void apply(ExchangeItem item, ItemRequestDTO dto) {
        if (dto.rentPrice() == null && dto.salePrice() == null) {
            throw new BusinessRuleException("Please enter a price for renting or selling");
        }
        if (dto.boughtYear() != null && dto.boughtYear() > ItemCalendar.today().getYear()) {
            throw new BusinessRuleException("This year is not possible");
        }
        item.setKind(kindRepository.findById(dto.kindCode()).filter(ExchangeKind::getIsActive)
                .orElseThrow(() -> new ResourceNotFoundException("Kind not found")));
        item.setTitle(dto.title().trim());
        item.setDescription(trimmed(dto.description()));
        item.setCondition(dto.condition());
        item.setBoughtYear(dto.boughtYear());
        item.setQuantity(dto.quantity());
        item.setPincode(pincodeService.require(dto.pincode()));
        item.setPlace(dto.place().trim());
        item.setRentPrice(dto.rentPrice());
        item.setDeposit(dto.rentPrice() == null ? null : dto.deposit());
        item.setSalePrice(dto.salePrice());
        item.setIsNegotiable(dto.salePrice() != null && dto.negotiable());
    }

    /** A closed item stays closed. Closing declines its requests, but nothing that was already agreed. */
    @Transactional
    public void setStatus(UUID userId, UUID itemId, ItemStatus status) {
        ExchangeItem item = lockOwn(userId, itemId);
        requireOffered(item);
        if (status == ItemStatus.REMOVED) throw new AccessDeniedException("Only an admin removes items");
        if (status == ItemStatus.CLOSED) {
            if (!taking(itemId).isEmpty()) {
                throw new BusinessRuleException("Please finish or cancel what you agreed first");
            }
            dealService.declineRequests(item);
        }
        item.setStatus(status);
    }

    @Transactional
    public UUID addPhoto(UUID userId, UUID itemId, PhotoDataDTO dto) {
        requireOffered(lockOwn(userId, itemId));
        if (photoRepository.countByItemId(itemId) >= MOST_PHOTOS) {
            throw new BusinessRuleException("No more photos can be added");
        }
        ExchangePhoto photo = new ExchangePhoto();
        photo.setItemId(itemId);
        photo.setImage(Base64Image.decode(dto.image())
                .orElseThrow(() -> new BusinessRuleException("Please choose a JPEG or PNG picture")));
        return photoRepository.save(photo).getId();
    }

    @Transactional
    public void deletePhoto(UUID userId, UUID itemId, UUID photoId) {
        lockOwn(userId, itemId);
        photoRepository.delete(photoRepository.findById(photoId).filter(p -> p.getItemId().equals(itemId))
                .orElseThrow(() -> new ResourceNotFoundException("Photo not found")));
    }

    // Reporting --------------------------------------------------------------------------------

    @Transactional
    public void report(UUID userId, UUID itemId, ReportRequestDTO dto) {
        ExchangeItem item = requireVisible(userId, itemId);
        if (item.getOwnerId().equals(userId)) throw new BusinessRuleException("You cannot report your own item");
        if (reportRepository.existsByItemIdAndReporterId(itemId, userId)) {
            throw new BusinessRuleException("You already reported this item");
        }
        ExchangeReport report = new ExchangeReport();
        report.setItemId(itemId);
        report.setReporterId(userId);
        report.setReason(dto.reason());
        report.setNote(trimmed(dto.note()));
        reportRepository.save(report);
    }

    // Shared -----------------------------------------------------------------------------------

    /** What is not offered any more is only seen by the owner and by who had a deal about it. */
    private ExchangeItem requireVisible(UUID userId, UUID itemId) {
        return itemRepository.findById(itemId)
                .filter(i -> i.getStatus() == ItemStatus.ACTIVE || i.getOwnerId().equals(userId)
                        || dealRepository.findByItem_IdAndStatusIn(itemId, List.of(DealStatus.values())).stream()
                                .anyMatch(d -> d.getTakerId().equals(userId)))
                .orElseThrow(() -> new ResourceNotFoundException("Item not found"));
    }

    private ExchangeItem lockOwn(UUID userId, UUID itemId) {
        ExchangeItem item = itemLock.lock(itemId);
        if (!item.getOwnerId().equals(userId)) throw new ResourceNotFoundException("Item not found");
        return item;
    }

    private static void requireOffered(ExchangeItem item) {
        if (item.getStatus() != ItemStatus.ACTIVE && item.getStatus() != ItemStatus.PAUSED) {
            throw new BusinessRuleException("This item is no longer offered");
        }
    }

    private List<ExchangeDeal> taking(UUID itemId) {
        return dealRepository.findByItem_IdAndStatusIn(itemId, DealStatus.TAKING);
    }

    private static List<UUID> ids(List<ExchangeItem> items) {
        return items.stream().map(ExchangeItem::getId).toList();
    }

    static String trimmed(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
