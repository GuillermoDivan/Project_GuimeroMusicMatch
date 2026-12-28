import { appEnvironment } from '../config/app-environment';

export function profileImageUrl(photo: string | null | undefined): string {
  if (!photo || photo === '/default-avatar.svg') return '/default-avatar.svg';
  const candidate = photo.startsWith('/media/profile-images/') ? `${appEnvironment.apiBaseUrl}${photo}` : photo;
  try {
    // La política de protocolo también cubre espacios/controles normalizados por el navegador.
    const url = new URL(candidate, 'https://musicmatch.invalid');
    return ['http:', 'https:'].includes(url.protocol) ? candidate : '/default-avatar.svg';
  } catch {
    return '/default-avatar.svg';
  }
}
