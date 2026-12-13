// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  base: './',
  plugins: [react()],
  build: {
    target: 'es2015',
    cssTarget: 'chrome69',
    rollupOptions: {
      treeshake: {
        // Estes modulos definem classes; o wrapper usado registra o elemento explicitamente.
        moduleSideEffects: (id) => !/\/node_modules\/@ionic\/core\/components\/ion-[^/]+\.js$/.test(id)
      }
    }
  },
  server: {
    host: '0.0.0.0',
    port: 8100,
    strictPort: true
  }
});
