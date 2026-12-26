package com.farmabook.farmAbook.ai.dto;

import com.farmabook.farmAbook.ai.enums.Topic;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/** A question in the words of the farmer, or a topic they tapped. A topic needs no AI. */
public record QuestionDTO(@Size(max = 300, message = "The question is too long") String question, Topic topic) {

    @AssertTrue(message = "Question is required")
    public boolean isAsked() {
        return topic != null || (question != null && !question.isBlank());
    }
}
