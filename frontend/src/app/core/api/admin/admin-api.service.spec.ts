import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { appEnvironment } from '../../config/app-environment';
import { AdminApiService } from './admin-api.service';

describe('AdminApiService — auditoría paginada', () => {
  let service: AdminApiService;
  let http: HttpTestingController;
  const base = `${appEnvironment.apiBaseUrl}/admin`;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(withXhr()), provideHttpClientTesting()] });
    service = TestBed.inject(AdminApiService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('usa base cero y defaults 20/30 sin perder metadatos Page', async () => {
    for (const [result, path, size] of [
      [firstValueFrom(service.listReports()), '/reported-messages', 20],
      [firstValueFrom(service.auditHistory(42)), '/chats/42/messages', 30],
    ] as const) {
      const request = http.expectOne(`${base}${path}?page=0&size=${size}`);
      expect(request.request.method).toBe('GET');
      expect(request.request.body).toBeNull();
      const page = { content: [], totalElements: 61, number: 0, size, totalPages: 4, first: true, last: false };
      request.flush(page);
      await expect(result).resolves.toEqual(page);
    }
  });

  it('envía páginas y tamaños explícitos sin usar APIs de participante', async () => {
    const reports = firstValueFrom(service.listReports(2, 10));
    const messages = firstValueFrom(service.auditHistory(42, 3, 15));
    http.expectOne(`${base}/reported-messages?page=2&size=10`).flush({ content: [], number: 2 });
    http.expectOne(`${base}/chats/42/messages?page=3&size=15`).flush({ content: [], number: 3 });
    await expect(reports).resolves.toMatchObject({ number: 2 });
    await expect(messages).resolves.toMatchObject({ number: 3 });
  });

  it('actualiza estado mediante PUT sin cuerpo y conserva la respuesta del servidor', async () => {
    const result = firstValueFrom(service.updateStatus(7, 'ACTIONED'));
    const request = http.expectOne(`${base}/reported-messages/7/status?status=ACTIONED`);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toBeNull();
    const confirmed = { reportedMessageId: 7, status: 'ACTIONED', reviewed: true };
    request.flush(confirmed);
    await expect(result).resolves.toEqual(confirmed);
  });
});
