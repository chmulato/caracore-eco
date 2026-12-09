import assert from 'node:assert/strict';
import { after, test } from 'node:test';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import ts from 'typescript';

// A decisao do cartao de leitura mora em src/services/coverageState.ts, que o App.tsx
// usa. Ela e transpilada aqui (e nao duplicada) para que o teste prove o mesmo codigo
// que sobe para o aparelho, sem precisar de navegador nem de React no servidor.
const directory = await mkdtemp(join(tmpdir(), 'eco-coverage-state-'));
after(() => rm(directory, { recursive: true, force: true }));
await writeFile(join(directory, 'package.json'), '{"type":"module"}');
const source = await readFile(new URL('../src/services/coverageState.ts', import.meta.url), 'utf8');
const { outputText } = ts.transpileModule(source, {
  fileName: 'coverageState.ts',
  compilerOptions: { target: ts.ScriptTarget.ES2015, module: ts.ModuleKind.ESNext }
});
await writeFile(join(directory, 'coverageState.js'), outputText);
const { readingIndicator } = await import(pathToFileURL(join(directory, 'coverageState.js')));

const dashboard = (over = {}) => ({
  source: 'BLUETOOTH',
  bluetoothActive: false,
  wifiListening: false,
  amostrasWifi: 0,
  ...over
});

test('each source proves it is reading in its own way', () => {
  assert.deepEqual(readingIndicator(null), { active: false, badgeKey: 'reading.stopped' });
  assert.deepEqual(readingIndicator(dashboard({ bluetoothActive: true })),
    { active: true, badgeKey: 'reading.active' });
  assert.deepEqual(readingIndicator(dashboard({ bluetoothActive: false })),
    { active: false, badgeKey: 'reading.stopped' });
});

test('the network badge follows the listening window, not the chart', () => {
  // Escuta de pe e periodo ainda sem amostra: a leitura esta ativa, o numero vem na
  // proxima batida. O grafico vazio nao e prova de leitura parada.
  assert.deepEqual(readingIndicator(dashboard({ source: 'WIFI', wifiListening: true })),
    { active: true, badgeKey: 'reading.networkActive' });
  // Radio desligado ou recusa do Android: parada, e o motivo vai na linha de estado.
  assert.deepEqual(readingIndicator(dashboard({ source: 'WIFI', wifiListening: false, amostrasWifi: 12 })),
    { active: false, badgeKey: 'reading.networkIdle' });
});

test('every badge the interface can emit exists in the catalog', async () => {
  const catalog = await readFile(new URL('../src/i18n/pt-BR.ts', import.meta.url), 'utf8');
  for (const key of ['reading.active', 'reading.stopped', 'reading.networkActive', 'reading.networkIdle']) {
    assert.ok(catalog.includes(`'${key}'`), `badge sem texto no catalogo: ${key}`);
  }
});
