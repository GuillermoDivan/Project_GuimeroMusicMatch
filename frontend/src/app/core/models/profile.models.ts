import { Gender } from './auth.models';
export type { Gender } from './auth.models';

export type SocialBattery = 'AVAILABLE' | 'AWAY' | 'BUSY';

export interface Artist {
  artistId: string;
  artistName: string;
}

export interface Genre {
  genreId: number;
  genreName: string;
}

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

export type Distance = 'MUY_CERCA' | 'CERCA' | 'LEJOS' | 'MUY_LEJOS';
export type CompatibilityPercentage =
  | 'MELODIAS_GEMELAS'
  | 'RITMO_PERFECTO'
  | 'BUENOS_ACORDES'
  | 'NOTAS_SIMILARES'
  | 'NO_DESAFINAN';

export interface MatchPreferences {
  userId: number;
  female: boolean;
  male: boolean;
  other: boolean;
  minAge: number;
  maxAge: number;
  distance: Distance | null;
  compatibilityPercentage: CompatibilityPercentage | null;
  longTermRelationship: boolean;
  justFriends: boolean;
  rightNow: boolean;
}

export type MatchPreferencesRequest = Omit<MatchPreferences, 'userId'>;
