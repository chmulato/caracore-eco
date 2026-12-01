import { Capacitor, registerPlugin } from '@capacitor/core';

export type CoverageSource = 'BLUETOOTH' | 'WIFI';
export type ReportPeriod = 'DIA' | 'SEMANA' | 'MES';

export interface CoveragePoint {
  inicio: number;
  fim: number;
  rotulo: string;
  passagens: number;
  visitasNaMedia: number;
  saidasInferidas: number;
  tempoMedioMs: number;
  picoBluetooth: number;
  picoWifi: number;
  permanenciaMediaEstimadaMs: number;
}

export interface CoverageDashboard {
  source: CoverageSource;
  period: ReportPeriod;
  bluetoothActive: boolean;
  bluetoothStatus: string;
  wifiRadioEnabled: boolean;
  wifiConnected: boolean;
  totalPassagens: number;
  visitasNaMedia: number;
  saidasInferidas: number;
  mediaSessoesMs: number;
  permanenciaMediaEstimadaMs: number;
  picoBluetooth: number;
  picoWifi: number;
  amostrasWifi: number;
  points: CoveragePoint[];
}

interface EcoCoveragePlugin {
  getDashboard(options: { period: ReportPeriod }): Promise<CoverageDashboard>;
  refresh(options: { period: ReportPeriod }): Promise<CoverageDashboard>;
  setSource(options: { source: CoverageSource }): Promise<CoverageDashboard>;
  setBluetoothActive(options: { active: boolean }): Promise<CoverageDashboard>;
}

const EcoCoverage = registerPlugin<EcoCoveragePlugin>('EcoCoverage');

export function isAndroidCoverageAvailable(): boolean {
  return Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android';
}

export async function loadCoverageDashboard(period: ReportPeriod): Promise<CoverageDashboard> {
  return EcoCoverage.getDashboard({ period });
}

export async function refreshCoverageDashboard(period: ReportPeriod): Promise<CoverageDashboard> {
  return EcoCoverage.refresh({ period });
}

export async function selectCoverageSource(source: CoverageSource): Promise<CoverageDashboard> {
  return EcoCoverage.setSource({ source });
}

export async function setBluetoothActive(active: boolean): Promise<CoverageDashboard> {
  return EcoCoverage.setBluetoothActive({ active });
}
