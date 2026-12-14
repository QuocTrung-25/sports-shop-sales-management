export interface AuthResponse {
  token: string;
  username: string;
  role: 'ROLE_ADMIN' | 'ROLE_SELLER' | 'ROLE_CUSTOMER';
}
