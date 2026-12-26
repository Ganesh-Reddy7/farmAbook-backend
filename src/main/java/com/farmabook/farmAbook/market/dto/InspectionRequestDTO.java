package com.farmabook.farmAbook.market.dto;

/** A crop to look at, with what the inspector needs to get there. */
public record InspectionRequestDTO(ListingDTO listing, String villageName, String farmerPhone) {
}
