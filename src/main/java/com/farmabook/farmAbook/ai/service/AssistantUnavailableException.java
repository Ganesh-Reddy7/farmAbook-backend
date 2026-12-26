package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;

public class AssistantUnavailableException extends BusinessRuleException {
    public AssistantUnavailableException() {
        super("The assistant is not available now");
    }
}
