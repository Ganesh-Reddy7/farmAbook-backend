package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.enums.Topic;

/** Finds out what a question is about. Gets only the question, never the records of the farmer. */
public interface TopicFinder {

    /** @throws AssistantUnavailableException when it does not run */
    Topic find(String question);

    /** Whether it runs. Also prepares it, because the first question after a pause is slow. */
    boolean prepare();
}
