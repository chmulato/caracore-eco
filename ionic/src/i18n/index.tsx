// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import { createContext, useContext, useEffect, useMemo } from 'react';
import type { ReactNode } from 'react';
import { createTranslator, defaultLocale, resolveLocale, translate } from './core.js';
import type { Locale, TranslationKey, TranslationValues, Translator } from './core.js';

const TranslationContext = createContext<{ locale: Locale; t: Translator }>({
  locale: defaultLocale,
  t: translate
});

export function I18nProvider({ locale = defaultLocale, children }: {
  locale?: Locale;
  children: ReactNode;
}) {
  const resolvedLocale = resolveLocale(locale);
  const value = useMemo(() => ({
    locale: resolvedLocale,
    t: createTranslator(resolvedLocale)
  }), [resolvedLocale]);

  useEffect(() => {
    document.documentElement.lang = resolvedLocale;
    document.title = value.t('app.name');
  }, [resolvedLocale, value]);

  return <TranslationContext.Provider value={value}>{children}</TranslationContext.Provider>;
}

export function useTranslation() {
  return useContext(TranslationContext);
}

export function LocalizedLabel({ id, values }: {
  id: TranslationKey;
  values?: TranslationValues;
}) {
  const { t } = useTranslation();
  return <>{t(id, values)}</>;
}
