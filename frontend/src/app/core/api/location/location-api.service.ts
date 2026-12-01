import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { appEnvironment } from '../../config/app-environment';

import { LocationStatus } from '../../models/location-status';
@Injectable({ providedIn: 'root' })
export class LocationApiService {
  private readonly http = inject(HttpClient);
  private url(id: number) { return `${appEnvironment.apiBaseUrl}/users/${id}/location`; }
  get(id: number) { return this.http.get<LocationStatus>(this.url(id), { observe: 'response' }); }
  put(id: number, latitude: number, longitude: number, etag: string) {
    return this.http.put<LocationStatus>(this.url(id), { latitude, longitude, consent: true },
      { headers: { 'If-Match': etag }, observe: 'response' });
  }
  delete(id: number) { return this.http.delete<void>(this.url(id)); }
}
