export type Gender = 'MASCULINO' | 'FEMENINO' | 'OTRX';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface AuthSession {
  token: string;
  refreshToken: string;
  userId: number;
  role: 'USER' | 'ADMIN';
}

export interface RegisterRequest {
  name: string;
  password: string;
  email: string;
  birthdate: string;
  photo: string;
  gender: Gender;
  pronouns: string;
  description: string;
}

export interface RegisterResponse { userId: number; }
export interface SpotifyLinkResponse { authorizationPath: string; }
