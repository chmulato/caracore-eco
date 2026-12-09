package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * Reconstrui amostras agregadas a partir de sessoes ja registradas. E o caminho da
 * fonte Wi-Fi que le o registro local: cada inicio de sessao vira uma amostra com a
 * quantidade de estacoes presentes naquele instante e o numero de passagens abertas
 * exatamente ali.
 *
 * Sessao invalida ou sem identidade nao gera amostra: contagem que nao aconteceu
 * nao pode aparecer no pico do grafico.
 */
public final class AmostrasDeSessoes {

    private AmostrasDeSessoes() {
    }

    public static List<RelatorioCobertura.AmostraWifi> deSessoes(List<SessaoCobertura> sessoes) {
        List<SessaoCobertura> validas = new ArrayList<SessaoCobertura>();
        if (sessoes != null) {
            for (SessaoCobertura sessao : sessoes) {
                if (sessao != null && sessao.valida) {
                    validas.add(sessao);
                }
            }
        }
        TreeSet<Long> instantes = new TreeSet<Long>();
        for (SessaoCobertura sessao : validas) {
            instantes.add(Long.valueOf(sessao.entrada));
        }
        List<RelatorioCobertura.AmostraWifi> amostras =
                new ArrayList<RelatorioCobertura.AmostraWifi>();
        for (Long instante : instantes) {
            long valor = instante.longValue();
            int presentes = 0;
            int novas = 0;
            for (SessaoCobertura sessao : validas) {
                if (sessao.entrada <= valor && sessao.saida >= valor) {
                    presentes++;
                }
                if (sessao.entrada == valor) {
                    novas++;
                }
            }
            amostras.add(new RelatorioCobertura.AmostraWifi(valor, presentes, novas));
        }
        return Collections.unmodifiableList(amostras);
    }
}
