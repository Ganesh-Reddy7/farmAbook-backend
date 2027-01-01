package com.farmabook.farmAbook.shop.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

public record EnquiryOrderDTO(@Valid DeliveryDTO delivery, @Size(max = 500) String note) {
}
