package com.cardice.cardice_backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * L'única classe que envia correus. Si no hi ha servidor de correu configurat ({@code spring.mail.host}) no
 * s'envia res: el missatge s'escriu al log del servidor, que és el que interessa mentre es desenvolupa.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> sender;
    private final String from;

    public MailService(ObjectProvider<JavaMailSender> sender,
                       @Value("${app.mail.from:no-reply@cardice.local}") String from) {
        this.sender = sender;
        this.from = from;
    }

    public void send(String to, String subject, String text) {
        JavaMailSender mailSender = sender.getIfAvailable();
        if (mailSender == null) {
            log.warn("[CORREU NO CONFIGURAT] S'enviaria a {} | {} | {}", to, subject, text);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            mailSender.send(message);
        } catch (MailException e) {
            // Un error ací no pot canviar la resposta: revelaria quins correus tenen compte.
            log.error("No s'ha pogut enviar el correu: {}", e.getMessage());
        }
    }
}
