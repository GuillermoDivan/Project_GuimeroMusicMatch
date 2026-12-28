import { expect, test, type Page, type WebSocketRoute } from '@playwright/test';
import { appEnvironment } from '../src/app/core/config/app-environment';
import { chat, history, match, message, page as paged, preferences, user } from '../src/app/core/models/integration-fixtures.spec-helper';

const api = appEnvironment.apiBaseUrl;
const unexpected = new WeakMap<Page, string[]>();
test.beforeEach(async ({ page }) => {
  const missing: string[] = []; unexpected.set(page, missing);
  await page.route(`${api}/**`, async route => {
    missing.push(`${route.request().method()} ${new URL(route.request().url()).pathname}`);
    await route.fulfill({ status: 501, body: 'API request missing an E2E mock' });
  });
  await page.routeWebSocket('ws://localhost:8080/**', socket => {
    missing.push(`WS ${socket.url()}`); socket.close();
  });
});
test.afterEach(async ({ page }) => expect(unexpected.get(page), 'REST y WS MusicMatch deben ser íntegramente simulados').toEqual([]));

async function session(page: Page, role: 'USER' | 'ADMIN' = 'USER') {
  await page.addInitScript(({ role }) => {
    if (!sessionStorage.getItem('fixture-session-initialized')) {
      localStorage.setItem('musicmatch.session', JSON.stringify({ token: `${role}-access`, refreshToken: `${role}-refresh`, userId: role === 'USER' ? 7 : 9, role }));
      sessionStorage.setItem('fixture-session-initialized', 'true');
    }
  }, { role });
}
async function json(page: Page, url: string, body: unknown, status = 200) {
  await page.route(url.replace(/^\*\*/, api), route => route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(body) }));
}
async function emptyMatching(page: Page) {
  await json(page, '**/generatematches/7', []);
  await json(page, '**/matches/users/7?*', paged([]));
}

test('reset válido/inválido y callback simulado limpian fragmento sin OAuth externo; 404 retorna al inicio', async ({ page }) => {
  let rejected = true;
  await page.route('**/users/password/reset', route => {
    expect(route.request().postDataJSON()).toEqual({ token: 'reset-simulado', newPassword: 'password123' });
    return rejected ? route.fulfill({ status: 400, contentType: 'application/json', body: '{}' }) : route.fulfill({ status: 204 });
  });
  await page.goto('/auth/reset-password?token=reset-simulado');
  await page.getByLabel('Nueva contraseña', { exact: true }).fill('password123');
  await page.getByLabel('Repite la contraseña').fill('password123');
  await page.getByRole('button', { name: 'Cambiar contraseña' }).click();
  await expect(page.getByRole('alert')).toBeVisible();
  rejected = false;
  await page.getByRole('button', { name: 'Cambiar contraseña' }).click();
  await expect(page).toHaveURL(/auth\/login\?passwordReset=true/);
  expect(await page.evaluate(() => localStorage.getItem('musicmatch.session'))).toBeNull();
  await page.goto('/auth/callback#error=access_denied');
  await expect(page.getByRole('alert')).toBeVisible();
  await json(page, '**/users/id/7', { ...user(), spotifyLinked: false });
  await page.goto('/auth/login');
  await page.goto('/auth/callback#token=callback-access&refresh=callback-refresh&userId=7&role=USER');
  await expect(page).toHaveURL(/onboarding$/);
  expect(new URL(page.url()).hash).toBe('');
  await page.evaluate(() => localStorage.clear());
  await page.goto('/ruta-inexistente');
  await expect(page.getByText('404', { exact: true })).toBeVisible();
  await page.getByRole('link', { name: /inicio/i }).last().click();
  await expect(page).toHaveURL('/');
});

test('recuperación muestra pending/error y202 no enumerativo sin simular SMTP real', async ({ page }) => {
  let pending: import('@playwright/test').Route | undefined;
  await page.route(`${api}/users/password/forgot`, route => { pending = route; });
  await page.goto('/auth/forgot-password'); await page.getByLabel('Correo electrónico').fill('ana@example.test');
  const submit = page.getByRole('button', { name: 'Enviar enlace' });
  await submit.click(); await expect(page.locator('button[type=submit]')).toBeDisabled();
  await expect.poll(() => !!pending).toBe(true);
  await pending!.fulfill({ status: 500, contentType: 'application/json', body: '{}' });
  await expect(page.getByRole('alert')).toBeVisible(); pending = undefined;
  await submit.click(); await expect.poll(() => !!pending).toBe(true); await pending!.fulfill({ status: 202 });
  await expect(page.getByRole('status')).toContainText('Si existe una cuenta');
});

