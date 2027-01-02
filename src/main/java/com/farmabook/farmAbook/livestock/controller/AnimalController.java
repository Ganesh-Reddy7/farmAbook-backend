package com.farmabook.farmAbook.livestock.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.PageDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.livestock.dto.AnimalDTO;
import com.farmabook.farmAbook.livestock.dto.AnimalDetailDTO;
import com.farmabook.farmAbook.livestock.dto.AnimalRequestDTO;
import com.farmabook.farmAbook.livestock.dto.AskDTO;
import com.farmabook.farmAbook.livestock.dto.KindDTO;
import com.farmabook.farmAbook.livestock.dto.ListingStatusDTO;
import com.farmabook.farmAbook.livestock.dto.PhotoDataDTO;
import com.farmabook.farmAbook.livestock.dto.ReportRequestDTO;
import com.farmabook.farmAbook.livestock.enums.AnimalSort;
import com.farmabook.farmAbook.livestock.enums.ListingStatus;
import com.farmabook.farmAbook.livestock.enums.Sex;
import com.farmabook.farmAbook.livestock.service.AnimalService;
import com.farmabook.farmAbook.livestock.service.RequestService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Animals for sale. */
@RestController
@RequestMapping("/api/livestock")
public class AnimalController {

    private static final int WIDEST = 500;

    private final AnimalService animalService;
    private final RequestService requestService;

    public AnimalController(AnimalService animalService, RequestService requestService) {
        this.animalService = animalService;
        this.requestService = requestService;
    }

    /** What can be sold, with the breeds. */
    @GetMapping("/kinds")
    public ResponseEntity<ApiResponse<List<KindDTO>>> getKinds() {
        return ApiResponseUtil.success("Kinds fetched successfully", animalService.getKinds());
    }

    @GetMapping("/animals")
    public ResponseEntity<ApiResponse<PageDTO<AnimalDTO>>> search(
            @AuthenticationPrincipal UUID userId, @RequestParam String pincode,
            @RequestParam(defaultValue = "50") int radius, @RequestParam(required = false) String kind,
            @RequestParam(required = false) String breed, @RequestParam(required = false) Sex sex,
            @RequestParam(required = false) BigDecimal minMilk, @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String text, @RequestParam(defaultValue = "NEAREST") AnimalSort sort,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Animals fetched successfully", animalService.search(userId,
                new AnimalService.Search(pincode, Math.min(radius, WIDEST), kind, breed, sex, minMilk, maxPrice, text, sort),
                page));
    }

    @GetMapping("/animals/mine")
    public ResponseEntity<ApiResponse<PageDTO<AnimalDTO>>> getMine(
            @AuthenticationPrincipal UUID userId, @RequestParam(required = false) List<ListingStatus> status,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Animals fetched successfully", animalService.getMine(userId, status, page));
    }

    @GetMapping("/animals/{animalId}")
    public ResponseEntity<ApiResponse<AnimalDetailDTO>> getOne(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID animalId,
            @RequestParam(required = false) String pincode) {
        return ApiResponseUtil.success("Animal fetched successfully", animalService.getDetail(userId, animalId, pincode));
    }

    /** Answers with the id of the new animal. */
    @PostMapping("/animals")
    public ResponseEntity<ApiResponse<UUID>> create(
            @AuthenticationPrincipal UUID userId, @RequestBody @Valid AnimalRequestDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Animal added", animalService.create(userId, dto));
    }

    @PutMapping("/animals/{animalId}")
    public ResponseEntity<ApiResponse<Void>> update(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID animalId, @RequestBody @Valid AnimalRequestDTO dto) {
        animalService.update(userId, animalId, dto);
        return ApiResponseUtil.success("Animal saved", null);
    }

    @PostMapping("/animals/{animalId}/status")
    public ResponseEntity<ApiResponse<Void>> setStatus(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID animalId, @RequestBody @Valid ListingStatusDTO dto) {
        animalService.setStatus(userId, animalId, dto.status());
        return ApiResponseUtil.success("Animal saved", null);
    }

    @PostMapping("/animals/{animalId}/renew")
    public ResponseEntity<ApiResponse<Void>> renew(@AuthenticationPrincipal UUID userId, @PathVariable UUID animalId) {
        animalService.renew(userId, animalId);
        return ApiResponseUtil.success("Animal renewed", null);
    }

    @PostMapping("/animals/{animalId}/photos")
    public ResponseEntity<ApiResponse<UUID>> addPhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID animalId, @RequestBody @Valid PhotoDataDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Photo added", animalService.addPhoto(userId, animalId, dto));
    }

    @DeleteMapping("/animals/{animalId}/photos/{photoId}")
    public ResponseEntity<ApiResponse<Void>> deletePhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID animalId, @PathVariable UUID photoId) {
        animalService.deletePhoto(userId, animalId, photoId);
        return ApiResponseUtil.success("Photo deleted", null);
    }

    @GetMapping("/photos/{photoId}")
    public ResponseEntity<ApiResponse<PhotoDataDTO>> getPhoto(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID photoId) {
        return ApiResponseUtil.success("Photo fetched successfully", animalService.getPhoto(userId, photoId));
    }

    @PostMapping("/animals/{animalId}/report")
    public ResponseEntity<ApiResponse<Void>> report(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID animalId, @RequestBody @Valid ReportRequestDTO dto) {
        animalService.report(userId, animalId, dto);
        return ApiResponseUtil.success("Report saved", null);
    }

    /** The user is interested. Answers with the id of the new request. */
    @PostMapping("/animals/{animalId}/requests")
    public ResponseEntity<ApiResponse<UUID>> ask(
            @AuthenticationPrincipal UUID userId, @PathVariable UUID animalId, @RequestBody @Valid AskDTO dto) {
        return ApiResponseUtil.success(HttpStatus.CREATED, "Request sent", requestService.ask(userId, animalId, dto));
    }
}
