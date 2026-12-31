package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.market.dto.DisputeDTO;
import com.farmabook.farmAbook.market.dto.OrderDetailDTO;
import com.farmabook.farmAbook.market.dto.OrderItemDTO;
import com.farmabook.farmAbook.market.dto.OrderOfBookingDTO;
import com.farmabook.farmAbook.market.dto.OrderSummaryDTO;
import com.farmabook.farmAbook.market.dto.PageDTO;
import com.farmabook.farmAbook.market.dto.PaymentDTO;
import com.farmabook.farmAbook.market.dto.PayoutDTO;
import com.farmabook.farmAbook.market.dto.PersonDTO;
import com.farmabook.farmAbook.market.dto.RatingDTO;
import com.farmabook.farmAbook.market.dto.ShipmentDTO;
import com.farmabook.farmAbook.market.dto.TransportDTO;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.entity.MarketOrder;
import com.farmabook.farmAbook.market.entity.MarketOrderItem;
import com.farmabook.farmAbook.market.entity.MarketRating;
import com.farmabook.farmAbook.market.enums.OrderStatus;
import com.farmabook.farmAbook.market.enums.TradeSide;
import com.farmabook.farmAbook.market.repository.MarketDisputeRepository;
import com.farmabook.farmAbook.market.repository.MarketOrderRepository;
import com.farmabook.farmAbook.market.repository.MarketPaymentRepository;
import com.farmabook.farmAbook.market.repository.MarketPayoutRepository;
import com.farmabook.farmAbook.market.repository.MarketRatingRepository;
import com.farmabook.farmAbook.market.repository.MarketShipmentRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Orders as the buyer, a farmer or an admin may see them. */
@Service
public class OrderQueryService {

    /** From here on both sides need to reach each other. */
    private static final Set<OrderStatus> CONTACTS_SHOWN = EnumSet.of(OrderStatus.PAID, OrderStatus.PICKUP_SCHEDULED,
            OrderStatus.IN_TRANSIT, OrderStatus.COMPLETED, OrderStatus.DISPUTED, OrderStatus.REFUNDED);

    private final MarketOrderRepository orderRepository;
    private final MarketShipmentRepository shipmentRepository;
    private final MarketPaymentRepository paymentRepository;
    private final MarketPayoutRepository payoutRepository;
    private final MarketRatingRepository ratingRepository;
    private final MarketDisputeRepository disputeRepository;
    private final MarketProfileService profileService;
    private final MarketPaymentSettings paymentSettings;
    private final CropNameService cropNameService;

    public OrderQueryService(MarketOrderRepository orderRepository, MarketShipmentRepository shipmentRepository,
                             MarketPaymentRepository paymentRepository, MarketPayoutRepository payoutRepository,
                             MarketRatingRepository ratingRepository, MarketDisputeRepository disputeRepository,
                             MarketProfileService profileService, MarketPaymentSettings paymentSettings,
                             CropNameService cropNameService) {
        this.orderRepository = orderRepository;
        this.shipmentRepository = shipmentRepository;
        this.paymentRepository = paymentRepository;
        this.payoutRepository = payoutRepository;
        this.ratingRepository = ratingRepository;
        this.disputeRepository = disputeRepository;
        this.profileService = profileService;
        this.paymentSettings = paymentSettings;
        this.cropNameService = cropNameService;
    }

    @Transactional(readOnly = true)
    public PageDTO<OrderSummaryDTO> getMine(UUID userId, TradeSide side, List<OrderStatus> status, int page) {
        Pageable pageable = PageRequest.of(page, 20);
        List<OrderStatus> wanted = EnumFilter.orAll(status, OrderStatus.class);
        return side == TradeSide.BUYING
                ? PageDTO.of(orderRepository.findByBuyer_UserIdAndStatusInOrderByCreatedAtDesc(userId, wanted, pageable),
                        o -> toSummary(o, o.getItems(), null))
                : PageDTO.of(orderRepository.findBySeller(userId, wanted, pageable),
                        o -> toSummary(o, itemsOf(o, userId), userId));
    }

    @Transactional(readOnly = true)
    public OrderDetailDTO getDetail(UUID userId, UUID orderId) {
        MarketOrder order = require(orderId);
        if (order.getBuyer().getUserId().equals(userId)) {
            return toDetail(order, TradeSide.BUYING, userId, order.getItems());
        }
        List<MarketOrderItem> own = itemsOf(order, userId);
        if (own.isEmpty()) {
            throw new AccessDeniedException("This order belongs to someone else");
        }
        return toDetail(order, TradeSide.SELLING, userId, own);
    }

    @Transactional(readOnly = true)
    public OrderDetailDTO getDetailForAdmin(UUID orderId) {
        MarketOrder order = require(orderId);
        return toDetail(order, null, null, order.getItems());
    }

