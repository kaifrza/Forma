import { Capacitor } from '@capacitor/core';
import { Haptics, ImpactStyle, NotificationType } from '@capacitor/haptics';
import { StatusBar, Style } from '@capacitor/status-bar';

let statusBarInitialized = false;

export async function initNativeChrome(): Promise<void> {
  if (statusBarInitialized || !Capacitor.isNativePlatform()) return;
  statusBarInitialized = true;
  try {
    await StatusBar.setStyle({ style: Style.Dark });
    await StatusBar.setBackgroundColor({ color: '#0D0E12' });
  } catch {
    // Ignore on platforms where StatusBar plugin is unavailable
  }
}

export function hapticTap(): void {
  if (!Capacitor.isNativePlatform()) return;
  void Haptics.impact({ style: ImpactStyle.Light }).catch(() => {});
}

export function hapticSnap(): void {
  if (!Capacitor.isNativePlatform()) return;
  void Haptics.selectionChanged().catch(() => {});
}

export function hapticSuccess(): void {
  if (!Capacitor.isNativePlatform()) return;
  void Haptics.notification({ type: NotificationType.Success }).catch(() => {});
}
