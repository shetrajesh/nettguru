
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from '../../services/auth.service';
import { AdminLoginComponent } from './admin-login';

describe('AdminLoginComponent', () => {
  let component: AdminLoginComponent;
  let fixture: ComponentFixture<AdminLoginComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AdminLoginComponent],
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            login: () => of({ message: '', role: 'ADMIN' }),
            verifyLoginOtp: () => of({ message: '', role: 'ADMIN' }),
            resendLoginOtp: () => of({ message: '' }),
            forgotPassword: () => of({ message: '' }),
            resendResetOtp: () => of({ message: '' }),
            verifyResetOtp: () => of({ message: '' }),
            resetPassword: () => of({ message: '' }),
            logout: () => of({ message: '' })
          }
        }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(AdminLoginComponent);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
