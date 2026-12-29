package com.farmabook.farmAbook.news.dto;

import java.time.Instant;

/**
 * What a phone notifies the farmer about.
 *
 * @param news  the most important one
 * @param more  how many others there are
 * @param until everything up to here is counted; the next question starts from it
 */
public record NewsAlertDTO(NewsDTO news, int more, Instant until) {
}
