package com.mkmateus.api.auth;

import com.mkmateus.api.auth.email.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class EmailDispatch {
    private static final Logger log = LoggerFactory.getLogger(EmailDispatch.class);
    private final EmailSender sender;
    public EmailDispatch(EmailSender sender) { this.sender = sender; }

    @Async("emailExecutor")
    public void enviarCodigo(String email, String codigo) {
        for (int tentativa = 1; tentativa <= 3; tentativa++) {
            try { sender.enviarCodigo(email, codigo); return; }
            catch (RuntimeException ex) {
                if (tentativa == 3) {
                    Throwable causa = ex;
                    while (causa.getCause() != null) causa = causa.getCause();
                    log.error("Falha ao enviar código de verificação: {} / causa raiz: {}: {}",
                            ex.getClass().getSimpleName(), causa.getClass().getName(), causa.getMessage());
                }
                else try { Thread.sleep(200L * tentativa); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
            }
        }
    }
}
