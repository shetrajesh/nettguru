
import { Routes } from '@angular/router';

import { HomeComponent } from './pages/home/home.component';
import { ViewClientsComponent } from './pages/view-clients/view-clients.component';
import { AddClientComponent } from './pages/add-client/add-client.component';
import { ViewTeamComponent } from './pages/view-team/view-team.component';
import { AddTeamComponent } from './pages/add-team/add-team.component';
import { AdminLoginComponent } from './pages/admin-login/admin-login';
import { DashboardComponent } from './pages/dashboard/dashboard.component';
import { EditClientComponent } from './pages/edit-client/edit-client.component';
import { EditTeamComponent } from './pages/edit-team/edit-team.component';
import { authGuard } from './guards/auth-guard';
import { AcceptInvitationComponent } from './pages/accept-invitation/accept-invitation.component';
import { TeamDashboardComponent } from './pages/team-dashboard/team-dashboard.component';

import { ClientDashboardComponent } from './features/client/dashboard/client-dashboard.component';
import { ClientLayoutComponent } from './features/client/layout/client-layout/client-layout.component';
import { UploadDocumentsComponent } from './features/client/upload/upload-documents.component';
import { DocumentsComponent } from './features/client/documents/documents.component';
import { RequestsComponent } from './features/client/requests/requests.component';
import { QuestionsComponent } from './features/client/questions/questions.component';
import { ReportsComponent } from './features/client/reports/reports.component';
import { ReportDetailsComponent } from './features/client/reports/report-details/report-details.component';
import { AccountComponent } from './features/client/account/account.component';
import { ChangePasswordComponent } from './features/client/account/change-password/change-password.component';
import { SecondStepComponent } from './features/client/account/second-step/second-step.component';
import { RememberedDevicesComponent } from './features/client/account/remember-devices/remember-devices.component';

import { AssociateDashboard } from './features/associate/dashboard/associate-dashboard.component';
import { ReviewerDashboardComponent } from './features/reviewer/dashboard/reviewer-dashboard.component';

export const routes: Routes = [

  // Public website
  {
    path: '',
    redirectTo: 'home',
    pathMatch: 'full'
  },
  {
    path: 'home',
    component: HomeComponent
  },
  {
    path: 'login',
    redirectTo: 'admin-login',
    pathMatch: 'full'
  },

  // Public login
  {
    path: 'admin-login',
    component: AdminLoginComponent
  },

  // Protected admin pages
  {
    path: 'admin/clients/invite',
    component: AddClientComponent,
    canActivate: [authGuard]
  },
  {
    path: 'admin/clients',
    component: ViewClientsComponent,
    pathMatch: 'full',
    canActivate: [authGuard]
  },
  {
    path: 'admin/team/invite',
    component: AddTeamComponent,
    canActivate: [authGuard]
  },
  {
    path: 'admin/team',
    component: ViewTeamComponent,
    pathMatch: 'full',
    canActivate: [authGuard]
  },
  {
    path: 'admin/dashboard',
    component: DashboardComponent,
    pathMatch: 'full',
    canActivate: [authGuard],
    data: { role: 'ADMIN' }
  },
  {
    path: 'admin/clients/edit/:id',
    component: EditClientComponent,
    canActivate: [authGuard]
  },
  {
    path: 'admin/team/edit/:id',
    component: EditTeamComponent,
    canActivate: [authGuard]
  },

  // Invitation acceptance
  {
    path: 'accept-invitation',
    component: AcceptInvitationComponent
  },

  // Team Dashboard
  {
    path: 'team/dashboard',
    component: TeamDashboardComponent,
    canActivate: [authGuard],
    pathMatch: 'full',
    data: { role: 'TEAM' }
  },

  // Associate Dashboard
  {
    path: 'associate/dashboard',
    component: AssociateDashboard,
    canActivate: [authGuard],
    pathMatch: 'full',
    data: { role: 'ASSOCIATE' }
  },

  // Reviewer Dashboard
  {
    path: 'reviewer/dashboard',
    component: ReviewerDashboardComponent,
    canActivate: [authGuard],
    pathMatch: 'full',
    data: { role: 'REVIEWER' }
  },

  // Client Portal
  {
    path: 'client',
    component: ClientLayoutComponent,
    canActivate: [authGuard],
    data: { role: 'CLIENT' },
    children: [
      {
        path: 'dashboard',
        component: ClientDashboardComponent
      },
      {
        path: 'upload',
        component: UploadDocumentsComponent
      },
      {
        path: 'documents',
        component: DocumentsComponent
      },
      {
        path: 'requests',
        component: RequestsComponent
      },
      {
        path: 'questions',
        component: QuestionsComponent
      },
      {
        path: 'reports/:id',
        component: ReportDetailsComponent
      },
      {
        path: 'reports',
        component: ReportsComponent
      },
      {
        path: 'account',
        component: AccountComponent
      },
      {
        path: 'account/change-password',
        component: ChangePasswordComponent
      },
      {
        path: 'account/second-step',
        component: SecondStepComponent
      },
      {
        path: 'account/remembered-devices',
        component: RememberedDevicesComponent
      },
      {
        path: '',
        redirectTo: 'dashboard',
        pathMatch: 'full'
      }
    ]
  },

  // Unknown URLs
  {
    path: '**',
    redirectTo: 'home'
  }
];