test('vínculo explícito parte de POST backend y vuelve por callback simulado, nunca llama Spotify desde Angular', async ({ page }) => {
  await session(page); let linked = false;
  await page.route(`${api}/users/id/7`, route => route.fulfill({ contentType: 'application/json', body: JSON.stringify({ ...user(), spotifyLinked: linked }) }));
  await json(page, '**/preferences/id/7', preferences());
  await page.route(`${api}/users/spotify/link`, route => {
    expect(route.request().method()).toBe('POST'); expect(route.request().headers()['authorization']).toBe('Bearer USER-access');
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify({ authorizationPath: '/oauth2/authorization/spotify' }) });
  });
  await page.route(`${api}/oauth2/authorization/spotify`, route => {
    linked = true;
    const frontend = new URL(page.url()).origin;
    return route.fulfill({ status: 302, headers: { location: `${frontend}/auth/callback#token=linked-access&refresh=linked-refresh&userId=7&role=USER` } });
  });
  await page.route('https://accounts.spotify.com/**', route => { unexpected.get(page)!.push('Spotify directo desde Angular'); return route.abort(); });
  await page.goto('/onboarding'); await page.getByRole('button', { name: 'Vincular Spotify' }).click();
  await expect(page.getByRole('button', { name: 'Continuar con preferencias' })).toBeVisible();
  expect(new URL(page.url()).hash).toBe('');
  expect(await page.evaluate(() => JSON.parse(localStorage.getItem('musicmatch.session')!).token)).toBe('linked-access');
});

test('invitación simulada rechazada/usada/vencida y carrera conserva login explícito', async ({ page }) => {
  const accepted = new Set<string>();
  await page.route('**/admin/invitations/accept', async route => {
    const token = route.request().postDataJSON().token;
    if (!['valid-simulated', 'race-simulated'].includes(token) || accepted.has(token)) return route.fulfill({ status: 400, contentType: 'application/json', body: JSON.stringify({ message: 'Invitación no válida' }) });
    accepted.add(token); return route.fulfill({ status: 204 });
  });
  let index = 0;
  for (const token of ['invalid-simulated', 'expired-simulated', 'valid-simulated', 'valid-simulated']) {
    await page.goto(`/auth/admin-invitation?token=${token}`);
    await page.getByLabel('Nombre').fill('Admin Simulado');
    await page.getByLabel('Contraseña', { exact: true }).fill('password123');
    await page.getByLabel('Repite la contraseña').fill('password123');
    await page.getByRole('button', { name: 'Crear cuenta administrativa' }).click();
    if (index++ === 2) await expect(page).toHaveURL(/auth\/login\?adminCreated=true/);
    else await expect(page.getByRole('alert')).toContainText('No pudimos aceptar la invitación. Revisa los datos y el enlace.');
    expect(await page.evaluate(() => localStorage.getItem('musicmatch.session'))).toBeNull();
  }
  // Carrera del doble, no prueba de concurrencia/persistencia backend032.
  const statuses = await page.evaluate(async api => Promise.all([1, 2].map(() => fetch(`${api}/admin/invitations/accept`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ token: 'race-simulated', name: 'Admin', password: 'password123' }) }).then(response => response.status))), api);
  expect(statuses.sort()).toEqual([204, 400]);
});

