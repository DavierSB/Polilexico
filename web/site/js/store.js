import { area } from "./area.js";

export function load(key, fallback) {
  try {
    const raw = localStorage.getItem(area.prefix + key);
    return raw === null ? fallback : JSON.parse(raw);
  } catch {
    return fallback;
  }
}

export function save(key, value) {
  try {
    if (value === undefined || value === null) localStorage.removeItem(area.prefix + key);
    else localStorage.setItem(area.prefix + key, JSON.stringify(value));
  } catch {
    return;
  }
}
