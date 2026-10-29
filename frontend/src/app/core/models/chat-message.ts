import { MessageDeliveryStatus } from './message-delivery-status';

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
