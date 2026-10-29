import { appEnvironment } from '../config/app-environment';
import { profileImageUrl } from './profile-image';

describe('URLs de avatar por contexto de imagen', () => {
  it.each(['javascript:alert(1)', ' JAVASCRIPT:alert(1)', 'java\nscript:alert(1)',
    'data:text/html,<script>alert(1)</script>', 'data:image/svg+xml,<svg onload="alert(1)"/>',
    'vbscript:msgbox(1)', 'file:///etc/passwd', 'https://[invalid'])('bloquea %s', photo => {
    expect(profileImageUrl(photo)).toBe('/default-avatar.svg');
  });
  it('conserva referencias de producto y URLs HTTP/HTTPS sin doble codificación', () => {
    expect(profileImageUrl('/media/profile-images/a.png')).toBe(`${appEnvironment.apiBaseUrl}/media/profile-images/a.png`);
    for (const photo of ['https://images.example/a.png?text=A%26B', 'http://images.example/a.png', '/assets/avatar.png']) {
      expect(profileImageUrl(photo)).toBe(photo);
    }
    expect(profileImageUrl(null)).toBe('/default-avatar.svg');
  });
});
