package com.farmabook.farmAbook.exchange.event;

import com.farmabook.farmAbook.exchange.entity.ExchangeDeal;
import com.farmabook.farmAbook.exchange.enums.ExchangeEventType;

/** An item came back (RETURNED) or was sold (SOLD), or the money came later (PAID). Published in its transaction. */
public record DealChangedEvent(ExchangeDeal deal, ExchangeEventType type) {
}
