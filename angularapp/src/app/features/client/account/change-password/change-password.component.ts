
import {
  ChangeDetectorRef,
  Component
} from '@angular/core';

import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';

@Component({
  selector: 'app-change-password',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './change-password.component.html',
  styleUrl: './change-password.component.css'
})
export class ChangePasswordComponent {

  private readonly apiUrl =
    'http://localhost:8080/api/client/account/change-password';

  currentPassword = '';
  newPassword = '';
  confirmPassword = '';

  isChangingPassword = false;

  successMessage = '';
  errorMessage = '';

  constructor(
    private http: HttpClient,
    private router: Router,
    private changeDetector: ChangeDetectorRef
  ) {}

  changePassword(): void {

    this.successMessage = '';
    this.errorMessage = '';

    if (
      !this.currentPassword ||
      !this.newPassword ||
      !this.confirmPassword
    ) {
      this.errorMessage = 'Please complete all password fields.';
      return;
    }

    if (
      this.newPassword.length < 8 ||
      this.newPassword.length > 72
    ) {
      this.errorMessage =
        'Password must be between 8 and 72 characters.';
      return;
    }

    if (this.newPassword !== this.confirmPassword) {
      this.errorMessage =
        'New password and confirmation do not match.';
      return;
    }

    if (this.currentPassword === this.newPassword) {
      this.errorMessage =
        'Your new password must be different from your current password.';
      return;
    }

    this.isChangingPassword = true;

    this.http.post<{ message: string }>(
      this.apiUrl,
      {
        currentPassword: this.currentPassword,
        newPassword: this.newPassword,
        confirmPassword: this.confirmPassword
      },
      { withCredentials: true }
    ).subscribe({

      next: (response) => {
        this.isChangingPassword = false;

        this.successMessage =
          response.message ||
          'Your password has been changed successfully.';

        this.currentPassword = '';
        this.newPassword = '';
        this.confirmPassword = '';

        this.changeDetector.markForCheck();
      },

      error: (error: HttpErrorResponse) => {
        this.isChangingPassword = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to change your password. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  goBack(): void {
    this.router.navigate(['/client/account']);
  }
}
