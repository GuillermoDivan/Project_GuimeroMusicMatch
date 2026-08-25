import { UserProfile } from './profile.models';

export interface ChatSummary {
  chatId: number;
  lastMessage: string | null;
  date: string;
  previousMessages: string[];
  sender: UserProfile;
  receiver: UserProfile;
}

export interface MatchItem {
  matchId: number;
  compatibilityPercentage: number;
  dateOfMatch: string;
  user1: UserProfile;
  user2: UserProfile;
  chat: ChatSummary;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}
