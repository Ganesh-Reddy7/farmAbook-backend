package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.market.dto.DisputeDecisionDTO;
import com.farmabook.farmAbook.market.dto.DisputeRequestDTO;
import com.farmabook.farmAbook.market.dto.RatingRequestDTO;
import com.farmabook.farmAbook.market.dto.ShipmentRequestDTO;
import com.farmabook.farmAbook.market.entity.MarketDispute;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.entity.MarketOrderItem;
import com.farmabook.farmAbook.market.entity.MarketPayment;
import com.farmabook.farmAbook.market.entity.MarketPayout;
import com.farmabook.farmAbook.market.entity.MarketProfile;
import com.farmabook.farmAbook.market.entity.MarketRating;
import com.farmabook.farmAbook.market.entity.MarketShipment;
import com.farmabook.farmAbook.market.enums.DisputeStatus;
import com.farmabook.farmAbook.market.enums.ListingStatus;
import com.farmabook.farmAbook.market.enums.NotificationType;
import com.farmabook.farmAbook.market.enums.OrderItemStatus;
import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.market.enums.PaymentStatus;
import com.farmabook.farmAbook.market.enums.PayoutKind;
import com.farmabook.farmAbook.market.enums.PayoutStatus;
import com.farmabook.farmAbook.market.repository.MarketDisputeRepository;
import com.farmabook.farmAbook.market.repository.MarketListingRepository;
import com.farmabook.farmAbook.market.repository.MarketOrderRepository;
import com.farmabook.farmAbook.market.repository.MarketPaymentRepository;
import com.farmabook.farmAbook.market.repository.MarketPayoutRepository;
import com.farmabook.farmAbook.market.repository.MarketProfileRepository;
import com.farmabook.farmAbook.market.repository.MarketRatingRepository;
import com.farmabook.farmAbook.market.repository.MarketShipmentRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Moves an order from step to step. Every method locks the order first and refuses a step that does not
 * fit the current status, so repeated or simultaneous requests cannot pay, deliver or refund twice.
 */
@Service
public class OrderFlowService {

    private static final Set<OrderStatus> BEFORE_PAYMENT =
            EnumSet.of(OrderStatus.AWAITING_FARMERS, OrderStatus.AWAITING_PAYMENT);
    private static final Set<OrderStatus> UNDER_WAY =
            EnumSet.of(OrderStatus.PAID, OrderStatus.PICKUP_SCHEDULED, OrderStatus.IN_TRANSIT);

    private final MarketOrderRepository orderRepository;
    private final MarketListingRepository listingRepository;
    private final MarketShipmentRepository shipmentRepository;
    private final MarketPaymentRepository paymentRepository;
    private final MarketPayoutRepository payoutRepository;
    private final MarketRatingRepository ratingRepository;
    private final MarketDisputeRepository disputeRepository;
    private final MarketProfileRepository profileRepository;
    private final MarketNotificationService notifications;
    private final MarketPaymentSettings paymentSettings;

    public OrderFlowService(MarketOrderRepository orderRepository, MarketListingRepository listingRepository,
                            MarketShipmentRepository shipmentRepository, MarketPaymentRepository paymentRepository,
                            MarketPayoutRepository payoutRepository, MarketRatingRepository ratingRepository,
                            MarketDisputeRepository disputeRepository, MarketProfileRepository profileRepository,
                            MarketNotificationService notifications, MarketPaymentSettings paymentSettings) {
        this.orderRepository = orderRepository;
        this.listingRepository = listingRepository;
        this.shipmentRepository = shipmentRepository;
        this.paymentRepository = paymentRepository;
        this.payoutRepository = payoutRepository;
        this.ratingRepository = ratingRepository;
        this.disputeRepository = disputeRepository;
        this.profileRepository = profileRepository;
        this.notifications = notifications;
        this.paymentSettings = paymentSettings;
    }

    // Farmers confirm ---------------------------------------------------------------------------

    @Transactional
    public void answerItem(UUID sellerId, UUID orderId, UUID itemId, boolean accept) {
        MarketOrder order = lock(orderId);
        MarketOrderItem item = requireOwnItem(order, itemId, sellerId);
        requireStatus(order, OrderStatus.AWAITING_FARMERS);
        if (item.getStatus() != OrderItemStatus.PENDING) {
            throw new BusinessRuleException("You already answered this order");
        }
        if (accept) {
            item.setStatus(OrderItemStatus.ACCEPTED);
        } else {
            decline(order, item);
        }
        finishAnswers(order);
    }

