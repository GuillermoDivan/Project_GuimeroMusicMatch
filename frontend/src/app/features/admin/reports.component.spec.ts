import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ReportPage } from '../../core/models/report-page';
import { MessagePage } from '../../core/models/message-page';
import { ModerationStatus } from '../../core/models/moderation-status';
import { ReportedMessage } from '../../core/models/reported-message';
import { appEnvironment } from '../../core/config/app-environment';
import { AdminReportsComponent } from './reports.component';

function report(id = 1, chatId = 42, status: ModerationStatus = 'PENDING'): ReportedMessage {
  return {
    reportedMessageId: id, chat: { chatId } as ReportedMessage['chat'],
    date: '2026-10-19T10:00:00', messageId: id, reporterId: 7,
    messageContent: `Reporte ${id}`, reason: 'Motivo de prueba', status,
    reviewed: status === 'DISMISSED' || status === 'ACTIONED',
  };
}

function reports(content = [report()], number = 0, totalElements = 21): ReportPage {
  return { content, number, size: 20, totalElements, totalPages: Math.ceil(totalElements / 20), first: number === 0, last: number + 1 >= Math.ceil(totalElements / 20) };
}

function messages(number = 0, chatId = 42, totalElements = 31): MessagePage {
  return {
    content: Array.from({ length: number === 0 ? Math.min(totalElements, 30) : 1 }, (_, i) => ({
      messageId: number === 0 ? i + 2 : 1, chatId, authorId: 7,
      content: `Chat ${chatId} mensaje ${number === 0 ? i + 2 : 1}`,
      createdAt: '2026-10-19T09:00:00', deliveryStatus: 'SENT', deliveredAt: null, readAt: null,
    })),
    number, size: 30, totalElements, totalPages: Math.ceil(totalElements / 30), first: number === 0, last: number + 1 >= Math.ceil(totalElements / 30),
  };
}

