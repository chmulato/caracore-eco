<p align="center">
  <strong>CaraCore Eco</strong><br>
  <em>O retorno do sinal: o que o fluxo da sua casa está dizendo, antes de você perguntar.</em>
</p>

# CaraCore Eco

Aplicativo Android para restaurante e evento que mostra, **no próprio aparelho**,
quantas mesas estão ocupadas, há quanto tempo cada uma está e onde o fluxo está
apertando. Ele não depende de nuvem, não pede conta, não manda dado para
servidor nenhum e não precisa de internet para funcionar.

O nome vem de *èco*: o que volta depois de um chamado. O Eco devolve a leitura do
que a casa já produziu — entrada, saída e tempo de cada mesa — em uma cor que
ninguém precisa acionar.

| | |
| --- | --- |
| Branch oficial | **master** |
| Repositório público | [`github.com/chmulato/caracore-eco`](https://github.com/chmulato/caracore-eco) — no ar desde 28/11/2026 |
| Versão publicada | **nenhuma** (sem etiqueta, sem release, sem `.apk` para baixar) |
| Plataforma | Android 7.0 (API 24) ou mais novo |
| Onde os dados moram | SQLite no próprio aparelho |
| Rede | Opcional, e só a rede local (LAN/Wi-Fi da casa) |
| Licença | [MIT](LICENSE) |
| Página do produto | [`docs/index.html`](docs/index.html) → `eco.caracore.com.br` (ainda não publicado) |
| Mascote parceiro | [Gaspar](https://gaspar.caracore.com.br/) — releases separadas |

## O que ele resolve

Almoço, jantar, buffete, evento com pulseira: a conta que importa é sempre a
mesma. O Eco responde três perguntas o dia inteiro, sem relatório no fim do dia:

- **Ocupação agora** — quantas mesas a casa está segurando neste minuto, e quais
  estão esperando uma decisão de alguém.
- **Tempo de cada mesa** — quanto tempo a mesa está, comparado ao limite
  cadastrado para aquele turno ou setor.
- **O que já passou** — o resumo do turno ou da janela do evento, com o que foi
  medido separado do que foi presumido.

O número precisa chegar enquanto ainda dá tempo de virar a mesa, abrir a segunda
fila do buffete ou antecipar a sobremesa. Depois do fechamento, é prestação de
contas; durante o serviço, é decisão.

## O semáforo que ninguém aciona

A cor do Eco não é um botão. É o resultado da conta que o aparelho faz com o que
ele mede e com o limite cadastrado:

| Estado | O que significa | O que a casa faz |
| --- | --- | --- |
| **Verde** ● | Dentro do combinado | Nada. A tela não insiste. |
| **Amarelo** ▲ | Chegando perto do limite | Ação preventiva: liberar mesa, abrir fila, antecipar. |
| **Vermelho** ■ | Passou do limite, ou lotação acima do cadastrado | Resposta rápida de segurança e de conforto. |
| **Cinza** ◌ | O instrumento não sabe (varredura parada, leitura estreita, decisão pendente) | Alguém olha. Buraco de observação **não** é tranquilidade. |

Sem alarme estridente e sem piscar: verde e amarelo mudam em silêncio. Som e
vibração pertencem às regras de alerta do turno, não à cor. E falha de leitura
nunca vira vermelho — vira cinza e chama gente.

Cada estado tem também um símbolo e um nome, então a leitura não depende só da
cor: funciona com daltonismo, com o brilho no máximo sob sol, em impressão
preto e branco e com leitor de tela.

## A dupla: Gaspar ancora, Eco responde

O [Gaspar](https://gaspar.caracore.com.br/) é o caixa da Cara Core no celular da
loja: cuida da rede local, do Bluetooth, do comprovante e do caminho de
atualização do próprio pacote. O Eco é o companheiro que reflete fluxo, ocupação
e tempo de residência por setor.

- Gaspar responde por *posso confiar no número*; Eco responde por *o que o número
  mostra*. Cada um cuida de um canal, e um nunca muda de cor pelo assunto do
  outro.
- **Calendários separados**: atualizar um não atualiza o outro, e o Eco nunca é
  oferecido pelo canal de atualização do Gaspar.

## A linha CaraCore CSO, lado a lado

A mesma casa tem uma linha de produtos para veículo, carga e a prova operacional
por trás do documento. Ela é vizinha do Eco, não dona dele:

| Frente | Status medido hoje nas páginas da casa | O que é |
| --- | --- | --- |
| [CaraCore CSO Gestão de Frotas](https://cso.caracore.com.br/) | **Disponível · em produção** | inventário de veículos, abastecimento, manutenção e qualidade operacional, no navegador, sem instalar nada. Não emite nota fiscal e não é rastreador. |
| [CaraCore CSO Gestão de Transportes](https://cso-transp.caracore.com.br/disponibilidade.html) | **Em desenvolvimento · alvo 08/11/2028** | operação de transportes, com a capacidade de localização pelo celular do motorista (a casa chama de *Virtual Tracker*). Não há arquivo público agora: o botão fica desativado de propósito até a validação e a homologação. |

- **O Eco funciona sozinho.** Ele não exige contratação do CSO nem do Gaspar para
  operar, e nada no app checa se o cliente tem outro produto da casa.
- Ao contrário: contratar o CSO Frotas hoje não inclui Transportes, e nenhum dos
  dois inclui o Eco. Cada frente tem seu instalar, sua release e seu contrato.
- É nesse sentido — visão de operação, não pacote conjunto — que o Eco é a porta
  de entrada visual da linha Cara Core.

Os rótulos acima não são deste repositório: são os que a própria
[página de disponibilidade do CSO](https://cso-transp.caracore.com.br/disponibilidade.html)
e a [Central de downloads da casa](https://download.caracore.com.br/) publicam,
lidos em 28/11/2026. A central ainda não lista o Eco, porque não há pacote.

## Seus dados não saem do aparelho

- A etiqueta está amarrada à **mesa, à comanda ou ao cartão** credenciado — nunca
  ao nome de alguém. O banco recusa uma etiqueta de pessoa.
- Participante entra na contagem por **opt-in** (ingresso, pulseira ou sessão do
  próprio app do evento).
- O app **não faz rastreamento passivo**: não fica varrendo endereço Bluetooth
  aleatório de quem passou na porta. Ele escuta só o serviço que é dele.
- O apoio que usa o Wi-Fi do entorno **nasce desligado** e só liga com escolha
  explícita na tela de ajustes.
- Leituras brutas ficam retidas **30 dias** por padrão; o resumo continua
  disponível. Descartou a pulseira, a série daquele objeto termina ali.

É LGPD tratada como projeto, não como cláusula no fim do contrato: mede-se tempo
e lugar de um objeto, não a identidade de uma pessoa.

## Dá para auditar a conta sem ter celular

O núcleo que faz a matemática (histerese de sinal, tempo de residência, regra de
alerta) não importa nada do Android. Ele compila em Java 8 puro e roda numa
bancada de quatro instrumentos que já funcionam nesta máquina:

| Instrumento | O que prova |
| --- | --- |
| `ferramentas\compilar-e-rodar-bancada.bat` | o motor, replay por escrito, zero surpresa |
| `ferramentas\rodar-testes-unitarios.bat` | a cartilha de testes do domínio (JUnit 4, classes descobertas no disco) |
| `ferramentas\validar-esquema.bat` | a ordem de organização do banco, contra SQLite de verdade |
| `ferramentas\gera-checksums.ps1` | a soma SHA-256 de um pacote, no formato que o mundo confere |

Como usar cada um, o que cada um precisa ter instalado e o que fazer quando um
deles fica vermelho está em [`BUILD.md`](BUILD.md). A documentação de produto e
arquitetura está em
[`docs/00-alinhamento-produto-e-arquitetura.md`](docs/00-alinhamento-produto-e-arquitetura.md);
o contrato do pacote distribuído está em [`dist/README.md`](dist/README.md).

## O que ainda não existe (para ninguém procurar)

- **Não há `.apk` para baixar.** A página e esta tabela não colocam botão de
  download enquanto não houver arquivo — nem link para release que não existe.
- **Não há build Gradle.** O projeto de celular ainda não está escrito; por isso
  a bancada roda `javac` direto.
- **Não há tela.** Painel, cadastro de zonas, sintonia e histórico estão no
  desenho, não no app.
- **Não há chave de release do Eco.** As pastas de chave da casa têm a chave do
  Gaspar e nenhuma do Eco; criar e guardar essa chave é decisão do dono.
- **O site ainda não foi publicado.** `eco.caracore.com.br` ainda não responde
  (medido em 28/11/2026); a base está pronta em `docs/`.

O que falta para o primeiro pacote é a validação de bancada com aparelho físico e
caixa postal reais — o mesmo portão que a casa já usa nos outros produtos.

## Licença

[MIT](LICENSE). Isso significa que qualquer pessoa pode usar, estudar, modificar
e redistribuir o código, inclusive em produto comercial, desde que mantenha o
aviso de copyright e desta licença. O software vem sem garantia nenhuma — o que
é o padrão honesto para uma casa que vende suporte e não um formulário.

## Suporte

Pela [Wiki da Cara Core](https://wiki.caracore.com.br/), que é a entrada única de
suporte da casa, ou por [suporte@caracore.com.br](mailto:suporte@caracore.com.br).
Informe o modelo do aparelho, a versão instalada e o que a tela mostrava.
