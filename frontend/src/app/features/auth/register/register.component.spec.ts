import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { of, throwError } from 'rxjs';
import { AuthApiService } from '../../../core/auth/api/auth-api.service';
import { SessionService } from '../../../core/auth/session/session.service';
import { RegisterComponent } from './register.component';

describe('RegisterComponent', () => {
  let fixture: ComponentFixture<RegisterComponent>;
  const authApi = { register: vi.fn() };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RegisterComponent],
      providers: [
         { provide: AuthApiService, useValue: authApi },
        { provide: SessionService, useValue: {} },
        provideRouter([]),
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(RegisterComponent);
    fixture.detectChanges();
    authApi.register.mockReset();
  });

  it('requires the fields needed to create a local account', () => {
    const form = fixture.componentInstance['form'];
    expect(form.invalid).toBe(true);
    expect(form.controls.password.hasError('minlength')).toBe(false);
    form.controls.password.setValue('short');
    expect(form.controls.password.hasError('minlength')).toBe(true);
    fixture.componentInstance['submit']();
    expect(form.touched).toBe(true);
  });

  it('trims registration values and navigates after success', () => {
    authApi.register.mockReturnValue(of({ userId: 10 }));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const form = fixture.componentInstance['form'];
    form.setValue({ name: ' Name ', email: 'user@example.com', password: 'password123', birthdate: '2000-01-01', photo: ' /photo.svg ', gender: 'OTRX', pronouns: ' they ', description: ' Description ' });
    fixture.componentInstance['submit']();
    expect(authApi.register).toHaveBeenCalledWith(expect.objectContaining({ name: 'Name', email: 'user@example.com', photo: '/photo.svg', pronouns: 'they', description: 'Description' }));
    expect(navigate).toHaveBeenCalledWith(['/auth/login'], { queryParams: { registered: 'true' } });
  });

  it('shows a server error after registration fails', () => {
    authApi.register.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 409 })));
    const form = fixture.componentInstance['form'];
    form.setValue({ name: 'Name', email: 'user@example.com', password: 'password123', birthdate: '2000-01-01', photo: '/photo.svg', gender: 'OTRX', pronouns: 'they', description: 'Description' });
    fixture.componentInstance['submit']();
    expect(fixture.componentInstance['errorMessage']()).toContain('existe');
  });
});
