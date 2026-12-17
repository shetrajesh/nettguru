import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";

import { DocumentsComponent } from "./documents.component";

describe("DocumentsComponent", () => {
  let component: DocumentsComponent;
  let fixture: ComponentFixture<DocumentsComponent>;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DocumentsComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(DocumentsComponent);
    component = fixture.componentInstance;
    httpTestingController = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    httpTestingController
      .expectOne("http://localhost:8080/api/client/documents")
      .flush([
        {
          documentId: 1,
          uploadBatchId: 10,
          originalFilename: "statement.pdf",
          documentType: "Bank Statement",
          documentDescription: null,
          reportingMonth: "2026-09",
          fileSize: 10,
          contentType: "application/pdf",
          status: "PENDING",
          rejectionReason: null,
          uploadedAt: "2026-09-10T12:00:00Z",
        },
      ]);
    await fixture.whenStable();
  });

  afterEach(() => {
    httpTestingController.verify();
    vi.restoreAllMocks();
  });

  it("should create", () => {
    expect(component).toBeTruthy();
  });

  it("requests a document preview after one click", () => {
    const close = vi.fn();
    const previewWindow = {
      opener: window,
      location: { href: "" },
      close,
    } as unknown as Window;
    vi.spyOn(window, "open").mockReturnValue(previewWindow);

    fixture.detectChanges();
    const viewButton = fixture.nativeElement.querySelector(
      ".action-cell .text-button"
    ) as HTMLButtonElement;
    viewButton.click();

    const request = httpTestingController.expectOne(
      "http://localhost:8080/api/client/documents/1/content"
    );
    expect(request.request.withCredentials).toBe(true);

    request.flush(
      { message: "Unable to load document" },
      { status: 500, statusText: "Server Error" }
    );

    expect(close).toHaveBeenCalled();
    expect(component.documentActionMessage).toContain("statement.pdf");
  });
});
