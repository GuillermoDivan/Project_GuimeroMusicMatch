import { expect, test, type Page } from '@playwright/test';
import { appEnvironment } from '../src/app/core/config/app-environment';

const unexpectedApiRequests = new WeakMap<Page, string[]>();
const participantPaths = ['/onboarding', '/matches', '/matches/1', '/chats', '/chats/1', '/profile'];
const guestPaths = ['/', '/auth/login', '/auth/registro', '/auth/forgot-password', '/auth/reset-password', '/auth/admin-invitation?token=simulated'];

test.beforeEach(async ({ page }) => {
  const unexpected: string[] = [];
  unexpectedApiRequests.set(page, unexpected);
  await page.route(`${appEnvironment.apiBaseUrl}/**`, async (route) => {
    unexpected.push(`${route.request().method()} ${new URL(route.request().url()).pathname}`);
    await route.fulfill({ status: 501, body: 'API request missing an E2E mock' });
  });
});

test.afterEach(async ({ page }) => {
  expect(unexpectedApiRequests.get(page), 'All MusicMatch API requests must be simulated').toEqual([]);
});

async function mockReports(page: Page) {
  await page.route('**/admin/reported-messages?*', async (route) => {
    expect(route.request().headers()['authorization']).toMatch(/^Bearer admin-/);
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ content: [], totalElements: 0, totalPages: 0, number: 0, size: 20 }) });
  });
}

test('login ADMIN conserva solo navegación administrativa sin llamar APIs USER', async ({ page }) => {
  await mockReports(page);
  await page.route('**/users/login', async (route) => {
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ access: 'admin-access', refresh: 'admin-refresh', userId: 9, role: 'ADMIN' }) });
  });
  await page.goto('/auth/login');
  await page.getByLabel('Correo electrónico').fill('admin-local@example.test');
  await page.getByLabel('Contraseña', { exact: true }).fill('simulated-password');
  await page.getByRole('button', { name: 'Entrar', exact: true }).click();
  await expect(page).toHaveURL(/\/admin\/reports$/);
  await expect(page.getByRole('heading', { name: 'Moderación de reportes' })).toBeVisible();
  for (const path of [...participantPaths, ...guestPaths]) {
    await page.goto(path, { waitUntil: 'domcontentloaded' });
    await expect(page).toHaveURL(/\/admin\/reports$/);
    await expect(page.getByRole('heading', { name: 'Moderación de reportes' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Vincular Spotify' })).toHaveCount(0);
  }
});

test('sesión ADMIN restaurada y refresh simulado no habilitan rutas USER', async ({ page }) => {
  await page.addInitScript(() => {
    if (!localStorage.getItem('musicmatch.session')) {
      localStorage.setItem('musicmatch.session', JSON.stringify({ token: 'admin-expired', refreshToken: 'admin-refresh', userId: 9, role: 'ADMIN' }));
    }
  });
  let refreshes = 0;
  await page.route('**/users/refresh', async (route) => {
    refreshes++;
    expect(route.request().postDataJSON()).toEqual({ refresh: 'admin-refresh' });
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ access: 'admin-renewed', refresh: 'admin-refresh-renewed', userId: 9, role: 'ADMIN' }) });
  });
  await page.route('**/admin/reported-messages?*', async (route) => {
    if (route.request().headers()['authorization'] === 'Bearer admin-expired') {
      await route.fulfill({ status: 401, contentType: 'application/json', body: '{}' });
    } else {
      expect(route.request().headers()['authorization']).toBe('Bearer admin-renewed');
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ content: [] }) });
    }
  });
  await page.goto('/profile');
  await expect(page).toHaveURL(/\/admin\/reports$/);
  await expect(page.getByText('No hay reportes.', { exact: true })).toBeVisible();
  expect(refreshes).toBe(1);
  await expect(page.evaluate(() => JSON.parse(localStorage.getItem('musicmatch.session') ?? '{}'))).resolves.toEqual({
    token: 'admin-renewed', refreshToken: 'admin-refresh-renewed', userId: 9, role: 'ADMIN',
  });
  await page.reload();
  await expect(page.getByText('No hay reportes.', { exact: true })).toBeVisible();
  await page.goto('/onboarding');
  await expect(page).toHaveURL(/\/admin\/reports$/);
  await page.goto('/auth/login');
  await expect(page).toHaveURL(/\/admin\/reports$/);
  expect(refreshes).toBe(1);
});

test('USER no accede a administración y conserva matching; anónimo necesita login', async ({ page }) => {
  await page.goto('/admin/reports');
  await expect(page).toHaveURL(/\/auth\/login$/);
  await page.evaluate(() => localStorage.setItem('musicmatch.session', JSON.stringify({
    token: 'user-access', refreshToken: 'user-refresh', userId: 7, role: 'USER',
  })));
  await page.route('**/generatematches/7', async (route) => {
    await route.fulfill({ status: 200, contentType: 'application/json', body: '[]' });
  });
  await page.route('**/matches/users/7?*', async (route) => {
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ content: [] }) });
  });
  await page.goto('/admin/reports');
  await expect(page).toHaveURL(/\/matches$/);
  await expect(page.getByRole('heading', { name: 'Moderación de reportes' })).toHaveCount(0);
  await expect(page.getByRole('alert')).toHaveCount(0);
});
