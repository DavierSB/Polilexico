const HOUR = 3_600_000;
const DAY = 24 * HOUR;

export const DEADLINES = [12 * HOUR, DAY, 2 * DAY, 3 * DAY, 7 * DAY];
export const DEFAULT_DEADLINE = DAY;

export function deadlineLabel(ms) {
  if (ms < DAY) return `${Math.round(ms / HOUR)} h`;
  const days = Math.round(ms / DAY);
  return days === 1 ? "1 día" : `${days} días`;
}
