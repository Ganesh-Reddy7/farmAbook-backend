package com.farmabook.farmAbook.shop.service;

import com.farmabook.farmAbook.shop.repository.ShopEnquiryRepository;
import com.farmabook.farmAbook.shop.repository.ShopLicenceRepository;
import com.farmabook.farmAbook.shop.repository.ShopOrderRepository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Closes what nobody answered or finished, and reminds shops of licences that end. */
@Slf4j
@Component
public class ShopJob {

    private static final int DAYS_BEFORE_END = 30;

    private final ShopOrderRepository orderRepository;
    private final ShopEnquiryRepository enquiryRepository;
    private final ShopLicenceRepository licenceRepository;
    private final ShopOrderService orderService;
    private final ShopEnquiryService enquiryService;
    private final ShopAdminService adminService;

    public ShopJob(ShopOrderRepository orderRepository, ShopEnquiryRepository enquiryRepository,
                   ShopLicenceRepository licenceRepository, ShopOrderService orderService,
                   ShopEnquiryService enquiryService, ShopAdminService adminService) {
        this.orderRepository = orderRepository;
        this.enquiryRepository = enquiryRepository;
        this.licenceRepository = licenceRepository;
        this.orderService = orderService;
        this.enquiryService = enquiryService;
        this.adminService = adminService;
    }

    /** One transaction for each, so that one failure does not hold up the others. */
    @Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT10M")
    public void run() {
        LocalDateTime saved = LocalDateTime.now(); // as the timestamps of the rows
        LocalDate today = ShopClock.today();
        orderRepository.findForgotten(ShopClock.now(), saved.minusDays(ShopOrderService.DAYS_TO_FINISH),
                        saved.minusDays(ShopOrderService.DAYS_TO_FINISH_MACHINE))
                .forEach(id -> attempt(id, () -> orderService.expire(id)));
        orderRepository.findOfClosedAccounts().forEach(id -> attempt(id, () -> orderService.cancelOfClosedAccount(id)));
        enquiryRepository.findOver(saved.minusDays(ShopEnquiryService.DAYS_TO_ANSWER), today)
                .forEach(id -> attempt(id, () -> enquiryService.expire(id)));
        // Not at night, as phones show it
        if (ShopClock.now().getHour() >= 7) {
            licenceRepository.findEnding(today, today.plusDays(DAYS_BEFORE_END))
                    .forEach(id -> attempt(id, () -> adminService.remindOfEnd(id)));
        }
    }

    private void attempt(UUID id, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            log.error("Could not update {} of a shop", id, e);
        }
    }
}
