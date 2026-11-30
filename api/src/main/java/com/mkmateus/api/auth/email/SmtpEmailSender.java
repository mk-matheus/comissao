package com.mkmateus.api.auth.email;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class SmtpEmailSender implements EmailSender {
    private final JavaMailSender mailSender;

    public SmtpEmailSender(JavaMailSender mailSender) { this.mailSender = mailSender; }

    @Override
    public void enviarCodigo(String destinatario, String codigo) {
        var mensagem = new SimpleMailMessage();
        mensagem.setTo(destinatario);
        mensagem.setSubject("Código de verificação");
        mensagem.setText("Seu código é " + codigo + ". Ele expira em 15 minutos.");
        mailSender.send(mensagem);
    }
}
