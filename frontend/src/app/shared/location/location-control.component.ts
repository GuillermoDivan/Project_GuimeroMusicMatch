import { Component, DestroyRef, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { takeUntil } from 'rxjs';
import { LocationApiService } from '../../core/api/location/location-api.service';
import { LocationStatus } from '../../core/models/location-status';
import { GeolocationService } from '../../core/api/location/geolocation.service';
import { SessionService } from '../../core/auth/session/session.service';

@Component({
  selector: 'app-location-control',
  imports: [DatePipe],
  template: `<section aria-labelledby="location-title">
    <h2 id="location-title">Ubicación privada</h2>
    <p class="location-description">Tu ubicación es privada y solo se usa con tu permiso para encontrar nuevos matches.
      No compartimos tus coordenadas ni la distancia exacta. Tus matches anteriores se conservan;
      los nuevos pueden variar según tu ubicación y preferencias.</p>
    <p role="status">{{ statusText() }}</p>
    @if (status()?.available) { <p>Vigente hasta {{ status()?.expiresAt | date:'dd/MM/yyyy, HH:mm' }}</p> }
    @if (error()) { <p role="alert">{{ error() }}</p> }
    <div class="location-actions">
      <button class="location-button location-button--secondary" type="button" (click)="load()" [disabled]="busy()">Consultar estado</button>
      <button class="location-button location-button--primary" type="button" (click)="capture()" [disabled]="busy()">{{ status()?.available ? 'Consentir y actualizar ubicación' : 'Consentir y usar mi ubicación para nuevos matches' }}</button>
      <button class="location-button location-button--remove" type="button" (click)="revoke()">Retirar y eliminar ubicación</button>
    </div>
  </section>`,
  styleUrl: './location-control.component.scss',
})
export class LocationControlComponent {
  private readonly api = inject(LocationApiService);
  private readonly sensor = inject(GeolocationService);
  private readonly session = inject(SessionService);
  private readonly destroy = inject(DestroyRef);
  private readonly owner = this.session.userId();
  private readonly generation = this.session.generation();
  private operation = 0;
  protected readonly status = signal<LocationStatus | null>(null);
  protected readonly statusText = signal('Estado sin consultar.');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  constructor() {
    this.session.invalidated.pipe(takeUntilDestroyed(this.destroy)).subscribe(() => {
      ++this.operation; this.status.set(null); this.busy.set(false); this.error.set('');
      this.statusText.set('Sesión cambiada. Abre de nuevo tu perfil.');
    });
    this.destroy.onDestroy(() => { ++this.operation; });
  }
  private valid(op: number): boolean {
    return !!this.owner && !this.destroy.destroyed && op === this.operation &&
      this.generation === this.session.generation() && this.owner === this.session.userId();
  }
  protected load(): void { this.read(false); }
  protected capture(): void { this.read(true); }
  private read(capture: boolean): void {
    const op = ++this.operation;
    if (!this.valid(op)) return;
    this.busy.set(true); this.error.set('');
    this.api.get(this.owner!).pipe(takeUntil(this.session.invalidated), takeUntilDestroyed(this.destroy)).subscribe({
      next: response => {
        if (!this.valid(op)) return;
        this.apply(response.body);
        if (!capture) { this.busy.set(false); return; }
        const etag = response.headers.get('ETag');
        if (!etag || !/^"[a-f0-9-]{36}"$/.test(etag)) { this.fail(op, 'No se pudo obtener la revisión. Vuelve a consultar.'); return; }
        this.statusText.set('Esperando una lectura del navegador...');
        this.sensor.capture(position => {
          if (!this.valid(op)) return; // Antes de construir la petición; no retener position/par.
          const { latitude, longitude } = position.coords;
          if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) { this.fail(op, 'Lectura no válida.'); return; }
          this.api.put(this.owner!, latitude, longitude, etag)
            .pipe(takeUntil(this.session.invalidated), takeUntilDestroyed(this.destroy)).subscribe({
              next: saved => { if (this.valid(op)) { this.apply(saved.body); this.busy.set(false); } },
              error: error => this.fail(op, error.status === 412
                ? 'La ubicación cambió o caducó. Inicia una nueva captura explícita.'
                : 'No se pudo guardar. Inicia una nueva acción; no reenviamos la captura.'),
            });
        }, code => this.fail(op, code === 1 ? 'Permiso denegado. Puedes volver a intentarlo.'
          : code === 3 ? 'Se agotó el tiempo de captura.' : 'La ubicación no está disponible en este navegador.'));
      },
      error: () => this.fail(op, 'No se pudo consultar la ubicación. Reintenta explícitamente.'),
    });
  }
  protected revoke(): void {
    const op = ++this.operation; // Invalida primero incluso si GPS/PUT siguen pendientes.
    if (!this.valid(op)) return;
    this.busy.set(true); this.error.set('');
    this.api.delete(this.owner!).pipe(takeUntil(this.session.invalidated), takeUntilDestroyed(this.destroy)).subscribe({
      next: () => { if (this.valid(op)) { this.status.set({ available: false, receivedAt: null, expiresAt: null }); this.statusText.set('Ubicación retirada y eliminada.'); this.busy.set(false); } },
      error: () => this.fail(op, 'No se pudo confirmar la retirada. Reintenta eliminarla.'),
    });
  }
  private apply(status: LocationStatus | null): void {
    this.status.set(status);
    this.statusText.set(status?.available ? 'Ubicación disponible confirmada.' : 'Sin ubicación vigente.');
  }
  private fail(op: number, message: string): void {
    if (!this.valid(op)) return;
    this.busy.set(false); this.error.set(message);
    this.statusText.set(this.status()?.available ? 'Se conserva la última confirmación, sin renovar su plazo.' : 'Sin nueva ubicación confirmada.');
  }
}
