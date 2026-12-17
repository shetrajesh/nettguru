import { ComponentFixture, TestBed } from "@angular/core/testing";
import { of, Subject } from "rxjs";

import { QuestionsComponent } from "./questions.component";
import { ClientQuestion, QuestionsService } from "./questions.service";

describe("QuestionsComponent", () => {
  let component: QuestionsComponent;
  let fixture: ComponentFixture<QuestionsComponent>;
  let sentQuestion: Subject<ClientQuestion>;

  beforeEach(async () => {
    sentQuestion = new Subject<ClientQuestion>();

    await TestBed.configureTestingModule({
      imports: [QuestionsComponent],
      providers: [
        {
          provide: QuestionsService,
          useValue: {
            getClientQuestions: () => of([]),
            createClientMessage: () => sentQuestion.asObservable(),
            submitAnswer: () => of()
          }
        }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(QuestionsComponent);
    component = fixture.componentInstance;
    fixture.autoDetectChanges();
    await fixture.whenStable();
  });

  it("should create", () => {
    expect(component).toBeTruthy();
  });

  it("returns to the questions list after a message is sent", async () => {
    component.openNewQuestion();
    component.message = "I have a question";
    fixture.detectChanges();

    component.submitQuestion();
    sentQuestion.next({
      id: 1,
      clientId: 2,
      questionType: "CLIENT_MESSAGE",
      questionText: "I have a question",
      status: "OPEN",
      createdAt: "2026-11-12T10:00:00"
    });
    sentQuestion.complete();

    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector("form")).toBeNull();
    expect(fixture.nativeElement.textContent).toContain("I have a question");
  });
});
