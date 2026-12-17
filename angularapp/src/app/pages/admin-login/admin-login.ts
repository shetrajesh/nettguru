
import { CommonModule } from '@angular/common';
import { ChangeDetectorRef, Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { AuthService } from '../../services/auth.service';
import { PortalBrandComponent } from '../../shared/portal-brand/portal-brand.component';

@Component({
  selector: 'app-admin-login',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, PortalBrandComponent],
  templateUrl: './admin-login.html',
  styleUrl: './admin-login.css'
})
export class AdminLoginComponent {

  username = '';
  password = '';
  email = '';

  // Existing login OTP
  otp = '';
  pendingToken = '';
  rememberDevice = false;

  // Password reset
  resetChallengeToken = '';
  resetOtp = '';
  resetToken = '';
  newPassword = '';
  confirmPassword = '';

  showPassword = false;
  showNewPassword = false;
  showConfirmPassword = false;

  currentView:
    | 'login'
    | 'forgot'
    | 'otp'
    | 'reset-otp'
    | 'reset-password' = 'login';

  loginMessage = '';
  forgotMessage = '';
  otpMessage = '';
  resetMessage = '';
  resetSuccessMessage = '';

  credentialsInvalid = false;

  isLoading = false;
  isResendingOtp = false;
  isForgotLoading = false;
  isResetLoading = false;
  isResendingResetOtp = false;

  constructor(
    private router: Router,
    private authService: AuthService,
    private changeDetector: ChangeDetectorRef
  ) {}

  // =========================================================
  // LOGIN
  // =========================================================

  togglePassword(): void {
    this.showPassword = !this.showPassword;
  }

  login(): void {
    this.loginMessage = '';
    this.resetSuccessMessage = '';
    this.credentialsInvalid = false;

    const loginEmail = this.username.trim();

    if (!loginEmail || !this.password) {
      this.loginMessage =
        'Please enter your email address and password.';

      this.credentialsInvalid = true;
      return;
    }

    this.isLoading = true;

    this.authService.login(loginEmail, this.password).subscribe({
      next: (response) => {
        this.isLoading = false;
        this.password = '';

        if (response.requiresOtp && response.challengeId) {
          this.pendingToken = response.challengeId;
          this.otp = '';
          this.rememberDevice = false;

          this.otpMessage =
            'A verification code has been sent to your registered email address.';

          this.currentView = 'otp';

          this.changeDetector.markForCheck();
          return;
        }

        this.handleSuccessfulLogin(response);
      },

      error: (error) => {
        this.loginMessage =
          error.status === 0
            ? 'Cannot connect to the server. Please check that the backend is running.'
            : error.error?.detail ||
              error.error?.message ||
              'Login failed. Please check your credentials.';

        this.credentialsInvalid = true;
        this.isLoading = false;

        this.changeDetector.markForCheck();
      }
    });
  }

  // =========================================================
  // LOGIN OTP VERIFICATION
  // =========================================================

  verifyOtp(): void {
    this.otpMessage = '';

    if (!this.pendingToken) {
      this.otpMessage =
        'Your login verification session is missing. Please log in again.';
      return;
    }

    if (!/^\d{6}$/.test(this.otp)) {
      this.otpMessage =
        'Please enter a valid six-digit verification code.';
      return;
    }

    this.isLoading = true;

    this.authService.verifyLoginOtp(
      this.pendingToken,
      this.otp,
      this.rememberDevice
    ).subscribe({
      next: (response) => {
        this.isLoading = false;
        this.otp = '';

        this.handleSuccessfulLogin(response);
      },

      error: (error) => {
        this.otpMessage =
          error.error?.detail ||
          error.error?.message ||
          'OTP verification failed. Please try again.';

        this.isLoading = false;

        this.changeDetector.markForCheck();
      }
    });
  }

