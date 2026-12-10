import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AgentChatResponse,
  DiscordLinkCodeResponse,
  ToolConfirmationRequest,
} from '../../core/models/chat.model';

@Injectable({ providedIn: 'root' })
export class ChatService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/chat`;

  chat(query: string, conversationId?: string): Observable<AgentChatResponse> {
    let params = new HttpParams().set('query', query);
    if (conversationId) {
      params = params.set('conversationId', conversationId);
    }
    return this.http.get<AgentChatResponse>(this.baseUrl, { params });
  }

  confirm(request: ToolConfirmationRequest): Observable<AgentChatResponse> {
    return this.http.post<AgentChatResponse>(`${this.baseUrl}/confirm`, request);
  }

  generateDiscordLinkCode(): Observable<DiscordLinkCodeResponse> {
    return this.http.post<DiscordLinkCodeResponse>(`${this.baseUrl}/discord-link-code`, {});
  }
}
