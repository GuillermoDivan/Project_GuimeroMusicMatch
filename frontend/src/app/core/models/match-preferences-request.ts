import { MatchPreferences } from './match-preferences';

export type MatchPreferencesRequest = Omit<MatchPreferences, 'userId'>;
