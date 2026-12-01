import { Injectable } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class GeolocationService {
  capture(success: (position: GeolocationPosition) => void, failure: (code: number) => void): void {
    if (!navigator.geolocation) { failure(0); return; }
    navigator.geolocation.getCurrentPosition(success, error => failure(error.code),
      { maximumAge: 0, timeout: 10000, enableHighAccuracy: false });
  }
}
