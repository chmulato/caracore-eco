import type { CoverageDashboard } from './ecoCoverage';

export type ReadingBadgeKey =
  | 'reading.active'
  | 'reading.stopped'
  | 'reading.networkActive'
  | 'reading.networkIdle';

export interface ReadingIndicator {
  active: boolean;
  badgeKey: ReadingBadgeKey;
}

/**
 * The one place that decides what the badge says. Each source has its own proof of
 * being alive: Bluetooth reports the reader it holds, the network source reports the
 * local listening window it just ran. A missing dashboard is never "active".
 */
export function readingIndicator(dashboard: CoverageDashboard | null | undefined): ReadingIndicator {
  if (!dashboard) return { active: false, badgeKey: 'reading.stopped' };
  if (dashboard.source === 'WIFI') {
    return dashboard.wifiListening
      ? { active: true, badgeKey: 'reading.networkActive' }
      : { active: false, badgeKey: 'reading.networkIdle' };
  }
  return dashboard.bluetoothActive
    ? { active: true, badgeKey: 'reading.active' }
    : { active: false, badgeKey: 'reading.stopped' };
}
