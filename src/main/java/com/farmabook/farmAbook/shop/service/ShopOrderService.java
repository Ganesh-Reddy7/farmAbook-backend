package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.farmer.service.FarmerAccessService;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.shop.dto.DeliveryDTO;
import com.farmabook.farmAbook.shop.dto.EnquiryOrderDTO;
import com.farmabook.farmAbook.shop.dto.OrderRequestDTO;
import com.farmabook.farmAbook.shop.dto.ShopNoteDTO;
import com.farmabook.farmAbook.shop.dto.ShopRatingDTO;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopEnquiry;
import com.farmabook.farmAbook.shop.entity.ShopOrder;
import com.farmabook.farmAbook.shop.entity.ShopOrderLine;
import com.farmabook.farmAbook.shop.entity.ShopProduct;
import com.farmabook.farmAbook.shop.entity.ShopRating;
import com.farmabook.farmAbook.shop.enums.OrderStatus;
import com.farmabook.farmAbook.shop.enums.ShopEventType;
import com.farmabook.farmAbook.shop.enums.ShopSide;
import com.farmabook.farmAbook.shop.repository.ShopOrderRepository;
import com.farmabook.farmAbook.shop.repository.ShopProductRepository;
import com.farmabook.farmAbook.shop.repository.ShopRatingRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Buying, from the order to the rating. Ordering takes the goods off the stock at once; an order that ends early puts
 * them back. Every step locks the shop first and then checks the status.
 */
@Service
public class ShopOrderService {

    static final int HOURS_TO_ANSWER = 48;
    static final int DAYS_TO_FINISH = 14;
    static final int DAYS_TO_FINISH_MACHINE = 60;
    private static final int MOST_OPEN = 10;
    private static final String CHANGED = "This order has changed in the meantime";

    private final ShopOrderRepository orderRepository;
    private final ShopProductRepository productRepository;
    private final ShopRatingRepository ratingRepository;
    private final ProductService productService;
    private final ShopLicences licences;
    private final ShopLock shopLock;
    private final ShopNotices notices;
    private final PincodeService pincodeService;
    private final FarmerAccessService farmerAccessService;

    public ShopOrderService(ShopOrderRepository orderRepository, ShopProductRepository productRepository,
                            ShopRatingRepository ratingRepository, ProductService productService, ShopLicences licences,
                            ShopLock shopLock, ShopNotices notices, PincodeService pincodeService,
                            FarmerAccessService farmerAccessService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.ratingRepository = ratingRepository;
        this.productService = productService;
        this.licences = licences;
        this.shopLock = shopLock;
        this.notices = notices;
        this.pincodeService = pincodeService;
        this.farmerAccessService = farmerAccessService;
    }

    // Ordering ---------------------------------------------------------------------------------

    /** Answers with the id of the new order. */
    @Transactional
    public UUID order(UUID userId, UUID shopId, OrderRequestDTO dto) {
        User farmer = farmerAccessService.requireFarmer(userId).getUser();
        Shop shop = shopLock.lock(shopId);
        if (dto.lines().stream().map(OrderRequestDTO.Line::productId).distinct().count() < dto.lines().size()) {
            throw new BusinessRuleException("Each product can be chosen only once");
        }
        ShopOrder order = begin(farmer, shop, dto.note());
        for (OrderRequestDTO.Line line : dto.lines()) {
            ShopProduct product = shopLock.lockProduct(line.productId());
            if (!product.getShop().getId().equals(shopId)) throw new ResourceNotFoundException("Product not found");
            if (product.getPrice() == null) throw new BusinessRuleException("Please ask for the price first");
            add(order, product, product.getPrice(), line.quantity());
        }
        finish(order, dto.delivery());
        if (order.getAmount().compareTo(dto.amount()) != 0) {
            throw new BusinessRuleException("The prices have changed. Please look at them again");
        }
        return place(order);
    }

    /** Orders at the price the shop has answered with. The enquiry must be locked. */
    UUID orderAnswered(ShopEnquiry enquiry, EnquiryOrderDTO dto) {
        User farmer = farmerAccessService.requireFarmer(enquiry.getFarmerId()).getUser();
        ShopOrder order = begin(farmer, enquiry.getProduct().getShop(), dto.note());
        order.setEnquiryId(enquiry.getId());
        add(order, enquiry.getProduct(), enquiry.getPrice(), enquiry.getQuantity());
        finish(order, dto.delivery());
        return place(order);
    }

