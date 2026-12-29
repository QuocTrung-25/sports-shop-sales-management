export type UserRole = 'ROLE_ADMIN' | 'ROLE_SELLER' | 'ROLE_CUSTOMER';

export const USER_ROLE_LABELS: Record<UserRole, string> = {
  ROLE_CUSTOMER: 'Khách hàng',
  ROLE_SELLER: 'Nhân viên bán hàng',
  ROLE_ADMIN: 'Quản trị viên'
};

export interface AuthResponse {
  username: string;
  role: UserRole;
}

export interface AccountProfile extends AuthResponse {
  fullName: string;
  email: string;
  phone: string | null;
}

export type AccountProfileUpdate = Pick<AccountProfile, 'username' | 'fullName' | 'email'> & { phone: string };
