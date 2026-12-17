
import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import {
  QuestionsService,
  ClientQuestion as ApiQuestion
} from './questions.service';

interface ClientQuestion {
  id: number;
  subject: string;
  message: string;
  category: string;
  status: 'OPEN' | 'ANSWERED' | 'CLOSED';
  rawStatus: string;
  questionType: string;
  createdAt: string;
  response?: string;
  respondedAt?: string;

  transactionName?: string;
  transactionDate?: string;
  amount?: number;
  accountName?: string;

  selectedAnswer?: string;
  additionalDetails?: string;
  teamResponse?: string;
}

@Component({
  selector: 'app-questions',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './questions.component.html',
  styleUrl: './questions.component.css'
})
export class QuestionsComponent implements OnInit {

  questions: ClientQuestion[] = [];

  subject = '';
  message = '';
  category = 'General';

  selectedQuestion: ClientQuestion | null = null;

  showForm = false;
  searchTerm = '';
  selectedFilter = 'ALL';

  loading = false;
  submitting = false;
  errorMessage = '';

  selectedAnswer = '';
  additionalDetails = '';

  // Question selected from the Dashboard
  highlightedQuestionId: number | null = null;
  private pendingQuestionId: number | null = null;

  readonly answerOptions: string[] = [
    'Equipment or supplies',
    'Inventory for resale',
    'Repairs and maintenance',
    'Meals or entertainment',
    'Personal (not business)',
    'Something else'
  ];

  constructor(
    private questionsService: QuestionsService,
    private changeDetector: ChangeDetectorRef,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.route.queryParamMap.subscribe(params => {
      const questionId = Number(params.get('questionId'));

      this.pendingQuestionId =
        Number.isInteger(questionId) && questionId > 0
          ? questionId
          : null;

      if (this.pendingQuestionId && this.questions.length > 0) {
        this.openDashboardQuestion();
      }
    });

    this.loadQuestions();
  }

  get filteredQuestions(): ClientQuestion[] {
    return this.questions.filter(question => {
      const search = this.searchTerm.toLowerCase();

      const matchesSearch =
        question.subject.toLowerCase().includes(search) ||
        question.message.toLowerCase().includes(search) ||
        (question.transactionName || '').toLowerCase().includes(search);

      const matchesFilter =
        this.selectedFilter === 'ALL' ||
        question.status === this.selectedFilter;

      return matchesSearch && matchesFilter;
    });
  }

  get openCount(): number {
    return this.questions.filter(q => q.status === 'OPEN').length;
  }

  get answeredCount(): number {
    return this.questions.filter(q => q.status === 'ANSWERED').length;
  }

  loadQuestions(): void {
    this.loading = true;
    this.errorMessage = '';

    this.questionsService.getClientQuestions().subscribe({
      next: (apiQuestions) => {
        this.questions = apiQuestions.map(question =>
          this.mapQuestion(question)
        );

        if (this.selectedQuestion) {
          this.selectedQuestion =
            this.questions.find(q => q.id === this.selectedQuestion?.id) ?? null;
        }

        this.loading = false;

        if (this.pendingQuestionId) {
          this.openDashboardQuestion();
        }

        this.changeDetector.markForCheck();
      },
      error: (error) => {
        console.error('Error loading questions:', error);
        this.errorMessage =
          error.error?.message || 'Unable to load questions. Please try again.';
        this.loading = false;
        this.changeDetector.markForCheck();
      }
    });
  }

  private openDashboardQuestion(): void {
    if (!this.pendingQuestionId) {
      return;
    }

    const question = this.questions.find(
      q => q.id === this.pendingQuestionId
    );

    if (question) {
      this.viewQuestion(question);
      this.highlightedQuestionId = question.id;
    } else {
      console.warn(
        'Dashboard question was not found:',
        this.pendingQuestionId
      );
    }

    this.changeDetector.markForCheck();
  }

  private mapQuestion(question: ApiQuestion): ClientQuestion {
    const isClientMessage = question.questionType === 'CLIENT_MESSAGE';

    const isAnswered =
      question.status === 'ANSWERED' ||
      question.status === 'RESPONDED';

    return {
      id: question.id,
      subject: isClientMessage
        ? 'Message to team'
        : question.transactionName || 'Transaction question',

      message: question.questionText,
      category: question.questionType,
      status: isAnswered ? 'ANSWERED' : 'OPEN',
      rawStatus: question.status,
      questionType: question.questionType,

      createdAt: question.createdAt,

      response: question.teamResponse,
      teamResponse: question.teamResponse,
      respondedAt: question.respondedAt,

      transactionName: question.transactionName,
      transactionDate: question.transactionDate,
      amount: question.amount,
      accountName: question.accountName,

      selectedAnswer: question.selectedAnswer,
      additionalDetails: question.additionalDetails
    };
  }

  openNewQuestion(): void {
    this.showForm = true;
    this.selectedQuestion = null;
    this.errorMessage = '';
  }

  cancelForm(): void {
    this.showForm = false;
    this.subject = '';
    this.message = '';
    this.category = 'General';
    this.errorMessage = '';
  }

  submitQuestion(): void {
    if (!this.message.trim() || this.submitting) {
      return;
    }

    if (this.message.trim().length > 1000) {
      this.errorMessage = 'Your message cannot exceed 1000 characters.';
      return;
    }

    this.submitting = true;
    this.errorMessage = '';

    this.questionsService.createClientMessage({
      message: this.message.trim()
    }).subscribe({
      next: (apiQuestion) => {
        this.questions.unshift(this.mapQuestion(apiQuestion));
        this.submitting = false;
        this.cancelForm();
        this.changeDetector.markForCheck();
      },
      error: (error) => {
        console.error('Error submitting message:', error);
        this.errorMessage =
          error.error?.message || 'Unable to send your message. Please try again.';
        this.submitting = false;
        this.changeDetector.markForCheck();
      }
    });
  }

  submitAnswer(): void {
    if (!this.selectedQuestion || !this.selectedAnswer || this.submitting) {
      return;
    }

    if (this.additionalDetails.length > 1000) {
      this.errorMessage = 'Additional details cannot exceed 1000 characters.';
      return;
    }

    this.submitting = true;
    this.errorMessage = '';

    this.questionsService.submitAnswer(
      this.selectedQuestion.id,
      {
        selectedAnswer: this.selectedAnswer,
        additionalDetails: this.additionalDetails.trim()
      }
    ).subscribe({
      next: (apiQuestion) => {
        const updatedQuestion = this.mapQuestion(apiQuestion);

        const index = this.questions.findIndex(
          question => question.id === updatedQuestion.id
        );

        if (index !== -1) {
          this.questions[index] = updatedQuestion;
        }

        this.selectedQuestion = updatedQuestion;
        this.selectedAnswer = '';
        this.additionalDetails = '';
        this.submitting = false;
        this.changeDetector.markForCheck();
      },
      error: (error) => {
        console.error('Error submitting answer:', error);
        this.errorMessage =
          error.error?.message || 'Unable to submit your answer. Please try again.';
        this.submitting = false;
        this.changeDetector.markForCheck();
      }
    });
  }

  viewQuestion(question: ClientQuestion): void {
    this.selectedQuestion = question;
    this.selectedAnswer = question.selectedAnswer || '';
    this.additionalDetails = question.additionalDetails || '';
    this.showForm = false;
    this.errorMessage = '';
  }

  closeDetails(): void {
    this.selectedQuestion = null;
    this.selectedAnswer = '';
    this.additionalDetails = '';
    this.errorMessage = '';
    this.highlightedQuestionId = null;
  }
}
