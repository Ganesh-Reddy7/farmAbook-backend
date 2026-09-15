package com.farmabook.farmAbook.dto;

import com.farmabook.farmAbook.enums.*;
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
