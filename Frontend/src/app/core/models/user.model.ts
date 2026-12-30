export type UserRole = 'ROLE_ADMIN' | 'ROLE_SELLER' | 'ROLE_CUSTOMER';

export interface AuthResponse {
  token?: string | null;
  username: string;
  role: UserRole;
}

export interface AccountProfile extends AuthResponse {
  fullName: string;
  email: string;
  phone: string | null;
}

export const USER_ROLE_LABELS: Record<UserRole, string> = {
  ROLE_CUSTOMER: 'Khách hàng',
  ROLE_SELLER: 'Nhân viên bán hàng',
  ROLE_ADMIN: 'Quản trị viên'
};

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
export type AccountProfileUpdate = Pick<AccountProfile, 'username' | 'fullName' | 'email'> & { phone: string };
