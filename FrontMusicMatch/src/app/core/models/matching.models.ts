import { UserProfile } from './profile.models';

export interface ChatSummary {
  chatId: number;
  lastMessage: string | null;
  date: string;
  previousMessages: string[];
  sender: UserProfile;
  receiver: UserProfile;
  matchId: number | null;
  unreadCount: number;
}

export type MessageDeliveryStatus = 'SENT' | 'DELIVERED' | 'READ';

export interface ChatMessage {
  messageId: number;
  chatId: number;
  authorId: number;
  content: string;
  createdAt: string;
  deliveryStatus: MessageDeliveryStatus;
  deliveredAt: string | null;
  readAt: string | null;
}

export type ModerationStatus = 'PENDING' | 'IN_REVIEW' | 'DISMISSED' | 'ACTIONED';

export interface ReportedMessage {
  reportedMessageId: number;
  date: string;
  reason: string;
  reviewed: boolean;
  chat: ChatSummary;
  messageId: number;
  reporterId: number;
  messageContent: string;
  status: ModerationStatus;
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
