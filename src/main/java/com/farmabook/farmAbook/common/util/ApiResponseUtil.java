package com.farmabook.farmAbook.common.util;

import com.farmabook.farmAbook.common.dto.ApiResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public class ApiResponseUtil {

    public static <T> ResponseEntity<ApiResponse<T>> success(
            String message,
            T data
    ) {
        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        message,
                        HttpStatus.OK.value(),
                        data,
                        null
                )
        );
    }

    public static <T> ResponseEntity<ApiResponse<T>> success(
            HttpStatus status,
            String message,
            T data
    ) {
        return new ResponseEntity<>(
                new ApiResponse<>(
                        true,
                        message != null ? message : status.getReasonPhrase(),
                        status.value(),
                        data,
                        null
                ),
                status
        );
    }

    public static <T> ResponseEntity<ApiResponse<T>> error(
            HttpStatus status,
            String message,
            String exMessage) {
        return new ResponseEntity<>(
                new ApiResponse<>(
                        false,
                        message != null ? message : status.getReasonPhrase(),
                        status.value(),
                        null,
                        exMessage // now actually included
                ),
                status
        );
    }
}
