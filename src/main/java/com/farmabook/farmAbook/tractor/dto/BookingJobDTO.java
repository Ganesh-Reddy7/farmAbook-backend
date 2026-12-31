package com.farmabook.farmAbook.tractor.dto;

/**
 * The job of a booking.
 *
 * @param returnSaved true when its earnings are already in the returns
 */
public record BookingJobDTO(TractorScheduleResponse job, boolean returnSaved) {
}
