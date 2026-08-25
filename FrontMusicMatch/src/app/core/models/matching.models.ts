import { UserProfile } from './profile.models';

export interface ChatSummary {
  chatId: number;
  lastMessage: string | null;
  date: string;
  previousMessages: string[];
  sender: UserProfile;
  receiver: UserProfile;
  matchId: number | null;
}

export interface ChatMessage {
  messageId: number;
  chatId: number;
  authorId: number;
  content: string;
  createdAt: string;
}

export interface MessagePage {
  content: ChatMessage[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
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
