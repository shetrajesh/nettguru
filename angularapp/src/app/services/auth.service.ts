
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { switchMap } from 'rxjs/operators';

export interface LoginResponse {
  message: string;
  email?: string;
  role?: string;
  requiresOtp?: boolean;
  challengeId?: string;
}

export interface AdminSession {
  email: string;
  role: string;
}

export interface PasswordResetResponse {
  message: string;
  challengeToken?: string;
  resetToken?: string;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private readonly apiUrl = 'http://localhost:8080/api/auth';

  constructor(private http: HttpClient) {}

  /**
   * Fetches the CSRF cookie before sending POST requests.
   */
  private withCsrf<T>(url: string, body: object): Observable<T> {
    return this.http.get(`${this.apiUrl}/csrf`, {
      withCredentials: true
    }).pipe(
      switchMap(() =>
        this.http.post<T>(
          `${this.apiUrl}/${url}`,
          body,
          { withCredentials: true }
        )
      )
    );
  }

  /**
   * Login using email and password.
   */
  login(email: string, password: string) {
    return this.withCsrf<LoginResponse>('login', {
      email,
      password
    });
  }

  /**
   * Verify login OTP.
   */
  verifyLoginOtp(
    challengeId: string,
    otp: string,
    rememberDevice = false
  ) {
    return this.http.post<LoginResponse>(
      `${this.apiUrl}/verify-otp`,
      {
        challengeId,
        otp,
        rememberDevice
      },
      { withCredentials: true }
    );
  }

  /**
   * Resend login OTP.
   */
  resendLoginOtp(challengeId: string) {
    return this.http.post<{ message: string }>(
      `${this.apiUrl}/resend-otp`,
      {
        challengeId
      },
      { withCredentials: true }
    );
  }

  /**
   * Request password reset OTP.
   */
  forgotPassword(email: string) {
    return this.withCsrf<PasswordResetResponse>(
      'forgot-password',
      { email }
    );
  }

  /**
   * Resend password reset OTP.
   */
  resendResetOtp(challengeToken: string) {
    return this.withCsrf<PasswordResetResponse>(
      'resend-reset-otp',
      { challengeToken }
    );
  }

  /**
   * Verify password reset OTP.
   */
  verifyResetOtp(challengeToken: string, otp: string) {
    return this.withCsrf<PasswordResetResponse>(
      'verify-reset-otp',
      {
        challengeToken,
        otp
      }
    );
  }

  /**
   * Reset password.
   */
  resetPassword(
    challengeToken: string,
    resetToken: string,
    newPassword: string,
    confirmPassword: string
  ) {
    return this.withCsrf<PasswordResetResponse>(
      'reset-password',
      {
        challengeToken,
        resetToken,
        newPassword,
        confirmPassword
      }
    );
  }

  /**
   * Get the currently authenticated user.
   */
  getCurrentUser() {
    return this.http.get<AdminSession>(
      `${this.apiUrl}/me`,
      { withCredentials: true }
    );
  }

  /**
   * Record meaningful user activity.
   * This resets the backend inactivity timer.
   */
  recordActivity() {
    return this.withCsrf<{ message: string }>(
      'activity',
      {}
    );
  }

  /**
   * Logout the current user.
   */
  logout() {
    return this.http.post<{ message: string }>(
      `${this.apiUrl}/logout`,
      {},
      { withCredentials: true }
    );
  }
}
