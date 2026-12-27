package com.farmabook.farmAbook.market.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** An address someone can deliver to: house, street and village, with the pincode at the end. */
final class FullAddress {

    private static final int SHORTEST = 10;
    private static final Pattern FORM = Pattern.compile("(.*?)[\\s,-]+[1-9]\\d{5}", Pattern.DOTALL);

    private FullAddress() {
    }

    /** Returns the address without spaces around it. */
    static String require(String address) {
        String trimmed = address == null ? "" : address.trim();
        Matcher matcher = FORM.matcher(trimmed);
        if (!matcher.matches() || matcher.group(1).trim().length() < SHORTEST) {
            throw new BusinessRuleException("Please add your full address with pincode");
        }
        return trimmed;
    }
}
