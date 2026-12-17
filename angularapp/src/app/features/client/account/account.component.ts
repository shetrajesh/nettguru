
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
  firstName: string;
  lastName: string;
  email: string;
  mobileNumber: string | null;
  secondStepEnabled: boolean;
  reportReadyNotification: boolean;
  documentRequestNotification: boolean;
}

interface RememberedDevice {
  id: number;
  deviceName: string | null;
  browser: string | null;
  operatingSystem: string | null;
  createdAt: string;
  expiresAt: string;
  lastUsedAt: string | null;
}

@Component({
  selector: 'app-account',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './account.component.html',
  styleUrl: './account.component.css'
})
export class AccountComponent implements OnInit {

  private readonly apiUrl = 'http://localhost:8080/api/client/account';

  // Client profile
  fullName = '';
  email = '';
  phone = '';

  // Sign-in settings
  secondStepEnabled = false;

  // Remembered devices
  rememberedDevices: RememberedDevice[] = [];
  isLoadingDevices = false;
  revokingDeviceId: number | null = null;
  isRevokingAllDevices = false;

  // Email preferences
  reportReadyNotification = true;
  documentRequestNotification = true;

  // UI state
  isLoading = false;
  isSaving = false;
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

  // Load the authenticated client's account
  loadAccount(): void {
    this.isLoading = true;
    this.errorMessage = '';

    this.http.get<ClientAccount>(
      this.apiUrl,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.fullName =
          `${response.firstName} ${response.lastName}`.trim();

        this.email = response.email;
        this.phone = response.mobileNumber || '';
        this.secondStepEnabled = response.secondStepEnabled;

        this.reportReadyNotification =
          response.reportReadyNotification;

        this.documentRequestNotification =
          response.documentRequestNotification;

        this.isLoading = false;
        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isLoading = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to load your account details. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Save profile details and email notification preferences
  saveAccount(): void {
    this.successMessage = '';
    this.errorMessage = '';

    const nameParts = this.fullName.trim().split(/\s+/);

    if (nameParts.length < 2) {
      this.errorMessage = 'Please enter your first name and last name.';
      return;
    }

    const firstName = nameParts[0];
    const lastName = nameParts.slice(1).join(' ');

    const request = {
      firstName,
      lastName,
      mobileNumber: this.phone.trim(),
      reportReadyNotification: this.reportReadyNotification,
      documentRequestNotification: this.documentRequestNotification
    };

    this.isSaving = true;

    this.http.put<ClientAccount>(
      this.apiUrl,
      request,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.fullName =
          `${response.firstName} ${response.lastName}`.trim();

        this.email = response.email;
        this.phone = response.mobileNumber || '';
        this.secondStepEnabled = response.secondStepEnabled;

        this.reportReadyNotification =
          response.reportReadyNotification;

        this.documentRequestNotification =
          response.documentRequestNotification;

        this.isSaving = false;
        this.successMessage =
          'Your account details and email preferences have been saved.';

        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isSaving = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to save your account details. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Load remembered devices
  loadRememberedDevices(): void {
    this.isLoadingDevices = true;

    this.http.get<RememberedDevice[]>(
      `${this.apiUrl}/remembered-devices`,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.rememberedDevices = response || [];
        this.isLoadingDevices = false;
        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isLoadingDevices = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to load remembered devices. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Revoke one remembered device
  revokeRememberedDevice(device: RememberedDevice): void {
    if (this.revokingDeviceId !== null || this.isRevokingAllDevices) {
      return;
    }

    const deviceName =
      device.deviceName ||
      `${device.browser || 'Unknown browser'} (${device.operatingSystem || 'Unknown OS'})`;

    if (!window.confirm(
      `Are you sure you want to revoke access for ${deviceName}?`
    )) {
      return;
    }

    this.successMessage = '';
    this.errorMessage = '';
    this.revokingDeviceId = device.id;

    this.http.delete<{ message: string }>(
      `${this.apiUrl}/remembered-devices/${device.id}`,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.revokingDeviceId = null;
        this.successMessage =
          response.message || 'The device has been revoked.';

        this.loadRememberedDevices();
        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.revokingDeviceId = null;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to revoke this device. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Revoke all remembered devices
  revokeAllRememberedDevices(): void {
    if (
      this.rememberedDevices.length === 0 ||
      this.revokingDeviceId !== null ||
      this.isRevokingAllDevices
    ) {
      return;
    }

    if (!window.confirm(
      'Are you sure you want to forget all remembered devices? You will need email OTP verification again on your next login.'
    )) {
      return;
    }

    this.successMessage = '';
    this.errorMessage = '';
    this.isRevokingAllDevices = true;

    this.http.delete<{ message: string }>(
      `${this.apiUrl}/remembered-devices`,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.isRevokingAllDevices = false;
        this.successMessage =
          response.message || 'All remembered devices have been revoked.';

        this.loadRememberedDevices();
        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isRevokingAllDevices = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to revoke remembered devices. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  goToChangePassword(): void {
    this.router.navigate(['/client/account/change-password']);
  }

  goToSecondStepSettings(): void {
    this.router.navigate(['/client/account/second-step']);
  }

  goToRememberedDevices(): void {
    this.router.navigate(['/client/account/remembered-devices']);
  }
}
