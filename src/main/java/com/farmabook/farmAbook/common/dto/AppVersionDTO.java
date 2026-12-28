package com.farmabook.farmAbook.common.dto;

/** Apps older than {@code oldestVersion} ask their user to update and do not open. */
public record AppVersionDTO(String oldestVersion) {
}
