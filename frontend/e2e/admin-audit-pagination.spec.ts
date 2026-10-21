import { expect, test, type Page, type Route } from '@playwright/test';
import { appEnvironment } from '../src/app/core/config/app-environment';

const unexpectedApiRequests = new WeakMap<Page, string[]>();
// Representa contenido de una conversación inactiva: ChatReadDto no expone active.
// El mock no acredita actividad/persistencia del chat en backend.
const inactiveChatId = 42;
const reports = Array.from({ length: 23 }, (_, index) => ({
  reportedMessageId: 23 - index,
  date: new Date(Date.UTC(2026, 9, 19, 10, 0, 23 - index)).toISOString(),
  reason: 'Motivo simulado', reviewed: false, status: 'PENDING',
  chat: {
    chatId: index === 1 ? 99 : inactiveChatId, lastMessage: null, date: '2026-10-19T09:00:00',
    previousMessages: [], sender: { userId: 7 }, receiver: { userId: 8 }, matchId: 1, unreadCount: 0,
  },
  messageId: index + 1, reporterId: 7, messageContent: `Reporte simulado ${23 - index}`,
}));

function pageOf<T>(content: T[], number: number, size: number, totalElements: number) {
  const totalPages = Math.ceil(totalElements / size);
  return { content, number, size, totalElements, totalPages, first: number === 0, last: number + 1 >= totalPages };
}

function reportPage(number = 0) {
  return pageOf(reports.slice(number * 20, (number + 1) * 20), number, 20, reports.length);
}

function messagePage(chatId: number, number = 0) {
  const total = chatId === inactiveChatId ? 65 : 2;
  const end = total - number * 30;
  const start = Math.max(0, end - 30);
  return pageOf(Array.from({ length: Math.max(0, end - start) }, (_, i) => ({
    messageId: start + i + 1, chatId, authorId: 7,
    content: `Chat ${chatId} · mensaje ${start + i + 1}`,
    createdAt: new Date(Date.UTC(2026, 9, 19, 9, start + i)).toISOString(),
    deliveryStatus: 'SENT', deliveredAt: null, readAt: null,
  })), number, 30, total);
}

const json = (route: Route, body: unknown, status = 200) => route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(body) });
const deferred = () => {
  let resolve!: () => void;
  const promise = new Promise<void>((done) => { resolve = done; });
  return { promise, resolve };
};

test.beforeEach(async ({ page }) => {
  const unexpected: string[] = [];
  unexpectedApiRequests.set(page, unexpected);
  // Misma guarda 501 que A/B: ningún endpoint no simulado llega a MusicMatch.
  await page.route(`${appEnvironment.apiBaseUrl}/**`, async (route) => {
    unexpected.push(`${route.request().method()} ${new URL(route.request().url()).pathname}`);
    await route.fulfill({ status: 501, body: 'API request missing an E2E mock' });
  });
  await page.routeWebSocket(`${appEnvironment.apiBaseUrl.replace(/^http/, 'ws')}/**`, (socket) => {
    unexpected.push(`WebSocket ${socket.url()}`);
    socket.close();
  });
  await page.addInitScript(() => localStorage.setItem('musicmatch.session', JSON.stringify({
    token: 'admin-audit-simulated', refreshToken: 'admin-refresh-simulated', userId: 9, role: 'ADMIN',
  })));
  await page.route('**/admin/reported-messages?*', async (route) => {
    const query = new URL(route.request().url()).searchParams;
    expect(route.request().method()).toBe('GET');
    expect(route.request().headers()['authorization']).toBe('Bearer admin-audit-simulated');
    expect(query.get('size')).toBe('20');
    await json(route, reportPage(Number(query.get('page'))));
  });
  await page.route('**/admin/chats/*/messages?*', async (route) => {
    const url = new URL(route.request().url());
    expect(route.request().method()).toBe('GET');
    expect(route.request().headers()['authorization']).toBe('Bearer admin-audit-simulated');
    expect(url.searchParams.get('size')).toBe('30');
    const chat = Number(url.pathname.split('/')[3]);
    await json(route, messagePage(chat, Number(url.searchParams.get('page'))));
  });
});

test.afterEach(async ({ page }) => {
  expect(unexpectedApiRequests.get(page), 'Todas las APIs simuladas; sin endpoints participantes/read/delivered/STOMP').toEqual([]);
});