describe('AdminReportsComponent — fase D', () => {
  let fixture: ComponentFixture<AdminReportsComponent>;
  let component: AdminReportsComponent;
  let http: HttpTestingController;
  const base = `${appEnvironment.apiBaseUrl}/admin`;
  const reportsUrl = (page = 0) => `${base}/reported-messages?page=${page}&size=20`;
  const historyUrl = (page = 0, chat = 42) => `${base}/chats/${chat}/messages?page=${page}&size=30`;
  const text = () => fixture.nativeElement.textContent as string;
  const render = () => fixture.detectChanges();
  const selectStatus = (status: ModerationStatus, item = component['reportsPage']()!.content[0]) => {
    const select = fixture.nativeElement.querySelector('select') as HTMLSelectElement;
    select.value = status;
    component['update'](item, { target: select } as unknown as Event);
    render();
    return select;
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AdminReportsComponent],
      providers: [provideRouter([]), provideHttpClient(withXhr()), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(AdminReportsComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    render();
  });
  afterEach(() => http.verify());

  it('presenta estados en español y conserva los valores de la API', () => {
    http.expectOne(reportsUrl()).flush(reports());
    render();
    const options = Array.from(fixture.nativeElement.querySelectorAll('select option')) as HTMLOptionElement[];
    expect(options.map(option => [option.value, option.textContent?.trim()])).toEqual([
      ['PENDING', 'Pendiente'], ['IN_REVIEW', 'En revisión'],
      ['DISMISSED', 'Descartado'], ['ACTIONED', 'Con medidas tomadas'],
    ]);
  });

  it('reproduce la brecha anterior: permite alcanzar más de 20 reportes, volver y respetar límites/orden', () => {
    expect(text()).toContain('Cargando reportes...');
    component['moveReports'](1);
    const page = reports(Array.from({ length: 20 }, (_, i) => report(21 - i)));
    http.expectOne(reportsUrl()).flush(page);
    render();
    expect(component['reportsPage']()).toEqual(page);
    expect(fixture.nativeElement.querySelectorAll('article').length).toBe(20);
    expect(fixture.nativeElement.querySelector('article').textContent).toContain('Reporte 21');
    expect(text()).toContain('Página 1 de 2 de reportes');
    component['moveReports'](-1);
    http.expectNone(reportsUrl(-1));
    component['moveReports'](1);
    render();
    expect(text()).not.toContain('Reporte 21');
    expect(text()).toContain('Cargando reportes...');
    component['moveReports'](1);
    http.expectOne(reportsUrl(1)).flush(reports([report(1)], 1));
    render();
    expect(text()).toContain('Página 2 de 2 de reportes');
    expect(fixture.nativeElement.querySelector('nav button:last-child').disabled).toBe(true);
    component['moveReports'](1);
    http.expectNone(reportsUrl(2));
    component['moveReports'](-1);
    http.expectOne(reportsUrl()).flush(page);
    expect(component['reportsPage']()!.content).toEqual(page.content);
  });

  it('cancela respuestas obsoletas de reportes y permite vacío/error/reintento sin contenido mal rotulado', () => {
    const old = http.expectOne(reportsUrl());
    component['load'](1);
    expect(old.cancelled).toBe(true);
    http.expectOne(reportsUrl(1)).flush('fallo', { status: 500, statusText: 'Error' });
    render();
    expect(text()).toContain('Reintentar reportes');
    expect(text()).not.toContain('No hay reportes.');
    expect(component['reportsPage']()).toBeNull();
    component['load']();
    render();
    expect(component['errorMessage']()).toBe('');
    http.expectOne(reportsUrl(1)).flush(reports([], 1, 0));
    render();
    expect(text()).toContain('No hay reportes.');
    expect(fixture.nativeElement.querySelector('nav')).toBeNull();
  });

  it('recorre más de 30 mensajes manteniendo orden recibido y sin llamadas de lectura/entrega', () => {
    http.expectOne(reportsUrl()).flush(reports());
    component['loadHistory']();
    http.expectNone(historyUrl());
    component['history'](report());
    component['moveHistory'](1);
    render();
    expect(text()).toContain('Cargando historial...');
    const first = messages();
    http.expectOne(historyUrl()).flush(first);
    component['moveHistory'](-1);
    component['moveHistory'](1);
    render();
    expect(component['auditMessages']()).toBeNull();
    expect(text()).not.toContain('Chat 42 mensaje 2');
    http.expectOne(historyUrl(1)).flush(messages(1));
    render();
    expect(text()).toContain('Página 2 de 2 del historial');
    component['moveHistory'](1);
    http.expectNone(historyUrl(2));
    component['moveHistory'](-1);
    http.expectOne(historyUrl()).flush(first);
    expect(component['auditMessages']()).toEqual(first);
    expect(first.content.map((m) => m.messageId)).toEqual(Array.from({ length: 30 }, (_, i) => i + 2));
    // HttpTestingController.verify rechaza cualquier endpoint adicional no esperado.
  });

  it('reinicia selección desde página posterior y cancela historial anterior aunque llegue tarde', () => {
    http.expectOne(reportsUrl()).flush(reports([report(), report(2, 99)]));
    component['history'](report());
    http.expectOne(historyUrl()).flush(messages());
    component['moveHistory'](1);
    const old = http.expectOne(historyUrl(1));
    component['history'](report(2, 99));
    expect(old.cancelled).toBe(true);
    expect(component['historyIndex']()).toBe(0);
    expect(component['auditMessages']()).toBeNull();
    http.expectOne(historyUrl(0, 99)).flush(messages(0, 99, 1));
    render();
    expect(text()).toContain('Conversación 99');
    expect(text()).not.toContain('Chat 42 mensaje');
    expect(component['auditMessages']()!.content[0].chatId).toBe(99);
  });

  it('errores/vacío/reintento de historial son independientes y no conservan mensajes previos', () => {
    http.expectOne(reportsUrl()).flush(reports());
    component['history'](report());
    http.expectOne(historyUrl()).flush(messages());
    component['moveHistory'](1);
    http.expectOne(historyUrl(1)).flush('fallo', { status: 503, statusText: 'Error' });
    render();
    expect(text()).toContain('Reintentar historial');
    expect(text()).toContain('Reporte 1');
    expect(component['errorMessage']()).toBe('');
    expect(component['auditMessages']()).toBeNull();
    component['loadHistory']();
    expect(component['historyError']()).toBe('');
    http.expectOne(historyUrl(1)).flush(messages(1));
    component['history'](report(2, 99));
    expect(component['historyIndex']()).toBe(0);
    http.expectOne(historyUrl(0, 99)).flush(messages(0, 99, 0));
    render();
    expect(text()).toContain('No hay mensajes en esta conversación.');
    component['load']();
    http.expectOne(reportsUrl()).flush('', { status: 500, statusText: 'Error' });
    expect(component['auditMessages']()!.totalElements).toBe(0);
    expect(component['historyError']()).toBe('');
  });

  it('seleccionar otro reporte de la misma conversación también reinicia a cero', () => {
    http.expectOne(reportsUrl()).flush(reports());
    component['history'](report());
    http.expectOne(historyUrl()).flush(messages());
    component['moveHistory'](1);
    http.expectOne(historyUrl(1)).flush(messages(1));
    component['history'](report(2));
    expect(component['historyIndex']()).toBe(0);
    http.expectOne(historyUrl()).flush(messages());
  });

  it.each<ModerationStatus>(['PENDING', 'IN_REVIEW', 'DISMISSED', 'ACTIONED'])('muestra %s solo tras confirmación del PUT y conserva metadatos/otros reportes', (status) => {
    const initial = report(1, 42, status === 'PENDING' ? 'IN_REVIEW' : 'PENDING');
    const page = reports([initial, report(2)]);
    http.expectOne(reportsUrl()).flush(page);
    render();
    const select = selectStatus(status);
    expect(select.value).toBe(initial.status);
    expect(select.disabled).toBe(true);
    selectStatus(status);
    const request = http.expectOne(`${base}/reported-messages/1/status?status=${status}`);
    expect(component['reportsPage']()!.content[0]).toEqual(initial);
    request.flush(report(1, 42, status));
    render();
    expect(select.value).toBe(status);
    expect(select.disabled).toBe(false);
    expect(component['reportsPage']()).toEqual({ ...page, content: [report(1, 42, status), report(2)] });
    selectStatus(status);
    http.expectNone(`${base}/reported-messages/1/status?status=${status}`);
  });

  it('fallo de estado conserva valor confirmado/lista y permite recuperación con respuesta canónica', () => {
    http.expectOne(reportsUrl()).flush(reports([report(), report(2)]));
    render();
    const select = selectStatus('ACTIONED');
    http.expectOne(`${base}/reported-messages/1/status?status=ACTIONED`).flush('', { status: 500, statusText: 'Error' });
    render();
    expect(select.value).toBe('PENDING');
    expect(text()).toContain('No pudimos actualizar el reporte.');
    expect(fixture.nativeElement.querySelectorAll('article').length).toBe(2);
    expect(component['errorMessage']()).toBe('');
    selectStatus('ACTIONED');
    // No inferir reviewed ni status del valor solicitado: usar el DTO confirmado completo.
    http.expectOne(`${base}/reported-messages/1/status?status=ACTIONED`).flush(report(1, 42, 'IN_REVIEW'));
    render();
    expect(select.value).toBe('IN_REVIEW');
    expect(text()).not.toContain('No pudimos actualizar el reporte.');
  });

  it.each([true, false])('una actualización tardía (éxito=%s) no altera una nueva página ni sus indicadores', (success) => {
    http.expectOne(reportsUrl()).flush(reports());
    render();
    selectStatus('ACTIONED');
    const old = http.expectOne(`${base}/reported-messages/1/status?status=ACTIONED`);
    component['moveReports'](1);
    const newer = reports([report(2)], 1);
    http.expectOne(reportsUrl(1)).flush(newer);
    if (success) old.flush(report(1, 42, 'ACTIONED'));
    else old.flush('', { status: 500, statusText: 'Error' });
    expect(component['reportsPage']()).toEqual(newer);
    expect(component['updating']()).toEqual({});
    expect(component['updateErrors']()).toEqual({});
  });

  it('destruir la pantalla cancela las suscripciones de listas y actualizaciones', () => {
    http.expectOne(reportsUrl()).flush(reports());
    render();
    selectStatus('DISMISSED');
    const update = http.expectOne(`${base}/reported-messages/1/status?status=DISMISSED`);
    component['history'](report());
    const history = http.expectOne(historyUrl());
    component['load']();
    const list = http.expectOne(reportsUrl());
    fixture.destroy();
    expect(update.cancelled).toBe(true);
    expect(history.cancelled).toBe(true);
    expect(list.cancelled).toBe(true);
  });

  it('032-C confirma solicitud202 sin prometer entrega y conserva email/error ante503', () => {
    http.expectOne(reportsUrl()).flush(reports([], 0, 0));
    component['invite']();
    component['inviteEmail'] = ' admin@example.test ';
    component['invite']();
    const request = http.expectOne(`${base}/invitations`);
    expect(request.request.body).toEqual({ email: 'admin@example.test' });
    request.flush(null, { status: 202, statusText: 'Accepted' });
    render();
    expect(component['inviteNotice']()).toBe('Solicitud de invitación aceptada.');
    expect(fixture.nativeElement.querySelector('.invite [role=status]').textContent).toBe('Solicitud de invitación aceptada.');
    expect(component['inviteEmail']).toBe('');
    component['inviteEmail'] = 'admin@example.test';
    component['invite']();
    expect(component['inviteNotice']()).toBe('');
    http.expectOne(`${base}/invitations`).flush({ status: 503, message: 'No se pudo procesar la solicitud de invitación.' }, { status: 503, statusText: 'Service Unavailable' });
    render();
    expect(component['inviteNotice']()).toBe('No pudimos enviar la invitación.');
    expect(fixture.nativeElement.querySelector('.invite [role=status]').textContent).toBe('No pudimos enviar la invitación.');
    expect(component['inviteEmail']).toBe('admin@example.test');
  });
});
