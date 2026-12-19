import { Capacitor } from "@capacitor/core";

export const isNativeApp = (): boolean => Capacitor.isNativePlatform();

const SERVER_KEY = "saathi.server";

/**
 * Where the Saathi server is. In the browser it is the same site (Vite proxies /api).
 * In the Android app it defaults to the laptop as seen from the emulator (10.0.2.2);
 * on a real phone, set the laptop's Wi-Fi address (or a hosted URL) in Settings.
 */
export function apiBase(): string {
  const saved = localStorage.getItem(SERVER_KEY);
  if (saved) return saved.replace(/\/+$/, "");
  return isNativeApp() ? "http://10.0.2.2:8787" : "";
}

export function setApiBase(url: string): void {
  if (url.trim()) localStorage.setItem(SERVER_KEY, url.trim());
  else localStorage.removeItem(SERVER_KEY);
}
