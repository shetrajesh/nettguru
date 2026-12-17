
import {
  ChangeDetectorRef,
  Component,
  OnInit,
  OnDestroy
} from '@angular/core';

import { CommonModule } from '@angular/common';

import {
  HttpClient,
  HttpErrorResponse
} from '@angular/common/http';

import { Subscription } from 'rxjs';

import { Router, RouterLink } from '@angular/router';

import { ClientDataService } from '../client-data.service';
import { Client } from '../../../models/portal.models';


interface ClientDocument {
  documentId: number;
  uploadBatchId: number;
  originalFilename: string;
  documentType: string;
  status: string;
  reportingMonth: string;
  uploadedAt: string;
}

interface ClientRequest {
  id: number;
  clientId: number;
  title: string;
  description: string;
  reportingMonth: string;
  dueDate: string;
  status: string;
  reviewNote: string;
  createdAt: string;
  overdue: boolean;
}

interface ClientQuestion {
  id: number;
  clientId: number;
  questionType: string;
  transactionName: string;
  transactionDate: string;
  amount: number;
  accountName: string;
  questionText: string;
  status: string;
  createdAt: string;
}

interface ClientReport {
  id: number;
  reportName: string;
  reportingMonth: string;
  description: string;
  originalFileName: string;
  fileFormat: string;
  fileSizeBytes: number;
  pageCount: number;
  status: string;
  readyAt: string;
  expiresAt: string;
}


@Component({
  selector: 'app-client-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './client-dashboard.component.html',
  styleUrl: './client-dashboard.component.css',
})
export class ClientDashboardComponent implements OnInit, OnDestroy {

  private readonly API_BASE = 'http://localhost:8080/api';

  clientName = '';
  clientEmail = '';
  accountStatus = '';
  loading = true;

  notificationCount = 0;

  reportingMonth = 'September';
  reportingYear = 2026;

  readonly progressSteps = [
    'Documents',
    'We are working on it',
    'Books Updated in QuickBooks',
    'Checking',
    'Report ready'
  ];

  currentProgressStep = 0;

  progressMessage =
    'Awaiting your first document submission.';

  uploadedDocuments: ClientDocument[] = [];
  documentLoadError = '';

  // Pending requests
  pendingRequests: ClientRequest[] = [];
  requestLoadError = '';

  // Pending questions
  pendingQuestions: ClientQuestion[] = [];
  questionLoadError = '';

  // Latest reports
  latestReports: ClientReport[] = [];
  reportLoadError = '';

  private clientSubscription?: Subscription;

  get progressPercent(): number {
    return (
      this.currentProgressStep /
      (this.progressSteps.length - 1)
    ) * 100;
  }

  constructor(
    private clientDataService: ClientDataService,
    private changeDetector: ChangeDetectorRef,
    private http: HttpClient,
    private router: Router
  ) {}


  // =====================================================
  // INITIALIZATION
  // =====================================================

  ngOnInit(): void {

    this.clientSubscription =
      this.clientDataService.client$.subscribe({

        next: (client: Client | null) => {

          if (client) {

            this.clientName =
              `${client.firstName || ''} ${client.lastName || ''}`.trim();

            this.clientEmail = client.email;

            this.accountStatus =
              client.status || 'Not specified';

            this.loading = false;

            this.changeDetector.markForCheck();
          }
        }
      });

    this.loadDocuments();
    this.loadPendingRequests();
    this.loadPendingQuestions();
    this.loadLatestReports();
  }

  ngOnDestroy(): void {
    this.clientSubscription?.unsubscribe();
  }


  // =====================================================
  // DOCUMENT STATUS
  // =====================================================

  formatDocumentStatus(status: string): string {

    switch (status.toUpperCase()) {

      case 'PENDING':
        return 'Received';

      case 'IN_REVIEW':
        return 'In review';

      case 'APPROVED':
        return 'Reviewed';

      case 'REJECTED':
        return 'Needs attention';

      default:
        return status;
    }
  }


  // =====================================================
  // LOAD DOCUMENTS
  // =====================================================

  private loadDocuments(): void {

    this.http.get<ClientDocument[]>(
      `${this.API_BASE}/client/documents`,
      { withCredentials: true }
    ).subscribe({

      next: (documents) => {

        this.uploadedDocuments = documents;

        this.updateProgress(documents);

        this.documentLoadError = '';

        this.changeDetector.markForCheck();
      },

      error: (_error: HttpErrorResponse) => {

        this.documentLoadError =
          'Unable to load document status. Please refresh the page.';

        this.changeDetector.markForCheck();
      }
    });
  }


  // =====================================================
  // UPDATE MONTHLY PROGRESS
  // =====================================================

