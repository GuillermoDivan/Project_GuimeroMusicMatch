import { Client } from '@stomp/stompjs';

export interface ChatContext {
  client: Client;
  chatId: number;
  userId: number;
  generation: number;
  pending: string[];
  delivered: Set<number>;
}
