package com.farmabook.farmAbook.booking.event;

import com.farmabook.farmAbook.booking.entity.ServiceBooking;
import com.farmabook.farmAbook.booking.enums.ServiceEventType;

/** A booking took a step. Published in its transaction, after the change. */
public record BookingChangedEvent(ServiceBooking booking, ServiceEventType type) {
}
