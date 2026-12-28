package com.farmabook.farmAbook.ai.service;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/** The parts of the assistant that other packages do not see. */
@TestConfiguration
@Import({PeriodAnswers.class, PersonAnswers.class, TractorAnswers.class, TradeAnswers.class})
public class AssistantAnswersConfig {
}
