import { appEnvironment } from '../../config/app-environment';

/** Sólo el endpoint backend de autorización explícita puede recibir la intención. */
export function spotifyAuthorizationUrl(path: string): string | null {
  if (!/^\/oauth2\/authorization\/spotify(?:\?[^#\s\\]*)?$/.test(path)
      || /%(?:0[ad]|2f|5c)/i.test(path)) return null;
  const base = new URL(appEnvironment.apiBaseUrl);
  const target = new URL(`${appEnvironment.apiBaseUrl}${path}`);
  return target.origin === base.origin && target.pathname === `${base.pathname.replace(/\/$/, '')}/oauth2/authorization/spotify`
    ? target.href : null;
}