test('onboarding completo crea preferencias404, actualiza existentes, resuelve avatar/URL/upload y logout API', async ({ page }) => {
  await session(page); await emptyMatching(page);
  let profile = user(); let pref: ReturnType<typeof preferences> | null = null;
  await page.route('**/users/id/7', async route => {
    if (route.request().method() === 'PUT') profile = { ...profile, ...route.request().postDataJSON() };
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify(profile) });
  });
  await page.route('**/preferences/id/7', route => route.fulfill({ status: pref ? 200 : 404, contentType: 'application/json', body: JSON.stringify(pref ?? {}) }));
  const savePref = async (route: import('@playwright/test').Route) => {
    pref = { ...preferences(), ...route.request().postDataJSON() };
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify(pref) });
  };
  await page.route('**/preferences/7', savePref); await page.route('**/preferences', savePref);
  let upload = 0;
  await page.route('**/users/7/photo', async route => {
    upload++;
    expect(route.request().headers()['content-type']).toContain('multipart/form-data');
    expect(route.request().postDataBuffer()?.toString()).toContain('name="file"');
    if (upload === 1) return route.fulfill({ status: 400, contentType: 'application/json', body: JSON.stringify({ message: 'Imagen inválida' }) });
    profile = { ...profile, photo: '/media/profile-images/simulated.png' };
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify(profile) });
  });
  await page.route('**/media/profile-images/*', route => route.fulfill({ contentType: 'image/svg+xml', body: '<svg xmlns="http://www.w3.org/2000/svg" width="1" height="1"/>' }));
  await page.route('https://example.test/avatar.svg', route => route.fulfill({ contentType: 'image/svg+xml', body: '<svg xmlns="http://www.w3.org/2000/svg"/>' }));
  await page.goto('/onboarding');
  await expect(page.getByAltText('Vista previa del avatar')).toHaveAttribute('src', '/default-avatar.svg');
  await page.getByRole('button', { name: 'URL', exact: true }).click();
  await page.getByLabel('URL de imagen', { exact: true }).fill('https://example.test/avatar.svg');
  await expect(page.getByAltText('Vista previa del avatar')).toHaveAttribute('src', 'https://example.test/avatar.svg');
  await page.getByRole('button', { name: 'Avatar', exact: true }).click();
  await page.locator('input[type=file]').setInputFiles({ name: 'invalid.txt', mimeType: 'text/plain', buffer: Buffer.from('invalid') });
  await expect(page.getByRole('alert')).toContainText('No se pudo guardar la imagen.');
  await page.locator('input[type=file]').setInputFiles({ name: 'valid.png', mimeType: 'image/png', buffer: Buffer.from('simulated-image') });
  await expect(page.getByAltText('Vista previa del avatar')).toHaveAttribute('src', `${api}/media/profile-images/simulated.png`);
  await page.getByRole('button', { name: 'Continuar con preferencias' }).click();
  await page.getByLabel('Mujeres', { exact: true }).check();
  await page.getByRole('combobox', { name: 'Distancia', exact: true }).selectOption('CERCA');
  await page.getByRole('button', { name: 'Ver mis matches' }).click(); await expect(page).toHaveURL(/matches$/);
  await page.goto('/onboarding');
  await page.getByRole('button', { name: 'Continuar con preferencias' }).click();
  await expect(page.getByLabel('Mujeres', { exact: true })).toBeChecked();
  await page.getByLabel('Edad mínima').fill('25');
  await page.getByRole('button', { name: 'Ver mis matches' }).click(); await expect(page).toHaveURL(/matches$/);
  expect(pref?.minAge).toBe(25);
  let revocations = 0;
  await page.route('**/users/logout', async route => { revocations++; expect(route.request().postDataJSON()).toEqual({ refresh: 'USER-refresh' }); await route.fulfill({ status: 500, contentType: 'application/json', body: '{}' }); });
  await page.goto('/onboarding'); await page.getByRole('button', { name: 'Cerrar sesión' }).click();
  await expect(page).toHaveURL(/auth\/login$/); expect(revocations).toBe(1);
  expect(await page.evaluate(() => localStorage.getItem('musicmatch.session'))).toBeNull();
});

test('más20matches: Page, detalle/chat posterior y errores visibles de generación/cierre/bloqueo', async ({ page }) => {
  await session(page); let failed = true;
  await page.route('**/generatematches/7', route => failed ? route.fulfill({ status: 403, contentType: 'application/json', body: JSON.stringify({ message: 'Generación rechazada' }) }) : route.fulfill({ contentType: 'application/json', body: '[]' }));
  await page.route('**/matches/users/7?*', route => {
    const number = Number(new URL(route.request().url()).searchParams.get('page'));
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify(paged(number ? [match(21)] : Array.from({ length: 20 }, (_, i) => match(i + 1)), number, 21)) });
  });
  await page.route(`${api}/matches/21`, route => route.request().method() === 'DELETE' ? route.fulfill({ status: 403, contentType: 'application/json', body: '{}' }) : route.fulfill({ contentType: 'application/json', body: JSON.stringify(match(21)) }));
  await json(page, '**/users/7/ban/21', {}, 500);
  await page.goto('/matches');
  await expect(page.getByRole('alert')).toContainText('No pudimos generar matches. Puedes reintentar.');
  await expect(page.locator('article')).toHaveCount(20);
  failed = false; await page.getByRole('button', { name: 'Actualizar matches' }).click(); await expect(page.getByRole('alert')).toHaveCount(0);
  await page.getByRole('button', { name: 'Siguientes' }).click(); await expect(page.getByText('Página 2 de 2')).toBeVisible();
  await expect(page.locator('a[href="/chats/21"]')).toBeVisible();
  await page.getByRole('link', { name: 'Ver perfil' }).click(); await expect(page).toHaveURL(/matches\/21$/);
  await expect(page.locator('img')).toHaveAttribute('src', '/default-avatar.svg');
  page.on('dialog', dialog => dialog.accept());
  await page.getByRole('button', { name: 'Cerrar match' }).click(); await expect(page.getByRole('alert')).toContainText('No pudimos cerrar');
  await page.getByRole('button', { name: 'Bloquear', exact: true }).click(); await expect(page.getByRole('alert')).toContainText('No pudimos bloquear');
  await page.getByRole('link', { name: 'Volver a descubrir' }).click();
  await expect(page.getByText('Página 1 de 2')).toBeVisible();
});

