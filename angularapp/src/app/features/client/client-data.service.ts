
import { Injectable } from '@angular/core';
import { BehaviorSubject, Observable } from 'rxjs';
import { Client } from '../../models/portal.models';

@Injectable({
  providedIn: 'root'
})
export class ClientDataService {

  private clientSubject = new BehaviorSubject<Client | null>(null);

  client$: Observable<Client | null> =
    this.clientSubject.asObservable();

  setClient(client: Client): void {
    this.clientSubject.next(client);
  }

  getClient(): Client | null {
    return this.clientSubject.value;
  }

  clearClient(): void {
    this.clientSubject.next(null);
  }
}
