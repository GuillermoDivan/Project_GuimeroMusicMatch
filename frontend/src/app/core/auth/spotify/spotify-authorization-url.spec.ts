import { appEnvironment } from '../../config/app-environment';
import { spotifyAuthorizationUrl } from './spotify-authorization-url';

describe('destino de vinculación Spotify', () => {
  it('conserva el endpoint backend y la intención codificada', () => {
    const path = '/oauth2/authorization/spotify?link_intent=abc.def%3D';
    expect(spotifyAuthorizationUrl(path)).toBe(`${appEnvironment.apiBaseUrl}${path}`);
  });
  it.each(['https://evil.test', '//evil.test', '/\\evil.test', 'javascript:alert(1)',
    '/oauth2/authorization/spotify\r\nX-Test: injected', '/oauth2/authorization/spotify?x=%0d%0aX-Test:yes',
    '/oauth2/authorization/spotify/../other', '/%2f%2fevil.test', '/oauth2/authorization/spotify#https://evil.test',
    '/oauth2/authorization/spotify?x=%5cevil', '/other'])('rechaza %s sin navegar', path => {
    expect(spotifyAuthorizationUrl(path)).toBeNull();
  });
});
