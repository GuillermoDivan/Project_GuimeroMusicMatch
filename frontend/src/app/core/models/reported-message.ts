import { ChatSummary } from './chat-summary';
import { ModerationStatus } from './moderation-status';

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
