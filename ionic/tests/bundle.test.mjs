// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import assert from 'node:assert/strict';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { build } from 'vite';

const root = fileURLToPath(new URL('../', import.meta.url));
const result = await build({ root, logLevel: 'silent', build: { write: false } });
const chunks = result.output.filter((output) => output.type === 'chunk');
const modules = chunks.flatMap((chunk) => Object.keys(chunk.modules));

test('production JavaScript fits the budget without hiding weight in other chunks', () => {
  const entry = chunks.find((chunk) => chunk.isEntry);
  assert.ok(entry, 'Missing application entry');
  assert.ok(Buffer.byteLength(entry.code) <= 500_000, 'Entry exceeds 500 kB');
  const total = chunks.reduce((bytes, chunk) => bytes + Buffer.byteLength(chunk.code), 0);
  assert.ok(total <= 550_000, `All JavaScript exceeds 550 kB: ${total}`);
});

test('unused Ionic controls are absent from the production module graph', () => {
  for (const name of ['datetime', 'input', 'textarea', 'select', 'range']) {
    assert.equal(modules.some((id) => id.endsWith(`/@ionic/core/components/ion-${name}.js`)),
      false, `Unused ion-${name} was bundled`);
  }
});

test('production keeps the React entry, Ionic shell, translations and native bridge', () => {
  for (const suffix of [
    '/src/main.tsx', '/src/App.tsx', '/src/i18n/index.tsx', '/src/i18n/pt-BR.ts',
    '/src/services/ecoCoverage.ts', '/@capacitor/core/dist/index.js',
    '/@ionic/core/components/ion-app.js', '/@ionic/core/components/ion-content.js',
    '/@ionic/core/components/ion-card-title.js', '/@ionic/react/dist/index.js'
  ]) {
    assert.ok(modules.some((id) => id.endsWith(suffix)), `Missing required module: ${suffix}`);
  }
});

test('production carries the shortcut state and the future-period copy', () => {
  // Os dois sao literais, entao sobrevivem ao minificador: provam que a tela que sobe para o
  // aparelho e a que distingue atalho fora da janela de agora e periodo que ainda nao foi.
  const code = chunks.map((chunk) => chunk.code).join('');
  assert.ok(code.includes('is-outside'), 'shortcut outside the current window is absent');
  assert.ok(code.includes('chart.periodoFuturo'), 'future-period copy is absent');
});
