package com.farmabook.farmAbook.catalog.crop.service;

import com.farmabook.farmAbook.catalog.crop.dto.CropCategoryOptionDTO;
import com.farmabook.farmAbook.catalog.crop.dto.CropOptionDTO;
import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.crop.repository.CropCategoryRepository;
import com.farmabook.farmAbook.catalog.crop.repository.CropMetaDataRepository;
import com.farmabook.farmAbook.legacy.entity.Crop;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CropMetaDataService {

    @Autowired private CropCategoryRepository cropCategoryRepository;
    @Autowired private CropMetaDataRepository cropRepository;

    @Cacheable("cropCategories")
    public List<CropCategoryOptionDTO> getAllCategories() {
        return cropCategoryRepository.findAll().stream()
                .map(c -> new CropCategoryOptionDTO(c.getId(), c.getName()))
                .sorted((a, b) -> a.getName().compareTo(b.getName()))
                .collect(Collectors.toList());
    }

    @Cacheable(value = "cropsByCategory", key = "#categoryId + ':' + #stateCode")
    public List<CropOptionDTO> getCropsByCategory(UUID categoryId, String stateCode) {
        return cropRepository.findByCategory_IdOrderByCropNameAsc(categoryId).stream()
                .map(crop -> mapToDTO(crop, stateCode))
                .collect(Collectors.toList());
    }

    public List<CropOptionDTO> searchCrops(String search, String stateCode) {
        return cropRepository.searchByName(search).stream()
                .map(crop -> mapToDTO(crop, stateCode))
                .collect(Collectors.toList());
    }

    private CropOptionDTO mapToDTO(CropMetaData crop, String stateCode) {
        String resolvedName = (stateCode != null && !stateCode.isBlank())
                ? crop.getVernacularName(stateCode)  // uses the fallback chain from last message
                : crop.getCropName();                // no state given → plain English name

        return new CropOptionDTO(
                crop.getId(),
                crop.getCropCode(),
                crop.getCropName(),
                crop.getCropType(),
                crop.getScientificName(),
                resolvedName
        );
    }
}
