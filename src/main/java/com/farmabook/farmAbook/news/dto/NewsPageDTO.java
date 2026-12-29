package com.farmabook.farmAbook.news.dto;

import java.util.List;

/** One page of a longer list. */
public record NewsPageDTO(List<NewsDTO> items, boolean hasMore) {
}
