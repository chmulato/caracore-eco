// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import type { TranslationKey, Translator } from './core.js';

const bluetoothMessages: Readonly<Record<string, TranslationKey>> = {
  'Bluetooth ainda nao iniciado': 'bluetooth.notStarted',
  'Leitura Bluetooth pausada: fonte Wi-Fi selecionada': 'bluetooth.wifiSelected',
  'Leitura Bluetooth pausada pelo operador': 'bluetooth.pausedByOperator',
  'Permissoes recusadas. Toque em iniciar para tentar novamente.': 'bluetooth.permissionsRefused',
  'Android nao permitiu iniciar. Toque em retomar para tentar novamente.': 'bluetooth.startRefused',
  'Aguardando inicio da leitura Bluetooth': 'bluetooth.starting',
  'Permissoes ausentes. Toque em retomar para autorizar a leitura.': 'bluetooth.permissionsMissing',
  'Android nao permitiu retomar. Tente pelo botao de leitura.': 'bluetooth.resumeRefused',
  'Leitura Bluetooth pausada. Toque em retomar para ler.': 'bluetooth.paused',
  'Bluetooth pausado: conceda as permissoes de dispositivos proximos': 'bluetooth.nearbyPermission',
  'Bluetooth nao disponivel neste aparelho': 'bluetooth.unavailable',
  'Bluetooth desligado no aparelho': 'bluetooth.off',
  'Descoberta classica ativa; BLE indisponivel': 'bluetooth.classicOnly',
  'BLE e descoberta classica ativos; estimativas sujeitas a anuncios e enderecos aleatorios': 'bluetooth.bothActive',
  'Bluetooth pausado: permissao de leitura indisponivel': 'bluetooth.readPermission',
  'Descoberta classica bloqueada pela permissao Bluetooth': 'bluetooth.discoveryBlocked',
  'Sinal recebido, mas o sistema bloqueou o identificador temporario': 'bluetooth.identifierBlocked',
  'Leitor BLE encerrado sem permissao para confirmar a parada': 'bluetooth.stopPermission',
  'Descoberta classica encerrada pelo sistema': 'bluetooth.discoveryEnded',
  'Leitura BLE solicitada; descoberta classica indisponivel': 'bluetooth.bleOnly',
  'Android nao iniciou a descoberta Bluetooth. Toque em retomar.': 'bluetooth.discoveryRefused',
  'Leitura interrompida: falha ao gravar a amostra. Toque em retomar.': 'bluetooth.sampleFailed',
  'Leitura interrompida: falha ao gravar a parada. Toque em retomar.': 'bluetooth.stopPersistFailed',
  'Leitura encerrada; o Android segurou parte da parada. Toque em retomar.': 'bluetooth.shutdownIncomplete',
  'Leitura interrompida pelo Android. Toque em retomar.': 'bluetooth.interrupted'
};

const channelMessages: Readonly<Record<string, TranslationKey>> = {
  'chave do canal: pronta': 'channel.keyReady',
  'canal parado: este pacote nasceu sem chave publica': 'channel.keyMissing',
  'canal parado: a chave publica colada nao e base64': 'channel.keyBase64',
  'canal parado: este Android nao fala Ed25519 nativo': 'channel.noEd25519',
  'canal parado: a chave publica colada nao e uma chave Ed25519 valida': 'channel.invalidKey',
  'contato em voo': 'channel.inFlight',
  'canal: ainda nao conferido': 'channel.notChecked',
  'sem contato com o canal agora; nada do funcionamento local muda por isso': 'channel.offline',
  'a casa ainda nao publicou anuncio para o Eco neste endereco': 'channel.unpublished',
  'o canal respondeu com algo que nao e um anuncio valido': 'channel.invalidResponse',
  'o anuncio que chegou nao confere com a assinatura da casa': 'channel.signatureRefused',
  'ultimo numero conferido neste aparelho; o canal nao respondeu agora': 'update.cached',
  'anuncio assinado pela casa nesta consulta': 'update.signed'
};

const wifiMessages: Readonly<Record<string, TranslationKey>> = {
  'Escuta local da rede ainda nao comecou': 'wifi.notStarted',
  'Escuta local ativa; nenhum aparelho se anunciou na ultima amostra': 'wifi.activeEmpty',
  'Wi-Fi indisponivel: o radio esta desligado': 'wifi.radioOff',
  'Wi-Fi indisponivel: a conexao ativa nao e Wi-Fi': 'wifi.notConnected',
  'Wi-Fi indisponivel: o Android recusou a escuta do segmento local': 'wifi.refused',
  'Wi-Fi indisponivel: a escuta do segmento local falhou': 'wifi.failed',
  'Wi-Fi indisponivel: a escuta do segmento local falhou de forma inesperada': 'wifi.failedUnexpected',
  'Wi-Fi indisponivel: o Android nao revelou o endereco do proprio aparelho': 'wifi.noOwnAddress'
};

