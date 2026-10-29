import { Artist } from './artist';
import { Gender } from './gender';
import { Genre } from './genre';
import { SocialBattery } from './social-battery';

export interface UserProfile {
  userId: number;
  name: string | null;
  birthdate: string | null;
  photo: string | null;
  gender: Gender | null;
  pronouns: string | null;
  description: string | null;
  socialBattery: SocialBattery | null;
  currentSong: string | null;
  spotifyLinked: boolean;
  Artists: Artist[];
  Genres: Genre[];
  bannedUsers: number[];
}
