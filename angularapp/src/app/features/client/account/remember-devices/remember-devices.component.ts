
import {
  ChangeDetectorRef,
  Component,
  OnInit
} from '@angular/core';

import { CommonModule } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';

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
  selector: 'app-remembered-devices',
  standalone: true,
  imports: [CommonModule],
  templateUrl: 'remember-devices.component.html',
  styleUrls: ['remember-devices.component.css']
})
export class RememberedDevicesComponent implements OnInit {

  private readonly apiUrl =
    'http://localhost:8080/api/client/account/remembered-devices';

  rememberedDevices: RememberedDevice[] = [];

  isLoading = false;
  revokingDeviceId: number | null = null;
  isRevokingAll = false;

  successMessage = '';
  errorMessage = '';

  constructor(
    private http: HttpClient,
    private router: Router,
    private changeDetector: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadRememberedDevices();
  }

  // Load all remembered devices
  loadRememberedDevices(): void {
    this.isLoading = true;
    this.errorMessage = '';

    this.http.get<RememberedDevice[]>(
      this.apiUrl,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.rememberedDevices = response || [];
        this.isLoading = false;
        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isLoading = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to load remembered devices. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Revoke one remembered device
  revokeDevice(device: RememberedDevice): void {
    if (this.revokingDeviceId !== null || this.isRevokingAll) {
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
      `${this.apiUrl}/${device.id}`,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.revokingDeviceId = null;
        this.successMessage =
          response.message || 'The device has been revoked successfully.';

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
  revokeAllDevices(): void {
    if (
      this.rememberedDevices.length === 0 ||
      this.revokingDeviceId !== null ||
      this.isRevokingAll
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
    this.isRevokingAll = true;

    this.http.delete<{ message: string }>(
      this.apiUrl,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.isRevokingAll = false;
        this.successMessage =
          response.message || 'All remembered devices have been revoked.';

        this.loadRememberedDevices();
        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isRevokingAll = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to revoke remembered devices. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Return to Account page
  goBackToAccount(): void {
    this.router.navigate(['/client/account']);
  }
}