  resendOtp(): void {
    this.otpMessage = '';

    if (!this.pendingToken) {
      this.otpMessage =
        'Your login verification session is missing. Please log in again.';
      return;
    }

    this.isResendingOtp = true;

    this.authService.resendLoginOtp(this.pendingToken).subscribe({
      next: (response) => {
        this.isResendingOtp = false;
        this.otp = '';
        this.otpMessage = response.message;

        this.changeDetector.markForCheck();
      },

      error: (error) => {
        this.isResendingOtp = false;

        this.otpMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to resend the verification code. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // =========================================================
  // ROLE-BASED LOGIN REDIRECTION
  // =========================================================

  private handleSuccessfulLogin(response: {
    message: string;
    email?: string;
    role?: string;
  }): void {

    if (!response.role) {
      this.loginMessage =
        'The server did not return an account role. Please contact your administrator.';

      this.credentialsInvalid = true;
      this.authService.logout().subscribe();

      this.changeDetector.markForCheck();
      return;
    }

    const role = response.role
      .toUpperCase()
      .replace(/^ROLE_/, '');

    switch (role) {

      case 'ADMIN':
        this.router.navigate(['/admin/dashboard']);
        break;

      case 'TEAM':
        this.router.navigate(['/team/dashboard']);
        break;

      case 'ASSOCIATE':
        this.router.navigate(['/associate/dashboard']);
        break;

      case 'REVIEWER':
        this.router.navigate(['/reviewer/dashboard']);
        break;

      case 'CLIENT':
        this.router.navigate(['/client/dashboard']);
        break;

      default:
        this.loginMessage =
          'Your account role is not recognized. Please contact your administrator.';

        this.credentialsInvalid = true;
        this.authService.logout().subscribe();
        break;
    }

    this.changeDetector.markForCheck();
  }

  // =========================================================
  // FORGOT PASSWORD - EMAIL
  // =========================================================

  showForgotPassword(): void {
    this.currentView = 'forgot';

    this.email = '';
    this.resetChallengeToken = '';
    this.resetOtp = '';
    this.resetToken = '';

    this.forgotMessage = '';
    this.resetMessage = '';
    this.resetSuccessMessage = '';

    this.clearLoginError();
  }

  continueForgotPassword(): void {
    this.forgotMessage = '';

    const recoveryEmail = this.email.trim();

    if (!recoveryEmail) {
      this.forgotMessage =
        'Please enter your email address.';
      return;
    }

    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(recoveryEmail)) {
      this.forgotMessage =
        'Please enter a valid email address.';
      return;
    }

    this.isForgotLoading = true;

    this.authService.forgotPassword(recoveryEmail).subscribe({
      next: (response) => {
        this.isForgotLoading = false;

        if (!response.challengeToken) {
          this.forgotMessage =
            'Unable to start password recovery. Please try again.';

          this.changeDetector.markForCheck();
          return;
        }

        this.resetChallengeToken = response.challengeToken;
        this.resetOtp = '';
        this.resetMessage = '';

        this.currentView = 'reset-otp';

        this.resetMessage =
          response.message ||
          'If an account exists with this email, a verification code has been sent.';

        this.changeDetector.markForCheck();
      },

      error: (error) => {
        this.isForgotLoading = false;

        this.forgotMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to process your request. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  clearForgotMessage(): void {
    this.forgotMessage = '';
  }

  // =========================================================
  // FORGOT PASSWORD - OTP VERIFICATION
  // =========================================================

  verifyResetOtp(): void {
    this.resetMessage = '';

    if (!this.resetChallengeToken) {
      this.resetMessage =
        'Your password recovery session is missing. Please start again.';
      return;
    }

    if (!/^\d{6}$/.test(this.resetOtp)) {
      this.resetMessage =
        'Please enter a valid six-digit verification code.';
      return;
    }

    this.isResetLoading = true;

    this.authService.verifyResetOtp(
      this.resetChallengeToken,
      this.resetOtp
    ).subscribe({
      next: (response) => {
        this.isResetLoading = false;

        if (!response.resetToken) {
          this.resetMessage =
            'Verification could not be completed. Please try again.';

          this.changeDetector.markForCheck();
          return;
        }

        this.resetToken = response.resetToken;
        this.resetOtp = '';

        this.currentView = 'reset-password';
        this.resetMessage = '';

        this.changeDetector.markForCheck();
      },

      error: (error) => {
        this.isResetLoading = false;

        this.resetMessage =
          error.error?.detail ||
          error.error?.message ||
          'Invalid or expired verification code. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  resendResetOtp(): void {
    this.resetMessage = '';

    if (!this.resetChallengeToken) {
      this.resetMessage =
        'Your password recovery session is missing. Please start again.';
      return;
    }

    this.isResendingResetOtp = true;

    this.authService.resendResetOtp(
      this.resetChallengeToken
    ).subscribe({
      next: (response) => {
        this.isResendingResetOtp = false;
        this.resetOtp = '';
        this.resetMessage = response.message;

        this.changeDetector.markForCheck();
      },

      error: (error) => {
        this.isResendingResetOtp = false;

        this.resetMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to resend the verification code. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // =========================================================
  // FORGOT PASSWORD - SET NEW PASSWORD
  // =========================================================

  submitNewPassword(): void {
    this.resetMessage = '';

    if (!this.resetChallengeToken || !this.resetToken) {
      this.resetMessage =
        'Your password reset session is missing. Please start again.';
      return;
    }

    if (!this.newPassword || !this.confirmPassword) {
      this.resetMessage =
        'Please enter and confirm your new password.';
      return;
    }

    if (this.newPassword.length < 8 || this.newPassword.length > 72) {
      this.resetMessage =
        'Password must contain between 8 and 72 characters.';
      return;
    }

    if (this.newPassword !== this.confirmPassword) {
      this.resetMessage =
        'The passwords do not match.';
      return;
    }

    this.isResetLoading = true;

    this.authService.resetPassword(
      this.resetChallengeToken,
      this.resetToken,
      this.newPassword,
      this.confirmPassword
    ).subscribe({
      next: (response) => {
        this.isResetLoading = false;

        this.username = this.email.trim();
        this.password = '';

        this.newPassword = '';
        this.confirmPassword = '';

        this.resetOtp = '';
        this.resetToken = '';
        this.resetChallengeToken = '';

        this.currentView = 'login';

        this.resetSuccessMessage =
          response.message ||
          'Your password has been reset successfully. Please log in using your new password.';

        this.changeDetector.markForCheck();
      },

      error: (error) => {
        this.isResetLoading = false;

        this.resetMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to reset your password. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // =========================================================
  // NAVIGATION AND HELPERS
  // =========================================================

  backToLogin(): void {
    this.currentView = 'login';

    this.password = '';
    this.otp = '';
    this.pendingToken = '';

    this.email = '';

    this.resetChallengeToken = '';
    this.resetOtp = '';
    this.resetToken = '';
    this.newPassword = '';
    this.confirmPassword = '';

    this.rememberDevice = false;

    this.loginMessage = '';
    this.otpMessage = '';
    this.forgotMessage = '';
    this.resetMessage = '';
    this.resetSuccessMessage = '';

    this.credentialsInvalid = false;

    this.isLoading = false;
    this.isResendingOtp = false;
    this.isForgotLoading = false;
    this.isResetLoading = false;
    this.isResendingResetOtp = false;
  }

  clearLoginError(): void {
    this.loginMessage = '';
    this.credentialsInvalid = false;
  }
}
