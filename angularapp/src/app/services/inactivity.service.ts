
import { Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';

@Injectable({
  providedIn: 'root'
})
export class InactivityService {

  private readonly IDLE_TIMEOUT = 30 * 60 * 1000;
  private readonly WARNING_DURATION = 60;
  private readonly ACTIVITY_SYNC_INTERVAL = 60 * 1000;

  private readonly STORAGE_KEY = 'nettguru_last_activity';
  private readonly CHANNEL_NAME = 'nettguru_session_activity';

  readonly warningVisible = signal(false);
  readonly remainingSeconds = signal(this.WARNING_DURATION);

  private lastActivityAt = 0;
  private timer: ReturnType<typeof setInterval> | null = null;
  private lastBackendUpdate = 0;
  private started = false;
  private loggingOut = false;

  private channel: BroadcastChannel | null = null;

  private readonly activityEvents = [
    'mousedown',
    'keydown',
    'touchstart',
    'scroll',
    'click',
    'pointerdown'
  ];

  private readonly handleUserActivity = () => {
    this.recordUserActivity(true);
  };

  private readonly handleStorageChange = (event: StorageEvent) => {
    if (event.key === this.STORAGE_KEY && event.newValue) {
      const timestamp = Number(event.newValue);

      if (Number.isFinite(timestamp) && timestamp > this.lastActivityAt) {
        this.applyActivity(timestamp, false);
      }
    }
  };

  constructor(
    private authService: AuthService,
    private router: Router
  ) {}

  /**
   * Start inactivity tracking after authentication.
   */
  start(): void {
    if (this.started || this.loggingOut) {
      return;
    }

    this.started = true;

    const storedActivity = Number(
      localStorage.getItem(this.STORAGE_KEY)
    );

    const now = Date.now();

    this.lastActivityAt =
      Number.isFinite(storedActivity) &&
      storedActivity > 0 &&
      now - storedActivity < this.IDLE_TIMEOUT
        ? storedActivity
        : now;

    this.attachActivityListeners();
    this.initializeCrossTabSync();

    this.authService.recordActivity().subscribe({
      next: () => {
        this.lastBackendUpdate = Date.now();
      },
      error: () => {
        // The next authenticated activity will retry the update.
      }
    });

    this.timer = setInterval(() => {
      this.checkInactivity();
    }, 1000);
  }

  /**
   * Stop inactivity tracking.
   */
  stop(): void {
    this.started = false;

    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }

    this.detachActivityListeners();

    window.removeEventListener(
      'storage',
      this.handleStorageChange
    );

    if (this.channel) {
      this.channel.close();
      this.channel = null;
    }

    this.warningVisible.set(false);
  }

  /**
   * Attach browser activity listeners.
   */
  private attachActivityListeners(): void {
    this.activityEvents.forEach(eventName => {
      document.addEventListener(
        eventName,
        this.handleUserActivity,
        { passive: true }
      );
    });
  }

  /**
   * Remove browser activity listeners.
   */
  private detachActivityListeners(): void {
    this.activityEvents.forEach(eventName => {
      document.removeEventListener(
        eventName,
        this.handleUserActivity
      );
    });
  }

  /**
   * Initialize cross-tab activity synchronization.
   */
  private initializeCrossTabSync(): void {
    window.addEventListener(
      'storage',
      this.handleStorageChange
    );

    if ('BroadcastChannel' in window) {
      this.channel = new BroadcastChannel(
        this.CHANNEL_NAME
      );

      this.channel.onmessage = event => {
        const message = event.data;

        if (message?.type === 'activity') {
          this.applyActivity(message.timestamp, false);
        }

        if (message?.type === 'logout') {
          this.stop();
          window.location.reload();
        }
      };
    }
  }

  /**
   * Record meaningful activity in the current tab.
   */
  private recordUserActivity(broadcast: boolean): void {
    if (!this.started || this.loggingOut) {
      return;
    }

    const timestamp = Date.now();

    this.applyActivity(timestamp, broadcast);
  }

  /**
   * Apply activity locally and synchronize with other tabs.
   */
  private applyActivity(
    timestamp: number,
    broadcast: boolean
  ): void {
    if (!this.started || this.loggingOut) {
      return;
    }

    if (timestamp <= this.lastActivityAt) {
      return;
    }

    this.lastActivityAt = timestamp;

    localStorage.setItem(
      this.STORAGE_KEY,
      String(timestamp)
    );

    this.warningVisible.set(false);
    this.remainingSeconds.set(this.WARNING_DURATION);

    if (broadcast && this.channel) {
      this.channel.postMessage({
        type: 'activity',
        timestamp
      });
    }

    this.updateBackendActivity();
  }

  /**
   * Send activity to the backend, with a 60-second throttle.
   */
  private updateBackendActivity(): void {
    const now = Date.now();

    if (
      now - this.lastBackendUpdate <
      this.ACTIVITY_SYNC_INTERVAL
    ) {
      return;
    }

    this.lastBackendUpdate = now;

    this.authService.recordActivity().subscribe({
      error: () => {
        // Do not interrupt the user.
        // Backend session validation remains authoritative.
      }
    });
  }

  /**
   * Check whether the user has been inactive for 30 minutes.
   */
  private checkInactivity(): void {
    if (!this.started || this.loggingOut) {
      return;
    }

    const elapsed = Date.now() - this.lastActivityAt;

    if (elapsed >= this.IDLE_TIMEOUT) {
      const elapsedAfterTimeout =
        elapsed - this.IDLE_TIMEOUT;

      const remaining = Math.max(
        0,
        this.WARNING_DURATION -
          Math.floor(elapsedAfterTimeout / 1000)
      );

      this.warningVisible.set(true);
      this.remainingSeconds.set(remaining);

      if (remaining <= 0) {
        this.logout();
      }

      return;
    }

    this.warningVisible.set(false);
    this.remainingSeconds.set(this.WARNING_DURATION);
  }

  /**
   * User chooses to stay logged in.
   */
  stayLoggedIn(): void {
    this.recordUserActivity(true);
  }

  /**
   * Log out when the user chooses Log Out or the countdown expires.
   */
  logout(): void {
    if (this.loggingOut) {
      return;
    }

    this.loggingOut = true;

    if (this.channel) {
      this.channel.postMessage({
        type: 'logout'
      });
    }

    localStorage.removeItem(this.STORAGE_KEY);

    this.stop();

    this.authService.logout().subscribe({
      next: () => {
        this.router.navigate(['/']);
      },
      error: () => {
        // Even if the server request fails, return to the app entry route.
        this.router.navigate(['/']);
      }
    });
  }
}