for (const action of ['close', 'block'] as const) {
  for (const entry of ['direct-new-tab', 'external-referrer', 'list'] as const) {
    test(`F01 ${action} desde ${entry}: fallo conserva perfil y éxito navega a matches interno`, async ({ page, baseURL }) => {
      await session(page);
      await json(page, '**/generatematches/7', []); await json(page, '**/matches/users/7?*', paged([match(21)]));
      let attempts = 0;
      const result = (route: import('@playwright/test').Route) => ++attempts === 1
        ? route.fulfill({ status: 403, contentType: 'application/json', body: '{}' })
        : route.fulfill({ status: 204 });
      await page.route(`${api}/matches/21`, route => route.request().method() === 'DELETE'
        ? result(route) : route.fulfill({ contentType: 'application/json', body: JSON.stringify(match(21)) }));
      await page.route(`${api}/users/7/ban/21`, result);
      if (entry === 'external-referrer') {
        await page.route('http://outside.example.test/start', route => route.fulfill({ contentType: 'text/html', body: `<a href="${baseURL}/matches/21">Abrir match</a>` }));
        await page.goto('http://outside.example.test/start'); await page.getByRole('link', { name: 'Abrir match' }).click();
        expect(await page.evaluate(() => document.referrer)).toContain('http://outside.example.test/');
      } else if (entry === 'list') {
        await page.goto('/matches'); await page.getByRole('link', { name: 'Ver perfil' }).click();
      } else {
        // Cada test recibe una pestaña nueva de Playwright, inicialmente about:blank.
        await page.goto('/matches/21'); expect(await page.evaluate(() => document.referrer)).toBe('');
      }
      page.on('dialog', dialog => dialog.accept());
      const button = page.getByRole('button', { name: action === 'close' ? 'Cerrar match' : 'Bloquear', exact: true });
      await button.click(); await expect(page.getByRole('alert')).toContainText(action === 'close' ? 'No pudimos cerrar' : 'No pudimos bloquear');
      await expect(page).toHaveURL(/\/matches\/21$/); await expect(page.getByRole('heading', { name: 'Persona 8', exact: true })).toBeVisible();
      await button.click(); await expect(page).toHaveURL(/\/matches$/); await expect(page.locator('.match-grid')).toBeVisible();
      expect(attempts).toBe(2);
    });
  }
}