    @Transactional(readOnly = true)
    public PageDTO<OrderSummaryDTO> getByStatus(Collection<OrderStatus> statuses, int page) {
        return PageDTO.of(orderRepository.findByStatusInOrderByUpdatedAtAsc(statuses, PageRequest.of(page, 20)),
                o -> toSummary(o, o.getItems(), null));
    }

    /** Null when the vehicle was booked for something else. */
    @Transactional(readOnly = true)
    public OrderOfBookingDTO getOfBooking(UUID userId, UUID bookingId) {
        return orderRepository.findByTransport(bookingId).stream()
                .filter(order -> order.sellerIds().contains(userId))
                .map(order -> new OrderOfBookingDTO(order.getId(), order.getOrderNumber()))
                .findFirst().orElse(null);
    }

    private MarketOrder require(UUID orderId) {
        return orderRepository.findById(orderId).orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private List<MarketOrderItem> itemsOf(MarketOrder order, UUID sellerId) {
        return order.getItems().stream().filter(i -> i.getSeller().getUserId().equals(sellerId)).toList();
    }

    private OrderSummaryDTO toSummary(MarketOrder order, List<MarketOrderItem> items, UUID sellerId) {
        // Of a cancelled order the buyer still wants to see how much it was
        List<MarketOrderItem> live = items.stream().filter(i -> i.getStatus().isLive()).toList();
        List<MarketOrderItem> counted = live.isEmpty() ? items : live;
        return new OrderSummaryDTO(order.getId(), order.getOrderNumber(), order.getCrop().getId(),
                order.getCrop().getCropName(), cropNameService.displayName(order.getCrop(), order.getState()),
                sum(counted, MarketOrderItem::getQuantity), sum(counted, MarketOrderItem::getAmount),
                (int) counted.stream().map(i -> i.getSeller().getUserId()).distinct().count(),
                PersonDTO.of(order.getBuyer()), order.getStatus(),
                sellerId == null ? null
                        : counted.stream().map(MarketOrderItem::getStatus).min(Comparator.naturalOrder()).orElse(null),
                order.getDueAt(), order.getCreatedAt());
    }

    private static BigDecimal sum(List<MarketOrderItem> items, Function<MarketOrderItem, BigDecimal> value) {
        return items.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** {@code side} is null for an admin, who sees everything. */
    private OrderDetailDTO toDetail(MarketOrder order, TradeSide side, UUID userId, List<MarketOrderItem> items) {
        boolean seller = side == TradeSide.SELLING;
        boolean contacts = side == null || CONTACTS_SHOWN.contains(order.getStatus());
        Map<UUID, RatingDTO> ratings = ratingRepository
                .findAllById(items.stream().map(MarketOrderItem::getId).toList()).stream()
                .collect(Collectors.toMap(MarketRating::getOrderItemId, RatingDTO::of));
        List<PayoutDTO> payouts = payoutRepository.findByOrder_IdOrderByKindAsc(order.getId()).stream()
                .filter(p -> side == null || p.getPayee().getUserId().equals(userId))
                .map(PayoutDTO::of).toList();
        return new OrderDetailDTO(
                toSummary(order, items, seller ? userId : null),
                side,
                order.getState().getNameEn(),
                !seller || contacts ? order.getDeliveryAddress() : null,
                contacts && side != TradeSide.BUYING ? profileService.phoneOf(order.getBuyer()) : null,
                items.stream().map(i -> toItem(i, contacts && !seller, ratings.get(i.getId()), seller)).toList(),
                side == TradeSide.BUYING && order.getStatus() == OrderStatus.AWAITING_PAYMENT
                        ? paymentSettings.instructionsFor(order) : null,
                seller ? null : paymentRepository.findFirstByOrder_IdOrderBySubmittedAtDesc(order.getId())
                        .map(PaymentDTO::of).orElse(null),
                shipmentRepository.findById(order.getId()).map(ShipmentDTO::of).orElse(null),
                disputeRepository.findById(order.getId()).map(DisputeDTO::of).orElse(null),
                payouts);
    }

    private OrderItemDTO toItem(MarketOrderItem item, boolean withPhone, RatingDTO rating, boolean own) {
        // The others only need to know that it is coming, not what the farmer tried
        TransportDTO transport = item.hasTransport() || own && item.getTransport() != null
                ? TransportDTO.of(item.getTransport(), own) : null;
        MarketListing listing = item.getListing();
        return new OrderItemDTO(item.getId(), listing.getId(), PersonDTO.of(item.getSeller()),
                withPhone && item.getStatus().isLive() ? profileService.phoneOf(item.getSeller()) : null,
                item.getVariety(), item.getGrade(), listing.getVillage().getNameEn(), listing.getDistrict().getNameEn(),
                item.getQuantity(), item.getPrice(), item.getAmount(), item.getStatus(), rating,
                transport);
    }
}