    private void decline(MarketOrder order, MarketOrderItem item) {
        drop(List.of(item), OrderItemStatus.DECLINED);
        notifications.aboutOrder(order.getBuyer().getUserId(), NotificationType.ORDER_ITEM_DECLINED, order,
                item.getSeller().getDisplayName(), item.getAmount());
    }

    /** Once all farmers have answered, the buyer pays for what is left. */
    private void finishAnswers(MarketOrder order) {
        if (order.getItems().stream().anyMatch(i -> i.getStatus() == OrderItemStatus.PENDING)) {
            return;
        }
        order.updateTotal();
        if (order.liveItems().isEmpty()) {
            order.moveTo(OrderStatus.CANCELLED, null);
            notifications.aboutOrder(order.getBuyer().getUserId(), NotificationType.ORDER_CANCELLED, order, null, null);
            return;
        }
        order.moveTo(OrderStatus.AWAITING_PAYMENT, LocalDateTime.now().plus(OrderPlacementService.TIME_TO_PAY));
        notifications.aboutOrder(order.getBuyer().getUserId(), NotificationType.ORDER_READY_TO_PAY, order, null,
                order.getTotal());
    }

    @Transactional
    public void cancel(UUID buyerId, UUID orderId) {
        MarketOrder order = lock(orderId);
        requireBuyer(order, buyerId);
        if (!BEFORE_PAYMENT.contains(order.getStatus())) {
            throw new BusinessRuleException("This order can no longer be cancelled");
        }
        cancel(order);
    }

    private void cancel(MarketOrder order) {
        List<MarketOrderItem> live = order.liveItems();
        drop(live, OrderItemStatus.CANCELLED);
        order.moveTo(OrderStatus.CANCELLED, null);
        live.stream().map(i -> i.getSeller().getUserId()).distinct().forEach(seller ->
                notifications.aboutOrder(seller, NotificationType.ORDER_CANCELLED, order,
                        order.getBuyer().getDisplayName(), null));
    }

    /** Steps that ran out of time. Listings of farmers who did not answer are paused, as they seem out of date. */
    @Transactional
    public void expire(UUID orderId) {
        MarketOrder order = lock(orderId);
        if (order.getDueAt() == null || order.getDueAt().isAfter(LocalDateTime.now())) {
            return; // someone acted in the meantime
        }
        if (order.getStatus() == OrderStatus.AWAITING_FARMERS) {
            for (MarketOrderItem item : order.getItems()) {
                if (item.getStatus() == OrderItemStatus.PENDING) {
                    decline(order, item);
                    if (item.getListing().getStatus() == ListingStatus.ACTIVE) {
                        item.getListing().setStatus(ListingStatus.PAUSED);
                    }
                }
            }
            finishAnswers(order);
        } else if (order.getStatus() == OrderStatus.AWAITING_PAYMENT) {
            cancel(order);
            notifications.aboutOrder(order.getBuyer().getUserId(), NotificationType.ORDER_CANCELLED, order, null, null);
        }
    }

    // Payment -----------------------------------------------------------------------------------

    @Transactional
    public void submitPayment(UUID buyerId, UUID orderId, String reference) {
        MarketOrder order = lock(orderId);
        requireBuyer(order, buyerId);
        requireStatus(order, OrderStatus.AWAITING_PAYMENT);
        if (!paymentSettings.isSetUp()) {
            throw new BusinessRuleException("Payments are not set up yet");
        }
        if (paymentRepository.existsByReferenceIgnoreCaseAndStatusNot(reference, PaymentStatus.REJECTED)) {
            throw new BusinessRuleException("This transaction number was already used");
        }
        MarketPayment payment = new MarketPayment();
        payment.setOrder(order);
        payment.setAmount(order.getTotal());
        payment.setReference(reference);
        paymentRepository.save(payment);
        order.moveTo(OrderStatus.PAYMENT_REVIEW, null);
    }

    /** An admin has seen the money on the account. It is held until the delivery. */
    @Transactional
    public void confirmPayment(UUID paymentId) {
        MarketPayment payment = lockSubmitted(paymentId);
        MarketOrder order = payment.getOrder();
        payment.setStatus(PaymentStatus.HELD);
        payment.setDecidedAt(LocalDateTime.now());
        order.moveTo(OrderStatus.PAID, null);
        notifications.aboutOrder(order.getBuyer().getUserId(), NotificationType.PAYMENT_CONFIRMED, order, null,
                payment.getAmount());
        amountsBySeller(order.liveItems()).forEach((seller, amount) ->
                notifications.aboutOrder(seller.getUserId(), NotificationType.PAYMENT_CONFIRMED, order,
                        order.getBuyer().getDisplayName(), amount));
    }

