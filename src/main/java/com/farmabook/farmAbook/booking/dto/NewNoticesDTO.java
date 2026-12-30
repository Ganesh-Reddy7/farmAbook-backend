package com.farmabook.farmAbook.booking.dto;

import java.time.LocalDateTime;

/** For the check of the phones. They send [until] back as the next since. The newest is null when there is nothing new. */
public record NewNoticesDTO(ServiceNoticeDTO newest, int count, LocalDateTime until) {
}
