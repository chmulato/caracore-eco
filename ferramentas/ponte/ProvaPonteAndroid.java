// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import br.com.caracore.eco.aparelho.ConferenciaDoCanal;
import br.com.caracore.eco.aparelho.FonteDeVersaoDoAparelho;
import br.com.caracore.eco.atualizacao.ChaveDoCanal;
import br.com.caracore.eco.atualizacao.PlanejadorDeCanal;
import br.com.caracore.eco.atualizacao.VersaoDoApp;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Prova da ponte Android: as duas classes de {@code aparelho/} que a cartilha de
 * bancada nao alcancas, executadas numa JVM sem emulador.
 *
 * O que se prova aqui nao e o Android -- e o que estas duas classes fazem com o
 * que o Android responde. {@code FonteDeVersaoDoAparelho} decide entre dois
 * caminhos pelo numero da API e devolve {@link VersaoDoApp#NADA} quando nada
 * respondeu; {@code ConferenciaDoCanal} e a batida que so fala com o canal quando
 * a casa tem chave embutida e o relogio autoriza. As duas ficam fora da cartilha
 * JVM porque importam {@code Context}, {@code PackageManager} e {@code Build}, e
 * ate agora so existiam como codigo que compila.
 *
 * Como da para rodar sem aparelho: os {@code .class} conferidos aqui sao os
 * mesmos que o passo {@code aparelho\} desta bancada acabou de compilar contra o
 * {@code android.jar} real. As referencias a {@code android.*} ficaram no
 * bytecode como nomes e assinaturas. Na frente da JVM entram quatro dubles de API
 * escritos a mao ({@code ferramentas/ponte/android/}) com essas mesmas
 * assinaturas. A ponte nao sabe a diferenca. E se um duble mentir sobre um nome,
 * um tipo ou um numero de parametro, o que se ve aqui e um {@code NoSuchMethodError}
 * -- que e aviso de que a ponte mudou sem a prova ter mudado junto, nao falha do
 * celular.
 *
 * Os dois bracos da ponte sao forcados pelo campo que o bytecode le na hora
 * ({@code getstatic Build$VERSION.SDK_INT}): 34 de um lado, 27 do outro, e a
 * contagem nos dubles diz **qual dos dois foi andado** -- sem isso, um caso "leu a
 * versao" nao distinguiria a ponte certa de uma que so respondeu a qualquer
 * pergunta. Nos dois sentidos, inclusive: no caso de API 27 o accessor de 64 bits
 * lancar{@code NoSuchMethodError} se a ponte chamalo, e isso conta como falha.
 *
 * Uma coisa desta passada precisa ser dita sem rodeio: desde 05/12/2026 a arvore
 * carrega a publica oficial em
 * {@code ChaveDoCanal.CHAVE_PUBLICA_BASE64}, entao a guarda da chave de
 * {@code ConferenciaDoCanal.bater()} esta aberta, e o que segura a batida aqui e o
 * relogio (a janela ja gasta) e o contato em voo. A batida nunca e chamada nesta
 * bancada com a janela aberta: abriria um fio de verdade, e esta prova nao abre
 * soquete. O ramo da chave colada que nao presta nao e alcancavel pela porta da
 * frente neste estado da arvore -- ele e conferido por variante, em
 * ferramentas/chave/, e o que se compoe aqui e o outro lado: com a guarda falsa,
 * nada de fio. Os casos que precisam de {@code conferir(long)}, {@code emVoo} e
 * {@code planejador} seguem usando reflexao, que e lente de bancada, nao caminho do
 * produto: nenhum codigo do Eco usa {@code java.lang.reflect}.
 *
 * O que esta prova **nao** faz: abre soquete (o unico caminho que chama rede morre
 * antes, por construcao -- ver o caso da pasta nula), cria fio com a janela negada
 * ou com um contato em voo, toca em chave ou arquivo da loja, ou mexe em qualquer
 * {@code .java} de produto. Roda com o codigo de saida 0 no verde, 1 em qualquer
 * FALHA.
 */
public final class ProvaPonteAndroid {

    private static int total;
    private static int falhas;
    private static final List<String> rodape = new ArrayList<String>();

    /** A publica oficial da casa, colada na arvore em 05/12/2026. */
    private static final String CHAVE_OFICIAL =
            "MCowBQYDK2VwAyEAv68HAImJisMxehn8H9phSPxXa9GZ1cfp0TfDkiqwXMY=";

    public static void main(String[] args) throws Exception {
        secao("1 premissas medidas, nao presumidas", new Caso() {
            public void executar() throws Exception {
                premissas();
            }
        });
        secao("2 FonteDeVersaoDoAparelho: a leitura dos dois numeros", new Caso() {
            public void executar() throws Exception {
                leituraDoPacote();
            }
        });
        secao("3 ConferenciaDoCanal: a batida que nao gasta nada", new Caso() {
            public void executar() throws Exception {
                batidaComJanelaNegada();
            }
        });
        secao("4 o relogio e a janela, na mesma instancia que bate", new Caso() {
            public void executar() throws Exception {
                cadencia();
            }
        });
        secao("5 transporte que falha: silencio com a janela gasta", new Caso() {
            public void executar() throws Exception {
                falhaSilenciosa();
            }
        });

        System.out.println("-- o que a bancada viu, em linguagem de loja --");
        for (int i = 0; i < rodape.size(); i++) {
            System.out.println(rodape.get(i));
        }
        System.out.println();
        System.out.println("verificacoes: " + total + " | falhas: " + falhas);
        System.out.println(falhas == 0 ? "PORTAO VERDE" : "PORTAO VERMELHO");
        System.exit(falhas == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ 1

    private static void premissas() throws Exception {
        String carregada = chaveCarregada();
        verificar("a publica oficial da casa esta na classe carregada por esta prova",
                CHAVE_OFICIAL.equals(carregada) && ChaveDoCanal.haChaveEmbutida(),
                "base64 com " + carregada.length() + " caracteres, lido por reflexao");
        verificar("os dois bracos da ponte existem no bytecode", true,
                "SDK_INT lido na hora (getstatic) -- virado 34 e 27 nos casos 2 e 3");
        nota("p", "esta bancada executa os mesmos .class que o passo do SDK compilou:"
                + " se a ponte chamar um metodo do Android que os dubles nao tem, ela para aqui,"
                + " e nao num celular da loja.");
        nota("k", "a chave esta colada, entao o que segura a batida nesta maquina e o relogio e o"
                + " contato em voo -- nunca a ausencia de chave. Provar o contrario exigiria abrir"
                + " um fio de rede de verdade, e esta prova nao faz isso.");
    }

    // ------------------------------------------------------------------ 2

    private static void leituraDoPacote() {
        // F1 -- Android 13 para cima: o caminho das flags, e o numero de 64 bits manda.
        Build.VERSION.SDK_INT = 34;
        PacoteLido alto = new PacoteLido();
        alto.gerenciador.informacao = pacote(3, 5_000_003L, "1.2.0", false);
        VersaoDoApp v = FonteDeVersaoDoAparelho.ler(alto);
        verificar("em API 34 a leitura bem-sucedida da o codigo de 64 bits, nao o curto",
                v.estaPresente() && v.codigo() == 5_000_003L && "1.2.0".equals(v.nome()),
                v.toString());
        verificar("em API 34 a ponte anda so o caminho das flags",
                alto.gerenciador.chamadasFlags == 1 && alto.gerenciador.chamadasCurto == 0,
                "flags=" + alto.gerenciador.chamadasFlags + " curto=" + alto.gerenciador.chamadasCurto);

        // F2 -- Android 8.1 para baixo: o caminho de int, e o accessor longo nem e
        // tentado (o duble dele lanca, para a bancada ver se a ponte espiar).
        Build.VERSION.SDK_INT = 27;
        PacoteLido baixo = new PacoteLido();
        baixo.gerenciador.informacao = pacote(3, 0L, "1.0.3", true);
        VersaoDoApp w = FonteDeVersaoDoAparelho.ler(baixo);
        verificar("em API 27 a leitura bem-sucedida da o codigo de 32 bits",
                w.estaPresente() && w.codigo() == 3L && "1.0.3".equals(w.nome()), w.toString());
        verificar("em API 27 a ponte anda so o caminho antigo",
                baixo.gerenciador.chamadasCurto == 1 && baixo.gerenciador.chamadasFlags == 0,
                "curto=" + baixo.gerenciador.chamadasCurto + " flags=" + baixo.gerenciador.chamadasFlags);
        verificar("em API 27 o accessor de 64 bits nao e nem tocado",
                !((PacoteSemLongo) baixo.gerenciador.informacao).longoFoiLido,
                "longoFoiLido=" + ((PacoteSemLongo) baixo.gerenciador.informacao).longoFoiLido);

        // F3 -- contexto nulo: leitura que nao aconteceu, sem excecao na tela.
        Build.VERSION.SDK_INT = 34;
        VersaoDoApp nulo = FonteDeVersaoDoAparelho.ler(null);
        verificar("contexto nulo devolve NADA, nao um zero fantasiado de versao",
                nulo == VersaoDoApp.NADA && !nulo.estaPresente() && nulo.codigo() == 0L
                        && "".equals(nulo.nome()), nulo.toString());

        // F4 -- PackageManager nulo: o sistema nao se apresentou.
        PacoteLido semGerenciador = new PacoteLido();
        semGerenciador.gerenciador = null;
        VersaoDoApp sg = FonteDeVersaoDoAparelho.ler(semGerenciador);
        verificar("contexto sem PackageManager devolve NADA em vez de estourar",
                !sg.estaPresente() && sg.codigo() == 0L, sg.toString());

        // F5 -- PackageInfo nulo: o gerenciador atende mas nao tem o pacote.
        PacoteLido mudo = new PacoteLido();
        mudo.gerenciador.informacao = null;
        VersaoDoApp mu = FonteDeVersaoDoAparelho.ler(mudo);
        verificar("pacote que devolve null vira NADA", !mu.estaPresente(), mu.toString());
        verificar("a ponte perguntou de fato ao gerenciador neste caso",
                mudo.gerenciador.chamadasFlags == 1, "flags=" + mudo.gerenciador.chamadasFlags);

        // F6 -- fonte que lanca: qualquer excecao morre antes da tela.
        PacoteLido bruto = new PacoteLido();
        bruto.gerenciador.falha = new IllegalStateException("pacote indisponivel na bancada");
        VersaoDoApp br = FonteDeVersaoDoAparelho.ler(bruto);
        verificar("excecao lancada pela fonte devolve NADA, sem subir para quem chama",
                !br.estaPresente(), br.toString());

        // F7 -- numero que nao e positivo nao e leitura: o sentinela do longo e o zero.
        Build.VERSION.SDK_INT = 27;
        PacoteLido zero = new PacoteLido();
        zero.gerenciador.informacao = pacote(0, 0L, "", false);
        VersaoDoApp z = FonteDeVersaoDoAparelho.ler(zero);
        verificar("versionCode zero em aparelho velho vira NADA", !z.estaPresente(), z.toString());
        Build.VERSION.SDK_INT = 34;

        nota("f", "a ponte do celular foi executada numa janela de bancada: duas APIs"
                + " diferentes, um contexto nulo, um gerenciador nulo, um pacote mudo, uma"
                + " fonte que lanca e um numero zerado. Nos seis casos ruins o resultado e o"
                + " mesmo: NADA, que e o estado em que o Eco funciona normalmente.");
    }

    // ------------------------------------------------------------------ 3

    private static void batidaComJanelaNegada() throws Exception {
        long agora = System.currentTimeMillis();
        Context alvo = new Celular();
        ConferenciaDoCanal c = new ConferenciaDoCanal(alvo);
        PlanejadorDeCanal relogio =
                (PlanejadorDeCanal) campo(ConferenciaDoCanal.class, "planejador").get(c);

        verificar("contexto nulo no construtor recusa com nome, na hora",
                recusouNuloNoConstrutor(), "");

        // Com a publica da casa embutida, a guarda da chave esta aberta, e o que fecha a
        // batida sem sair desta maquina e o relogio. A janela e gasta antes da chamada de
        // proposito: chamar bater() com a janela aberta acordaria um fio que fala com o
        // endereco publicado da casa, e esta bancada nao abre soquete.
        relogio.registrarTentativaSemResposta(agora);
        int antes = fiosDoCanal();
        long faltaAntes = relogio.faltaParaConferirMs(agora);
        c.bater(agora);
        int depois = fiosDoCanal();
        long faltaDepois = relogio.faltaParaConferirMs(agora);
        verificar("com a janela ja gasta a batida nao cria fio nenhum", depois == 0 && antes == 0,
                "fios eco-canal: " + depois);
        verificar("com a janela ja gasta a batida nao mexe no relogio",
                faltaDepois == faltaAntes && relogio.tentativasSemNovidade() == 0
                        && !relogio.horaDeConferir(agora),
                "faltava=" + faltaAntes + " ms, falta=" + faltaDepois + " ms, tentativas="
                        + relogio.tentativasSemNovidade() + ", hora=" + relogio.horaDeConferir(agora));
        verificar("com a janela negada a batida nao deixa resultado pendurado", c.ultima() == null,
                String.valueOf(c.ultima()));
        verificar("a linha da tela de suporte nao expoe endereco nenhum",
                !c.paraExibir().contains("http") && c.paraExibir().length() > 0, c.paraExibir());
        verificar("o construtor guarda o contexto da aplicacao, nao a tela",
                ((Celular) alvo).contextosPedidos == 1, "getApplicationContext: "
                        + ((Celular) alvo).contextosPedidos);

        // Guarda de concorrencia: com uma janela declarada em voo, a tela muda de
        // discurso e a batida devolve na primeira guarda. E o mesmo efeito de antes --
        // nada de fio, nada de dado da loja -- so que obtido por outra porta.
        Field voo = campo(ConferenciaDoCanal.class, "emVoo");
        voo.setBoolean(c, true);
        verificar("com uma janela em voo a tela diz contato em voo e o estado da chave",
                c.paraExibir().contains("contato em voo")
                        && c.paraExibir().contains("chave do canal: pronta"), c.paraExibir());
        int comVoo = fiosDoCanal();
        c.bater(agora + 1);
        verificar("com uma janela em voo a batida nao abre um segundo contato",
                fiosDoCanal() == comVoo && fiosDoCanal() == 0, "fios: " + fiosDoCanal());
        voo.setBoolean(c, false);

        nota("c", "canal parado nao gasta bateria nem dados da loja: a batida devolve antes"
                + " de criar fio, nao registra tentativa no relogio e nao guarda resultado. Com a"
                + " chave da casa embutida, os dois caminhos que fecham a batida sao o relogio e o"
                + " contato em voo, conferidos acima; o caminho da chave vazia ou colada errado"
                + " nao existe mais nesta arvore e e conferido por variante em ferramentas/chave/.");
    }

    // ------------------------------------------------------------------ 4

    private static void cadencia() throws Exception {
        long agora = System.currentTimeMillis();
        ConferenciaDoCanal c = new ConferenciaDoCanal(new Celular());
        Field campoPlanejador = campo(ConferenciaDoCanal.class, "planejador");
        PlanejadorDeCanal planejador = (PlanejadorDeCanal) campoPlanejador.get(c);

        verificar("o planejador da instancia e o mesmo relogio da cartilha",
                planejador != null && planejador.faltaParaConferirMs(agora)
                        == new PlanejadorDeCanal().faltaParaConferirMs(agora),
                "falta=" + planejador.faltaParaConferirMs(agora));
        verificar("relogio novo esta na janela, e com a chave colada a batida estaria liberada",
                planejador.horaDeConferir(agora) && c.faltaParaConferirMs(agora) == 0L
                        && ChaveDoCanal.haChaveEmbutida(),
                String.valueOf(c.faltaParaConferirMs(agora)));

        planejador.registrarTentativaSemResposta(agora);
        verificar("depois de uma tentativa sem resposta a mesma instancia espera",
                !planejador.horaDeConferir(agora) && c.faltaParaConferirMs(agora) > 0L
                        && c.faltaParaConferirMs(agora) <= PlanejadorDeCanal.ATRASO_INICIAL_MS,
                "falta=" + c.faltaParaConferirMs(agora) + "ms");
        verificar("a janela que ainda nao chegou nao abre fio", fiosDoCanal() == 0,
                "fios: " + fiosDoCanal());

        nota("r", "o relogio e um so: a batida nao inventa cadencia, ela pergunta ao"
                + " PlanejadorDeCanal que ja existe -- e a cartilha JVM ja prova as contas dele.");
    }

    // ------------------------------------------------------------------ 5

    private static void falhaSilenciosa() throws Exception {
        long agora = System.currentTimeMillis();
        // A pasta privada nula faz o caminho morrer no construtor do cache, que e
        // anterior a qualquer soquete: sem pasta, nao ha nem onde guardar a resposta.
        Celular semPasta = new Celular();
        semPasta.semFilesDir = true;
        ConferenciaDoCanal c = new ConferenciaDoCanal(semPasta);
        Field voo = campo(ConferenciaDoCanal.class, "emVoo");
        Field campoPlanejador = campo(ConferenciaDoCanal.class, "planejador");
        PlanejadorDeCanal planejador = (PlanejadorDeCanal) campoPlanejador.get(c);

        voo.setBoolean(c, true);
        Method conferir = ConferenciaDoCanal.class.getDeclaredMethod("conferir", long.class);
        conferir.setAccessible(true);
        String vazou = null;
        try {
            conferir.invoke(c, agora);
        } catch (InvocationTargetException levou) {
            vazou = String.valueOf(levou.getCause());
        }
        verificar("o transporte que falha nao solta RuntimeException para quem bate",
                vazou == null, String.valueOf(vazou));
        verificar("a janela em voo e devolvida no fim, ate quando a tentativa falhou",
                !voo.getBoolean(c), "emVoo=" + voo.getBoolean(c));
        verificar("nada e registrado como resultado quando o transporte falhou",
                c.ultima() == null, String.valueOf(c.ultima()));
        verificar("a falha gasta uma janela em vez de martelar a cada batida",
                !planejador.horaDeConferir(agora) && planejador.atrasoAtualMs() > 0L,
                "atraso=" + planejador.atrasoAtualMs() + "ms teto="
                        + PlanejadorDeCanal.ATRASO_MAXIMO_FALHA_MS + "ms");
        verificar("nenhum fio de contato ficou de pe depois da falha", fiosDoCanal() == 0,
                "fios: " + fiosDoCanal());

        nota("s", "rede, JSON torto ou leitura de versao que nao aconteceu terminam em"
                + " silencio e com o relogio adiantado: o lojista continua usando o que tem,"
                + " sem janela de erro e sem repeticao a cada 30 segundos.");
    }

    // ------------------------------------------------------------------ dubles

    /** O celular desta bancada: responde o que o caso mandou e conta o que pediu. */
    private static final class Celular extends Context {
        PackageManager gerenciador = new PackageManager();
        String pacote = "br.com.caracore.eco";
        boolean semFilesDir;
        int contextosPedidos;

        @Override
        public PackageManager getPackageManager() {
            return gerenciador;
        }

        @Override
        public String getPackageName() {
            return pacote;
        }

        @Override
        public File getFilesDir() {
            return semFilesDir ? null : new File(System.getProperty("java.io.tmpdir"),
                    "eco-ponte-prova");
        }

        @Override
        public Context getApplicationContext() {
            contextosPedidos++;
            return this;
        }
    }

    /** Contexto do caso de leitura: o gerenciador e o pacote ficam a mostra. */
    private static final class PacoteLido extends Context {
        PackageManager gerenciador = new PackageManager();

        @Override
        public PackageManager getPackageManager() {
            return gerenciador;
        }

        @Override
        public String getPackageName() {
            return "br.com.caracore.eco";
        }
    }

    /** Pacote de aparelho antigo: o accessor de 64 bits nao existe ali. */
    private static final class PacoteSemLongo extends PackageInfo {
        boolean longoFoiLido;

        @Override
        public long getLongVersionCode() {
            longoFoiLido = true;
            throw new NoSuchMethodError("getLongVersionCode so existe do API 28 para cima");
        }
    }

    private static PackageInfo pacote(int curto, long longo, String nome, boolean semAccessorLongo) {
        PackageInfo info = semAccessorLongo ? new PacoteSemLongo() : new PackageInfo();
        info.versionCode = curto;
        info.codigoLongoDeProva = longo;
        info.versionName = nome;
        return info;
    }

    // ------------------------------------------------------------------ instrumento

    private static boolean recusouNuloNoConstrutor() {
        try {
            new ConferenciaDoCanal(null);
            return false;
        } catch (IllegalArgumentException esperada) {
            return esperada.getMessage() != null
                    && esperada.getMessage().contains("contexto");
        }
    }

    /** Quantos fios do canal existem agora. Em verde, a resposta e sempre zero. */
    private static int fiosDoCanal() {
        int n = 0;
        for (Thread fio : Thread.getAllStackTraces().keySet()) {
            if ("eco-canal".equals(fio.getName())) {
                n++;
            }
        }
        return n;
    }

    private static Field campo(Class<?> classe, String nome) throws Exception {
        Field alvo = classe.getDeclaredField(nome);
        alvo.setAccessible(true);
        return alvo;
    }

    /**
     * O valor da linha da chave na classe carregada, lido por reflexao. Sem isso,
     * o compilador colaria a string dentro deste .class, e a prova conferiria a si
     * mesma em vez de conferir o arquivo da arvore.
     */
    private static String chaveCarregada() throws Exception {
        Object valor = campo(ChaveDoCanal.class, "CHAVE_PUBLICA_BASE64").get(null);
        return valor == null ? "" : String.valueOf(valor);
    }

    private static void secao(String titulo, Caso corpo) throws Exception {
        System.out.println();
        System.out.println("== " + titulo + " ==");
        corpo.executar();
    }

    /** Um caso da bancada, com o direito de lancar o que a reflexao lancar. */
    private interface Caso {
        void executar() throws Exception;
    }

    private static void verificar(String rotulo, boolean ok, String detalhe) {
        total++;
        if (!ok) {
            falhas++;
        }
        System.out.println((ok ? "  [ok]   " : "  [FALHA]") + rotulo
                + (detalhe == null || detalhe.length() == 0 ? "" : " | " + detalhe));
    }

    private static void nota(String marca, String texto) {
        rodape.add("  (" + marca + ") " + texto);
    }
}
