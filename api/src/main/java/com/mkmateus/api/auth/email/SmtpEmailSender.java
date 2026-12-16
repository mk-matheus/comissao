package com.mkmateus.api.auth.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class SmtpEmailSender implements EmailSender {
    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailSender(JavaMailSender mailSender, @Value("${MAIL_FROM:}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void enviarCodigo(String destinatario, String codigo) {
        var mensagem = new SimpleMailMessage();
        if (!from.isBlank()) mensagem.setFrom(from);
        mensagem.setTo(destinatario);
        mensagem.setSubject("Código de verificação");
        mensagem.setText("Seu código é " + codigo + ". Ele expira em 15 minutos.");
        mailSender.send(mensagem);
    }
}
