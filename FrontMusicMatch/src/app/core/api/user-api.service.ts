import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { appEnvironment } from '../config/app-environment';
import { UserProfile, UserUpdateRequest } from '../models/profile.models';

@Injectable({ providedIn: 'root' })
export class UserApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${appEnvironment.apiBaseUrl}/users`;

  getById(userId: number): Observable<UserProfile> {
    return this.http.get<UserProfile>(`${this.url}/id/${userId}`);
  }

  update(userId: number, request: UserUpdateRequest): Observable<UserProfile> {
    return this.http.put<UserProfile>(`${this.url}/id/${userId}`, request);
  }

  uploadPhoto(userId: number, file: File): Observable<UserProfile> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<UserProfile>(`${this.url}/${userId}/photo`, formData);
  }
}