  private updateProgress(documents: ClientDocument[]): void {

    if (documents.length === 0) {

      this.currentProgressStep = 0;

      this.progressMessage =
        'Awaiting your first document submission.';

      return;
    }

    const latestBatchId = documents[0].uploadBatchId;

    const latestBatch = documents.filter(
      document => document.uploadBatchId === latestBatchId
    );

    const [year, month] = documents[0].reportingMonth
      .split('-')
      .map(Number);

    this.reportingMonth = new Date(year, month - 1, 1)
      .toLocaleDateString('en-US', { month: 'long' });

    this.reportingYear = year;

    const statuses = latestBatch.map(
      document => document.status.toUpperCase()
    );

    if (statuses.includes('REJECTED')) {

      this.currentProgressStep = 1;

      this.progressMessage =
        'Some documents need your attention. Please contact our team.';

    } else if (statuses.includes('PENDING')) {

      this.currentProgressStep = 1;

      this.progressMessage =
        'Documents received and waiting for our team to begin work.';

    } else if (statuses.includes('IN_REVIEW')) {

      this.currentProgressStep = 2;

      this.progressMessage =
        'Your documents are being reviewed by our team.';

    } else if (statuses.every(status => status === 'APPROVED')) {

      this.currentProgressStep = 3;

      this.progressMessage =
        'Your document review is complete.';

    } else {

      this.currentProgressStep = 1;

      this.progressMessage = 'Documents received.';
    }
  }


  // =====================================================
  // PENDING CLIENT REQUESTS
  // =====================================================

  private loadPendingRequests(): void {

    this.http.get<ClientRequest[]>(
      `${this.API_BASE}/client/requests`,
      { withCredentials: true }
    ).subscribe({

      next: (requests) => {

        this.pendingRequests = requests
          .filter(request =>
            request.status?.toUpperCase() === 'OPEN'
          )
          .sort((a, b) =>
            new Date(b.createdAt).getTime() -
            new Date(a.createdAt).getTime()
          );

        this.requestLoadError = '';

        this.changeDetector.markForCheck();
      },

      error: (_error: HttpErrorResponse) => {

        this.requestLoadError =
          'Unable to load pending requests.';

        this.changeDetector.markForCheck();
      }
    });
  }


  // =====================================================
  // PENDING CLIENT QUESTIONS
  // =====================================================

  private loadPendingQuestions(): void {

    this.http.get<ClientQuestion[]>(
      `${this.API_BASE}/client/questions`,
      { withCredentials: true }
    ).subscribe({

      next: (questions) => {

        this.pendingQuestions = questions
          .filter(question =>
            question.questionType?.toUpperCase() ===
              'TRANSACTION_QUESTION' &&
            question.status?.toUpperCase() ===
              'NEEDS_CLIENT_ANSWER'
          )
          .sort((a, b) =>
            new Date(b.createdAt).getTime() -
            new Date(a.createdAt).getTime()
          );

        this.questionLoadError = '';

        this.changeDetector.markForCheck();
      },

      error: (_error: HttpErrorResponse) => {

        this.questionLoadError =
          'Unable to load pending questions.';

        this.changeDetector.markForCheck();
      }
    });
  }


  // =====================================================
  // LATEST APPROVED REPORTS
  // =====================================================

  private loadLatestReports(): void {

    this.http.get<ClientReport[]>(
      `${this.API_BASE}/client/reports`,
      { withCredentials: true }
    ).subscribe({

      next: (reports) => {

        this.latestReports = reports
          .filter(report =>
            report.status?.toUpperCase() === 'APPROVED'
          )
          .sort((a, b) =>
            new Date(b.readyAt).getTime() -
            new Date(a.readyAt).getTime()
          );

        this.reportLoadError = '';

        this.changeDetector.markForCheck();
      },

      error: (_error: HttpErrorResponse) => {

        this.reportLoadError =
          'Unable to load reports.';

        this.changeDetector.markForCheck();
      }
    });
  }


  // =====================================================
  // NAVIGATE TO REQUEST
  // =====================================================

  openRequest(request: ClientRequest): void {

    this.router.navigate(
      ['/client/requests'],
      {
        queryParams: {
          requestId: request.id
        }
      }
    );
  }


  // =====================================================
  // NAVIGATE TO QUESTION
  // =====================================================

  openQuestion(question: ClientQuestion): void {

    this.router.navigate(
      ['/client/questions'],
      {
        queryParams: {
          questionId: question.id
        }
      }
    );
  }


  // =====================================================
  // OPEN REPORT IN NEW BROWSER TAB
  // =====================================================

  openReport(report: ClientReport): void {

    const reportWindow = window.open('', '_blank');

    if (!reportWindow) {

      alert('Please allow pop-ups to open your report.');

      return;
    }

    reportWindow.document.title = 'Loading report...';

    this.http.get(
      `${this.API_BASE}/client/reports/${report.id}/download`,
      {
        withCredentials: true,
        responseType: 'blob'
      }
    ).subscribe({

      next: (file: Blob) => {

        const fileUrl = URL.createObjectURL(file);

        reportWindow.location.href = fileUrl;

        setTimeout(() => {
          URL.revokeObjectURL(fileUrl);
        }, 60000);
      },

      error: (_error: HttpErrorResponse) => {

        reportWindow.close();

        alert(
          'Unable to open this report. Please try again.'
        );
      }
    });
  }

}
