package com.farmabook.farmAbook.land.dto;

import com.farmabook.farmAbook.land.enums.AreaUnit;
import com.farmabook.farmAbook.land.enums.DocumentType;
import com.farmabook.farmAbook.land.enums.IrrigationType;
import com.farmabook.farmAbook.land.enums.OwnershipType;
import com.farmabook.farmAbook.land.enums.SurveyNumberType;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class ParcelResponseDTO {
    private UUID parcelId;

    private String stateName;
    private String districtName;
    private String subDistrictName;
    private String villageName;
    private String pincode;

    private String surveyNumber;
    private SurveyNumberType surveyNumberType;
    private String khataNumber;

    private BigDecimal area;
    private AreaUnit areaUnit;
    private BigDecimal areaInAcres;

    private Double latitude;
    private Double longitude;

    private OwnershipType ownershipType;
    private String ownerNameAsPerRecord;
    private DocumentType documentType;
    private String documentNumber;
    private String documentUrl;

    private String soilType;
    private IrrigationType irrigationType;
    private String currentCropType;

    private Boolean isActive;
    private LocalDateTime createdAt;
}
