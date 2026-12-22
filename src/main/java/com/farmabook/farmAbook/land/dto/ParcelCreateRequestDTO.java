package com.farmabook.farmAbook.land.dto;

import com.farmabook.farmAbook.land.enums.AreaUnit;
import com.farmabook.farmAbook.land.enums.DocumentType;
import com.farmabook.farmAbook.land.enums.IrrigationType;
import com.farmabook.farmAbook.land.enums.OwnershipType;
import com.farmabook.farmAbook.land.enums.SurveyNumberType;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class ParcelCreateRequestDTO {

    @NotNull(message = "Village is required")
    private UUID villageId;

    private String pincode;

    private String surveyNumber;
    private SurveyNumberType surveyNumberType;
    private String khataNumber;

    @NotNull(message = "Area is required")
    @DecimalMin(value = "0.01", message = "Area must be greater than 0")
    private BigDecimal area;

    @NotNull(message = "Area unit is required")
    private AreaUnit areaUnit;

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
}
