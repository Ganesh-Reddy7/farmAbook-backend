package com.farmabook.farmAbook.identity.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class ResetMailerTest {

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final ResetMailer mailer = new ResetMailer(sender, "agrivo@example.com", "secret");

    @ParameterizedTest
    @ValueSource(strings = {"en", "te", "hi", "fr"})
    void everyLanguageHasACompleteText(String language) {
        mailer.sendCode("to@example.com", "Ramesh", "012345", 10, language);
        mailer.sendChanged("to@example.com", "Ramesh", language);
        ArgumentCaptor<SimpleMailMessage> mails = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender, org.mockito.Mockito.times(2)).send(mails.capture());
        for (SimpleMailMessage mail : mails.getAllValues()) {
            assertThat(mail.getSubject()).isNotBlank().doesNotContain("012345");
            assertThat(mail.getText()).contains("Ramesh").doesNotContain("{");
            assertThat(mail.getFrom()).isEqualTo("Agrivo <agrivo@example.com>");
        }
        assertThat(mails.getAllValues().get(0).getText()).contains("012345", "10");
    }

    @Test
    void aFailedEmailDoesNotStopAnything() {
        doThrow(new MailSendException("no connection")).when(sender).send(any(SimpleMailMessage.class));
        mailer.sendChanged("to@example.com", "Ramesh", "en");
    }

    @Test
    void sendsNothingWithoutAnAccount() {
        ResetMailer without = new ResetMailer(sender, "", "");
        assertThat(without.isReady()).isFalse();
        without.sendChanged("to@example.com", "Ramesh", "en");
        verifyNoInteractions(sender);
    }
}
