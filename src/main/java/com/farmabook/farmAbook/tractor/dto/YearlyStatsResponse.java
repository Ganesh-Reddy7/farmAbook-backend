package com.farmabook.farmAbook.tractor.dto;

import lombok.Data;
import java.util.List;


@Data
public class YearlyStatsResponse {
    private Long farmerId;
    private int startYear;
    private int endYear;
    private List<YearlyStatsDTO> yearlyData;
}
