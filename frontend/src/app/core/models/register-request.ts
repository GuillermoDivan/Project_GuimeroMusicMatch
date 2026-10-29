import { Gender } from './gender';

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
