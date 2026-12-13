// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco.atualizacao;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * A ultima resposta valida do canal, guardada na pasta privada do aplicativo.
 *
 * Por que isto existe: o Eco trabalha sem internet, e uma loja pode perder o
 * sinal no meio do dia -- elevador, queda do provedor, Wi-Fi que autentica e nao
 * entrega nada. Quando a chamada nao consegue responder, a tela ainda precisa dizer qual e a versao
 * oficial que a casa anunciou por ultimo -- e esse numero so pode vir de uma
 * resposta que a casa assinou. Um valor "desconhecido" viraria tela em branco,
 * e um valor chutado viraria o "apareceu 0.0" que o {@link ManifestoEco} existe
 * para impedir.
 *
 * O que esta guardado aqui sao os **bytes crus do envelope que conferiram**, e
 * nao um resumo reescrito. O motivo e o mesmo da regra 1 do
 * {@link VerificadorDeCanal}: a assinatura pega aqueles bytes, entao reler o
 * arquivo e passar de novo pelo verificador. Se alguem mexer no arquivo
 * guardado, a assinatura nao bate e a leitura e tratada como ausencia -- nao
 * como versao nova. Este arquivo nunca e a fonte de confianca; e so o eco da
 * ultima vez que a confianca existiu.
 *
 * O que este arquivo **nao** faz: nao decide quando conferir (isso e do
 * {@link PlanejadorDeCanal}), nao fala com a rede, nao guarda segredo nenhum,
 * nao guarda chave, nao guarda numero de serie nem nada da loja, e nao promete
 * durar: o conteudo e descartavel por definicao, e apagar isto nao muda nada no
 * funcionamento local do produto.
 */
public final class CacheDoCanal {

    /** Nome fixo do arquivo, escolhido por esta classe e por ninguem mais. */
    public static final String ARQUIVO_DA_ULTIMA_RESPOSTA = "canal-ultima-resposta.bin";

    /** Teto do que se aceita guardar: o mesmo teto do corpo que o verificador confere. */
    public static final int TETO_BYTES = VerificadorDeCanal.LIMITE_CORPO_MANIFESTO;

    private final File pasta;

    /**
     * A pasta privada do aplicativo no celular, ou a pasta temporaria da bancada.
     * A pasta e criada na primeira gravacao, nao aqui: abrir arquivo de rede nao
     * pode ter como efeito colateral uma janela de erro na tela.
     */
    public CacheDoCanal(File pastaPrivada) {
        if (pastaPrivada == null) {
            throw new IllegalArgumentException("a pasta privada do cache nao pode ser nula");
        }
        this.pasta = pastaPrivada;
    }

    public File arquivo() {
        return new File(pasta, ARQUIVO_DA_ULTIMA_RESPOSTA);
    }

    /** Ha um arquivo de cache na pasta. Nao diz se ele e valido: quem diz isso e a assinatura. */
    public boolean haResposta() {
        return arquivo().isFile();
    }

    /**
     * Guarda os bytes que acabaram de conferir. Devolve falso quando nao deu
     * -- disco cheio, pasta em uso, permissao -- e falso aqui **nao e erro**:
     * a conferencia da vez aconteceu e o app segue funcionando sem memoria
     * nenhuma do que veio. Quem nao consegue gravar nao ganha o direito de
     * interromper a loja.
     */
    public boolean gravar(byte[] corpoQueConferiu) {
        if (corpoQueConferiu == null || corpoQueConferiu.length == 0
                || corpoQueConferiu.length > TETO_BYTES) {
            return false;
        }
        File destino = arquivo();
        File temporario = new File(pasta, ARQUIVO_DA_ULTIMA_RESPOSTA + ".tmp");
        FileOutputStream saida = null;
        try {
            if (!pasta.isDirectory() && !pasta.mkdirs() && !pasta.isDirectory()) {
                return false;
            }
            saida = new FileOutputStream(temporario);
            saida.write(corpoQueConferiu);
            saida.close();
            saida = null;
            File alvo = destino;
            if (alvo.exists() && !alvo.delete()) {
                temporario.delete();
                return false;
            }
            if (!temporario.renameTo(alvo)) {
                temporario.delete();
                return false;
            }
            return alvo.isFile();
        } catch (IOException e) {
            if (saida != null) {
                try {
                    saida.close();
                } catch (IOException ignorar) {
                    // nao ha o que fazer com um close que falha depois de um write que falhou
                }
            }
            temporario.delete();
            return false;
        }
    }

    /**
     * Os bytes guardados, ou {@code null} quando nao ha nada aproveitavel. O
     * tamanho e conferido aqui de proposito: um arquivo crescido por engano nao
     * chega ao verificador, que tem o mesmo teto e recusaria com outro motivo.
     * Um arquivo maior que o teto e apagado, para a loja nao carregar lixo
     * para sempre.
     */
    public byte[] ler() {
        File origem = arquivo();
        if (!origem.isFile()) {
            return null;
        }
        long tamanho = origem.length();
        if (tamanho <= 0L || tamanho > TETO_BYTES) {
            origem.delete();
            return null;
        }
        byte[] corpo = new byte[(int) tamanho];
        FileInputStream entrada = null;
        try {
            entrada = new FileInputStream(origem);
            int lido = 0;
            while (lido < corpo.length) {
                int n = entrada.read(corpo, lido, corpo.length - lido);
                if (n < 0) {
                    break;
                }
                lido += n;
            }
            if (lido != corpo.length) {
                return null;
            }
            return corpo;
        } catch (IOException e) {
            return null;
        } finally {
            if (entrada != null) {
                try {
                    entrada.close();
                } catch (IOException ignorar) {
                    // leitura de cache nunca interrompe nada
                }
            }
        }
    }

    /** Descarta a memoria do que veio. E o que a tela de suporte faz em "limpar historico do canal". */
    public void apagar() {
        arquivo().delete();
        new File(pasta, ARQUIVO_DA_ULTIMA_RESPOSTA + ".tmp").delete();
    }

    /** Linha da tela de suporte: existe memoria, e quanto ela pesa. Nenhum conteudo aparece aqui. */
    public String paraExibir() {
        File origem = arquivo();
        if (!origem.isFile()) {
            return "cache do canal: vazio";
        }
        return "cache do canal: " + origem.length() + " bytes guardados";
    }
}
