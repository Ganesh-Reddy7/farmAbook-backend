package com.farmabook.farmAbook.livestock.dto;

import com.farmabook.farmAbook.livestock.enums.Sex;

import java.util.List;

/** Names are in the language of the request. The flags say what the form asks for. */
public record KindDTO(
        String code,
        String name,
        Sex fixedSex,
        boolean givesMilk,
        boolean doesWork,
        boolean poultry,
        boolean hasTag,
        boolean rearingOnly,
        List<Breed> breeds) {

    public record Breed(String code, String name) {
    }
}
