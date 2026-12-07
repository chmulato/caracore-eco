import React from 'react';
import ReactDOM from 'react-dom/client';
import { IonApp, setupIonicReact } from '@ionic/react';
import App from './App';
import { I18nProvider } from './i18n';
import { translate } from './i18n/core';
import './theme/variables.css';
import './theme/layout.css';

import '@ionic/react/css/core.css';
import '@ionic/react/css/normalize.css';
import '@ionic/react/css/structure.css';
import '@ionic/react/css/typography.css';
import '@ionic/react/css/padding.css';
import '@ionic/react/css/flex-utils.css';
import '@ionic/react/css/display.css';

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
