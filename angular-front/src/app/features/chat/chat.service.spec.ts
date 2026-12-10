import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { ChatService } from './chat.service';

describe('ChatService', () => {
  let service: ChatService;
  let httpMock: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/chat`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ChatService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('sends chat queries, confirmation approvals, and discord link requests', () => {
    service.chat('Quel est mon solde ?', 'conv-1').subscribe();
    const chatReq = httpMock.expectOne(
      (req) =>
        req.url === baseUrl &&
        req.params.get('query') === 'Quel est mon solde ?' &&
        req.params.get('conversationId') === 'conv-1',
    );
    expect(chatReq.request.method).toBe('GET');
    chatReq.flush({
      conversationId: 'conv-1',
      answer: '1000 MAD',
      confirmationId: null,
      pendingToolCalls: [],
    });

    service
      .confirm({ conversationId: 'conv-1', confirmationId: 'conf-9', approved: true })
      .subscribe();
    const confirmReq = httpMock.expectOne(`${baseUrl}/confirm`);
    expect(confirmReq.request.method).toBe('POST');
    expect(confirmReq.request.body).toEqual({
      conversationId: 'conv-1',
      confirmationId: 'conf-9',
      approved: true,
    });
    confirmReq.flush({});

    service.generateDiscordLinkCode().subscribe();
    const linkReq = httpMock.expectOne(`${baseUrl}/discord-link-code`);
    expect(linkReq.request.method).toBe('POST');
    linkReq.flush({ code: 'ABCD1234', expiresAt: '2026-12-11T12:00:00Z' });
  });
});