    @Transactional
    public void rejectPayment(UUID paymentId, String note) {
        MarketPayment payment = lockSubmitted(paymentId);
        MarketOrder order = payment.getOrder();
        payment.setStatus(PaymentStatus.REJECTED);
        payment.setNote(note);
        payment.setDecidedAt(LocalDateTime.now());
        order.moveTo(OrderStatus.AWAITING_PAYMENT, LocalDateTime.now().plus(OrderPlacementService.TIME_TO_PAY));
        notifications.aboutOrder(order.getBuyer().getUserId(), NotificationType.PAYMENT_REJECTED, order, null,
                payment.getAmount());
    }

    private MarketPayment lockSubmitted(UUID paymentId) {
        MarketPayment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        // Only the holder of the lock may trust the order's status, which moves together with the payment
        requireStatus(lock(payment.getOrder().getId()), OrderStatus.PAYMENT_REVIEW);
        return payment;
    }

    // Transport ---------------------------------------------------------------------------------

    /** The buyer sends one vehicle to all farmers of the order. Can be changed until the first one hands over. */
    @Transactional
    public void schedulePickup(UUID buyerId, UUID orderId, ShipmentRequestDTO dto) {
        MarketOrder order = lock(orderId);
        requireBuyer(order, buyerId);
        List<MarketOrderItem> toCollect = order.liveItems().stream().filter(i -> !i.hasTransport()).toList();
        boolean started = toCollect.stream().anyMatch(i -> i.getStatus() == OrderItemStatus.HANDED_OVER);
        if (started || (order.getStatus() != OrderStatus.PAID && order.getStatus() != OrderStatus.PICKUP_SCHEDULED)) {
            throw new BusinessRuleException("The pickup can no longer be changed");
        }
        if (toCollect.isEmpty()) {
            throw new BusinessRuleException("The farmers already booked the transport");
        }
        MarketShipment shipment = shipmentRepository.findById(orderId).orElseGet(MarketShipment::new);
        shipment.setOrderId(orderId);
        shipment.setPickupDate(dto.pickupDate());
        shipment.setVehicleNumber(dto.vehicleNumber().trim().toUpperCase());
        shipment.setDriverName(dto.driverName().trim());
        shipment.setDriverPhone(dto.driverPhone());
        shipmentRepository.save(shipment);
        order.moveTo(OrderStatus.PICKUP_SCHEDULED, null);
        amountsBySeller(toCollect).forEach((seller, amount) ->
                notifications.aboutOrder(seller.getUserId(), NotificationType.PICKUP_SCHEDULED, order,
                        order.getBuyer().getDisplayName(), null));
    }

    @Transactional
    public void handOver(UUID sellerId, UUID orderId, UUID itemId) {
        MarketOrder order = lock(orderId);
        MarketOrderItem item = requireOwnItem(order, itemId, sellerId);
        // With an own vehicle the farmer does not wait for the buyer to plan the pickup
        if (!(item.hasTransport() && order.getStatus() == OrderStatus.PAID)) {
            requireStatus(order, OrderStatus.PICKUP_SCHEDULED);
        }
        if (item.getStatus() != OrderItemStatus.ACCEPTED) {
            throw new BusinessRuleException("You already answered this order");
        }
        item.setStatus(OrderItemStatus.HANDED_OVER);
        if (order.liveItems().stream().allMatch(i -> i.getStatus() == OrderItemStatus.HANDED_OVER)) {
            order.moveTo(OrderStatus.IN_TRANSIT, null);
            shipmentRepository.findById(orderId).ifPresent(s -> s.setDepartedAt(LocalDateTime.now()));
            notifications.aboutOrder(order.getBuyer().getUserId(), NotificationType.ORDER_DISPATCHED, order, null, null);
        }
    }

    /** The buyer has the crop, so the farmers get their money. */
    @Transactional
    public void confirmDelivery(UUID buyerId, UUID orderId) {
        MarketOrder order = lock(orderId);
        requireBuyer(order, buyerId);
        requireStatus(order, OrderStatus.IN_TRANSIT);
        finish(order, order.liveItems(), BigDecimal.ZERO);
    }

