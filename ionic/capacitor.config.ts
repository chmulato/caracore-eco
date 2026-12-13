// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'br.com.caracore.eco',
  appName: 'CaraCore Eco',
  webDir: 'dist',
  android: {
    path: 'android',
    // Sem isso o Capacitor usa "disable" e nunca instala o listener de insetos: em Android 15
    // (targetSdk 35) o conteudo fica por baixo da barra de status.
    adjustMarginsForEdgeToEdge: 'auto'
  }
};

export default config;
