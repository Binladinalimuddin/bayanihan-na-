import { registerSW } from 'virtual:pwa-register';

export interface BeforeInstallPromptEvent extends Event {
  prompt(): Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

declare global {
  interface Window {
    __islaPwa?: {
      deferredPrompt: BeforeInstallPromptEvent | null;
      offlineReady: boolean;
      needRefresh: boolean;
      promptInstall: () => Promise<'accepted' | 'dismissed' | 'unavailable'>;
      applyUpdate: () => Promise<void>;
    };
  }
}

const pwaState = {
  deferredPrompt: null as BeforeInstallPromptEvent | null,
  offlineReady: false,
  needRefresh: false,
  updateSW: null as null | ((reloadPage?: boolean) => Promise<void>),
  async promptInstall(): Promise<'accepted' | 'dismissed' | 'unavailable'> {
    const evt = pwaState.deferredPrompt;
    if (!evt) return 'unavailable';
    pwaState.deferredPrompt = null;
    try {
      await evt.prompt();
      const choice = await evt.userChoice;
      window.dispatchEvent(new CustomEvent('isla-pwa-install-state'));
      return choice.outcome;
    } catch {
      window.dispatchEvent(new CustomEvent('isla-pwa-install-state'));
      return 'dismissed';
    }
  },
  async applyUpdate(): Promise<void> {
    if (pwaState.updateSW) {
      await pwaState.updateSW(true);
    }
  },
};

window.__islaPwa = pwaState;

window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  pwaState.deferredPrompt = e as BeforeInstallPromptEvent;
  window.dispatchEvent(new CustomEvent('isla-pwa-install-state'));
});

window.addEventListener('appinstalled', () => {
  pwaState.deferredPrompt = null;
  window.dispatchEvent(new CustomEvent('isla-pwa-installed'));
  window.dispatchEvent(new CustomEvent('isla-pwa-install-state'));
});

pwaState.updateSW = registerSW({
  immediate: true,
  onOfflineReady() {
    pwaState.offlineReady = true;
    window.dispatchEvent(new CustomEvent('isla-pwa-offline-ready'));
  },
  onNeedRefresh() {
    pwaState.needRefresh = true;
    window.dispatchEvent(new CustomEvent('isla-pwa-need-refresh'));
  },
});
