export const APP_VERSION_NAME = '1.4';
export const APP_VERSION_CODE = 5;
export const GITHUB_REPO = 'uddindarua2018-ui/cmfe';

export interface AppReleaseInfo {
  tagName: string;
  versionName: string;
  releaseName: string;
  releaseNotes: string;
  htmlUrl: string;
  apkDownloadUrl?: string | null;
  hasNewerVersion: boolean;
}

function compareSemver(remote: string, local: string): number {
  const clean = (v: string) =>
    v
      .trim()
      .replace(/^v/i, '')
      .split('.')
      .map((s) => Number.parseInt(s.replace(/[^\d]/g, ''), 10) || 0);
  const a = clean(remote);
  const b = clean(local);
  const len = Math.max(a.length, b.length);
  for (let i = 0; i < len; i += 1) {
    const diff = (a[i] ?? 0) - (b[i] ?? 0);
    if (diff !== 0) return diff;
  }
  return 0;
}

export async function checkLatestGithubRelease(): Promise<AppReleaseInfo> {
  const resp = await fetch(`https://api.github.com/repos/${GITHUB_REPO}/releases/latest`, {
    headers: { Accept: 'application/vnd.github+json' },
  });
  if (!resp.ok) {
    throw new Error(`GitHub check failed (HTTP ${resp.status})`);
  }
  const data = (await resp.json()) as {
    tag_name?: string;
    name?: string;
    body?: string;
    html_url?: string;
    assets?: Array<{ name?: string; browser_download_url?: string }>;
  };

  const tagName = data.tag_name || `v${APP_VERSION_NAME}`;
  const versionName = tagName.replace(/^v/i, '');
  const apkAsset = data.assets?.find((a) => a.name?.toLowerCase().endsWith('.apk'));

  return {
    tagName,
    versionName,
    releaseName: data.name || tagName,
    releaseNotes: data.body?.trim() || 'Latest Contai Marine release notes available on GitHub.',
    htmlUrl: data.html_url || `https://github.com/${GITHUB_REPO}/releases/latest`,
    apkDownloadUrl: apkAsset?.browser_download_url ?? null,
    hasNewerVersion: compareSemver(versionName, APP_VERSION_NAME) > 0,
  };
}
