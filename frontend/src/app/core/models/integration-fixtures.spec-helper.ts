import { ChatMessage } from './chat-message';
import { ChatSummary } from './chat-summary';
import { MatchItem } from './match-item';
import { MessagePage } from './message-page';
import { PageResponse } from './page-response';
import { MatchPreferences } from './match-preferences';
import { UserProfile } from './user-profile';

export const user = (userId = 7): UserProfile => ({
  userId, name: `Persona ${userId}`, birthdate: '1990-01-01', photo: '/default-avatar.svg',
  gender: 'FEMENINO', pronouns: 'ella', description: 'Música y conversación', socialBattery: 'AVAILABLE',
  currentSong: 'Una canción', spotifyLinked: true, Artists: [{ artistId: 'a', artistName: 'Artista' }], Genres: [], bannedUsers: [],
});
export const preferences = (): MatchPreferences => ({ userId: 7, female: true, male: false, other: false, minAge: 18, maxAge: 45, distance: 'CERCA', compatibilityPercentage: 'NO_DESAFINAN', longTermRelationship: true, justFriends: false, rightNow: false });
export const chat = (chatId = 10): ChatSummary => ({ chatId, sender: user(), receiver: user(8), matchId: chatId, lastMessage: 'Hola', unreadCount: 1, date: '2026-10-20T10:00:00', previousMessages: [] });
export const match = (matchId = 1): MatchItem => ({ matchId, user1: user(), user2: user(8), chat: chat(matchId), compatibilityPercentage: 92, dateOfMatch: '2026-10-20T10:00:00' });
export const message = (messageId = 1, authorId = 8): ChatMessage => ({ messageId, chatId: 10, authorId, content: `Mensaje ${messageId}`, createdAt: `2026-10-20T10:${String(Math.floor(messageId / 60)).padStart(2, '0')}:${String(messageId % 60).padStart(2, '0')}`, deliveryStatus: 'SENT', deliveredAt: null, readAt: null });
export const page = <T>(content: T[], number = 0, totalElements = content.length, size = 20): PageResponse<T> & { first: boolean; last: boolean } => ({ content, number, size, totalElements, totalPages: Math.ceil(totalElements / size), first: number === 0, last: (number + 1) * size >= totalElements });
export const history = (content = [message()], number = 0, total = content.length): MessagePage => page(content, number, total, 30);
