package com.farmabook.farmAbook.exchange.dto;

/** Something that can be offered. The name is in the language of the request. */
public record KindDTO(String code, String name, boolean needsPapers) {
}
