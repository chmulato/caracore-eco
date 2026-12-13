// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import React from 'react';
import ReactDOM from 'react-dom/client';
import { IonApp, setupIonicReact } from '@ionic/react';
import App from './App';
import { I18nProvider } from './i18n';
import { translate } from './i18n/core';

import '@ionic/react/css/core.css';
import '@ionic/react/css/normalize.css';
import '@ionic/react/css/structure.css';
import '@ionic/react/css/typography.css';
import '@ionic/react/css/padding.css';
import '@ionic/react/css/flex-utils.css';
import '@ionic/react/css/display.css';

// O tema proprio vem depois das folhas do Ionic: elas redeclaram
// --ion-color-primary no mesmo seletor :root e venceriam por ordem.
import './theme/variables.css';
import './theme/layout.css';

const rootElement = document.getElementById('root');

if (!rootElement) {
  throw new Error(translate('app.rootMissing'));
}

setupIonicReact();

ReactDOM.createRoot(rootElement).render(
  <React.StrictMode>
    <I18nProvider>
      <IonApp>
        <App />
      </IonApp>
    </I18nProvider>
  </React.StrictMode>
);
