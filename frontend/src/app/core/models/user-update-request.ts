import { Gender } from './gender';
import { SocialBattery } from './social-battery';

export interface UserUpdateRequest {
  userId: number;
  name: string;
  birthdate: string;
  photo: string;
  gender: Gender;
  pronouns: string;
  description: string;
  socialBattery: SocialBattery;
  currentSong: string;
}
