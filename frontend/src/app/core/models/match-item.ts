import { ChatSummary } from './chat-summary';
import { UserProfile } from './user-profile';

export interface MatchItem {
  matchId: number;
  compatibilityPercentage: number;
  dateOfMatch: string;
  user1: UserProfile;
  user2: UserProfile;
  chat: ChatSummary;
}
