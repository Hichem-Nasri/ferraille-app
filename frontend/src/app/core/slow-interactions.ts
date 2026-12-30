interface EventTiming extends PerformanceEntry {
  interactionId?: number;
  target?: Node | null;
}

function describe(node: Node | null | undefined): string {
  if (!(node instanceof Element)) {
    return '?';
  }
  const own = node.tagName.toLowerCase() + Array.from({ length: Math.min(node.classList.length, 2) }, (_, i) => node.classList.item(i) ?? '').map((c) => '.' + c).join('');
  let host: Element | null = node;
  while (host && !host.tagName.toLowerCase().startsWith('fr-')) {
    host = host.parentElement;
  }
  return host && host !== node ? `${host.tagName.toLowerCase()} > ${own}` : own;
}

export function watchSlowInteractions(): void {
  if (typeof PerformanceObserver === 'undefined' || !PerformanceObserver.supportedEntryTypes?.includes('event')) {
    return;
  }
  let worst: { path: string; target: string; event: string; ms: number } | null = null;
  const flush = () => {
    if (!worst || localStorage.getItem('ferraille.noTrack') === '1') {
      worst = null;
      return;
    }
    const body = new Blob([JSON.stringify(worst)], { type: 'application/json' });
    navigator.sendBeacon?.('/api/lenteurs', body);
    worst = null;
  };
  try {
    new PerformanceObserver((list) => {
      for (const e of list.getEntries() as EventTiming[]) {
        if (!e.interactionId || e.duration < 200) {
          continue;
        }
        if (!worst || e.duration > worst.ms) {
          worst = { path: location.pathname, target: describe(e.target), event: e.name, ms: Math.round(e.duration) };
        }
      }
    }).observe({ type: 'event', buffered: true, durationThreshold: 200 } as PerformanceObserverInit);
  } catch {
    return;
  }
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'hidden') {
      flush();
    }
  });
}
