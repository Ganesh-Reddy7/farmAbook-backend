package com.farmabook.farmAbook.identity.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Emails about a forgotten password. The texts are in resources/mail, the first line is the subject. */
@Component
public class ResetMailer {

    private static final Logger log = LoggerFactory.getLogger(ResetMailer.class);

    private final JavaMailSender sender;
    private final String address;
    private final boolean ready;

    public ResetMailer(JavaMailSender sender, @Value("${spring.mail.username:}") String address,
                       @Value("${spring.mail.password:}") String password) {
        this.sender = sender;
        this.address = address.trim();
        this.ready = !address.isBlank() && !password.isBlank();
    }

    /** False until the email account is set up, see MAIL_USERNAME in application.yml. */
    public boolean isReady() {
        return ready;
    }

    public void sendCode(String to, String name, String code, long minutes, String language) {
        send(to, "code", language, Map.of("name", name, "code", code, "minutes", String.valueOf(minutes)));
    }

    public void sendChanged(String to, String name, String language) {
        send(to, "changed", language, Map.of("name", name));
    }

    private void send(String to, String text, String language, Map<String, String> values) {
        if (!ready) return;
        String[] parts = read(text, language).split("\n", 2);
        String body = parts[1].strip();
        for (var value : values.entrySet()) {
            body = body.replace("{" + value.getKey() + "}", value.getValue());
        }
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom("Agrivo <" + address + ">");
        mail.setTo(to);
        mail.setSubject(parts[0].strip());
        mail.setText(body);
        try {
            sender.send(mail);
        } catch (MailException e) {
            // Never the message of the error: it can contain the address
            log.warn("An email could not be sent: {}", e.getClass().getSimpleName());
        }
    }

    private static String read(String text, String language) {
        String known = "te".equals(language) || "hi".equals(language) ? language : "en";
        try {
            return new ClassPathResource("mail/%s_%s.txt".formatted(text, known))
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
