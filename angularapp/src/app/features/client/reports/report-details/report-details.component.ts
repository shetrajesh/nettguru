
import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';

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
  selector: 'app-report-details',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './report-details.component.html',
  styleUrl: './report-details.component.css'
})
export class ReportDetailsComponent implements OnInit {

  private readonly apiUrl = 'http://localhost:8080/api/client/reports';

  report: ClientReport | null = null;

  isLoading = false;
  isDownloading = false;
  errorMessage = '';
  actionMessage = '';

  constructor(
    private http: HttpClient,
    private route: ActivatedRoute,
    private router: Router,
    private changeDetector: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    const reportId = Number(this.route.snapshot.paramMap.get('id'));

    if (!Number.isInteger(reportId) || reportId <= 0) {
      this.errorMessage = 'Invalid report ID.';
      return;
    }

    this.loadReport(reportId);
  }

  // Fetch one report belonging to the authenticated client.
  loadReport(reportId: number): void {
    this.isLoading = true;
    this.errorMessage = '';

    this.http.get<ClientReport>(
      `${this.apiUrl}/${reportId}`,
      { withCredentials: true }
    ).subscribe({
      next: (response) => {
        this.report = response;
        this.isLoading = false;
        this.changeDetector.markForCheck();
      },
      error: (error: HttpErrorResponse) => {
        this.isLoading = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to load this report. It may have expired or is no longer available.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Download the report PDF.
  downloadReport(): void {
    if (!this.report || this.isDownloading) {
      return;
    }

    this.isDownloading = true;
    this.actionMessage = '';

    this.http.get(
      `${this.apiUrl}/${this.report.id}/download`,
      {
        withCredentials: true,
        responseType: 'blob'
      }
    ).subscribe({
      next: (file) => {
        const fileUrl = URL.createObjectURL(file);
        const link = window.document.createElement('a');

        link.href = fileUrl;
        link.download = this.report?.originalFileName || 'report.pdf';

        window.document.body.appendChild(link);
        link.click();
        link.remove();

        window.setTimeout(() => URL.revokeObjectURL(fileUrl), 1000);

        this.isDownloading = false;
        this.changeDetector.markForCheck();
      },
      error: () => {
        this.isDownloading = false;
        this.actionMessage =
          'Unable to download this report. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Return to the Reports list.
  goBack(): void {
    this.router.navigate(['/client/reports']);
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
      month: 'long',
      day: 'numeric',
      year: 'numeric'
    });
  }

  getDaysRemaining(): number {
    if (!this.report?.expiresAt) {
      return 0;
    }

    const expiry = new Date(this.report.expiresAt).getTime();
    const now = Date.now();

    return Math.max(
      0,
      Math.ceil((expiry - now) / (1000 * 60 * 60 * 24))
    );
  }

  getExpiryMessage(): string {
    const days = this.getDaysRemaining();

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