test('profile: error vs404 preferencias, PUT/POST confirmados, blocked/unban, upload rechazado, desactivar y logout', async ({ page }) => {
  await session(page); let profile = user(); let prefStatus = 500; let bannedStatus = 500; let banned = [user(8)];
  await page.route('**/users/id/7', async route => {
    if (route.request().method() === 'DELETE') return route.fulfill({ status: 204 });
    if (route.request().method() === 'PUT') profile = { ...profile, ...route.request().postDataJSON() };
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify(profile) });
  });
  await page.route('**/preferences/id/7', route => route.fulfill({ status: prefStatus, contentType: 'application/json', body: JSON.stringify(prefStatus === 200 ? preferences() : {}) }));
  let creations = 0; let updates = 0;
  await page.route('**/preferences/7', route => { creations++; return route.fulfill({ contentType: 'application/json', body: JSON.stringify({ ...preferences(), ...route.request().postDataJSON() }) }); });
  await page.route('**/preferences', route => { updates++; return route.fulfill({ contentType: 'application/json', body: JSON.stringify({ ...preferences(), ...route.request().postDataJSON() }) }); });
  await page.route('**/users/bannedlist/7', route => route.fulfill({ status: bannedStatus, contentType: 'application/json', body: JSON.stringify(bannedStatus === 200 ? banned : {}) }));
  await page.route('**/users/7/unban/8', route => { banned = []; return route.fulfill({ status: 200 }); });
  await json(page, '**/users/7/photo', {}, 413);
  await page.goto('/profile');
  await expect(page.getByText('No tienes personas bloqueadas.')).toHaveCount(0);
  await page.locator('form').nth(1).getByRole('button', { name: 'Guardar' }).click();
  expect(creations).toBe(0); expect(updates).toBe(0);
  prefStatus = 404; await page.getByRole('button', { name: 'Reintentar preferencias' }).click();
  await expect(page.getByText('Todavía no tienes preferencias guardadas.')).toBeVisible();
  await page.getByRole('combobox', { name: 'Distancia', exact: true }).selectOption('CERCA');
  await page.getByLabel('Edad mínima').fill('17'); await page.locator('form').nth(1).getByRole('button', { name: 'Guardar' }).click(); expect(creations).toBe(0);
  await page.getByLabel('Edad mínima').fill('25'); await page.locator('form').nth(1).getByRole('button', { name: 'Guardar' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Preferencias guardadas.' })).toBeVisible(); expect(creations).toBe(1);
  await page.locator('form').nth(1).getByRole('button', { name: 'Guardar' }).click(); await expect.poll(() => updates).toBe(1);
  bannedStatus = 200; await page.getByRole('button', { name: 'Reintentar bloqueados' }).click();
  page.on('dialog', dialog => dialog.accept()); await page.getByRole('button', { name: 'Desbloquear', exact: true }).click();
  await expect(page.getByText('No tienes personas bloqueadas.')).toBeVisible();
  await page.getByLabel('Nombre', { exact: true }).fill('Perfil editado'); await page.locator('form').first().getByRole('button', { name: 'Guardar' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Perfil guardado.' })).toBeVisible();
  await page.locator('input[type=file]').setInputFiles({ name: 'large.png', mimeType: 'image/png', buffer: Buffer.alloc(5 * 1024 * 1024 + 1) });
  await expect(page.getByRole('alert')).toContainText('No pudimos guardar la imagen.');
  await page.getByRole('button', { name: 'Desactivar mi cuenta' }).click(); await expect(page).toHaveURL(/auth\/login$/);
  expect(await page.evaluate(() => localStorage.getItem('musicmatch.session'))).toBeNull();
});

test('ADMIN sale desde auditoría sin visitar recursos USER aun cuando revocación falla', async ({ page }) => {
  await session(page, 'ADMIN'); await json(page, '**/admin/reported-messages?*', paged([]));
  let revocations = 0;
  await page.route('**/users/logout', route => { revocations++; return route.fulfill({ status: 500, contentType: 'application/json', body: '{}' }); });
  await page.goto('/admin/reports'); await page.getByRole('button', { name: 'Cerrar sesión' }).click();
  await expect(page).toHaveURL(/auth\/login$/); expect(revocations).toBe(1);
  expect(await page.evaluate(() => localStorage.getItem('musicmatch.session'))).toBeNull();
});

test('032-C solicitud de invitación202 y fallo503 no prometen entrega ni borran email al fallar', async ({ page }) => {
  await session(page, 'ADMIN'); await json(page, '**/admin/reported-messages?*', paged([]));
  let status = 202;
  await page.route(`${api}/admin/invitations`, route => {
    expect(route.request().method()).toBe('POST');
    expect(route.request().postDataJSON()).toEqual({ email: status === 202 ? 'accepted@example.test' : 'retry@example.test' });
    return status === 202 ? route.fulfill({ status: 202 }) : route.fulfill({ status: 503, contentType: 'application/json', body: JSON.stringify({ status: 503, message: 'No se pudo procesar la solicitud de invitación.' }) });
  });
  await page.goto('/admin/reports');
  const email = page.getByRole('textbox', { name: 'Email del administrador' });
  const notice = page.locator('.invite [role=status]');
  await email.fill('accepted@example.test'); await page.getByRole('button', { name: 'Enviar invitación', exact: true }).click();
  await expect(notice).toHaveText('Solicitud de invitación aceptada.'); await expect(email).toHaveValue('');
  status = 503; await email.fill('retry@example.test'); await page.getByRole('button', { name: 'Enviar invitación', exact: true }).click();
  await expect(notice).toHaveText('No pudimos enviar la invitación.'); await expect(email).toHaveValue('retry@example.test');
  await expect(page.getByText('Solicitud de invitación aceptada.', { exact: true })).toHaveCount(0);
});

test('ARI034-01 desactivación A pendiente, logout y login B no ejecutan callbacks de la vista abandonada', async ({ page }) => {
  await session(page);
  let deletion: import('@playwright/test').Route | undefined;
  await page.route(`${api}/users/id/7`, route => {
    if (route.request().method() === 'DELETE') { deletion = route; return; }
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify(user()) });
  });
  await json(page, '**/preferences/id/7', preferences()); await json(page, '**/users/bannedlist/7', []);
  await page.route(`${api}/users/logout`, route => route.fulfill({ status: 204 }));
  await json(page, '**/users/login', { access: 'B-access', refresh: 'B-refresh', userId: 9, role: 'ADMIN' });
  await json(page, '**/admin/reported-messages?*', paged([]));
  await page.goto('/profile'); page.on('dialog', dialog => dialog.accept());
  await page.getByRole('button', { name: 'Desactivar mi cuenta' }).click(); await expect.poll(() => !!deletion).toBe(true);
  const cancelled = page.waitForEvent('requestfailed', request => request.url() === `${api}/users/id/7` && request.method() === 'DELETE');
  await page.getByRole('button', { name: 'Salir', exact: true }).click(); await cancelled;
  await expect(page).toHaveURL(/auth\/login$/);
  await page.getByLabel('Correo electrónico').fill('B@example.test'); await page.getByLabel('Contraseña', { exact: true }).fill('password123');
  await page.getByRole('button', { name: 'Entrar', exact: true }).click(); await expect(page).toHaveURL(/admin\/reports$/);
  // La respuesta simulada puede completarse en servidor; observar/cancelar el cliente no revierte DELETE.
  await deletion!.fulfill({ status: 204 });
  await expect(page.getByRole('heading', { name: 'Moderación de reportes' })).toBeVisible();
  expect(await page.evaluate(() => JSON.parse(localStorage.getItem('musicmatch.session')!))).toEqual({ token: 'B-access', refreshToken: 'B-refresh', userId: 9, role: 'ADMIN' });
});

