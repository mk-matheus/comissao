package com.mkmateus.api.common.util;

import java.text.Normalizer;
import java.util.Locale;

public final class NomeNormalizador {
    private NomeNormalizador() { }
    public static String normalizar(String valor) {
        return Normalizer.normalize(valor, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }
}