test('recorre 23 reportes y 65 mensajes de chat inactivo representativo sin invertir ni mezclar páginas', async ({ page }) => {
  await page.goto('/admin/reports');
  const articles = page.locator('.report');
  await expect(articles).toHaveCount(20);
  await expect(articles.first()).toContainText('Reporte simulado 23');
  await expect(articles.last()).toContainText('Reporte simulado 4');
  await expect(page.getByRole('button', { name: 'Reportes anteriores' })).toBeDisabled();
  await page.getByRole('button', { name: 'Reportes siguientes' }).click();
  await expect(articles).toHaveCount(3);
  await expect(page.getByText('Página 2 de 2 de reportes', { exact: true })).toBeVisible();
  await expect(articles.last()).toContainText('Reporte simulado 1');
  await expect(page.getByRole('button', { name: 'Reportes siguientes' })).toBeDisabled();
  await page.getByRole('button', { name: 'Reportes anteriores' }).click();
  await expect(articles).toHaveCount(20);
  await expect(articles.first()).toContainText('Reporte simulado 23');
  await articles.first().getByRole('button', { name: 'Ver historial' }).click();
  const messages = page.locator('.audit-message');
  await expect(messages).toHaveCount(30);
  await expect(messages.first()).toContainText('Chat 42 · mensaje 36');
  await expect(messages.last()).toContainText('Chat 42 · mensaje 65');
  await expect(page.getByRole('button', { name: 'Mensajes más recientes' })).toBeDisabled();
  await page.getByRole('button', { name: 'Mensajes más antiguos' }).click();
  await expect(messages).toHaveCount(30);
  await expect(messages.first()).toContainText('Chat 42 · mensaje 6');
  await expect(messages.last()).toContainText('Chat 42 · mensaje 35');
  await page.getByRole('button', { name: 'Mensajes más antiguos' }).click();
  await expect(messages).toHaveCount(5);
  await expect(messages.first()).toContainText('Chat 42 · mensaje 1');
  await expect(messages.last()).toContainText('Chat 42 · mensaje 5');
  await expect(page.getByRole('button', { name: 'Mensajes más antiguos' })).toBeDisabled();
  await page.getByRole('button', { name: 'Mensajes más recientes' }).click();
  await expect(page.getByText('Página 2 de 3 del historial', { exact: true })).toBeVisible();
  await expect(messages.first()).toContainText('Chat 42 · mensaje 6');
});

for (const success of [true, false]) {
  test(`cambiar conversación desde página posterior ignora respuesta tardía ${success ? 'exitosa' : 'fallida'}`, async ({ page }) => {
    const requested = deferred();
    const release = deferred();
    const finished = deferred();
    await page.route('**/admin/chats/42/messages?page=1&size=30', async (route) => {
      requested.resolve();
      await release.promise;
      await json(route, success ? messagePage(42, 1) : {}, success ? 200 : 500);
      finished.resolve();
    });
    await page.goto('/admin/reports');
    await page.locator('.report').first().getByRole('button', { name: 'Ver historial' }).click();
    await expect(page.locator('.audit-message')).toHaveCount(30);
    await page.getByRole('button', { name: 'Mensajes más antiguos' }).click();
    await requested.promise;
    await expect(page.getByText('Cargando historial...', { exact: true })).toBeVisible();
    await expect(page.locator('.audit-message')).toHaveCount(0);
    await page.locator('.report').nth(1).getByRole('button', { name: 'Ver historial' }).click();
    await expect(page.getByRole('heading', { name: 'Historial de auditoría · Conversación 99' })).toBeVisible();
    await expect(page.getByText('Página 1 de 1 del historial', { exact: true })).toBeVisible();
    await expect(page.locator('.audit-message')).toHaveCount(2);
    release.resolve();
    await finished.promise;
    await expect(page.locator('.audit-message').first()).toContainText('Chat 99 · mensaje 1');
    await expect(page.locator('.audit')).not.toContainText('Chat 42 · mensaje');
    await expect(page.getByRole('alert')).toHaveCount(0);
  });
}

