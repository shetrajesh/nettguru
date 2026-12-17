
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface ClientQuestion {
  id: number;
  clientId: number;
  clientName?: string;
  questionType: string;

  transactionName?: string;
  transactionDate?: string;
  amount?: number;
  accountName?: string;

  questionText: string;
  status: string;

  assignedToId?: number;
  assignedToName?: string;

  selectedAnswer?: string;
  additionalDetails?: string;
  answeredAt?: string;

  teamResponse?: string;
  respondedAt?: string;
  createdAt: string;
}

export interface CreateClientMessageRequest {
  message: string;
}

export interface SubmitQuestionAnswerRequest {
  selectedAnswer: string;
  additionalDetails?: string;
}

@Injectable({
  providedIn: 'root'
})
export class QuestionsService {
  private readonly apiUrl = 'http://localhost:8080/api';

  constructor(private http: HttpClient) {}

  // Get all questions and messages belonging to the logged-in client.
  getClientQuestions(): Observable<ClientQuestion[]> {
    return this.http.get<ClientQuestion[]>(
      `${this.apiUrl}/client/questions`
    );
  }

  // Send a new message to the team.
  createClientMessage(
    request: CreateClientMessageRequest
  ): Observable<ClientQuestion> {
    return this.http.post<ClientQuestion>(
      `${this.apiUrl}/client/questions/message`,
      request
    );
  }

  // Submit an answer to a transaction question.
  submitAnswer(
    questionId: number,
    request: SubmitQuestionAnswerRequest
  ): Observable<ClientQuestion> {
    return this.http.post<ClientQuestion>(
      `${this.apiUrl}/client/questions/${questionId}/answer`,
      request
    );
  }
}
