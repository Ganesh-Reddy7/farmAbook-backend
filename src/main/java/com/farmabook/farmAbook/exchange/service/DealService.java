package com.farmabook.farmAbook.exchange.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.exchange.dto.DealNoteDTO;
import com.farmabook.farmAbook.exchange.dto.DealRatingDTO;
import com.farmabook.farmAbook.exchange.dto.DealRequestDTO;
import com.farmabook.farmAbook.exchange.dto.DealResultDTO;
import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.entity.ExchangeItem;
import com.farmabook.farmAbook.exchange.entity.ExchangeRating;
import com.farmabook.farmAbook.exchange.enums.DealSide;
import com.farmabook.farmAbook.exchange.enums.DealStatus;
import com.farmabook.farmAbook.exchange.enums.DealType;
import com.farmabook.farmAbook.exchange.enums.ExchangeEventType;
import com.farmabook.farmAbook.exchange.enums.ItemStatus;
import com.farmabook.farmAbook.exchange.event.DealChangedEvent;
import com.farmabook.farmAbook.exchange.repository.ExchangeDealRepository;
import com.farmabook.farmAbook.exchange.repository.ExchangeRatingRepository;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.UserRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** Renting and buying, from the request to the end. Every step locks the item first and then checks the status. */
@Service
public class DealService {

    static final int HOURS_TO_ANSWER = 48;
    /** Agreed sales that nobody finished are closed after this time, so that others can buy it. */
    static final int DAYS_TO_SELL = 14;
    private static final int MOST_REQUESTS = 10;
    private static final String CHANGED = "This deal has changed in the meantime";
    private static final String NOT_FREE = "Not enough pieces are free on these days";
    private static final String PLANNED = "You planned work with it on these days";
    private static final String NOT_LEFT = "Not enough pieces are left";

    private final ExchangeDealRepository dealRepository;
    private final ExchangeRatingRepository ratingRepository;
    private final ItemLock itemLock;
    private final ExchangeNotices notices;
    private final FarmerAccessService farmerAccessService;
    private final UserRepository userRepository;
    private final List<ItemPlans> plans;
    private final ApplicationEventPublisher events;

    public DealService(ExchangeDealRepository dealRepository, ExchangeRatingRepository ratingRepository,
                       ItemLock itemLock, ExchangeNotices notices, FarmerAccessService farmerAccessService,
                       UserRepository userRepository, List<ItemPlans> plans, ApplicationEventPublisher events) {
        this.dealRepository = dealRepository;
        this.ratingRepository = ratingRepository;
        this.itemLock = itemLock;
        this.notices = notices;
        this.farmerAccessService = farmerAccessService;
        this.userRepository = userRepository;
        this.plans = plans;
        this.events = events;
    }

