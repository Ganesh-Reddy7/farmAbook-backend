package com.farmabook.farmAbook.news.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;
import com.farmabook.farmAbook.news.dto.NewsAlertDTO;
import com.farmabook.farmAbook.news.dto.NewsForYouDTO;
import com.farmabook.farmAbook.news.dto.NewsPageDTO;
import com.farmabook.farmAbook.news.enums.NewsTopic;
import com.farmabook.farmAbook.news.service.NewsService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Agriculture news. For every signed-in user. Languages are "en", "te" and "hi", separated by commas. */
@RestController
@RequestMapping("/api/news")
public class NewsController {

    private final NewsService newsService;

    public NewsController(NewsService newsService) {
        this.newsService = newsService;
    }

    /** News about the crops the farmer has sown this year, and the latest. */
    @GetMapping("/for-you")
    public ResponseEntity<ApiResponse<NewsForYouDTO>> getForYou(
            @AuthenticationPrincipal UUID userId, @RequestParam Set<String> languages) {
        return ApiResponseUtil.success("News fetched successfully", newsService.getForYou(userId, languages));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<NewsPageDTO>> getNews(
            @AuthenticationPrincipal UUID userId, @RequestParam Set<String> languages,
            @RequestParam(required = false) NewsTopic topic, @RequestParam(defaultValue = "false") boolean myCrops,
            @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("News fetched successfully",
                newsService.getNews(userId, languages, topic, myCrops, page));
    }

    /** For the notification of the phone: what is new for the farmer since then, or nothing. */
    @GetMapping("/alert")
    public ResponseEntity<ApiResponse<NewsAlertDTO>> getAlert(
            @AuthenticationPrincipal UUID userId, @RequestParam Set<String> languages, @RequestParam Instant since) {
        return ApiResponseUtil.success("News fetched successfully", newsService.getAlert(userId, languages, since));
    }

    @GetMapping("/saved")
    public ResponseEntity<ApiResponse<NewsPageDTO>> getSaved(
            @AuthenticationPrincipal UUID userId, @RequestParam(defaultValue = "0") int page) {
        return ApiResponseUtil.success("Saved news fetched successfully", newsService.getSaved(userId, page));
    }

    @PutMapping("/{id}/saved")
    public ResponseEntity<ApiResponse<Void>> save(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        newsService.save(userId, id);
        return ApiResponseUtil.success("News saved", null);
    }

    @DeleteMapping("/{id}/saved")
    public ResponseEntity<ApiResponse<Void>> unsave(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        newsService.unsave(userId, id);
        return ApiResponseUtil.success("News no longer saved", null);
    }
}
