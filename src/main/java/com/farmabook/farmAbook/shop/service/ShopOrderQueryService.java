package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.catalog.location.entity.Pincode;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.shop.dto.OrderDTO;
import com.farmabook.farmAbook.shop.dto.OrderDetailDTO;
import com.farmabook.farmAbook.shop.dto.ShopSummaryDTO;
import com.farmabook.farmAbook.shop.entity.Shop;
import com.farmabook.farmAbook.shop.entity.ShopOrder;
import com.farmabook.farmAbook.shop.entity.ShopOrderLine;
import com.farmabook.farmAbook.shop.entity.ShopProduct;
import com.farmabook.farmAbook.shop.enums.EnquiryStatus;
import com.farmabook.farmAbook.shop.enums.LicenceStatus;
import com.farmabook.farmAbook.shop.enums.OrderStatus;
import com.farmabook.farmAbook.shop.enums.ShopEventType;
import com.farmabook.farmAbook.shop.enums.ShopSide;
import com.farmabook.farmAbook.shop.repository.ShopEnquiryRepository;
import com.farmabook.farmAbook.shop.repository.ShopEventRepository;
import com.farmabook.farmAbook.shop.repository.ShopLicenceRepository;
import com.farmabook.farmAbook.shop.repository.ShopOrderRepository;
import com.farmabook.farmAbook.shop.repository.ShopProductRepository;
import com.farmabook.farmAbook.shop.repository.ShopRatingRepository;
import com.farmabook.farmAbook.shop.repository.ShopReportRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ShopOrderQueryService {

    private static final int PAGE = 20;

    private final ShopOrderRepository orderRepository;
    private final ShopProductRepository productRepository;
    private final ShopEnquiryRepository enquiryRepository;
    private final ShopRatingRepository ratingRepository;
    private final ShopEventRepository eventRepository;
    private final ShopLicenceRepository licenceRepository;
    private final ShopReportRepository reportRepository;
    private final ShopNotices notices;

    public ShopOrderQueryService(ShopOrderRepository orderRepository, ShopProductRepository productRepository,
                                 ShopEnquiryRepository enquiryRepository, ShopRatingRepository ratingRepository,
                                 ShopEventRepository eventRepository, ShopLicenceRepository licenceRepository,
                                 ShopReportRepository reportRepository, ShopNotices notices) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.enquiryRepository = enquiryRepository;
        this.ratingRepository = ratingRepository;
        this.eventRepository = eventRepository;
        this.licenceRepository = licenceRepository;
        this.reportRepository = reportRepository;
        this.notices = notices;
    }

    /** The latest first. */
    @Transactional(readOnly = true)
    public PageDTO<OrderDTO> getMine(UUID userId, ShopSide side, List<OrderStatus> status, int page) {
        List<OrderStatus> wanted = status == null || status.isEmpty() ? List.of(OrderStatus.values()) : status;
        Pageable pageable = PageRequest.of(page, PAGE, Sort.by(Sort.Direction.DESC, "orderNo"));
        Page<ShopOrder> orders = side == ShopSide.FARMER
                ? orderRepository.findByFarmerIdAndStatusIn(userId, wanted, pageable)
                : orderRepository.findByShop_OwnerIdAndStatusIn(userId, wanted, pageable);
        Map<UUID, String> categories = categoriesOf(orders.getContent());
        return PageDTO.of(orders, o -> toDTO(o, side, categories));
    }

    @Transactional(readOnly = true)
    public OrderDetailDTO getDetail(UUID userId, UUID orderId) {
        ShopOrder o = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        ShopSide side = ShopOrderService.sideOf(userId, o);
        Shop s = o.getShop();
        Pincode pincode = o.getIsDelivery() ? o.getPincode() : s.getPincode();
        return new OrderDetailDTO(toDTO(o, side, categoriesOf(List.of(o))), o.getLines().stream()
                .map(l -> new OrderDetailDTO.Line(l.getProductId(), l.getName(), l.getPack(), l.getPrice(),
                        l.getQuantity(), l.getTotal())).toList(),
                o.getDeliveryCharge(), pincode.getPincode(), o.getIsDelivery() ? o.getPlace() : s.getPlace(),
                ShopMapper.region(pincode), s.getOpensAt(), s.getClosesAt(), o.getEnquiryId(), o.getNote(),
                o.getReasonNote(), ratingRepository.existsById(orderId), stepsOf(orderId));
    }

    /** What is told to both sides is shown once. */
    private List<OrderDetailDTO.Step> stepsOf(UUID orderId) {
        Map<ShopEventType, OrderDetailDTO.Step> steps = new LinkedHashMap<>();
        eventRepository.findByOrderIdOrderByCreatedAtAsc(orderId).stream()
                .filter(e -> e.getType() != ShopEventType.RATED)
                .forEach(e -> steps.putIfAbsent(e.getType(), new OrderDetailDTO.Step(e.getType(), e.getCreatedAt())));
        return List.copyOf(steps.values());
    }

    /** Whether the user bought this and has it. */
    @Transactional(readOnly = true)
    public boolean isDoneFor(UUID farmerId, UUID orderId) {
        return orderRepository.findById(orderId).filter(o -> o.getFarmerId().equals(farmerId)
                && o.getStatus() == OrderStatus.COMPLETED).isPresent();
    }

    @Transactional(readOnly = true)
    public ShopSummaryDTO getSummary(UUID userId, boolean admin) {
        List<OrderStatus> open = List.of(OrderStatus.PLACED, OrderStatus.ACCEPTED, OrderStatus.READY);
        return new ShopSummaryDTO(
                orderRepository.countByShop_OwnerIdAndStatusIn(userId, List.of(OrderStatus.PLACED, OrderStatus.ACCEPTED)),
                enquiryRepository.countByProduct_Shop_OwnerIdAndStatus(userId, EnquiryStatus.OPEN),
                orderRepository.countByFarmerIdAndStatusIn(userId, open), notices.countUnread(userId),
                admin ? licenceRepository.countByStatus(LicenceStatus.PENDING) + reportRepository.countReportedProducts() : 0);
    }

    /** The category of the first product of each order, for its picture. */
    private Map<UUID, String> categoriesOf(List<ShopOrder> orders) {
        if (orders.isEmpty()) return Map.of();
        return productRepository.findByIdIn(orders.stream().map(o -> o.getLines().get(0).getProductId()).toList()).stream()
                .collect(Collectors.toMap(ShopProduct::getId, p -> p.getCategory().getCode()));
    }

    private static OrderDTO toDTO(ShopOrder o, ShopSide side, Map<UUID, String> categories) {
        boolean seller = side == ShopSide.SHOP;
        ShopOrderLine first = o.getLines().get(0);
        return new OrderDTO(o.getId(), o.getOrderNo(), side, o.getShop().getId(),
                seller ? o.getFarmerName() : o.getShop().getName(), seller ? o.getFarmerPhone() : o.getShop().getPhone(),
                first.getName(), categories.get(first.getProductId()), o.getLines().size(), o.getAmount(),
                o.getIsDelivery(), o.getStatus(), o.getPaidAt(), o.getAnswerBy(), o.getCreatedAt());
    }
}
