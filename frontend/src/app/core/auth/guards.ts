import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { can, canWritePolicies, homePath } from '../capabilities';
import { AuthSession } from './auth-session.service';

export const authGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return session.isSignedIn() ? true : router.createUrlTree(['/login']);
};

export const guestGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return session.isSignedIn() ? router.createUrlTree([homePath(session.role())]) : true;
};

export const creditReadGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return can(session.role(), 'credits:read') ? true : router.createUrlTree(['/forbidden']);
};

export const clientReadGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return can(session.role(), 'clients:read') ? true : router.createUrlTree(['/forbidden']);
};

export const policyReadGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return can(session.role(), 'policies:read') ? true : router.createUrlTree(['/forbidden']);
};

export const policyWriteGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  const current = session.session();
  return current && canWritePolicies(current) ? true : router.createUrlTree(['/forbidden']);
};

export const organizationWriteGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return can(session.role(), 'organization:write') ? true : router.createUrlTree(['/forbidden']);
};

export const creditCreateGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return can(session.role(), 'credits:create') ? true : router.createUrlTree(['/forbidden']);
};

export const riskReadGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return can(session.role(), 'risks:read') ? true : router.createUrlTree(['/forbidden']);
};

export const riskCreateGuard: CanActivateFn = () => {
  const session = inject(AuthSession);
  const router = inject(Router);
  return can(session.role(), 'risks:create') ? true : router.createUrlTree(['/forbidden']);
};
