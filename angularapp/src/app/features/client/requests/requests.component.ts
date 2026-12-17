
import {
  ChangeDetectorRef,
  Component,
  OnInit
} from '@angular/core';

import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

import {
  HttpClient,
  HttpErrorResponse,
  HttpEventType,
  HttpResponse
} from '@angular/common/http';

import { ActivatedRoute } from '@angular/router';


interface ClientRequest {
  id: number;
  title: string;
  description?: string;
  reportingMonth: string;
  dueDate: string;
  status: string;
  reviewNote?: string;
  overdue: boolean;
}

interface RequestSubmissionResponse {
  id: number;
  documentId: number;
  submittedAt: string;
}


@Component({
  selector: 'app-requests',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './requests.component.html',
  styleUrl: './requests.component.css'
})
export class RequestsComponent implements OnInit {

  private readonly apiUrl =
    'http://localhost:8080/api/client/requests';

  constructor(
    private http: HttpClient,
    private changeDetector: ChangeDetectorRef,
    private route: ActivatedRoute
  ) {}


  // =========================================
  // REQUEST DATA
  // =========================================

  requests: ClientRequest[] = [];

  selectedRequest: ClientRequest | null = null;

  highlightedRequestId: number | null = null;


  // =========================================
  // FILE SELECTION
  // =========================================

  selectedFiles: File[] = [];

  submissionNote = '';

  readonly maxFileSize = 15 * 1024 * 1024;

  readonly maxFiles = 20;

  readonly allowedExtensions = [
    'pdf',
    'jpg',
    'jpeg',
    'png',
    'csv',
    'xls',
    'xlsx'
  ];


  // =========================================
  // LOADING AND UPLOAD STATE
  // =========================================

  isLoading = false;

  isUploading = false;

  uploadProgress = 0;

  errorMessage = '';

  uploadErrorMessage = '';

  successMessage = '';


  // =========================================
  // INITIALIZATION
  // =========================================

  ngOnInit(): void {

    const requestId =
      this.route.snapshot.queryParamMap.get('requestId');

    const parsedRequestId = requestId
      ? Number(requestId)
      : null;

    this.highlightedRequestId =
      parsedRequestId !== null &&
      Number.isInteger(parsedRequestId) &&
      parsedRequestId > 0
        ? parsedRequestId
        : null;

    this.loadRequests();
  }


  // =========================================
  // LOAD CLIENT REQUESTS
  // =========================================

  loadRequests(): void {

    this.isLoading = true;

    this.errorMessage = '';

    this.http.get<ClientRequest[]>(
      this.apiUrl,
      {
        withCredentials: true
      }
    ).subscribe({

      next: (response) => {

        this.requests = response;

        this.isLoading = false;

        // Scroll to the request opened from Dashboard.
        if (
          this.highlightedRequestId !== null &&
          this.requests.some(
            request => request.id === this.highlightedRequestId
          )
        ) {

          setTimeout(() => {

            const element = document.getElementById(
              `request-${this.highlightedRequestId}`
            );

            element?.scrollIntoView({
              behavior: 'smooth',
              block: 'center'
            });

          }, 100);

        } else {

          this.highlightedRequestId = null;

        }

        this.changeDetector.markForCheck();
      },

      error: (error: HttpErrorResponse) => {

        this.isLoading = false;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          'Unable to load requests. Please try again.';

        this.changeDetector.markForCheck();
      }

    });
  }


  // =========================================
  // OPEN SUBMISSION MODAL
  // =========================================

  openSubmission(request: ClientRequest): void {

    if (request.status !== 'OPEN' || this.isUploading) {
      return;
    }

    this.selectedRequest = request;

    this.selectedFiles = [];

    this.submissionNote = '';

    this.uploadProgress = 0;

    this.uploadErrorMessage = '';

    this.successMessage = '';
  }


  // =========================================
  // CLOSE SUBMISSION MODAL
  // =========================================

  closeSubmission(): void {

    if (this.isUploading) {
      return;
    }

    this.selectedRequest = null;

    this.selectedFiles = [];

    this.submissionNote = '';

    this.uploadProgress = 0;

    this.uploadErrorMessage = '';

    this.successMessage = '';
  }


  // =========================================
  // SELECT FILES
  // =========================================

  onFilesSelected(event: Event): void {

    const input = event.target as HTMLInputElement;

    if (input.files) {

      this.addFiles(Array.from(input.files));

    }

    input.value = '';
  }


  // =========================================
  // VALIDATE AND ADD FILES
  // =========================================

