import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideRouter } from "@angular/router";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";

import { UploadDocumentsComponent } from "./upload-documents.component";

describe("UploadDocumentsComponent", () => {
  let component: UploadDocumentsComponent;
  let fixture: ComponentFixture<UploadDocumentsComponent>;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UploadDocumentsComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(UploadDocumentsComponent);
    component = fixture.componentInstance;
    httpTestingController = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it("should create", () => {
    expect(component).toBeTruthy();
  });

  it("shows upload success as soon as the server responds", async () => {
    component.selectedDocumentType = "Bank Statement";
    component.reportingMonth = "2026-09";
    component.fileItems = [
      {
        file: new File(["statement"], "statement.pdf", {
          type: "application/pdf",
        }),
        status: "Ready",
        error: "",
      },
    ];

    fixture.detectChanges();
    component.uploadDocuments();

    httpTestingController
      .expectOne("http://localhost:8080/api/client/documents/upload")
      .flush([
        {
          documentId: 1,
          uploadBatchId: 10,
          originalFilename: "statement.pdf",
          documentType: "Bank Statement",
          status: "PENDING",
        },
      ]);

    await fixture.whenStable();
    fixture.detectChanges();

    const progressBar = fixture.nativeElement.querySelector(
      '[role="progressbar"]'
    ) as HTMLElement;

    expect(component.uploadComplete).toBe(true);
    expect(component.uploadProgress).toBe(100);
    expect(progressBar.getAttribute("aria-valuenow")).toBe("100");
    expect(progressBar.querySelector(".progress-fill")!.style.width).toBe(
      "100%"
    );

    const documentsButton = fixture.nativeElement.querySelector(
      'button[routerLink="/client/documents"]'
    ) as HTMLButtonElement;
    expect(documentsButton).toBeTruthy();
    expect(documentsButton.disabled).toBe(false);
  });
});