test('carga/error/vacío y reintento de ambas listas son independientes', async ({ page }) => {
  let reportsAttempt = 0;
  let historyAttempt = 0;
  const releaseReports = deferred();
  await page.route('**/admin/reported-messages?*', async (route) => {
    reportsAttempt++;
    if (reportsAttempt === 1) await json(route, {}, 500);
    else if (reportsAttempt === 2) {
      await releaseReports.promise;
      await json(route, reportPage());
    } else await json(route, pageOf([], 0, 20, 0));
  });
  await page.route('**/admin/chats/42/messages?*', async (route) => {
    historyAttempt++;
    if (historyAttempt === 1) await json(route, {}, 503);
    else await json(route, messagePage(42));
  });
  await page.route('**/admin/chats/99/messages?*', (route) => json(route, pageOf([], 0, 30, 0)));
  await page.goto('/admin/reports');
  await expect(page.getByRole('alert')).toContainText('No tienes acceso o no pudimos cargar los reportes.');
  await page.getByRole('button', { name: 'Reintentar reportes' }).click();
  await expect(page.getByText('Cargando reportes...', { exact: true })).toBeVisible();
  await expect(page.locator('.report')).toHaveCount(0);
  releaseReports.resolve();
  await expect(page.locator('.report')).toHaveCount(20);
  await page.locator('.report').first().getByRole('button', { name: 'Ver historial' }).click();
  await expect(page.locator('.audit').getByRole('alert')).toContainText('No pudimos cargar el historial');
  await expect(page.locator('.report')).toHaveCount(20);
  await page.getByRole('button', { name: 'Reintentar historial' }).click();
  await expect(page.locator('.audit-message')).toHaveCount(30);
  await page.locator('.report').nth(1).getByRole('button', { name: 'Ver historial' }).click();
  await expect(page.getByText('No hay mensajes en esta conversación.', { exact: true })).toBeVisible();
  await expect(page.locator('.audit-message')).toHaveCount(0);
  await page.getByRole('button', { name: 'Reportes siguientes' }).click();
  await expect(page.getByText('No hay reportes.', { exact: true })).toBeVisible();
  await expect(page.getByText('No hay mensajes en esta conversación.', { exact: true })).toBeVisible();
  await expect(page.getByRole('alert')).toHaveCount(0);
});

test('PUT confirma los cuatro estados, restaura tras fallo y no reinicia página', async ({ page }) => {
  let failNext = true;
  const release = deferred();
  const requested = deferred();
  await page.route('**/admin/reported-messages/*/status?*', async (route) => {
    const url = new URL(route.request().url());
    expect(route.request().method()).toBe('PUT');
    expect(route.request().postData()).toBeNull();
    const id = Number(url.pathname.split('/')[3]);
    const status = url.searchParams.get('status');
    if (failNext) {
      failNext = false;
      await json(route, {}, 500);
      return;
    }
    if (status === 'IN_REVIEW') {
      requested.resolve();
      await release.promise;
    }
    await json(route, { ...reports.find((item) => item.reportedMessageId === id), status, reviewed: status === 'DISMISSED' || status === 'ACTIONED' });
  });
  await page.goto('/admin/reports');
  await page.getByRole('button', { name: 'Reportes siguientes' }).click();
  const article = page.locator('.report').first();
  const select = article.getByRole('combobox');
  await select.selectOption('ACTIONED');
  await expect(article.getByRole('alert')).toContainText('No pudimos actualizar el reporte.');
  await expect(select).toHaveValue('PENDING');
  await expect(page.locator('.report')).toHaveCount(3);
  await select.selectOption('IN_REVIEW');
  await requested.promise;
  await expect(select).toBeDisabled();
  await expect(select).toHaveValue('PENDING');
  release.resolve();
  await expect(select).toHaveValue('IN_REVIEW');
  for (const status of ['DISMISSED', 'ACTIONED', 'PENDING']) {
    await select.selectOption(status);
    await expect(select).toHaveValue(status);
    await expect(select).toBeEnabled();
  }
  await expect(page.getByText('Página 2 de 2 de reportes', { exact: true })).toBeVisible();
  await expect(page.locator('.report').nth(1).getByRole('combobox')).toHaveValue('PENDING');
  await expect(page.getByRole('alert')).toHaveCount(0);
});

test('un PUT tardío no cambia otro reporte al navegar', async ({ page }) => {
  const requested = deferred();
  const release = deferred();
  const finished = deferred();
  await page.route('**/admin/reported-messages/23/status?*', async (route) => {
    requested.resolve();
    await release.promise;
    await json(route, { ...reports[0], status: 'ACTIONED', reviewed: true });
    finished.resolve();
  });
  await page.goto('/admin/reports');
  await page.locator('.report').first().getByRole('combobox').selectOption('ACTIONED');
  await requested.promise;
  await page.getByRole('button', { name: 'Reportes siguientes' }).click();
  await expect(page.locator('.report')).toHaveCount(3);
  release.resolve();
  await finished.promise;
  await expect(page.locator('.report').first()).toContainText('Reporte simulado 3');
  await expect(page.locator('.report').first().getByRole('combobox')).toHaveValue('PENDING');
  await expect(page.getByRole('alert')).toHaveCount(0);
});