  addFiles(files: File[]): void {

    if (this.isUploading) {
      return;
    }

    this.uploadErrorMessage = '';

    this.successMessage = '';

    for (const file of files) {

      // Prevent duplicate files.
      const alreadyAdded = this.selectedFiles.some(
        existing =>
          existing.name === file.name &&
          existing.size === file.size &&
          existing.lastModified === file.lastModified
      );

      if (alreadyAdded) {
        continue;
      }


      // Maximum file count.
      if (this.selectedFiles.length >= this.maxFiles) {

        this.uploadErrorMessage =
          'You can select a maximum of 20 files per request.';

        break;
      }


      // File extension validation.
      const extension = file.name
        .split('.')
        .pop()
        ?.toLowerCase();

      if (
        !extension ||
        !this.allowedExtensions.includes(extension)
      ) {

        this.uploadErrorMessage =
          `${file.name}: This file type is not accepted.`;

        continue;
      }


      // File size validation.
      if (file.size > this.maxFileSize) {

        this.uploadErrorMessage =
          `${file.name}: File exceeds the 15 MB limit.`;

        continue;
      }


      // Empty file validation.
      if (file.size === 0) {

        this.uploadErrorMessage =
          `${file.name}: This file is empty.`;

        continue;
      }


      this.selectedFiles.push(file);
    }

    this.changeDetector.markForCheck();
  }


  // =========================================
  // REMOVE SELECTED FILE
  // =========================================

  removeFile(index: number): void {

    if (this.isUploading) {
      return;
    }

    this.selectedFiles.splice(index, 1);

    this.uploadErrorMessage = '';

    this.changeDetector.markForCheck();
  }


  // =========================================
  // FORMAT FILE SIZE
  // =========================================

  formatFileSize(size: number): string {

    if (size < 1024 * 1024) {

      return (size / 1024).toFixed(1) + ' KB';

    }

    return (size / (1024 * 1024)).toFixed(2) + ' MB';
  }


  // =========================================
  // SUBMIT DOCUMENTS
  // =========================================

  submitDocuments(): void {

    this.uploadErrorMessage = '';

    this.successMessage = '';

    if (this.isUploading) {
      return;
    }


    // Verify selected request.
    if (!this.selectedRequest) {

      this.uploadErrorMessage =
        'Please select a request first.';

      return;
    }


    // Verify request status.
    if (this.selectedRequest.status !== 'OPEN') {

      this.uploadErrorMessage =
        'This request is no longer accepting submissions.';

      return;
    }


    // Verify files.
    if (this.selectedFiles.length === 0) {

      this.uploadErrorMessage =
        'Please select at least one document.';

      return;
    }


    // Verify maximum file count.
    if (this.selectedFiles.length > this.maxFiles) {

      this.uploadErrorMessage =
        'You can upload a maximum of 20 files.';

      return;
    }


    // =====================================
    // CREATE MULTIPART FORM DATA
    // =====================================

    const formData = new FormData();

    for (const file of this.selectedFiles) {

      formData.append('files', file);

      formData.append('documentTypes', 'Other');

      formData.append(
        'descriptions',
        this.selectedRequest.title
      );
    }


    // Optional client note.
    formData.append(
      'submissionNote',
      this.submissionNote.trim()
    );


    // =====================================
    // START UPLOAD
    // =====================================

    const requestId = this.selectedRequest.id;

    const uploadUrl =
      `${this.apiUrl}/${requestId}/submit`;


    this.isUploading = true;

    this.uploadProgress = 0;

    this.uploadErrorMessage = '';

    this.successMessage = '';


    this.http.post<RequestSubmissionResponse[]>(
      uploadUrl,
      formData,
      {
        withCredentials: true,
        reportProgress: true,
        observe: 'events'
      }
    ).subscribe({

      next: (event) => {

        // Upload progress.
        if (event.type === HttpEventType.UploadProgress) {

          if (event.total) {

            this.uploadProgress = Math.round(
              (event.loaded / event.total) * 100
            );

          }

          this.changeDetector.markForCheck();
        }


        // Upload completed.
        if (event instanceof HttpResponse) {

          this.handleUploadSuccess(event);
        }

      },


      // Upload failed.
      error: (error: HttpErrorResponse) => {

        this.isUploading = false;

        this.uploadProgress = 0;

        this.uploadErrorMessage =
          error.error?.detail ||
          error.error?.message ||
          error.error?.error ||
          'Document submission failed. Please try again.';

        this.changeDetector.markForCheck();
      }

    });

  }


  // =========================================
  // HANDLE SUCCESSFUL SUBMISSION
  // =========================================

  private handleUploadSuccess(
    response: HttpResponse<RequestSubmissionResponse[]>
  ): void {

    const count = response.body?.length ?? 0;


    if (count === 0) {

      this.isUploading = false;

      this.uploadProgress = 0;

      this.uploadErrorMessage =
        'The server returned no submission records. Please verify the upload.';

      this.changeDetector.markForCheck();

      return;
    }


    this.isUploading = false;

    this.uploadProgress = 100;

    this.successMessage =
      `${count} document(s) submitted successfully.`;


    // Close popup and clear selected files.
    this.selectedRequest = null;

    this.selectedFiles = [];

    this.submissionNote = '';


    // Refresh request list to retrieve updated status.
    this.loadRequests();

    this.changeDetector.markForCheck();
  }

}
