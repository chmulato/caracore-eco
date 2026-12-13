<p align="center">
  <img src="docs/assets/img/mascote-eco-frente.png" alt="Eco, o mascote que acompanha o movimento da casa" width="180" height="217">
</p>

<p align="center">
  <strong>CaraCore Eco</strong><br>
  <em>O retorno do sinal: o que o movimento da sua casa está dizendo, antes de alguém perguntar.</em>
</p>

# CaraCore Eco

## Licença e Propriedade Intelectual

O **CaraCore Eco** é o componente de varredura, descoberta e enlace local via
Wi-Fi e Bluetooth de um sistema de transmissão peer-to-peer (P2P) sem nuvem,
atuando em conjunto com o **Gaspar** (desktop) e o **Gasparzinho** (mobile).

Este software é distribuído sob a licença **GNU General Public License v2.0
(GPL-2.0-only)**, com o texto integral em [LICENSE](LICENSE). Qualquer
redistribuição ou modificação distribuída deve manter o código-fonte aberto sob
a mesma licença.

Desenvolvido e mantido por **Cara Core Informática**.

Vitrine oficial de downloads: https://download.caracore.com.br

> **Atualizacao de objetivo (02/12/2026):** o produto passa a priorizar a
> estimativa do tempo medio de residencia de aparelhos na cobertura, sem
> cadastro. Wi-Fi ambiental e preferencial, mas a API Wi-Fi comum do Android
> nao identifica todos os aparelhos proximos. A jornada principal usa sessoes
> Bluetooth por janela de silencio; a observacao ambiental Wi-Fi permanece
> indisponivel, e o fluxo antigo de etiquetas permanece preservado fora da
> jornada principal. Veja o metodo, as pendencias de campo e as
> limitacoes no [inventario](docs/03-inventario-regras-negocio.md). As secoes
> abaixo descrevem decisoes anteriores e nao devem ser lidas como promessa do
> novo comportamento.

**Eco** é o mascote que acompanha o movimento da casa. Ele olha para o que já
está acontecendo — quem entrou, quem saiu, há quanto tempo uma mesa, uma
comanda ou um setor está ocupado — e devolve isso para quem está em campo em
uma cor, sem precisar de pergunta, relatório ou de alguém mexendo em botão.

O nome vem de *èco*: o que volta depois de um chamado. Você chama; o Eco
devolve a resposta da própria casa.

Ainda **não há aplicativo para instalar**: o Eco está sendo construído, e esta
página descreve o que ele vai fazer e o que já está resolvido. Nada aqui promete
um botão de download que não existe.

## A ficha, em quatro linhas

| | |
| --- | --- |
| Para quem | restaurante, buffete, evento com pulseira, show, excursão e espaço de atendimento |
| O que entrega | ocupação, tempo de permanência e onde o fluxo está apertando — no minuto em que ainda dá tempo de agir |
| Precisa de internet? | não. Funciona sozinho no aparelho da loja, sem conta e sem enviar nada para lugar nenhum |
| Licença | código aberto, [GPL-2.0-only](LICENSE) — libera o código, não a marca |
| Titularidade | **Christian Vladimir Uhdre Mulato** e **Cara Core Informática** — marca, mascote, arte e textos com todos os direitos reservados (Leis nº 9.609/1998 e nº 9.610/1998) |

## Quem é o Eco

O Eco responde uma pergunta só: **“o que o número está mostrando?”** Ele reflete
fluxo, ocupação e tempo de permanência por setor, e devolve isso como uma cor na
tela — sem pergunta, sem relatório e sem precisar de alguém mexendo em botão.

No desenho, o Eco é uma silhueta serena feita de arcos concêntricos — ondas
saindo de um retorno, como o próprio nome diz. Traço limpo, discreto, nada
cartunesco: é um mascote para ficar o dia inteiro na tela de quem está
trabalhando, não para aparecer em propaganda.

E a cor dele tem uma regra própria: **o Eco nunca muda de cor porque o aparelho
está com problema técnico**. Falta de leitura aparece como cinza, com aviso para
alguém olhar — nunca como vermelho culpando quem está na unidade. Assim, uma cor na
tela nunca faz alguém correr pelo motivo errado.

## Onde ele ajuda quem está em campo

- **Evento e show** — o portão e a pista têm gente credenciada, e o que
  interessa é se um ponto está segurando tempo demais ou se a fila do bar
  virou fila de espera.
