package com.farmabook.farmAbook.catalog.location.controller;

import com.farmabook.farmAbook.catalog.location.dto.PincodeDTO;
import com.farmabook.farmAbook.catalog.location.service.PincodeService;
import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Needs a login, unlike the other locations, because it can ask another server. */
@RestController
@RequestMapping("/api/pincodes")
public class PincodeController {

    private final PincodeService pincodeService;

    public PincodeController(PincodeService pincodeService) {
        this.pincodeService = pincodeService;
    }

    @GetMapping("/{pincode}")
    public ResponseEntity<ApiResponse<PincodeDTO>> find(@PathVariable String pincode) {
        return ApiResponseUtil.success("PIN code found", PincodeDTO.of(pincodeService.require(pincode)));
    }

    /** About how many km it is by road. */
    @GetMapping("/{from}/road/{to}")
    public ResponseEntity<ApiResponse<Integer>> getRoad(@PathVariable String from, @PathVariable String to) {
        return ApiResponseUtil.success("Distance estimated",
                PincodeService.roadKilometres(pincodeService.require(from), pincodeService.require(to)));
    }
}