function knownMessage(text: string, messages: Readonly<Record<string, TranslationKey>>, t: Translator): string {
  return Object.prototype.hasOwnProperty.call(messages, text) ? t(messages[text]) : text;
}

export function localizeBluetoothStatus(text: string, t: Translator): string {
  const suffix = '; Android pode limitar leituras em segundo plano';
  if (text.endsWith(suffix)) {
    const status = text.slice(0, -suffix.length);
    if (status === 'Descoberta classica ativa; BLE indisponivel'
        || status === 'BLE e descoberta classica ativos; estimativas sujeitas a anuncios e enderecos aleatorios'
        || status === 'Leitura BLE solicitada; descoberta classica indisponivel') {
      return t('bluetooth.backgroundLimit', { status: knownMessage(status, bluetoothMessages, t) });
    }
  }
  // O numero do erro do Android e diagnostico interno: a tela diz o que falhou e o que fazer,
  // sem expor o codigo (D89).
  if (/^Leitura interrompida: BLE falhou \(erro -?\d+\)\. Toque em retomar para tentar novamente\.$/.test(text)) {
    return t('bluetooth.bleInterrupted');
  }
  return /^BLE indisponivel \(erro -?\d+\); descoberta classica continua$/.test(text)
    ? t('bluetooth.bleError') : knownMessage(text, bluetoothMessages, t);
}

/** Estado da escuta do segmento local: a frase nativa vira texto da loja, sem endereco. */
export function localizeWifiStatus(text: string, t: Translator): string {
  const anunciados = /^Escuta local ativa; (\d+) aparelho\(s\) na ultima amostra$/.exec(text);
  return anunciados ? t('wifi.active', { count: anunciados[1] }) : knownMessage(text, wifiMessages, t);
}

function channelPart(text: string, t: Translator): string {  const minutes = /^canal: proximo contato em (\d+) min$/.exec(text);
  return minutes ? t('channel.nextContact', { minutes: minutes[1] }) : knownMessage(text, channelMessages, t);
}

function channelResult(text: string, t: Translator): string {
  const novelty = /^tem versao nova: CaraCore Eco (.+?)( \(ultimo anuncio guardado; o canal nao respondeu agora\))?$/.exec(text);
  if (novelty) {
    const status = t('channel.newVersion', { version: novelty[1] });
    return novelty[2] ? t('channel.cachedUnavailable', { status }) : status;
  }
  const current = /^voce ja esta na versao (.+?)( \(ultimo anuncio guardado\))?$/.exec(text);
  if (current) {
    const status = t('channel.currentVersion', { version: current[1] });
    return current[2] ? t('channel.cached', { status }) : status;
  }
  return knownMessage(text, channelMessages, t);
}

export function localizeChannelStatus(text: string, t: Translator): string {
  const marker = '; ultima: ';
  const position = text.indexOf(marker);
  const status = (position < 0 ? text : text.slice(0, position))
    .split('; ').map((part) => channelPart(part, t)).join('; ');
  return position < 0 ? status : t('channel.lastResult', {
    status,
    result: channelResult(text.slice(position + marker.length), t)
  });
}

export function localizeUpdateNotice(text: string, t: Translator): string {
  // Release notes are authored content, not translation keys or message templates.
  const marker = ' | notas: ';
  const position = text.indexOf(marker);
  const notice = (position < 0 ? text : text.slice(0, position)).split(' | ').map((part) => {
    const available = /^Novo CaraCore Eco (.+) disponivel$/.exec(part);
    if (available) return t('update.available', { version: available[1] });
    const required = /^CaraCore Eco (.+) precisa ser instalado$/.exec(part);
    if (required) return t('update.required', { version: required[1] });
    const size = /^cerca de (\d+) MB$/.exec(part);
    if (size) return t('update.size', { megabytes: size[1] });
    return knownMessage(part, channelMessages, t);
  }).join(' | ');
  return position < 0 ? notice : t('update.notes', {
    notice,
    notes: text.slice(position + marker.length)
  });
}
