
import {
  ChangeDetectorRef,
  Component,
  OnInit
} from '@angular/core';

import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';

interface ClientAccount {
  secondStepEnabled: boolean;
}

interface OtpResponse {
  message: string;
}

@Component({
  selector: 'app-second-step',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './second-step.component.html',
  styleUrl: './second-step.component.css'
})
export class SecondStepComponent implements OnInit {

  private readonly apiUrl = 'http://localhost:8080/api/client/account';

  secondStepEnabled = false;

  selectedAction: 'ENABLE' | 'DISABLE' | null = null;

  otp = '';

  isLoading = false;
  isSendingOtp = false;
  isVerifyingOtp = false;

  otpRequested = false;

  successMessage = '';
  errorMessage = '';

  constructor(
    private http: HttpClient,
    private router: Router,
    private changeDetector: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadAccount();
  }

  // Load the current second-step preference
  loadAccount(): void {
    this.isLoading = true;
    this.errorMessage = '';

    this.http.get<ClientAccount>(
      this.apiUrl,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.secondStepEnabled = response.secondStepEnabled;
        this.isLoading = false;

        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isLoading = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to load your verification settings.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Request an OTP for enabling or disabling verification
  requestOtp(action: 'ENABLE' | 'DISABLE'): void {
    if (this.isSendingOtp || this.isVerifyingOtp || this.isLoading) {
      return;
    }

    this.selectedAction = action;
    this.otp = '';
    this.successMessage = '';
    this.errorMessage = '';
    this.isSendingOtp = true;

    this.http.post<OtpResponse>(
      `${this.apiUrl}/second-step/request-otp`,
      { action },
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.otpRequested = true;
        this.isSendingOtp = false;
        this.successMessage = response.message;

        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isSendingOtp = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to send the verification code. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Verify the OTP and update the preference
  verifyOtp(): void {
    if (
      !this.selectedAction ||
      this.isVerifyingOtp ||
      this.isSendingOtp
    ) {
      return;
    }

    if (!/^\d{6}$/.test(this.otp)) {
      this.errorMessage = 'Please enter a valid six-digit verification code.';
      return;
    }

    this.isVerifyingOtp = true;
    this.successMessage = '';
    this.errorMessage = '';

    this.http.post<ClientAccount>(
      `${this.apiUrl}/second-step/verify-otp`,
      {
        action: this.selectedAction,
        otp: this.otp
      },
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.secondStepEnabled = response.secondStepEnabled;

        this.isVerifyingOtp = false;
        this.otpRequested = false;
        this.selectedAction = null;
        this.otp = '';

        this.successMessage = this.secondStepEnabled
          ? 'Second-step verification has been enabled successfully.'
          : 'Second-step verification has been disabled successfully.';

        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isVerifyingOtp = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to verify the code. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Cancel the current OTP screen
  cancelVerification(): void {
    this.otpRequested = false;
    this.selectedAction = null;
    this.otp = '';
    this.successMessage = '';
    this.errorMessage = '';
  }

  // Return to the Account page
  goBack(): void {
    this.router.navigate(['/client/account']);
  }
}
