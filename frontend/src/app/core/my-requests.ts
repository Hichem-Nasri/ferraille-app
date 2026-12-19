export interface FollowedRequest {
  token: string;
  title: string;
  at: number;
}

const KEY = 'ferraille.followedRequests';

export function followedRequests(): FollowedRequest[] {
  try {
    const raw = JSON.parse(localStorage.getItem(KEY) ?? '[]');
    return Array.isArray(raw)
      ? raw.filter((x): x is FollowedRequest => !!x && typeof x.token === 'string' && typeof x.title === 'string')
      : [];
  } catch {
    return [];
  }
}

export function rememberFollowedRequest(token: string, title: string): void {
  try {
    const list = followedRequests().filter((x) => x.token !== token);
    list.unshift({ token, title, at: Date.now() });
    localStorage.setItem(KEY, JSON.stringify(list.slice(0, 20)));
  } catch {
    return;
  }
}

export function forgetFollowedRequest(token: string): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(followedRequests().filter((x) => x.token !== token)));
  } catch {
    return;
  }
}
