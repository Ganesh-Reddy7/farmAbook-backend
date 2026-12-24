package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.catalog.crop.service.CropNameService;
import com.farmabook.farmAbook.market.dto.ListingDTO;
import com.farmabook.farmAbook.market.dto.PersonDTO;
import com.farmabook.farmAbook.market.entity.MarketListing;
import com.farmabook.farmAbook.market.enums.ListingFileKind;
import com.farmabook.farmAbook.market.repository.MarketListingFileRepository;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Listings as the app shows them. Call inside a transaction. */
@Component
public class ListingMapper {

    private final MarketListingFileRepository fileRepository;
    private final CropNameService cropNameService;

    public ListingMapper(MarketListingFileRepository fileRepository, CropNameService cropNameService) {
        this.fileRepository = fileRepository;
        this.cropNameService = cropNameService;
    }

    public ListingDTO toDTO(MarketListing listing) {
        return toDTOs(List.of(listing)).get(0);
    }

    public List<ListingDTO> toDTOs(List<MarketListing> listings) {
        Map<UUID, UUID> photos = firstPhotos(listings);
        return listings.stream().map(l -> toDTO(l, photos.get(l.getId()))).toList();
    }

    /** The first photo of each listing, read with one query. */
    public Map<UUID, UUID> firstPhotos(Collection<MarketListing> listings) {
        Map<UUID, UUID> photos = new HashMap<>();
        if (listings.isEmpty()) {
            return photos;
        }
        for (var file : fileRepository.findInfo(listings.stream().map(MarketListing::getId).toList())) {
            if (file.getKind() == ListingFileKind.PHOTO) {
                photos.putIfAbsent(file.getListingId(), file.getId());
            }
        }
        return photos;
    }

    public ListingDTO toDTO(MarketListing l, UUID photoId) {
        return new ListingDTO(l.getId(), l.getCrop().getId(), l.getCrop().getCropName(),
                cropNameService.displayName(l.getCrop(), l.getState()), l.getVariety(), l.getQuantity(),
                l.smallestOrder(), l.getPrice(), l.getNegotiable(), l.getGrade(), l.getOrganic(), l.getAvailableFrom(),
                l.getDistrict().getNameEn(), l.getState().getNameEn(), l.getStatus(), l.getInspectionStatus(),
                PersonDTO.of(l.getSeller()), photoId);
    }
}
