import { api, json } from './client';
import type { AuthResponse } from './types';

export function login(email: string, password: string): Promise<AuthResponse> {
  return api<AuthResponse>('/auth/login', json('POST', { email, password }));
}

export function register(email: string, password: string, displayName: string): Promise<AuthResponse> {
  return api<AuthResponse>('/auth/register', json('POST', { email, password, displayName }));
}
