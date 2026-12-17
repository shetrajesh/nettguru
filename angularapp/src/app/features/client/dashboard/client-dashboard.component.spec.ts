import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";

import { ClientDashboardComponent } from "./client-dashboard.component";

describe("ClientDashboardComponent", () => {
  let component: ClientDashboardComponent;
  let fixture: ComponentFixture<ClientDashboardComponent>;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ClientDashboardComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(ClientDashboardComponent);
    component = fixture.componentInstance;
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it("should create", () => {
    expect(component).toBeTruthy();
  });

  it("updates the progress tracker after loading an uploaded batch", async () => {
    fixture.detectChanges();

    httpTestingController
      .expectOne("http://localhost:8080/api/client/documents")
      .flush([
        {
          documentId: 1,
          uploadBatchId: 10,
          originalFilename: "statement.pdf",
          documentType: "Bank Statement",
          status: "PENDING",
          reportingMonth: "2026-09",
          uploadedAt: "2026-09-10T12:00:00Z",
        },
      ]);

    await fixture.whenStable();
    fixture.detectChanges();

    expect(component.currentProgressStep).toBe(1);
    expect(component.reportingMonth).toBe("September");
    expect(fixture.nativeElement.textContent).toContain(
      "Documents received and waiting for our team to begin work."
    );
    expect(fixture.nativeElement.textContent).toContain("statement.pdf");
  });
});
