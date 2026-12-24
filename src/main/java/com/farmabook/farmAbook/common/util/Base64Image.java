package com.farmabook.farmAbook.common.util;

import java.util.Base64;
import java.util.Optional;

/** JPEG and PNG pictures sent as Base64 text. */
public final class Base64Image {

    // 500 KB of picture is about 700,000 characters of Base64
    public static final int MAX_LENGTH = 700_000;

    private Base64Image() {
    }

    /** Empty when the text is not a JPEG or PNG picture. */
    public static Optional<byte[]> decode(String base64) {
        byte[] image;
        try {
            image = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        return isJpeg(image) || isPng(image) ? Optional.of(image) : Optional.empty();
    }

    public static String encode(byte[] image) {
        return Base64.getEncoder().encodeToString(image);
    }

    private static boolean isJpeg(byte[] b) {
        return b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean isPng(byte[] b) {
        return b.length > 4 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }
}
