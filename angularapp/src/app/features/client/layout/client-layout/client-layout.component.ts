
import { CommonModule } from '@angular/common';
import {
  ChangeDetectorRef,
  Component,
  OnDestroy,
  OnInit
} from '@angular/core';

import { Router, RouterOutlet } from '@angular/router';
import { Subscription, timer } from 'rxjs';

import { ClientSidebarComponent } from '../client-sidebar/client-sidebar.component';
import { AuthService } from '../../../../services/auth.service';
import {
  PortalApiService,
  ClientNotification
} from '../../../../services/portal-api.service';

import { ClientDataService } from '../../client-data.service';
import { Client } from '../../../../models/portal.models';

@Component({
  selector: 'app-client-layout',
  standalone: true,
  templateUrl: './client-layout.component.html',
  styleUrl: './client-layout.component.css',
  imports: [
    CommonModule,
    ClientSidebarComponent,
    RouterOutlet
  ]
})
export class ClientLayoutComponent implements OnInit, OnDestroy {

  clientName = 'Client';
  businessName = 'Business Name';
  accountStatus = 'Not specified';

  notificationCount = 0;
  notifications: ClientNotification[] = [];

  showNotifications = false;
  notificationsLoading = false;
  notificationError = false;

  private notificationSubscription?: Subscription;

  constructor(
    private authService: AuthService,
    private portalApi: PortalApiService,
    private clientDataService: ClientDataService,
    private router: Router,
    private changeDetector: ChangeDetectorRef
  ) {}

  ngOnInit(): void {

    this.authService.getCurrentUser().subscribe({
      next: (user) => {

        this.portalApi.getClients().subscribe({
          next: (clients: Client[]) => {

            const client = clients.find(
              item =>
                item.email.trim().toLowerCase() ===
                user.email.trim().toLowerCase()
            );

            if (client) {

              this.clientDataService.setClient(client);

              this.clientName =
                `${client.firstName || ''} ${client.lastName || ''}`.trim();

              this.businessName =
                client.displayName ||
                client.legalName ||
                'Business Name';

              this.accountStatus =
                client.status || 'Not specified';

              this.changeDetector.markForCheck();

            } else {
              console.warn(
                'No client record found for the logged-in email.'
              );
            }
          },

          error: (error) => {
            console.error('Failed to load client details:', error);
            this.changeDetector.markForCheck();
          }
        });

        // Refresh notifications immediately and every 30 seconds.
        this.notificationSubscription = timer(0, 30000).subscribe(() => {
          this.loadNotifications();
        });
      },

      error: (error) => {
        console.error('Failed to retrieve logged-in user:', error);
        this.router.navigate(['/admin-login']);
      }
    });
  }

  ngOnDestroy(): void {
    this.notificationSubscription?.unsubscribe();
  }

  // Load notifications and unread count from backend.
  loadNotifications(): void {

    this.notificationsLoading = true;

    this.portalApi.getClientNotifications().subscribe({
      next: (notifications) => {

        this.notifications = notifications;

        this.notificationsLoading = false;
        this.notificationError = false;

        this.changeDetector.markForCheck();
      },

      error: (error) => {

        console.error('Failed to load notifications:', error);

        this.notificationsLoading = false;
        this.notificationError = true;

        this.changeDetector.markForCheck();
      }
    });

    this.portalApi.getUnreadNotificationCount().subscribe({
      next: (count) => {

        this.notificationCount = count;

        this.changeDetector.markForCheck();
      },

      error: (error) => {
        console.error('Failed to load unread notification count:', error);
      }
    });
  }

  // Open or close the notification dropdown.
  toggleNotifications(): void {

    this.showNotifications = !this.showNotifications;

    if (this.showNotifications) {
      this.loadNotifications();
    }
  }

  // Close the notification dropdown.
  closeNotifications(): void {
    this.showNotifications = false;
  }

  // Handle notification click, mark it as read and navigate.
  onNotificationClick(notification: ClientNotification): void {

    if (notification.read) {
      this.navigateToNotification(notification);
      return;
    }

    this.portalApi.markNotificationAsRead(notification.id).subscribe({

      next: () => {

        notification.read = true;
        notification.readAt = new Date().toISOString();

        this.notificationCount = Math.max(
          0,
          this.notificationCount - 1
        );

        this.changeDetector.markForCheck();

        this.navigateToNotification(notification);
      },

      error: (error) => {

        console.error('Failed to mark notification as read:', error);

        // Still allow the client to open the relevant page.
        this.navigateToNotification(notification);
      }
    });
  }

  // Navigate according to the notification type.
  private navigateToNotification(
    notification: ClientNotification
  ): void {

    this.showNotifications = false;

    switch (notification.notificationType) {

      case 'QUESTION_ASKED':
        this.router.navigate(['/client/questions']);
        break;

      case 'REPORT_READY':

        if (notification.referenceId != null) {
          this.router.navigate([
            '/client/reports',
            notification.referenceId
          ]);
        } else {
          this.router.navigate(['/client/reports']);
        }

        break;

      case 'DOCUMENT_REQUEST':
      case 'DOCUMENT_CORRECTION':
        this.router.navigate(['/client/requests']);
        break;

      default:
        console.warn(
          'Unknown notification type:',
          notification.notificationType
        );
        break;
    }

    this.changeDetector.markForCheck();
  }
}
