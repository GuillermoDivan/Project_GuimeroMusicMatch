import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthApiService } from '../../../core/auth/auth-api.service';
import { SessionService } from '../../../core/auth/session.service';
import { RegisterComponent } from './register.component';

describe('RegisterComponent', () => {
  let fixture: ComponentFixture<RegisterComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RegisterComponent],
      providers: [
        { provide: AuthApiService, useValue: {} },
        { provide: SessionService, useValue: {} },
        provideRouter([]),
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(RegisterComponent);
    fixture.detectChanges();
  });

  it('requires the fields needed to create a local account', () => {
    const form = fixture.componentInstance['form'];
    expect(form.invalid).toBe(true);
    expect(form.controls.password.hasError('minlength')).toBe(false);
    form.controls.password.setValue('short');
    expect(form.controls.password.hasError('minlength')).toBe(true);
  });
});
