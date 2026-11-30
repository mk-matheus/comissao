package com.mkmateus.api.cadastro;

import com.mkmateus.api.common.util.NomeNormalizador;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class NomeNormalizadorTest {
    @Test
    void removeAcentosUniformizaCaixaEspacosEPreservaOrdemDasPalavras() {
        assertThat(NomeNormalizador.normalizar("  Maria   das Graças ")).isEqualTo("maria das gracas");
        assertThat(NomeNormalizador.normalizar("maria das gracas")).isEqualTo("maria das gracas");
        assertThat(NomeNormalizador.normalizar("Graça Maria")).isEqualTo("graca maria");
    }
}