    private ShopOrder begin(User farmer, Shop shop, String note) {
        if (shop.getOwnerId().equals(farmer.getUserId())) throw new BusinessRuleException("This is your own shop");
        if (orderRepository.countByFarmerIdAndStatus(farmer.getUserId(), OrderStatus.PLACED) >= MOST_OPEN) {
            throw new BusinessRuleException("You have too many open orders");
        }
        ShopOrder order = new ShopOrder();
        order.setShop(shop);
        order.setFarmerId(farmer.getUserId());
        order.setFarmerName(farmer.getUsername());
        order.setFarmerPhone(farmer.getPhone());
        order.setNote(ShopMapper.trimmed(note));
        order.setAnswerBy(ShopClock.now().plusHours(HOURS_TO_ANSWER));
        return order;
    }

    private void add(ShopOrder order, ShopProduct product, BigDecimal price, int quantity) {
        boolean licensed = ShopLicences.covers(licences.activeOf(product.getShop().getId()), product.getCategory());
        if (!productService.isOrderable(product, licensed)) {
            throw new BusinessRuleException("This product cannot be ordered now");
        }
        if (product.getStock() < quantity) throw new BusinessRuleException("The shop does not have so many");
        ShopOrderLine line = new ShopOrderLine();
        line.setOrder(order);
        line.setProductId(product.getId());
        line.setName(product.getName());
        line.setPack(product.getPack());
        line.setPrice(price);
        line.setQuantity(quantity);
        line.setPosition((short) order.getLines().size());
        order.getLines().add(line);
    }

