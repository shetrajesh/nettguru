import { ComponentFixture, TestBed } from "@angular/core/testing";
import { provideHttpClient } from "@angular/common/http";
import {
  HttpTestingController,
  provideHttpClientTesting,
} from "@angular/common/http/testing";

import { RequestsComponent } from "./requests.component";

describe("RequestsComponent", () => {
  let component: RequestsComponent;
  let fixture: ComponentFixture<RequestsComponent>;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RequestsComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(RequestsComponent);
    component = fixture.componentInstance;
    httpTestingController = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it("loads requests and clears the loading state after one response", async () => {
    expect(component).toBeTruthy();
    expect(component.isLoading).toBe(true);

    httpTestingController
      .expectOne("http://localhost:8080/api/client/requests")
      .flush([
        {
          id: 1,
          title: "Bank statement",
          reportingMonth: "2026-09",
          dueDate: "2026-10-15",
          status: "OPEN",
          overdue: false,
        },
      ]);

    await fixture.whenStable();

    expect(component.isLoading).toBe(false);
    expect(component.requests).toHaveLength(1);
    expect(fixture.nativeElement.textContent).toContain("Bank statement");
    expect(fixture.nativeElement.textContent).not.toContain("Loading requests...");
  });
});
