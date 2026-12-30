package com.farmabook.farmAbook.booking.entity;

import jakarta.persistence.Embeddable;
import org.springframework.context.i18n.LocaleContextHolder;

/** A text in the languages of the app. */
@Embeddable
public record LocalText(String en, String te, String hi) {

    /** In the language of the request (Accept-Language). */
    public String text() {
        return switch (LocaleContextHolder.getLocale().getLanguage()) {
            case "te" -> te;
            case "hi" -> hi;
            default -> en;
        };
    }
}