for (const failure of ['terminal', 'initial-history-failure']) {
  test(`ARI034-03 ${failure}: draft conservado, sin envío ni optimista eterno`, async ({ page }) => {
    await session(page); await json(page, '**/chats/10', chat());
    await json(page, '**/chats/10/messages?*', failure === 'terminal' ? history([]) : {}, failure === 'terminal' ? 200 : 500);
    let socket: WebSocketRoute | undefined; let historyId = ''; let sends = 0;
    if (failure === 'terminal') await page.routeWebSocket('ws://localhost:8080/ws/websocket', ws => {
      socket = ws;
      ws.onMessage(raw => {
        const frame = raw.toString();
        if (frame.startsWith('CONNECT\n')) ws.send('CONNECTED\nversion:1.2\nheart-beat:0,0\n\n\0');
        if (frame.startsWith('SUBSCRIBE\n') && frame.includes('destination:/user/queue/history')) historyId = /^id:(.+)$/m.exec(frame)![1];
        if (frame.startsWith('SEND\n') && frame.includes('destination:/app/history/10')) ws.send(`MESSAGE\nsubscription:${historyId}\nmessage-id:history\ndestination:/user/queue/history\n\n${JSON.stringify(history([]))}\0`);
        if (frame.startsWith('SEND\n') && frame.includes('destination:/app/send/10')) sends++;
      });
    });
    await page.goto('/chats/10');
    if (failure === 'terminal') {
      await expect(page.getByText('Chat conectado', { exact: true })).toBeVisible();
      socket!.send('ERROR\nmessage:terminal-simulado\n\nError terminal simulado\0');
    } else await expect(page.getByRole('status').filter({ hasText: 'No pudimos cargar el historial.' })).toBeVisible();
    await expect(page.getByText('Chat no disponible', { exact: true })).toBeVisible();
    const draft = page.getByLabel('Mensaje', { exact: true }); await draft.fill('No perder mi borrador');
    await expect(page.getByRole('button', { name: 'Enviar', exact: true })).toBeDisabled(); await draft.press('Enter');
    await expect(draft).toHaveValue('No perder mi borrador'); await expect(page.locator('article.message')).toHaveCount(0); expect(sends).toBe(0);
  });
}

