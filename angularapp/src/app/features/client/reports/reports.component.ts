
import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { RouterModule } from '@angular/router';

interface ClientReport {
  id: number;
  reportName: string;
  reportingMonth: string;
  description: string | null;
  originalFileName: string;
  fileFormat: string;
  fileSizeBytes: number;
  pageCount: number | null;
  status: string;
  readyAt: string;
  expiresAt: string;
}

@Component({
  selector: 'app-reports',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './reports.component.html',
  styleUrl: './reports.component.css'
})
export class ReportsComponent implements OnInit {

  private readonly apiUrl = 'http://localhost:8080/api/client/reports';

  reports: ClientReport[] = [];
  isLoading = false;
  errorMessage = '';
  actionMessage = '';
  downloadingReportId: number | null = null;

  constructor(
    private http: HttpClient,
    private changeDetector: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadReports();
  }

  loadReports(): void {
    this.isLoading = true;
    this.errorMessage = '';

    this.http.get<ClientReport[]>(
      this.apiUrl,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.reports = response ?? [];
        this.isLoading = false;
        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isLoading = false;
        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to load your reports. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  viewReport(report: ClientReport): void {
    window.location.href = `/client/reports/${report.id}`;
  }

  downloadReport(report: ClientReport): void {
    this.downloadingReportId = report.id;
    this.actionMessage = '';

    this.http.get(
      `${this.apiUrl}/${report.id}/download`,
      {
        withCredentials: true,
        responseType: 'blob'
      }
    ).subscribe({
      next: (file) => {
        const fileUrl = URL.createObjectURL(file);
        const link = window.document.createElement('a');

        link.href = fileUrl;
        link.download = report.originalFileName || 'report.pdf';

        window.document.body.appendChild(link);
        link.click();
        link.remove();

        window.setTimeout(() => URL.revokeObjectURL(fileUrl), 1000);

        this.downloadingReportId = null;
        this.changeDetector.markForCheck();
      },
      error: () => {
        this.downloadingReportId = null;
        this.actionMessage =
          `Unable to download ${report.reportName}. Please try again.`;

        this.changeDetector.markForCheck();
      }
    });
  }

  formatMonth(month: string): string {
    if (!month) {
      return '';
    }

    const [year, monthNumber] = month.split('-');

    return new Date(
      Number(year),
      Number(monthNumber) - 1
    ).toLocaleDateString('en-US', {
      month: 'long',
      year: 'numeric'
    });
  }

  formatDate(date: string): string {
    if (!date) {
      return '';
    }

    return new Date(date).toLocaleDateString('en-US', {
      month: 'short',
      day: 'numeric',
      year: 'numeric'
    });
  }

  getDaysRemaining(expiryDate: string): number {
    const expiry = new Date(expiryDate).getTime();
    const now = Date.now();

    return Math.max(
      0,
      Math.ceil((expiry - now) / (1000 * 60 * 60 * 24))
    );
  }

  getExpiryMessage(expiryDate: string): string {
    const days = this.getDaysRemaining(expiryDate);

    if (days === 0) {
      return 'Expires today';
    }

    if (days === 1) {
      return 'Expires tomorrow';
    }

    return `Expires in ${days} days`;
  }

  formatFileSize(bytes: number): string {
    if (!bytes || bytes <= 0) {
      return '0 MB';
    }

    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  }
}
