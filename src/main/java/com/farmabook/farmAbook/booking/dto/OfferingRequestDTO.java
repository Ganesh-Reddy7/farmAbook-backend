package com.farmabook.farmAbook.booking.dto;

import com.farmabook.farmAbook.common.util.Base64Image;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

/**
 * The document is needed the first time, with another licence number and after a rejection.
 *
 * @param adultsOnly the leader of a group confirms that all workers are 18 or older, not needed for machines
 */
public record OfferingRequestDTO(
        @NotBlank(message = "Licence number is required") @Size(max = 60) String licenceNumber,
        @Size(max = Base64Image.MAX_LENGTH, message = "The picture is too large") String document,
        @NotNull(message = "Machines are required") @Min(1) @Max(100) Short machines,
        @NotEmpty(message = "Prices are required") @Size(max = 50) List<@Valid @NotNull Price> prices,
        @NotEmpty(message = "Times are required") @Size(max = 70) List<@Valid @NotNull Slot> slots,
        Boolean adultsOnly) {

    public record Price(
            @NotBlank String workCode,
            @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
            @DecimalMin("0.01") @Digits(integer = 6, fraction = 2) BigDecimal minQuantity,
            @DecimalMin("0.01") @Digits(integer = 6, fraction = 2) BigDecimal maxQuantity,
            @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal minCharge,
            @DecimalMin("0.01") @Digits(integer = 6, fraction = 2) BigDecimal maxLoad) {
    }

    public record Slot(@NotNull @Min(1) @Max(7) Short weekday, @NotNull LocalTime start, @NotNull LocalTime end) {
    }
}