test('más20chats y más30mensajes: STOMP totalmente simulado, delivered finito, lectura/bandeja, history/reconnect, reporte/bloqueo', async ({ page }) => {
  await session(page); await emptyMatching(page);
  let reads = 0; let reports = 0; let deliveries = 0; let connects = 0;
  let socket: WebSocketRoute; let topicId = ''; let historyId = '';
  let olderRequest: import('@playwright/test').Route | undefined; let olderRequests = 0;
  const rows = Array.from({ length: 31 }, (_, i) => message(i + 1));
  const hostileText = '<img data-muma041 src=x onerror="window.muma041Executed=true"> Música & \'comillas\' 🎵';
  rows[30] = { ...rows[30], content: hostileText };
  await page.route('**/chats/users/7?*', route => {
    const number = Number(new URL(route.request().url()).searchParams.get('page'));
    const chats = number ? [{ ...chat(21), unreadCount: reads ? 0 : 1 }] : Array.from({ length: 20 }, (_, i) => chat(i + 1));
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify(paged(chats, number, 21)) });
  });
  await json(page, '**/chats/10', chat());
  await page.route('**/chats/10/messages?*', route => {
    const number = Number(new URL(route.request().url()).searchParams.get('page'));
    if (number === 1 && ++olderRequests === 1) { olderRequest = route; return; }
    return route.fulfill({ contentType: 'application/json', body: JSON.stringify(history(number ? rows.slice(0, 1) : rows.slice(-30), number, rows.length)) });
  });
  await page.route('**/chats/10/read', route => { reads++; return route.fulfill({ status: 204 }); });
  await page.route('**/reported-messages', route => { reports++; return route.fulfill({ status: 201, contentType: 'application/json', body: '{}' }); });
  await page.route('**/users/7/ban/10', route => route.fulfill({ status: 204 }));
  let frameId = 0;
  const emit = (subscription: string, destination: string, value: unknown) => socket.send(`MESSAGE\nsubscription:${subscription}\nmessage-id:mock-${++frameId}\ndestination:${destination}\ncontent-type:application/json\n\n${JSON.stringify(value)}\0`);
  // Ningún connectToServer: este broker es exclusivamente un doble de protocolo.
  await page.routeWebSocket('ws://localhost:8080/ws/websocket', ws => {
    socket = ws; connects++; topicId = ''; historyId = '';
    ws.onMessage(raw => {
      for (const frame of raw.toString().split('\0').filter(item => item.trim())) {
        const [headers, body = ''] = frame.trimStart().split('\n\n');
        const lines = headers.split('\n'); const command = lines.shift();
        const fields = Object.fromEntries(lines.map(line => [line.slice(0, line.indexOf(':')), line.slice(line.indexOf(':') + 1)]));
        if (command === 'CONNECT') { expect(fields['Authorization']).toBe('Bearer USER-access'); ws.send('CONNECTED\nversion:1.2\nheart-beat:0,0\n\n\0'); }
        else if (command === 'SUBSCRIBE') {
          if (fields['destination'] === '/topic/chat/10') topicId = fields['id'];
          else if (fields['destination'] === '/user/queue/history') historyId = fields['id'];
          else unexpected.get(page)!.push(`SUBSCRIBE ${fields['destination']}`);
        } else if (command === 'SEND') {
          const destination = fields['destination'];
          if (destination === '/app/history/10') {
            const number = JSON.parse(body).page; emit(historyId, '/user/queue/history', history(number ? rows.slice(0, 1) : rows.slice(-30), number, rows.length));
          } else if (destination === '/app/send/10') {
            const sent = { ...message(rows.length + 1, 7), content: JSON.parse(body).content }; rows.push(sent);
            emit(topicId, '/topic/chat/10', sent); emit(topicId, '/topic/chat/10', { ...sent, deliveryStatus: 'DELIVERED', deliveredAt: '2026-10-20T10:02:00' });
          } else if (destination.startsWith('/app/delivered/10/')) {
            deliveries++; expect(deliveries).toBeLessThan(100);
            const delivered = rows.find(row => row.messageId === Number(destination.split('/').at(-1)))!;
            emit(topicId, '/topic/chat/10', { ...delivered, deliveryStatus: 'DELIVERED' });
          } else unexpected.get(page)!.push(`SEND ${destination}`);
        } else if (!['DISCONNECT', 'UNSUBSCRIBE'].includes(command ?? '')) unexpected.get(page)!.push(`STOMP ${command}`);
      }
    });
  });
  await page.goto('/chats'); await expect(page.locator('.chat-row')).toHaveCount(20);
  await page.getByRole('button', { name: 'Siguientes' }).click(); await expect(page.getByText('Página 2')).toBeVisible();
  await page.getByRole('button', { name: 'Anteriores' }).click(); await expect(page.locator('.chat-row')).toHaveCount(20);
  await page.goto('/chats/10'); await expect(page.getByText('Chat conectado', { exact: true })).toBeVisible();
  await expect.poll(() => page.locator('article.message').count()).toBeGreaterThanOrEqual(30);
  await expect(page.locator('article.message').filter({ hasText: hostileText })).toHaveCount(1);
  await expect(page.locator('[data-muma041]')).toHaveCount(0);
  expect(await page.evaluate(() => (window as unknown as Record<string, unknown>)['muma041Executed'])).toBeUndefined();
  await page.locator('.history').evaluate(panel => { panel.scrollTop = 0; });
  await expect.poll(() => !!olderRequest).toBe(true);
  const recoveryConnect = connects + 1; socket.close({ code: 1012, reason: 'recovery0 with REST1 pending' });
  await expect.poll(() => connects, { timeout: 15000 }).toBe(recoveryConnect);
  await expect(page.getByText('Chat conectado', { exact: true })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Cargando...', exact: true })).toBeDisabled(); expect(olderRequests).toBe(1);
  await olderRequest!.fulfill({ contentType: 'application/json', body: JSON.stringify(history(rows.slice(0, 1), 1, rows.length)) });
  await expect(page.locator('article.message')).toHaveCount(31);
  await page.getByLabel('Mensaje', { exact: true }).fill('Texto repetido'); await page.getByRole('button', { name: 'Enviar', exact: true }).click();
  await page.getByLabel('Mensaje', { exact: true }).fill('Texto repetido'); await page.getByRole('button', { name: 'Enviar', exact: true }).click();
  await expect(page.locator('article.message')).toHaveCount(33); await expect(page.locator('article.mine').last()).toContainText('entregado');
  const incoming = message(34); rows.push(incoming); emit(topicId, '/topic/chat/10', incoming); emit(topicId, '/topic/chat/10', incoming);
  await expect(page.locator('article.message')).toHaveCount(34); await expect.poll(() => reads).toBeGreaterThan(1);
  const count = deliveries; await page.waitForTimeout(150); expect(deliveries).toBe(count);
  rows.push(message(35)); const nextConnection = connects + 1; socket.close({ code: 1012, reason: 'simulated reconnect' });
  await expect(page.getByText('Chat reconectando', { exact: true })).toBeVisible();
  await expect.poll(() => connects, { timeout: 15000 }).toBe(nextConnection);
  await expect(page.locator('article.message')).toHaveCount(35);
  page.on('dialog', dialog => dialog.accept(dialog.type() === 'prompt' ? 'motivo simulado' : undefined));
  await page.getByRole('button', { name: 'Reportar mensaje' }).first().click(); await expect.poll(() => reports).toBe(1);
  await page.goto('/chats'); await page.getByRole('button', { name: 'Siguientes' }).click(); await expect(page.locator('.unread')).toHaveCount(0);
  await page.goto('/chats/10'); await expect(page.getByText('Chat conectado', { exact: true })).toBeVisible();
  await page.getByRole('button', { name: 'Bloquear', exact: true }).click(); await expect(page).toHaveURL(/matches$/);
});

