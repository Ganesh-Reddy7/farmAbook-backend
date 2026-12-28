package com.farmabook.farmAbook.common.controller;

import com.farmabook.farmAbook.common.dto.ApiResponse;
import com.farmabook.farmAbook.common.dto.AppVersionDTO;
import com.farmabook.farmAbook.common.util.ApiResponseUtil;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public, because the app asks before anybody has logged in. */
@RestController
@RequestMapping("/api/app")
public class AppVersionController {

    private final AppVersionDTO version;

    public AppVersionController(@Value("${app.oldest-version}") String oldestVersion) {
        String oldest = oldestVersion.trim();
        // The app ignores what it cannot read, so a typing mistake would go unnoticed
        if (!oldest.matches("\\d{1,6}\\.\\d{1,6}\\.\\d{1,6}")) {
            throw new IllegalArgumentException("APP_OLDEST_VERSION must look like 1.2.0");
        }
        this.version = new AppVersionDTO(oldest);
    }

    @GetMapping("/version")
    public ResponseEntity<ApiResponse<AppVersionDTO>> getVersion() {
        return ApiResponseUtil.success("App version fetched successfully", version);
    }
}
