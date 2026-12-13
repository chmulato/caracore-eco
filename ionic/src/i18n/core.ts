// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

import { ptBR } from './pt-BR.js';

export type Locale = 'pt-BR' | 'en' | 'es' | 'it';
export type TranslationKey = keyof typeof ptBR;
export type TranslationValues = Readonly<Record<string, string | number>>;
export type TranslationCatalog = Partial<Record<TranslationKey, string>>;
export type Catalogs = Partial<Record<Locale, TranslationCatalog>>;
export type Translator = (key: TranslationKey, values?: TranslationValues) => string;
export const defaultLocale: Locale = 'pt-BR';
export const catalogs: Catalogs = { 'pt-BR': ptBR };

function ownValue<T extends object>(object: T, key: PropertyKey): unknown {
  return Object.prototype.hasOwnProperty.call(object, key)
    ? object[key as keyof T]
    : undefined;
}

export function resolveLocale(locale: string, available: Catalogs = catalogs): Locale {
  return ownValue(available, locale) ? locale as Locale : defaultLocale;
}

export function createTranslator(locale: string = defaultLocale, available: Catalogs = catalogs): Translator {
  const selected = ownValue(available, resolveLocale(locale, available)) as TranslationCatalog | undefined;
  return (key, values = {}) => {
    const translated = selected ? ownValue(selected, key) : undefined;
    const fallback = ownValue(ptBR, key);
    const template = typeof translated === 'string' && translated.length > 0
      ? translated
      : typeof fallback === 'string' ? fallback : key;
    return template.replace(/\{(\w+)\}/g, (placeholder, name: string) => {
      const value = ownValue(values, name);
      return typeof value === 'string' || typeof value === 'number' ? String(value) : placeholder;
    });
  };
}

export const translate = createTranslator();
