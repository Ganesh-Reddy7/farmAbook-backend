package com.farmabook.farmAbook.catalog.crop.service;

import com.farmabook.farmAbook.catalog.crop.entity.CropMetaData;
import com.farmabook.farmAbook.catalog.location.entity.State;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

/** Picks the local name of a crop shown next to its English one. */
@Service
public class CropNameService {

    /**
     * The name in the language of the request (Accept-Language), when the crop has one.
     * Otherwise the name used in the state, or the English name without a state.
     */
    public String displayName(CropMetaData crop, State state) {
        String name = crop.getNameInLanguage(LocaleContextHolder.getLocale().getLanguage());
        return name != null ? name : crop.getVernacularName(state != null ? state.getStateCode() : null);
    }
}
