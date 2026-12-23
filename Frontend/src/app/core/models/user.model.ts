export type UserRole = 'ROLE_ADMIN' | 'ROLE_SELLER' | 'ROLE_CUSTOMER';

export interface AuthResponse {
  token: string;
  username: string;
  role: UserRole;
}

export interface UserSummary {
  id: number;
  username: string;
  role: UserRole;
  enabled: boolean;
}

export interface CreateUserRequest {
  username: string;
  email: string;
  fullName: string;
  phone?: string;
  password: string;
  role: UserRole;
}
