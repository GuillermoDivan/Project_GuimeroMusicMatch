import { appEnvironment } from '../config/app-environment';

export function profileImageUrl(photo: string | null | undefined): string {
  if (!photo || photo === '/default-avatar.svg') return '/default-avatar.svg';
  return photo.startsWith('/media/profile-images/') ? `${appEnvironment.apiBaseUrl}${photo}` : photo;
}
