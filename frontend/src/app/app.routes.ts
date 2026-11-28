import { Routes } from '@angular/router';
import {
  authGuard,
  creditCreateGuard,
  guestGuard,
  organizationWriteGuard,
  policyReadGuard,
  policyWriteGuard,
  riskCreateGuard,
} from './core/auth/guards';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    title: 'Ingresar | Consola de créditos',
    loadComponent: () => import('./features/login/login').then((component) => component.Login),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell').then((component) => component.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'credits' },
      {
        path: 'credits',
        title: 'Solicitudes | Consola de créditos',
        loadComponent: () =>
          import('./features/credits/credit-list').then((component) => component.CreditList),
      },
      {
        path: 'credits/new',
        canActivate: [creditCreateGuard],
        title: 'Nueva solicitud | Consola de créditos',
        loadComponent: () =>
          import('./features/credits/credit-create').then((component) => component.CreditCreate),
      },
      {
        path: 'credits/:id',
        title: 'Detalle de solicitud | Consola de créditos',
        loadComponent: () =>
          import('./features/credits/credit-detail').then((component) => component.CreditDetail),
      },
      {
        path: 'clients',
        title: 'Clientes | Consola de créditos',
        loadComponent: () =>
          import('./features/clients/client-list').then((component) => component.ClientList),
      },
      {
        path: 'clients/:id',
        title: 'Detalle de cliente | Consola de créditos',
        loadComponent: () =>
          import('./features/clients/client-detail').then((component) => component.ClientDetail),
      },
      {
        path: 'risks',
        title: 'Riesgos | Consola de créditos',
        loadComponent: () =>
          import('./features/risks/risk-list').then((component) => component.RiskList),
      },
      {
        path: 'risks/new',
        canActivate: [riskCreateGuard],
        title: 'Evaluación manual | Consola de créditos',
        loadComponent: () =>
          import('./features/risks/risk-create').then((component) => component.RiskCreate),
      },
      {
        path: 'organization',
        canActivate: [organizationWriteGuard],
        title: 'Datos de la entidad | Consola de créditos',
        loadComponent: () =>
          import('./features/organization/organization-settings').then(
            (component) => component.OrganizationSettings,
          ),
      },
      {
        path: 'policies',
        canActivate: [policyReadGuard],
        title: 'Políticas | Consola de créditos',
        loadComponent: () =>
          import('./features/policies/policy-list').then((component) => component.PolicyList),
      },
      {
        path: 'policies/edit',
        canActivate: [policyReadGuard, policyWriteGuard],
        title: 'Editar política | Consola de créditos',
        loadComponent: () =>
          import('./features/policies/policy-form').then((component) => component.PolicyForm),
      },
      {
        path: 'policies/history',
        canActivate: [policyReadGuard],
        title: 'Historial de política | Consola de créditos',
        loadComponent: () =>
          import('./features/policies/policy-detail').then((component) => component.PolicyDetail),
      },
      {
        path: 'employees',
        title: 'Empleados | Consola de créditos',
        loadComponent: () =>
          import('./features/employees/employee-list').then((component) => component.EmployeeList),
      },
      {
        path: 'employees/:id',
        title: 'Detalle de empleado | Consola de créditos',
        loadComponent: () =>
          import('./features/employees/employee-detail').then(
            (component) => component.EmployeeDetail,
          ),
      },
      {
        path: 'forbidden',
        title: 'Acceso denegado | Consola de créditos',
        loadComponent: () =>
          import('./features/forbidden/forbidden').then((component) => component.Forbidden),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