- **Excursão e deslocamento** — o grupo que chega, o grupo que sai, e o tempo
  que cada trecho do roteiro está levando.
- **Espaço de atendimento** — guichê, triagem, sala de espera: quantos estão
  dentro, há quanto tempo, e o que ainda espera uma decisão de alguém.
- **Restaurante e buffete** — a mesa que está no ponto, a mesa que passou do
  tempo combinado e a hora de liberar mesa, abrir a segunda fila ou antecipar a
  sobremesa.

O número precisa chegar **enquanto ainda dá tempo de liberar a unidade**. Depois do
fechamento, qualquer conta é prestação de contas; durante o serviço, é decisão.

## Os quatro sinais do dia a dia

A cor do Eco não é um botão: é o resultado da conta entre o que o aparelho está
vendo e o limite que a casa cadastrou para aquele turno ou setor.

| Sinal | O que está dizendo | O que a casa costuma fazer |
| --- | --- | --- |
| **Verde** ● | Dentro do combinado. | Nada. A tela não insiste. |
| **Amarelo** ▲ | Começando a apertar: algumas unidades perto do limite, ou o fluxo subindo na direção da capacidade. | Ação preventiva: liberar unidade, abrir fila, antecipar. |
| **Vermelho** ■ | Passou do limite, ou a ocupação está acima do que foi cadastrado. | Resposta rápida — de conforto e de segurança. |
| **Cinza** ◌ | Ainda faltam informações: o aparelho não está vendo o suficiente para afirmar. | Alguém olha. Falta de leitura **não** é sinal de tranquilidade. |

Quatro cuidados que fazem parte do sinal:

- **Sem alarde.** Verde e amarelo mudam em silêncio. Som e vibração pertencem
  às regras de alerta que a casa escolhe, não à cor do dia a dia.
- **Cor nunca é susto nem desculpa.** Um problema de observação vira cinza e
  chama gente; não vira vermelho para culpar alguém.
- **Não depende só da cor.** Cada estado tem também um símbolo e um nome, então
  funciona com daltonismo, com o brilho no máximo embaixo do sol, em impressão
  preto e branco e com leitor de tela.
- **Ritmo que o celular não entrega não vira conta.** O Android limita quantas
  vezes um aplicativo pode procurar sinais, e pode atrasar uma procura sem
  avisar. Por isso o Eco não aceita uma regra de cadastro mais rápida do que o
  aparelho consegue cumprir: é melhor recusar na entrada do que passar o turno
  inteiro mostrando "falta de leitura" e culpar o rádio da pulseira. Essa conta
  já está escrita e testada no código; a tela que a explica ainda não existe.

## Feito para não invadir

- O Eco acompanha **só quem faz parte da operação credenciada**: mesa, comanda,
  cartão ou pulseira da casa. Ele não rastreia desconhecidos na rua e não fica
  farejando aparelho de quem só passou pela porta.
- Participante entra na contagem por **autorização dada pelo próprio
  participante** — pelo ingresso, pela pulseira ou pelo app do evento.
- **Não há nada amarrado ao endereço do aparelho.** Os celulares modernos trocam
  esse endereço sozinhos, de propósito, e um mascote que dependesse dele estaria
  atrás de uma medida de privacidade, não da casa. O que identifica é a etiqueta
  que a própria casa emite.
- As etiquetas estão amarradas a **objetos, nunca a nomes**. Uma etiqueta com
  nome de pessoa é recusada na entrada, não no relatório.
- O detalhe bruto do que foi escutado **vence e sai sozinho** (o padrão da casa
  é um mês); o resumo com o que aconteceu continua disponível.
- Descartou a pulseira, o histórico daquele objeto termina ali. Não fica cópia
  dormindo no aparelho.

Isso é cuidado com a privacidade tratado como parte do produto, não como cláusula
no fim do contrato: o que se mede é tempo e movimento de um objeto, não a
identidade de uma pessoa.

## Ele se vira sozinho — e conversa quando quiserem

O Eco foi feito para **funcionar sozinho no aparelho da loja**: sem cadastro,
sem depender de servidor de terceiros e sem internet para operar. Se a casa
resolver ampliar a visão para outros pontos, ele combina com o resto da linha
Cara Core — mas nada no aplicativo checa se o cliente tem outro produto, e
nenhum produto da casa é pré-requisito para o Eco trabalhar.

