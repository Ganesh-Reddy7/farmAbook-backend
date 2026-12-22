package com.farmabook.farmAbook.catalog.crop.controller;

import com.farmabook.farmAbook.catalog.crop.dto.CropCategoryOptionDTO;
import com.farmabook.farmAbook.catalog.crop.dto.CropOptionDTO;
import com.farmabook.farmAbook.catalog.crop.service.CropMetaDataService;
import com.farmabook.farmAbook.legacy.service.CropService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/cropMetaData")
public class CropMetaDataController {

    @Autowired
    private CropMetaDataService cropService;

    @GetMapping("/categories")
    public List<CropCategoryOptionDTO> getCategories() {
        return cropService.getAllCategories();
    }

    @GetMapping("/crops")
    public List<CropOptionDTO> getCrops(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String stateCode) {

        if (search != null && !search.isBlank()) {
            return cropService.searchCrops(search, stateCode);
        }
        return cropService.getCropsByCategory(categoryId, stateCode);
    }
}
