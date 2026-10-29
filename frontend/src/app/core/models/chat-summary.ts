import { UserProfile } from './user-profile';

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
