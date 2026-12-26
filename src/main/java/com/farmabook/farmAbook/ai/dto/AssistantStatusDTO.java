package com.farmabook.farmAbook.ai.dto;

/** @param ready false when only the topics can be asked, because the AI does not run */
public record AssistantStatusDTO(boolean ready) {
}
