package com.farmabook.farmAbook.news.dto;

import java.util.List;

/**
 * @param hasCrops whether the farmer has sown a crop this year that news is sorted by
 * @param myCrops  about these crops
 * @param latest   everything else, newest first
 */
public record NewsForYouDTO(boolean hasCrops, NewsPageDTO myCrops, List<NewsDTO> latest) {
}
