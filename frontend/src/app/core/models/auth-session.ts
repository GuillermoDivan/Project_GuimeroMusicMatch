export interface AuthSession {
  token: string;
  refreshToken: string;
  userId: number;
  role: 'USER' | 'ADMIN';
}
