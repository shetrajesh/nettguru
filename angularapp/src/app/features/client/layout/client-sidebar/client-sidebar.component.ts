
import { Component } from '@angular/core';
import { Input } from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  RouterLink,
  RouterLinkActive,
  Router
} from '@angular/router';

import { AuthService } from '../../../../services/auth.service';
import { PortalBrandComponent } from '../../../../shared/portal-brand/portal-brand.component';

@Component({
  selector: 'app-client-sidebar',
  standalone: true,
  imports: [
    CommonModule,
    RouterLink,
    RouterLinkActive,
    PortalBrandComponent
  ],
  templateUrl: './client-sidebar.component.html',
  styleUrl: './client-sidebar.component.css'
})


export class ClientSidebarComponent {
@Input() clientName = 'Client';
@Input() businessName = 'Business Name';
  constructor(
    private router: Router,
    private authService: AuthService
  ) {}

  navigation = [
    { label: 'Home', route: '/client/dashboard' },
    { label: 'Upload documents', route: '/client/upload' },
    { label: 'Requests', route: '/client/requests' },
    { label: 'My documents', route: '/client/documents' },
    { label: 'Questions', route: '/client/questions' },
    { label: 'Reports', route: '/client/reports' },
    { label: 'Account', route: '/client/account' }
  ];

  signOut(): void {
    this.authService.logout().subscribe({
      next: () => {
        this.router.navigate(['/admin-login']);
      },
      error: (error) => {
        console.error('Client logout failed:', error);
        this.router.navigate(['/admin-login']);
      }
    });
  }
}