    /** Answers with the id of the new deal. */
    @Transactional
    public UUID request(UUID userId, UUID itemId, DealRequestDTO dto) {
        User taker = farmerAccessService.requireFarmer(userId).getUser();
        ExchangeItem item = itemLock.lock(itemId);
        if (item.getOwnerId().equals(userId)) throw new BusinessRuleException("This is your own item");
        User owner = userRepository.findByUserId(item.getOwnerId()).filter(u -> Boolean.TRUE.equals(u.getIsActive()))
                .orElse(null);
        boolean rent = dto.type() == DealType.RENT;
        BigDecimal listed = rent ? item.getRentPrice() : item.getSalePrice();
        if (item.getStatus() != ItemStatus.ACTIVE || owner == null || listed == null) {
            throw new BusinessRuleException("This item is no longer offered");
        }
        boolean twice = dealRepository.findByItem_IdAndStatusIn(itemId, List.of(DealStatus.REQUESTED)).stream()
                .anyMatch(d -> d.getTakerId().equals(userId));
        if (twice) throw new BusinessRuleException("You already asked for this item");
        if (dealRepository.countByTakerIdAndStatus(userId, DealStatus.REQUESTED) >= MOST_REQUESTS) {
            throw new BusinessRuleException("You have too many open requests");
        }

        ExchangeDeal deal = new ExchangeDeal();
        deal.setItem(item);
        deal.setType(dto.type());
        deal.setTakerId(userId);
        deal.setTakerName(taker.getUsername());
        deal.setTakerPhone(taker.getPhone());
        deal.setOwnerPhone(owner.getPhone());
        deal.setQuantity(dto.quantity());
        deal.setNote(ItemService.trimmed(dto.note()));
        LocalDateTime answerBy = ItemCalendar.now().plusHours(HOURS_TO_ANSWER);
        BigDecimal pieces = BigDecimal.valueOf(dto.quantity());
        if (rent) {
            requirePossibleDays(dto.fromDay(), dto.toDay());
            deal.setFromDay(dto.fromDay());
            deal.setToDay(dto.toDay());
            deal.setPrice(listed);
            deal.setDeposit(item.getDeposit() == null ? null : item.getDeposit().multiply(pieces));
            deal.setAmount(listed.multiply(pieces)
                    .multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(dto.fromDay(), dto.toDay()) + 1)));
            LocalDateTime firstDayEnds = dto.fromDay().atTime(23, 59);
            if (firstDayEnds.isBefore(answerBy)) answerBy = firstDayEnds;
        } else {
            deal.setPrice(dto.price() != null && item.getIsNegotiable() ? dto.price() : listed);
            deal.setAmount(deal.getPrice().multiply(pieces));
        }
        deal.setAnswerBy(answerBy);
        requireFree(deal);
        deal.setDealNo(dealRepository.nextNumber());
        dealRepository.save(deal);
        notices.toOwner(ExchangeEventType.REQUESTED, deal);
        return deal.getId();
    }

    /** Requests that no longer fit after this are declined at once, so that nobody waits for nothing. */
    @Transactional
    public void accept(UUID userId, UUID dealId) {
        ExchangeDeal deal = lockAs(DealSide.OWNER, userId, dealId, DealStatus.REQUESTED);
        // The job that closes old requests runs only every few minutes
        if (deal.getAnswerBy().isBefore(ItemCalendar.now())) throw new BusinessRuleException(CHANGED);
        requireFree(deal);
        if (deal.isRent() && plans.stream()
                .anyMatch(p -> p.isNeeded(deal.getItem().getId(), deal.getFromDay(), deal.getToDay()))) {
            throw new BusinessRuleException(PLANNED);
        }
        deal.setStatus(DealStatus.ACCEPTED);
        deal.setAcceptedAt(ItemCalendar.now());
        notices.toTaker(ExchangeEventType.ACCEPTED, deal);
        for (ExchangeDeal other : requestsOf(deal.getItem())) {
            if (isFree(other)) continue;
            other.setStatus(DealStatus.DECLINED);
            notices.toTaker(ExchangeEventType.TAKEN, other);
        }
    }

    @Transactional
    public void decline(UUID userId, UUID dealId, DealNoteDTO dto) {
        ExchangeDeal deal = lockAs(DealSide.OWNER, userId, dealId, DealStatus.REQUESTED);
        deal.setStatus(DealStatus.DECLINED);
        deal.setReasonNote(ItemService.trimmed(dto.note()));
        notices.toTaker(ExchangeEventType.DECLINED, deal);
    }

    /** Until the item is handed over. The owner declines a request and cancels only what was agreed. */
    @Transactional
    public void cancel(UUID userId, UUID dealId, DealNoteDTO dto) {
        ExchangeDeal deal = itemLock.lockDeal(dealId);
        DealSide side = sideOf(userId, deal);
        requireStatus(deal, side == DealSide.TAKER
                ? List.of(DealStatus.REQUESTED, DealStatus.ACCEPTED) : List.of(DealStatus.ACCEPTED));
        deal.setStatus(DealStatus.CANCELLED);
        deal.setReasonNote(ItemService.trimmed(dto.note()));
        tellOther(ExchangeEventType.CANCELLED, deal, side);
    }

    @Transactional
    public void handOver(UUID userId, UUID dealId) {
        ExchangeDeal deal = lockAs(DealSide.OWNER, userId, dealId, DealStatus.ACCEPTED);
        if (!deal.isRent()) throw new BusinessRuleException(CHANGED);
        if (deal.getFromDay().isAfter(ItemCalendar.today())) {
            throw new BusinessRuleException("The first day has not come yet");
        }
        deal.setStatus(DealStatus.HANDED_OVER);
        notices.toTaker(ExchangeEventType.HANDED_OVER, deal);
    }

    /** The item came back, or it was sold. Sold pieces are taken off, and the item closes with the last one. */
    @Transactional
    public void complete(UUID userId, UUID dealId, DealResultDTO dto) {
        ExchangeDeal deal = lockAs(DealSide.OWNER, userId, dealId, DealStatus.ACCEPTED, DealStatus.HANDED_OVER);
        if (deal.isRent() != (deal.getStatus() == DealStatus.HANDED_OVER)) throw new BusinessRuleException(CHANGED);
        deal.setFinalAmount(dto.amount());
        if (dto.paid()) deal.setPaidAt(LocalDateTime.now());
        deal.setStatus(DealStatus.COMPLETED);
        ExchangeEventType end = deal.isRent() ? ExchangeEventType.RETURNED : ExchangeEventType.SOLD;
        notices.toTaker(end, deal);
        events.publishEvent(new DealChangedEvent(deal, end));
        if (deal.isRent()) return;
        ExchangeItem item = deal.getItem();
        item.setQuantity(item.getQuantity() - deal.getQuantity());
        if (item.getQuantity() > 0) return;
        if (item.getStatus() != ItemStatus.REMOVED) item.setStatus(ItemStatus.CLOSED);
        declineRequests(item);
    }

    @Transactional
    public void markPaid(UUID userId, UUID dealId) {
        ExchangeDeal deal = lockAs(DealSide.OWNER, userId, dealId, DealStatus.COMPLETED);
        if (deal.getPaidAt() != null) throw new BusinessRuleException(CHANGED);
        deal.setPaidAt(LocalDateTime.now());
        notices.toTaker(ExchangeEventType.PAID, deal);
        events.publishEvent(new DealChangedEvent(deal, ExchangeEventType.PAID));
    }

    @Transactional
    public void rate(UUID userId, UUID dealId, DealRatingDTO dto) {
        ExchangeDeal deal = itemLock.lockDeal(dealId);
        DealSide side = sideOf(userId, deal);
        requireStatus(deal, List.of(DealStatus.COMPLETED));
        boolean byOwner = side == DealSide.OWNER;
        if (ratingRepository.existsByDealIdAndByOwner(dealId, byOwner)) {
            throw new BusinessRuleException("You already rated this deal");
        }
        ExchangeRating rating = new ExchangeRating();
        rating.setDealId(dealId);
        rating.setByOwner(byOwner);
        rating.setRatedId(byOwner ? deal.getTakerId() : deal.getItem().getOwnerId());
        rating.setRaterName(byOwner ? deal.getItem().getOwnerName() : deal.getTakerName());
        rating.setStars(dto.stars());
        rating.setComment(ItemService.trimmed(dto.comment()));
        ratingRepository.save(rating);
        tellOther(ExchangeEventType.RATED, deal, side);
    }

    // For the job ------------------------------------------------------------------------------

    /** Closes a request nobody answered, or what was agreed and never happened. Does nothing when that has changed. */
    @Transactional
    public void expire(UUID dealId) {
        ExchangeDeal deal = itemLock.lockDeal(dealId);
        boolean forgotten = switch (deal.getStatus()) {
            case REQUESTED -> deal.getAnswerBy().isBefore(ItemCalendar.now());
            case ACCEPTED -> deal.isRent() ? deal.getToDay().isBefore(ItemCalendar.today())
                    : deal.getAcceptedAt().isBefore(ItemCalendar.now().minusDays(DAYS_TO_SELL));
            default -> false;
        };
        if (!forgotten) return;
        boolean agreed = deal.getStatus() == DealStatus.ACCEPTED;
        deal.setStatus(DealStatus.EXPIRED);
        notices.toTaker(ExchangeEventType.EXPIRED, deal);
        if (agreed) notices.toOwner(ExchangeEventType.EXPIRED, deal);
    }

    /** Tells both sides on the last day, and once more when it is late. */
    @Transactional
    public void remind(UUID dealId) {
        ExchangeDeal deal = itemLock.lockDeal(dealId);
        if (deal.getStatus() != DealStatus.HANDED_OVER || deal.getToDay().isAfter(ItemCalendar.today())) return;
        ExchangeEventType type = deal.getToDay().isBefore(ItemCalendar.today()) ? ExchangeEventType.LATE : ExchangeEventType.DUE;
        notices.toTaker(type, deal);
        notices.toOwner(type, deal);
    }

    /** For a user who closed the account. The other side is told. */
    @Transactional
    public void cancelOfClosedAccount(UUID dealId) {
        ExchangeDeal deal = itemLock.lockDeal(dealId);
        if (!DealStatus.OPEN.contains(deal.getStatus())) return;
        deal.setStatus(DealStatus.CANCELLED);
        notices.toTaker(ExchangeEventType.CANCELLED, deal);
        notices.toOwner(ExchangeEventType.CANCELLED, deal);
    }

    // For items, which are locked already ------------------------------------------------------

    void declineRequests(ExchangeItem item) {
        for (ExchangeDeal deal : requestsOf(item)) {
            deal.setStatus(DealStatus.DECLINED);
            notices.toTaker(ExchangeEventType.DECLINED, deal);
        }
    }

    /** When an admin removes an item. What is with another farmer must still come back. */
    void cancelAll(ExchangeItem item) {
        declineRequests(item);
        for (ExchangeDeal deal : dealRepository.findByItem_IdAndStatusIn(item.getId(), List.of(DealStatus.ACCEPTED))) {
            deal.setStatus(DealStatus.CANCELLED);
            notices.toTaker(ExchangeEventType.CANCELLED, deal);
        }
    }

    ItemCalendar calendarOf(ExchangeItem item) {
        return new ItemCalendar(item.getQuantity(),
                dealRepository.findByItem_IdAndStatusIn(item.getId(), DealStatus.TAKING), ItemCalendar.today());
    }

    // Shared -----------------------------------------------------------------------------------

    private List<ExchangeDeal> requestsOf(ExchangeItem item) {
        return dealRepository.findByItem_IdAndStatusIn(item.getId(), List.of(DealStatus.REQUESTED));
    }

    private boolean isFree(ExchangeDeal deal) {
        ItemCalendar calendar = calendarOf(deal.getItem());
        return deal.getQuantity() <= (deal.isRent()
                ? calendar.freeBetween(deal.getFromDay(), deal.getToDay()) : calendar.freeForSale());
    }

    private void requireFree(ExchangeDeal deal) {
        if (!isFree(deal)) throw new BusinessRuleException(deal.isRent() ? NOT_FREE : NOT_LEFT);
    }

    private static void requirePossibleDays(LocalDate from, LocalDate to) {
        LocalDate today = ItemCalendar.today();
        if (from == null || to == null || from.isBefore(today) || to.isBefore(from)
                || to.isAfter(today.plusDays(ItemCalendar.DAYS_AHEAD))
                || ChronoUnit.DAYS.between(from, to) >= ItemCalendar.LONGEST_RENT) {
            throw new BusinessRuleException("Please choose other days");
        }
    }

    private void tellOther(ExchangeEventType type, ExchangeDeal deal, DealSide by) {
        if (by == DealSide.OWNER) notices.toTaker(type, deal);
        else notices.toOwner(type, deal);
    }

    private ExchangeDeal lockAs(DealSide side, UUID userId, UUID dealId, DealStatus... allowed) {
        ExchangeDeal deal = itemLock.lockDeal(dealId);
        if (sideOf(userId, deal) != side) throw new ResourceNotFoundException("Deal not found");
        requireStatus(deal, List.of(allowed));
        return deal;
    }

    private static void requireStatus(ExchangeDeal deal, List<DealStatus> allowed) {
        if (!allowed.contains(deal.getStatus())) throw new BusinessRuleException(CHANGED);
    }

    /** Others do not even learn that the deal exists. */
    static DealSide sideOf(UUID userId, ExchangeDeal deal) {
        if (deal.getTakerId().equals(userId)) return DealSide.TAKER;
        if (deal.getItem().getOwnerId().equals(userId)) return DealSide.OWNER;
        throw new ResourceNotFoundException("Deal not found");
    }
}