    /** Pays the farmers of the delivered items in proportion, and the rest back to the buyer. */
    private void finish(MarketOrder order, List<MarketOrderItem> delivered, BigDecimal refund) {
        BigDecimal deliveredTotal = delivered.stream().map(MarketOrderItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal toShare = order.getTotal().subtract(refund);
        delivered.forEach(item -> item.setStatus(OrderItemStatus.DELIVERED));
        BigDecimal left = toShare;
        var shares = new ArrayList<>(amountsBySeller(delivered).entrySet());
        for (int i = 0; i < shares.size(); i++) {
            // The last farmer gets what is left, so rounding never loses or creates a paisa
            BigDecimal share = i == shares.size() - 1 ? left
                    : toShare.multiply(shares.get(i).getValue()).divide(deliveredTotal, 2, RoundingMode.HALF_UP);
            left = left.subtract(share);
            MarketProfile seller = shares.get(i).getKey();
            addPayout(order, seller, PayoutKind.FARMER, share);
            notifications.aboutOrder(seller.getUserId(), NotificationType.ORDER_DELIVERED, order,
                    order.getBuyer().getDisplayName(), share);
        }
        addPayout(order, order.getBuyer(), PayoutKind.REFUND, refund);
        shipmentRepository.findById(order.getId()).ifPresent(s -> s.setDeliveredAt(LocalDateTime.now()));
        paymentRepository.findFirstByOrder_IdOrderBySubmittedAtDesc(order.getId())
                .ifPresent(p -> p.setStatus(PaymentStatus.RELEASED));
        order.moveTo(delivered.isEmpty() ? OrderStatus.REFUNDED : OrderStatus.COMPLETED, null);
    }

    private void addPayout(MarketOrder order, MarketProfile payee, PayoutKind kind, BigDecimal amount) {
        if (amount.signum() <= 0) {
            return;
        }
        MarketPayout payout = new MarketPayout();
        payout.setOrder(order);
        payout.setPayee(payee);
        payout.setKind(kind);
        payout.setAmount(amount);
        payoutRepository.save(payout);
    }

    @Transactional
    public void markPayoutPaid(UUID payoutId, String reference) {
        MarketPayout payout = payoutRepository.lock(payoutId)
                .orElseThrow(() -> new ResourceNotFoundException("Payout not found"));
        if (payout.getStatus() == PayoutStatus.PAID) {
            throw new BusinessRuleException("This amount is already paid");
        }
        payout.setStatus(PayoutStatus.PAID);
        payout.setReference(reference);
        payout.setPaidAt(LocalDateTime.now());
        notifications.aboutOrder(payout.getPayee().getUserId(), NotificationType.PAYOUT_SENT, payout.getOrder(), null,
                payout.getAmount());
    }

    // Ratings -----------------------------------------------------------------------------------

    @Transactional
    public void rate(UUID buyerId, UUID orderId, UUID itemId, RatingRequestDTO dto) {
        MarketOrder order = lock(orderId);
        requireBuyer(order, buyerId);
        MarketOrderItem item = requireItem(order, itemId);
        if (item.getStatus() != OrderItemStatus.DELIVERED) {
            throw new BusinessRuleException("You can rate the farmer after the delivery");
        }
        if (ratingRepository.existsById(itemId)) {
            throw new BusinessRuleException("You already rated this farmer");
        }
        MarketRating rating = new MarketRating();
        rating.setOrderItemId(itemId);
        rating.setSeller(item.getSeller());
        rating.setBuyer(order.getBuyer());
        rating.setStars(dto.stars());
        rating.setComment(dto.comment() == null || dto.comment().isBlank() ? null : dto.comment().trim());
        ratingRepository.save(rating);
        notifications.aboutOrder(item.getSeller().getUserId(), NotificationType.RATING_RECEIVED, order,
                order.getBuyer().getDisplayName(), BigDecimal.valueOf(dto.stars()));
        profileRepository.addRating(item.getSeller().getUserId(), dto.stars());
    }

    // Problems ----------------------------------------------------------------------------------

    /** Stops the order and keeps the money held until an admin decides. */
    @Transactional
    public void openDispute(UUID userId, UUID orderId, DisputeRequestDTO dto) {
        MarketOrder order = lock(orderId);
        MarketProfile me = order.getBuyer().getUserId().equals(userId) ? order.getBuyer()
                : order.liveItems().stream().map(MarketOrderItem::getSeller)
                        .filter(s -> s.getUserId().equals(userId)).findFirst()
                        .orElseThrow(() -> new AccessDeniedException("This order belongs to someone else"));
        if (!UNDER_WAY.contains(order.getStatus())) {
            throw new BusinessRuleException("A problem can be reported between payment and delivery");
        }
        MarketDispute dispute = new MarketDispute();
        dispute.setOrderId(orderId);
        dispute.setOpenedBy(me);
        dispute.setReason(dto.reason());
        dispute.setDescription(dto.description().trim());
        if (dto.image() != null) {
            dispute.setPhoto(MarketProfileService.decodeImage(dto.image()));
        }
        disputeRepository.save(dispute);
        order.moveTo(OrderStatus.DISPUTED, null);
        people(order).filter(id -> !id.equals(userId)).forEach(id ->
                notifications.aboutOrder(id, NotificationType.DISPUTE_OPENED, order, me.getDisplayName(), null));
    }

    @Transactional
    public void resolveDispute(UUID orderId, DisputeDecisionDTO dto) {
        MarketOrder order = lock(orderId);
        requireStatus(order, OrderStatus.DISPUTED);
        BigDecimal refund = dto.refundAmount();
        if (refund.compareTo(order.getTotal()) > 0) {
            throw new BusinessRuleException("The refund cannot be more than the order");
        }
        boolean full = refund.compareTo(order.getTotal()) == 0;
        List<MarketOrderItem> handedOver = order.liveItems().stream()
                .filter(i -> i.getStatus() == OrderItemStatus.HANDED_OVER).toList();
        List<MarketOrderItem> stillThere = order.liveItems().stream()
                .filter(i -> i.getStatus() == OrderItemStatus.ACCEPTED).toList();
        BigDecimal notHandedOver = stillThere.stream().map(MarketOrderItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (refund.compareTo(notHandedOver) < 0) {
            throw new BusinessRuleException("The refund must cover what was not handed over");
        }
        MarketDispute dispute = disputeRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Problem not found"));
        dispute.setStatus(DisputeStatus.RESOLVED);
        dispute.setResolution(dto.resolution().trim());
        dispute.setRefundAmount(refund);
        dispute.setResolvedAt(LocalDateTime.now());
        people(order).toList().forEach(id ->
                notifications.aboutOrder(id, NotificationType.DISPUTE_RESOLVED, order, null, refund));
        drop(stillThere, OrderItemStatus.CANCELLED);
        if (full) {
            handedOver.forEach(item -> item.setStatus(OrderItemStatus.CANCELLED));
        }
        finish(order, full ? List.of() : handedOver, refund);
    }

    // Shared ------------------------------------------------------------------------------------

    private MarketOrder lock(UUID orderId) {
        return orderRepository.lock(orderId).orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private void requireStatus(MarketOrder order, OrderStatus status) {
        if (order.getStatus() != status) {
            throw new BusinessRuleException("The order has already moved on. Please refresh");
        }
    }

    private void requireBuyer(MarketOrder order, UUID userId) {
        if (!order.getBuyer().getUserId().equals(userId)) {
            throw new AccessDeniedException("This order belongs to someone else");
        }
    }

    private MarketOrderItem requireItem(MarketOrder order, UUID itemId) {
        return order.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private MarketOrderItem requireOwnItem(MarketOrder order, UUID itemId, UUID sellerId) {
        MarketOrderItem item = requireItem(order, itemId);
        if (!item.getSeller().getUserId().equals(sellerId)) {
            throw new AccessDeniedException("This order belongs to someone else");
        }
        return item;
    }

    /** Takes items out of the order and puts the crop back on sale. */
    private void drop(List<MarketOrderItem> items, OrderItemStatus status) {
        if (items.isEmpty()) {
            return;
        }
        Map<UUID, MarketListing> listings = listingRepository
                .lockAll(items.stream().map(i -> i.getListing().getId()).toList())
                .stream().collect(Collectors.toMap(MarketListing::getId, l -> l));
        for (MarketOrderItem item : items) {
            MarketListing listing = listings.get(item.getListing().getId());
            listing.setQuantity(listing.getQuantity().add(item.getQuantity()));
            item.setStatus(status);
        }
    }

    private Map<MarketProfile, BigDecimal> amountsBySeller(List<MarketOrderItem> items) {
        return items.stream().collect(Collectors.toMap(MarketOrderItem::getSeller, MarketOrderItem::getAmount,
                BigDecimal::add, LinkedHashMap::new));
    }

    private Stream<UUID> people(MarketOrder order) {
        return Stream.concat(Stream.of(order.getBuyer().getUserId()),
                order.liveItems().stream().map(i -> i.getSeller().getUserId())).distinct();
    }
}
