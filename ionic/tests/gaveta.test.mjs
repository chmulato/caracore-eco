// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import assert from 'node:assert/strict';
import { test } from 'node:test';
import { readFile } from 'node:fs/promises';

// A gaveta dos ajustes e uma folha propria do React, nao um IonMenu: por isso o teclado tem de
// caber nela. As provas aqui sao de texto porque a armadilha mora no efeito da pagina, que so
// roda com DOM e navegador -- mas o que ela promete (Tab circulando, Esc saindo, foco devolvido
// ao ☰) fica nomeado no codigo que sobe para o aparelho.
const pagina = await readFile(new URL('../src/App.tsx', import.meta.url), 'utf8');
const catalogo = await readFile(new URL('../src/i18n/pt-BR.ts', import.meta.url), 'utf8');

test('fechada, a gaveta nao deixa o ☰ apontando para um id que nao existe', () => {
  assert.match(pagina, /aria-controls=\{menuAberto \? 'app-menu' : undefined\}/,
    'aria-controls fixo aponta para uma gaveta que so nasce aberta');
  assert.match(pagina, /aria-expanded=\{menuAberto\}/);
  assert.match(pagina, /\{menuAberto && \(/);
});

test('aberta, o Tab circula dentro da gaveta e o Shift+Tab volta pelo outro lado', () => {
  assert.match(pagina, /const menuDrawerRef = useRef<HTMLElement \| null>\(null\)/);
  assert.match(pagina, /if \(event\.key !== 'Tab'\) return;/);
  assert.match(pagina, /const gaveta = menuDrawerRef\.current;/);
  assert.match(pagina, /querySelectorAll<HTMLElement>\(/,
    'sem a lista de focaveis a armadilha nao sabe onde a gaveta comeca e termina');
  assert.match(pagina, /if \(event\.shiftKey && \(fora \|\| ativo === primeiro\)\) \{[\s\S]{0,120}?ultimo\.focus\(\)/,
    'Shift+Tab no primeiro controle tem de fechar o ciclo pelo ultimo');
  assert.match(pagina, /else if \(!event\.shiftKey && \(fora \|\| ativo === ultimo\)\) \{[\s\S]{0,120}?primeiro\.focus\(\)/,
    'Tab no ultimo controle tem de voltar ao primeiro em vez de sair da gaveta');
});

test('o item do menu nomeia a folha que abre, sem prometer efeito', () => {
  const rotulo = (chave) => {
    const achado = catalogo.match(new RegExp(`'${chave.replace('.', '\\.')}': '([^']*)'`));
    assert.ok(achado, `${chave} sem rotulo no catalogo`);
    return achado[1];
  };
  assert.equal(rotulo('calibragem.open'), rotulo('calibragem.title'),
    'o menu e a folha precisam do mesmo nome para a loja achar o que abriu');
  assert.equal(rotulo('perfil.open'), rotulo('perfil.title'));
  for (const chave of ['calibragem.open', 'perfil.open']) {
    assert.equal(/^Ajustar\b/i.test(rotulo(chave)), false,
      `${chave} promete um efeito que a versao ainda nao faz`);
  }
});

test('o Esc e a devolucao do foco ao ☰ continuam de pe', () => {
  assert.match(pagina, /if \(event\.key === 'Escape'\) \{[\s\S]{0,80}?fecharMenu\(\);/);
  assert.match(pagina, /menuToggleRef\.current\?\.focus\(\)/);
  assert.match(pagina, /ref=\{menuDrawerRef\}/);
  // O fundo escurecido e o botao de fechar sao as saidas de ponteiro, e nao podem sumir.
  assert.match(pagina, /className="menu-scrim"[^>]*onClick=\{fecharMenu\}/);
  assert.match(pagina, /ref=\{menuCloseRef\}[^>]*onClick=\{fecharMenu\}/);
});
