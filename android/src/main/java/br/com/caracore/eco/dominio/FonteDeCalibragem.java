// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.dominio;

/**
 * As quatro fontes que a calibragem conhece: os tres canais de radio que contam presenca e a
 * ponte serial do conector USB-C.
 *
 * O que esta lista e: o nome canonico de cada fonte para o disco, para a tela e para os
 * motivos. Ela nao decide nada sozinha -- quem guarda numero e {@link PerfilDeCalibragem}.
 *
 * Por que ela existe separada de {@link Tecnologia}: `Tecnologia` descreve de onde veio uma
 * leitura ja produzida (BLE, Wi-Fi ou mao do operador) e e gravada na tabela de leituras como
 * proveniencia de dado. Fonte de calibragem descreve o que a loja ajusta, entao inclui o
 * Bluetooth classico -- que nunca vira leitura porque so descobre aparelhos -- e o USB-C, que nao
 * conta pessoa nenhuma. Misturar os dois custaria migrar a coluna `tecnologia` por uma palavra de
 * interface, e o historico ja gravado deixaria de bater.
 *
 * A chave de cada fonte e a mesma palavra que a onda da tela ja usa como bloco (`ble`, `wifi`,
 * `classico`): `audio` nao aparece aqui porque o tom do fone e um ensaio do sinal, nao um canal
 * de contagem, e quem o governa e {@link PerfilDeSinalUsb}.
 */
public enum FonteDeCalibragem {

    /** Anuncios BLE lidos pelo escaner: o unico canal desta casa que enxerga dBm. */
    BLUETOOTH_BAIXA_ENERGIA("ble", "Bluetooth de baixa energia", true),

    /** Clientes da rede local lidos pelo registro do roteador e pela escuta de anuncios. */
    REDE_LOCAL("wifi", "Rede local (Wi-Fi)", false),

    /** Descoberta classica: reaparecimento de aparelhos ja pareados, sem leitura de forca. */
    BLUETOOTH_CLASSICO("classico", "Bluetooth classico", false),

    /** Ponte serial pelo conector USB-C, tratada como periferico e nao como contador. */
    USB_SERIAL("usb", "USB-C / serial", false);

    private final String chave;
    private final String nomeDeLoja;
    private final boolean medeForcaDeSinal;

    FonteDeCalibragem(String chave, String nomeDeLoja, boolean medeForcaDeSinal) {
        this.chave = chave;
        this.nomeDeLoja = nomeDeLoja;
        this.medeForcaDeSinal = medeForcaDeSinal;
    }

    /** O prefixo que aparece em toda chave de disco desta fonte. */
    public String chave() {
        return chave;
    }

    /** Como a fonte se chama na frase que o lojista le, em uma linha e sem acento. */
    public String nomeDeLoja() {
        return nomeDeLoja;
    }

    /**
     * Se esta fonte mede intensidade de sinal hoje.
     *
     * Resposta honesta, medida na onda da tela: apenas o BLE tem caminho de dBm no dominio
     * ({@link Leitura#ble(String, String, int, long, String)} e {@link ClasseSinal}), e mesmo ele
     * ainda nao e alimentado por quem olha o radio em producao -- o escaner da casa entrega
     * identificador, nao medida. Wi-Fi e clasico contam presenca por lista de clientes e por
     * descoberta, entao um limiar de dBm para eles seria a loja ajustando um numero que ninguem
     * le.
     */
    public boolean medeForcaDeSinal() {
        return medeForcaDeSinal;
    }

    /** A fonte desta chave do disco; null quando a chave nao e de fonte nenhuma. */
    public static FonteDeCalibragem deChave(String chave) {
        if (chave == null) {
            return null;
        }
        String limpa = chave.trim();
        for (FonteDeCalibragem fonte : values()) {
            if (fonte.chave.equals(limpa)) {
                return fonte;
            }
        }
        return null;
    }
}
