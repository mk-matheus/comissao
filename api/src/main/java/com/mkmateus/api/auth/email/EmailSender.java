package com.mkmateus.api.auth.email;

public interface EmailSender {
    void enviarCodigo(String destinatario, String codigo);
}
