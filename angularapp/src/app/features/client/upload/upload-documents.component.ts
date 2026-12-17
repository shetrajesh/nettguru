
import { ChangeDetectorRef, Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  HttpClient,
  HttpErrorResponse,
  HttpEventType,
  HttpResponse
} from '@angular/common/http';

interface UploadFileItem {
  file: File;
  status: 'Ready' | 'Not accepted';
  error: string;
}

interface DocumentUploadResponse {
  documentId: number;
  uploadBatchId: number;
  originalFilename: string;
  documentType: string;
  status: string;
}

@Component({
  selector: 'app-upload-documents',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './upload-documents.component.html',
  styleUrl: './upload-documents.component.css'
})
export class UploadDocumentsComponent {

  private readonly apiUrl =
    'http://localhost:8080/api/client/documents/upload';

  constructor(
    private http: HttpClient,
    private changeDetector: ChangeDetectorRef
  ) {}

  selectedDocumentType = '';
  reportingMonth = '';
  noteForTeam = '';
  otherDescription = '';

  reportingMonthOptions = this.generateMonthOptions();

  fileItems: UploadFileItem[] = [];

  isDragging = false;
  isUploading = false;
  uploadProgress = 0;

  uploadComplete = false;
  uploadedCount = 0;

  successMessage = '';
  errorMessage = '';

  readonly maxFileSize = 15 * 1024 * 1024;
  readonly maxFiles = 20;

  readonly allowedExtensions = [
    'pdf', 'jpg', 'jpeg', 'png', 'csv', 'xls', 'xlsx'
  ];

  get readyFiles(): UploadFileItem[] {
    return this.fileItems.filter(
      item => item.status === 'Ready'
    );
  }

  get readyCount(): number {
    return this.readyFiles.length;
  }

  get rejectedCount(): number {
    return this.fileItems.filter(
      item => item.status === 'Not accepted'
    ).length;
  }

  generateMonthOptions(): { value: string; label: string }[] {
    const options: { value: string; label: string }[] = [];
    const currentDate = new Date();

    for (let i = 0; i < 24; i++) {
      const date = new Date(
        currentDate.getFullYear(),
        currentDate.getMonth() - i,
        1
      );

      const value = `${date.getFullYear()}-${String(
        date.getMonth() + 1
      ).padStart(2, '0')}`;

      const label = date.toLocaleDateString('en-US', {
        month: 'long',
        year: 'numeric'
      });

      options.push({ value, label });
    }

    return options;
  }

  onFilesSelected(event: Event): void {
    const input = event.target as HTMLInputElement;

    if (input.files) {
      this.addFiles(Array.from(input.files));
    }

    input.value = '';
  }

  addFiles(files: File[]): void {
    if (this.isUploading || this.uploadComplete) {
      return;
    }

    this.errorMessage = '';
    this.successMessage = '';

    for (const file of files) {

      const alreadyAdded = this.fileItems.some(
        item =>
          item.file.name === file.name &&
          item.file.size === file.size &&
          item.file.lastModified === file.lastModified
      );

      if (alreadyAdded) {
        continue;
      }

      if (this.fileItems.length >= this.maxFiles) {
        this.errorMessage =
          'You can select a maximum of 20 files per batch.';
        break;
      }

      const extension = file.name.split('.').pop()?.toLowerCase();

      let error = '';

      if (!extension || !this.allowedExtensions.includes(extension)) {
        error = 'This file type is not accepted.';
      } else if (file.size > this.maxFileSize) {
        error = 'This file exceeds the 15 MB limit.';
      } else if (file.size === 0) {
        error = 'This file is empty.';
      }

      this.fileItems.push({
        file,
        status: error ? 'Not accepted' : 'Ready',
        error
      });
    }
  }

  onDragOver(event: DragEvent): void {
    event.preventDefault();
    this.isDragging = true;
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    this.isDragging = false;
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.isDragging = false;

    if (event.dataTransfer?.files) {
      this.addFiles(Array.from(event.dataTransfer.files));
    }
  }

  removeFile(index: number): void {
    if (this.isUploading) {
      return;
    }

    this.fileItems.splice(index, 1);
    this.errorMessage = '';
  }

  formatFileSize(size: number): string {
    if (size < 1024 * 1024) {
      return (size / 1024).toFixed(1) + ' KB';
    }

    return (size / (1024 * 1024)).toFixed(2) + ' MB';
  }

  uploadDocuments(): void {

    this.errorMessage = '';
    this.successMessage = '';

    if (this.isUploading) {
      return;
    }

    if (!this.selectedDocumentType || !this.reportingMonth) {
      this.errorMessage =
        'Please select a document type and reporting month.';
      return;
    }

    if (this.readyCount === 0) {
      this.errorMessage =
        'Please select at least one accepted document.';
      return;
    }

    if (
      this.selectedDocumentType === 'Other' &&
      !this.otherDescription.trim()
    ) {
      this.errorMessage =
        'Please provide a description for Other documents.';
      return;
    }

    const formData = new FormData();

    formData.append('reportingMonth', this.reportingMonth);
    formData.append('noteForTeam', this.noteForTeam);

    for (const item of this.readyFiles) {

      formData.append('files', item.file);

      formData.append(
        'documentTypes',
        this.selectedDocumentType
      );

      formData.append(
        'descriptions',
        this.selectedDocumentType === 'Other'
          ? this.otherDescription.trim()
          : ''
      );
    }

    this.isUploading = true;
    this.uploadProgress = 0;

    this.http.post<DocumentUploadResponse[]>(
      this.apiUrl,
      formData,
      {
        withCredentials: true,
        reportProgress: true,
        observe: 'events'
      }
    ).subscribe({

      next: (event) => {

        if (event.type === HttpEventType.UploadProgress) {
          if (event.total) {
            this.uploadProgress = Math.round(
              (event.loaded / event.total) * 100
            );
          }
          this.changeDetector.markForCheck();
        }

        if (event instanceof HttpResponse) {
          this.handleUploadSuccess(event);
        }
      },

      error: (error: HttpErrorResponse) => {
        this.isUploading = false;
        this.uploadProgress = 0;

        this.errorMessage =
          error.error?.detail ||
          error.error?.message ||
          error.error?.error ||
          'Document upload failed. Please try again.';
        this.changeDetector.markForCheck();
      }

    });
  }

  private handleUploadSuccess(
    response: HttpResponse<DocumentUploadResponse[]>
  ): void {

    const count = response.body?.length ?? 0;

    if (count === 0) {
      this.isUploading = false;
      this.uploadProgress = 0;
      this.errorMessage =
        'The server returned no uploaded documents. Please verify your documents.';
      return;
    }

    this.isUploading = false;
    this.uploadProgress = 100;
    this.uploadedCount = count;
    this.uploadComplete = true;

    this.successMessage =
      `${count} document(s) received successfully.`;
    this.changeDetector.markForCheck();
  }

  sendMoreFiles(): void {
    this.fileItems = [];
    this.noteForTeam = '';
    this.otherDescription = '';

    this.uploadComplete = false;
    this.uploadedCount = 0;
    this.uploadProgress = 0;

    this.successMessage = '';
    this.errorMessage = '';
  }
}
