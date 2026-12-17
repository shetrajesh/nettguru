
import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';

interface ClientDocument {
  documentId: number;
  uploadBatchId: number;
  originalFilename: string;
  documentType: string;
  documentDescription: string | null;
  reportingMonth: string;
  fileSize: number;
  contentType: string;
  status: 'PENDING' | 'IN_REVIEW' | 'APPROVED' | 'REJECTED';
  rejectionReason: string | null;
  uploadedAt: string;
}

@Component({
  selector: 'app-documents',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './documents.component.html',
  styleUrl: './documents.component.css'
})
export class DocumentsComponent implements OnInit {

  private readonly apiUrl =
    'http://localhost:8080/api/client/documents';

  documents: ClientDocument[] = [];

  isLoading = false;
  errorMessage = '';
  documentActionMessage = '';

  downloadingDocumentId: number | null = null;

  selectedType = 'ALL';
  selectedMonth = 'ALL';

  constructor(
    private http: HttpClient,
    private changeDetector: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.loadDocuments();
  }

  // Fetch documents from the backend.
  loadDocuments(): void {
    this.isLoading = true;
    this.errorMessage = '';

    this.http.get<ClientDocument[]>(
      this.apiUrl,
      { withCredentials: true }
    ).subscribe({

      next: (response) => {
        this.documents = response ?? [];
        this.isLoading = false;
        this.changeDetector.markForCheck();
      },

      error: (error: HttpErrorResponse) => {
        this.isLoading = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to load your documents. Please try again.';

        this.changeDetector.markForCheck();
      }
    });
  }

  // Preview a document.
  viewDocument(document: ClientDocument): void {
    const previewWindow = window.open('', '_blank');

    if (!previewWindow) {
      this.documentActionMessage =
        'Allow pop-ups to view your documents.';
      return;
    }

    previewWindow.opener = null;
    this.documentActionMessage = '';

    this.http.get(
      `${this.apiUrl}/${document.documentId}/content`,
      { withCredentials: true, responseType: 'blob' }
    ).subscribe({
      next: (file) => {
        const fileUrl = URL.createObjectURL(file);
        previewWindow.location.href = fileUrl;

        window.setTimeout(() => URL.revokeObjectURL(fileUrl), 60_000);
      },

      error: () => {
        previewWindow.close();

        this.documentActionMessage =
          `Unable to open ${document.originalFilename}. Please try again.`;

        this.changeDetector.markForCheck();
      }
    });
  }

  // Download a document.
  downloadDocument(doc: ClientDocument): void {
    this.downloadingDocumentId = doc.documentId;
    this.documentActionMessage = '';

    this.http.get(
      `${this.apiUrl}/${doc.documentId}/download`,
      {
        withCredentials: true,
        responseType: 'blob'
      }
    ).subscribe({

      next: (file) => {
        const fileUrl = URL.createObjectURL(file);

        const link = window.document.createElement('a');
        link.href = fileUrl;
        link.download = doc.originalFilename;

        window.document.body.appendChild(link);
        link.click();
        link.remove();

        window.setTimeout(() => URL.revokeObjectURL(fileUrl), 1000);

        this.downloadingDocumentId = null;
        this.changeDetector.markForCheck();
      },

      error: () => {
        this.downloadingDocumentId = null;

        this.documentActionMessage =
          `Unable to download ${doc.originalFilename}. Please try again.`;

        this.changeDetector.markForCheck();
      }
    });
  }

  // Apply document type and month filters.
  get filteredDocuments(): ClientDocument[] {
    return this.documents.filter(document => {

      const matchesType =
        this.selectedType === 'ALL' ||
        document.documentType === this.selectedType;

      const matchesMonth =
        this.selectedMonth === 'ALL' ||
        document.reportingMonth === this.selectedMonth;

      return matchesType && matchesMonth;
    });
  }

  // Get available reporting months.
  get availableMonths(): string[] {
    return [...new Set(
      this.documents.map(document => document.reportingMonth)
    )].sort().reverse();
  }

  // Convert YYYY-MM into a readable month.
  formatMonth(month: string): string {
    const [year, monthNumber] = month.split('-');

    return new Date(
      Number(year),
      Number(monthNumber) - 1
    ).toLocaleDateString('en-US', {
      month: 'long',
      year: 'numeric'
    });
  }

  // Format uploaded date.
  formatDate(date: string): string {
    return new Date(date).toLocaleDateString('en-US', {
      month: 'short',
      day: 'numeric'
    });
  }

  // Display user-friendly document statuses.
  getStatusLabel(status: string): string {
    switch (status) {
      case 'PENDING':
        return 'Received';

      case 'IN_REVIEW':
        return 'In review';

      case 'APPROVED':
        return 'Reviewed';

      case 'REJECTED':
        return 'Please send again';

      default:
        return status;
    }
  }
}
