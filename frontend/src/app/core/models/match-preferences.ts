import { CompatibilityPercentage } from './compatibility-percentage';
import { Distance } from './distance';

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
