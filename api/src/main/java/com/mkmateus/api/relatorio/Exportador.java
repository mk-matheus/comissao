package com.mkmateus.api.relatorio;

import java.io.OutputStream;

public interface Exportador {
    void exportar(RelatorioDtos.Resultado resultado, OutputStream output);

    String contentType();

    String extensao();
}
