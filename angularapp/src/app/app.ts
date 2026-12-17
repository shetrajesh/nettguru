
import { Component, OnDestroy, OnInit, signal } from '@angular/core';
import { Router, RouterOutlet, NavigationEnd } from '@angular/router';
import { filter, Subscription } from 'rxjs';

import { AuthService } from './services/auth.service';
import { InactivityService } from './services/inactivity.service';

@Component({
  imports: [RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App implements OnInit, OnDestroy {

  protected readonly title = signal('temp-angular');

  // Accessible to the HTML template.
  protected readonly inactivity: InactivityService;

  private subscriptions = new Subscription();

  constructor(
    private authService: AuthService,
    inactivityService: InactivityService,
    private router: Router
  ) {
    this.inactivity = inactivityService;
  }

  ngOnInit(): void {
    // Check the existing session when the application starts.
    this.checkAuthentication();

    // Check again after navigation, so a login completed
    // without refreshing the page can start inactivity tracking.
    const navigationSubscription = this.router.events
      .pipe(filter(event => event instanceof NavigationEnd))
      .subscribe(() => {
        this.checkAuthentication();
      });

    this.subscriptions.add(navigationSubscription);
  }

  private checkAuthentication(): void {
    this.authService.getCurrentUser().subscribe({
      next: () => {
        this.inactivity.start();
      },
      error: () => {
        this.inactivity.stop();
      }
    });
  }

  stayLoggedIn(): void {
    this.inactivity.stayLoggedIn();
  }

  logout(): void {
    this.inactivity.logout();
  }

  ngOnDestroy(): void {
    this.subscriptions.unsubscribe();
    this.inactivity.stop();
  }
}