    private void finish(ShopOrder order, DeliveryDTO delivery) {
        Shop shop = order.getShop();
        BigDecimal goods = order.getLines().stream().map(ShopOrderLine::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        order.setIsDelivery(delivery != null);
        if (delivery != null) {
            List<UUID> ids = order.getLines().stream().map(ShopOrderLine::getProductId).toList();
            if (productRepository.findByIdIn(ids).stream().anyMatch(ShopProduct::getPickupOnly)) {
                throw new BusinessRuleException("Some of these products must be collected at the shop");
            }
            Pincode to = pincodeService.require(delivery.pincode());
            if (shop.getDeliveryKm() == null || Math.round(shop.getPincode().distanceTo(to)) > shop.getDeliveryKm()) {
                throw new BusinessRuleException("The shop does not deliver to this place");
            }
            order.setPincode(to);
            order.setPlace(delivery.place().trim());
            order.setDeliveryCharge(shop.deliveryFor(goods));
        }
        order.setAmount(goods.add(order.getDeliveryCharge()));
        order.setOrderNo(orderRepository.nextNumber());
    }

    /** Only now, as nothing can be refused any more. */
    private UUID place(ShopOrder order) {
        move(order, -1);
        orderRepository.save(order);
        notices.toShop(ShopEventType.PLACED, order);
        return order.getId();
    }

    // Steps ------------------------------------------------------------------------------------

    @Transactional
    public void accept(UUID userId, UUID orderId) {
        ShopOrder order = lockAs(ShopSide.SHOP, userId, orderId, OrderStatus.PLACED);
        // The job that closes old orders runs only every few minutes
        if (order.getAnswerBy().isBefore(ShopClock.now())) throw new BusinessRuleException(CHANGED);
        order.setStatus(OrderStatus.ACCEPTED);
        notices.toFarmer(ShopEventType.ACCEPTED, order);
    }

    @Transactional
    public void decline(UUID userId, UUID orderId, ShopNoteDTO dto) {
        ShopOrder order = lockAs(ShopSide.SHOP, userId, orderId, OrderStatus.PLACED);
        end(order, OrderStatus.DECLINED, dto.note());
        notices.toFarmer(ShopEventType.DECLINED, order);
    }

    /** It can be collected, or it is on the way. */
    @Transactional
    public void ready(UUID userId, UUID orderId) {
        ShopOrder order = lockAs(ShopSide.SHOP, userId, orderId, OrderStatus.ACCEPTED);
        order.setStatus(OrderStatus.READY);
        notices.toFarmer(ShopEventType.READY, order);
    }

    /** The farmer has the goods. Somebody who comes at once needs no step before. */
    @Transactional
    public void complete(UUID userId, UUID orderId, boolean paid) {
        ShopOrder order = lockAs(ShopSide.SHOP, userId, orderId, OrderStatus.ACCEPTED, OrderStatus.READY);
        order.setStatus(OrderStatus.COMPLETED);
        if (paid) order.setPaidAt(LocalDateTime.now());
        notices.toFarmer(ShopEventType.COMPLETED, order);
    }

    @Transactional
    public void markPaid(UUID userId, UUID orderId) {
        ShopOrder order = lockAs(ShopSide.SHOP, userId, orderId, OrderStatus.COMPLETED);
        if (order.getPaidAt() != null) throw new BusinessRuleException(CHANGED);
        order.setPaidAt(LocalDateTime.now());
        notices.toFarmer(ShopEventType.PAID, order);
    }

    /** Farmers until it is ready. A shop declines a new order and cancels only what it has accepted. */
    @Transactional
    public void cancel(UUID userId, UUID orderId, ShopNoteDTO dto) {
        ShopOrder order = shopLock.lockOrder(orderId);
        ShopSide side = sideOf(userId, order);
        requireStatus(order, side == ShopSide.FARMER ? List.of(OrderStatus.PLACED, OrderStatus.ACCEPTED)
                : List.of(OrderStatus.ACCEPTED, OrderStatus.READY));
        end(order, OrderStatus.CANCELLED, dto.note());
        if (side == ShopSide.FARMER) notices.toShop(ShopEventType.CANCELLED, order);
        else notices.toFarmer(ShopEventType.CANCELLED, order);
    }

    @Transactional
    public void rate(UUID userId, UUID orderId, ShopRatingDTO dto) {
        ShopOrder order = lockAs(ShopSide.FARMER, userId, orderId, OrderStatus.COMPLETED);
        if (ratingRepository.existsById(orderId)) throw new BusinessRuleException("You already rated this order");
        Shop shop = order.getShop();
        ShopRating rating = new ShopRating();
        rating.setOrderId(orderId);
        rating.setShopId(shop.getId());
        rating.setFarmerName(order.getFarmerName());
        rating.setStars(dto.stars());
        rating.setComment(ShopMapper.trimmed(dto.comment()));
        ratingRepository.save(rating);
        shop.setRatingTotal(shop.getRatingTotal() + dto.stars());
        shop.setRatingCount(shop.getRatingCount() + 1);
        notices.toShop(ShopEventType.RATED, order);
    }

    // For the job ------------------------------------------------------------------------------

    /** Closes an order nobody answered or finished. Does nothing when that has changed. */
    @Transactional
    public void expire(UUID orderId) {
        ShopOrder order = shopLock.lockOrder(orderId);
        boolean accepted = order.getStatus() == OrderStatus.ACCEPTED || order.getStatus() == OrderStatus.READY;
        int days = order.getEnquiryId() == null ? DAYS_TO_FINISH : DAYS_TO_FINISH_MACHINE;
        boolean forgotten = accepted ? order.getUpdatedAt().isBefore(LocalDateTime.now().minusDays(days))
                : order.getStatus() == OrderStatus.PLACED && order.getAnswerBy().isBefore(ShopClock.now());
        if (!forgotten) return;
        end(order, OrderStatus.EXPIRED, null);
        notices.toFarmer(ShopEventType.EXPIRED, order);
        notices.toShop(ShopEventType.EXPIRED, order);
    }

    @Transactional
    public void cancelOfClosedAccount(UUID orderId) {
        ShopOrder order = shopLock.lockOrder(orderId);
        if (!List.of(OrderStatus.PLACED, OrderStatus.ACCEPTED, OrderStatus.READY).contains(order.getStatus())) return;
        end(order, OrderStatus.CANCELLED, null);
        notices.toFarmer(ShopEventType.CANCELLED, order);
        notices.toShop(ShopEventType.CANCELLED, order);
    }

    // Shared -----------------------------------------------------------------------------------

    /** Puts the goods back on the stock. */
    private void end(ShopOrder order, OrderStatus status, String note) {
        move(order, 1);
        order.setStatus(status);
        order.setReasonNote(ShopMapper.trimmed(note));
    }

    /** Takes the goods off the stock (-1) or puts them back (1). */
    private void move(ShopOrder order, int sign) {
        Map<UUID, Integer> quantities = order.getLines().stream()
                .collect(Collectors.toMap(ShopOrderLine::getProductId, ShopOrderLine::getQuantity));
        productRepository.findByIdIn(quantities.keySet())
                .forEach(p -> p.setStock(p.getStock() + sign * quantities.get(p.getId())));
    }

    private ShopOrder lockAs(ShopSide side, UUID userId, UUID orderId, OrderStatus... allowed) {
        ShopOrder order = shopLock.lockOrder(orderId);
        if (sideOf(userId, order) != side) throw new ResourceNotFoundException("Order not found");
        requireStatus(order, List.of(allowed));
        return order;
    }

    private static void requireStatus(ShopOrder order, List<OrderStatus> allowed) {
        if (!allowed.contains(order.getStatus())) throw new BusinessRuleException(CHANGED);
    }

    /** Others do not even learn that the order exists. */
    static ShopSide sideOf(UUID userId, ShopOrder order) {
        if (order.getFarmerId().equals(userId)) return ShopSide.FARMER;
        if (order.getShop().getOwnerId().equals(userId)) return ShopSide.SHOP;
        throw new ResourceNotFoundException("Order not found");
    }
}
