import { ChatMessage } from '../../../core/models/chat-message';

export type DisplayMessage = ChatMessage & { pending?: boolean; failed?: boolean; afterId?: number };
