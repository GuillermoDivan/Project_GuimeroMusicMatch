import { expect, test, type Page } from '@playwright/test';
import { appEnvironment } from '../src/app/core/config/app-environment';

const unexpectedApiRequests = new WeakMap<Page, string[]>();

test.beforeEach(async ({ page }) => {
  const unexpected: string[] = [];
  unexpectedApiRequests.set(page, unexpected);
  // Specific mocks registered by each test take precedence over this guard.
  await page.route(`${appEnvironment.apiBaseUrl}/**`, async (route) => {
    unexpected.push(`${route.request().method()} ${new URL(route.request().url()).pathname}`);
    await route.fulfill({ status: 501, body: 'API request missing an E2E mock' });
  });
});

test.afterEach(async ({ page }) => {
  expect(unexpectedApiRequests.get(page), 'All MusicMatch API requests must be simulated').toEqual([]);
});

test('registra una cuenta y continúa al login sin crear una sesión', async ({ page }) => {
  await page.route('**/users/register', async (route) => {
    await route.fulfill({ status: 201, contentType: 'application/json', body: JSON.stringify({ userId: 42 }) });
  });
  await page.goto('/auth/registro');
  await page.getByRole('textbox', { name: 'Nombre', exact: true }).fill('Ana Music');
  await page.getByRole('textbox', { name: 'Correo electrónico', exact: true }).fill('ana@example.com');
  await page.getByLabel('Contraseña', { exact: true }).fill('password123');
  await page.getByLabel('Fecha de nacimiento').fill('1990-01-01');
  await page.getByLabel('Género').selectOption('FEMENINO');
  await page.getByLabel('Pronombres').fill('ella');
  await page.getByRole('textbox', { name: 'Una primera pista sobre ti', exact: true }).fill('Una descripción suficiente.');
  await page.getByRole('button', { name: 'Crear cuenta' }).click();
  await expect(page).toHaveURL(/\/auth\/login\?registered=true/);
  await expect(page.getByRole('status')).toContainText('Cuenta creada');
  await expect(page.evaluate(() => localStorage.getItem('musicmatch.session'))).resolves.toBeNull();
});

test('la landing es accesible sin backend', async ({ page }) => {
  await page.goto('/');
  await expect(page).toHaveTitle('MusicMatch | Afinidad musical');
  await expect(page.getByRole('link', { name: 'MusicMatch, inicio', exact: true }).first()).toHaveText('MusicMatch');
  await expect(page.getByRole('link', { name: /crear cuenta/i })).toBeVisible();
  await expect(page.getByRole('button', { name: /Spotify/i }).or(page.getByRole('link', { name: /Spotify/i }))).toBeVisible();
});

test('inicia sesión local y conserva la sesión completa', async ({ page }) => {
  await page.route('**/users/id/7', async (route) => {
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ userId: 7, name: 'Ana Music', spotifyLinked: false }),
    });
  });
  await page.route('**/users/login', async (route) => {
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ access: 'access-token', refresh: 'refresh-token', userId: 7, role: 'USER' }),
    });
  });
  await page.goto('/auth/login');
  await page.getByLabel('Correo electrónico').fill('ana@example.com');
  await page.getByLabel('Contraseña', { exact: true }).fill('password123');
  await page.getByRole('button', { name: 'Entrar' }).click();
  await expect(page).toHaveURL(/\/onboarding/);
  await expect(page.getByRole('button', { name: 'Vincular Spotify' })).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);
  await expect(page.evaluate(() => JSON.parse(localStorage.getItem('musicmatch.session') ?? '{}'))).resolves.toEqual({
    token: 'access-token',
    refreshToken: 'refresh-token',
    userId: 7,
    role: 'USER',
  });
});

test('muestra un error cuando el login local es rechazado', async ({ page }) => {
  await page.route('**/users/login', async (route) => {
    await route.fulfill({ status: 401, contentType: 'application/json', body: JSON.stringify({ message: 'Credenciales inválidas' }) });
  });
  await page.goto('/auth/login');
  await page.getByLabel('Correo electrónico').fill('ana@example.com');
  await page.getByLabel('Contraseña').fill('wrong-password');
  await page.getByRole('button', { name: 'Entrar' }).click();
  await expect(page.getByRole('alert')).toContainText('correo o la contraseña');
});

test('solicita recuperación de contraseña sin revelar la existencia de la cuenta', async ({ page }) => {
  await page.route('**/users/password/forgot', async (route) => {
    await route.fulfill({ status: 202 });
  });
  await page.goto('/auth/forgot-password');
  await page.getByLabel('Correo electrónico').fill('ana@example.com');
  await page.getByRole('button', { name: 'Enviar enlace' }).click();
  await expect(page.getByRole('status')).toContainText('Si existe una cuenta');
});

test('acepta una invitación administrativa simulada', async ({ page }) => {
  await page.route('**/admin/invitations/accept', async (route) => {
    await route.fulfill({ status: 204 });
  });
  await page.goto('/auth/admin-invitation?token=invite-token');
  await page.getByLabel('Nombre').fill('Admin Music');
  await page.getByLabel('Contraseña', { exact: true }).fill('password123');
  await page.getByLabel('Repite la contraseña').fill('password123');
  await page.getByRole('button', { name: 'Crear cuenta administrativa' }).click();
  await expect(page).toHaveURL(/\/auth\/login\?adminCreated=true/);
});
