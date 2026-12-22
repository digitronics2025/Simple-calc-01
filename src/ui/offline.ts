/**
 * Stores the app on the device so it opens without a network. The calculator
 * works the same without it, so a failure is only logged.
 */
export function enableOffline(): void {
  if (!('serviceWorker' in navigator)) return;
  navigator.serviceWorker.register('./sw.js').catch((error: unknown) => {
    console.warn('Simple Calc is not available offline', error);
  });
}
