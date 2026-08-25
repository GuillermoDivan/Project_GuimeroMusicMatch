import { expect, test } from '@playwright/test';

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
  await expect(page.evaluate(() => sessionStorage.getItem('musicmatch.session'))).resolves.toBeNull();
});

test('la landing es accesible sin backend', async ({ page }) => {
  await page.goto('/');
  await expect(page).toHaveTitle(/MusicMatch/);
  await expect(page.getByRole('link', { name: /crear cuenta/i })).toBeVisible();
});
