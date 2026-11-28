package br.com.caracore.eco.dominio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Quem e cada tag. Guarda apenas codigos de objeto fisico: numero da mesa,
 * numero da comanda, id do cartao. Nome de pessoa nao existe nesta tabela, e o
 * motivo pelo qual o app pode rodar sem aviso de consentimento individual no
 * salao (ver docs/05-privacidade-lgpd.md).
 */
public final class CatalogoTags {

    public static final class Registro {
        public final String codigoTag;
        public final UnidadeSessao unidade;
        public final String codigoMesa;
        public final String rotulo;
        public final boolean ativo;

        public Registro(String codigoTag, UnidadeSessao unidade, String codigoMesa, String rotulo, boolean ativo) {
            this.codigoTag = codigoTag;
            this.unidade = unidade;
            this.codigoMesa = codigoMesa;
            this.rotulo = rotulo;
            this.ativo = ativo;
        }

        @Override
        public String toString() {
            return codigoTag + " -> " + unidade.rotulo() + " " + (rotulo == null ? codigoTag : rotulo)
                    + (ativo ? "" : " (inativa)");
        }
    }

    private final Map<String, Registro> porTag = new LinkedHashMap<String, Registro>();

    public void registrar(Registro registro) {
        porTag.put(chave(registro.codigoTag), registro);
    }

    public void registrar(String codigoTag, UnidadeSessao unidade, String codigoMesa, String rotulo) {
        registrar(new Registro(codigoTag, unidade, codigoMesa, rotulo, true));
    }

    public void remover(String codigoTag) {
        porTag.remove(chave(codigoTag));
    }

    public Registro buscar(String codigoTag) {
        return porTag.get(chave(codigoTag));
    }

    public boolean contem(String codigoTag) {
        return porTag.containsKey(chave(codigoTag));
    }

    /** Tag ativa conhecida: so estas abrem sessao. */
    public Registro buscarAtiva(String codigoTag) {
        Registro r = buscar(codigoTag);
        return r != null && r.ativo ? r : null;
    }

    public List<Registro> listar() {
        List<Registro> todos = new ArrayList<Registro>(porTag.values());
        return Collections.unmodifiableList(todos);
    }

    public int tamanho() {
        return porTag.size();
    }

    /** A mesa tambem da na tag, para o operador achar a sessao pelo rotulo. */
    public String mesaDaTag(String codigoTag) {
        Registro r = buscar(codigoTag);
        if (r == null || r.codigoMesa == null || r.codigoMesa.trim().isEmpty()) {
            return r == null ? null : r.codigoTag;
        }
        return r.codigoMesa;
    }

    private static String chave(String codigoTag) {
        return codigoTag == null ? "" : codigoTag.trim().toUpperCase();
    }
}