test('MC041 contenido de perfil y error reflejado permanece texto; URL ejecutable no se activa en USER', async ({ page }) => {
  await session(page);
  const text = '<img data-muma041 src=x onerror="window.muma041Executed=true"> Ana & \'Música\' 🎵';
  await json(page, '**/matches/21', { ...match(21), user2: { ...user(8), name: text, description: text, photo: 'javascript:window.muma041Executed=true' } });
  await page.goto('/matches/21');
  await expect(page.getByRole('heading', { name: text })).toBeVisible();
  await expect(page.locator('[data-muma041]')).toHaveCount(0);
  await expect(page.locator('.hero-photo img')).not.toHaveAttribute('src', /^javascript:/i);
  expect(await page.evaluate(() => (window as unknown as Record<string, unknown>)['muma041Executed'])).toBeUndefined();
  await json(page, '**/users/id/7', user());
  await json(page, '**/preferences/id/7', { message: text }, 500);
  await page.goto('/onboarding');
  await expect(page.getByRole('alert')).toHaveText('No se pudieron cargar tus preferencias.');
  await expect(page.getByRole('alert')).not.toContainText(text);
  await expect(page.locator('[data-muma041]')).toHaveCount(0);
});

test('MC041 reportes e historial ADMIN no interpretan HTML almacenado simulado ni doble escape', async ({ page }) => {
  await session(page, 'ADMIN');
  const text = '<svg data-muma041 onload="window.muma041Executed=true"></svg> Texto & \'🎵\'';
  await json(page, '**/admin/reported-messages?*', { ...paged([{ reportedMessageId: 1, date: '2026-10-28T00:00:00', reason: text, reviewed: false, chat: chat(), messageId: 1, reporterId: 7, messageContent: text, status: 'PENDING' }]), first: true, last: true });
  await json(page, '**/admin/chats/10/messages?*', history([{ ...message(), content: text }], 0, 1));
  await page.goto('/admin/reports');
  await expect(page.locator('.report')).toContainText(text);
  await page.getByRole('button', { name: 'Ver historial' }).click();
  await expect(page.locator('.audit-message')).toContainText(text);
  await expect(page.locator('[data-muma041]')).toHaveCount(0);
  expect(await page.evaluate(() => (window as unknown as Record<string, unknown>)['muma041Executed'])).toBeUndefined();
});