As outras frentes da linha Cara Core hoje, com o status que as próprias páginas
da casa publicam (lidas em 28/11/2026):

| Frente | Situação real | O que é |
| --- | --- | --- |
| [CaraCore CSO Gestão de Frotas](https://cso.caracore.com.br/) | **Disponível · em produção** | veículos, abastecimento, manutenção e a qualidade operacional por trás do documento — abre no navegador, sem instalar nada |
| [CaraCore CSO Gestão de Transportes](https://cso-transp.caracore.com.br/disponibilidade.html) | **Em desenvolvimento · alvo 08/11/2028** | operação de transportes; o botão de instalação fica desativado de propósito até a validação e a homologação |

Cada frente tem seu instalar, seu ciclo de atualização e seu contrato. Atualizar
um não atualiza o outro — e nada no Eco depende de a casa ter qualquer outro
produto.

## O que ainda não existe (para ninguém procurar)

- **Não há aplicativo para baixar.** Enquanto não houver pacote, esta página e a
  ficha acima não colocam botão de download — nem link para uma versão que não
  existe.
- **Não há telas prontas.** Painel, cadastro de setores, ajuste de alcance e
  histórico estão desenhados e decididos; falta construir.
- **O site do produto ainda não foi ao ar.** A página está pronta na base deste
  repositório, mas o endereço público ainda não responde.
- **A Central de downloads da casa ainda não lista o Eco**, pelo mesmo motivo:
  não há pacote.

O que falta para o primeiro pacote é a mesma validação que a casa já fez nos
outros produtos: testar com aparelho físico de verdade, e não só no simulador.

## Onde está o resto

- **Como o Eco pensa e por que ele faz assim** — o documento de
  [alinhamento de produto e arquitetura](docs/00-alinhamento-produto-e-arquitetura.md),
  escrito para quem vai mexer no projeto.
- **O que a página pública do produto mostra** — [`docs/index.html`](docs/index.html).
- **Para quem compila e testa o código** — o [`BUILD.md`](BUILD.md) guarda a
  metade técnica: as ferramentas da casa, o que cada uma prova e o que fazer
  quando uma delas fica vermelha.
- **Como o pacote vai ser distribuído e conferido** — [`dist/README.md`](dist/README.md).
- **Quais regras de negócio o código aplica e como os testes as rastreiam** —
  o [inventário de regras](docs/03-inventario-regras-negocio.md).
- **Para detalhes de arquitetura, segurança, rádio BLE/Wi-Fi e build** — a
  [documentação técnica](docs/02-tecnico.md) diz o que existe no código, o que
  ainda é plano e como qualquer pessoa confere isso com o próprio comando.

Nada disso muda o que está escrito acima: esta página é a versão que um dono de
casa, um produtor de evento ou um coordenador de excursão consegue ler de ponta
a ponta sem precisar de tradutor.

## Licença e Propriedade Intelectual

O **CaraCore Eco** é o componente de varredura, descoberta e enlace local via
Wi-Fi e Bluetooth de um sistema de transmissão peer-to-peer (P2P) sem nuvem,
atuando em conjunto com o **Gaspar** (desktop) e o **Gasparzinho** (mobile).

Este software é distribuído sob a licença **GNU General Public License v2.0
(GPL-2.0-only)**, com o texto integral em [LICENSE](LICENSE). Qualquer
redistribuição ou modificação distribuída deve manter o código-fonte aberto sob
a mesma licença.

Desenvolvido e mantido por **Cara Core Informática**.

Vitrine oficial de downloads: https://download.caracore.com.br

A licença alcança o código. A marca Cara Core, o nome Eco, o desenho do mascote, a
arte e os textos desta vitrine e desta documentação são propriedade intelectual
exclusiva de **Christian Vladimir Uhdre Mulato** e da **Cara Core Informática**, com
todos os direitos reservados, protegidos pela Lei de Software (Lei nº 9.609/1998) e
pela Lei de Direitos Autorais (Lei nº 9.610/1998). Nada aqui autoriza usar a marca, o
logotipo ou o mascote como se fossem de outra casa.

## Suporte

Pela [Wiki da Cara Core](https://wiki.caracore.com.br/), que é a entrada única
de suporte da casa, ou por [suporte@caracore.com.br](mailto:suporte@caracore.com.br).
Quando o Eco estiver instalado, ajude avisando o modelo do aparelho, a versão
que aparece na tela e o que a tela mostrava naquele momento.
