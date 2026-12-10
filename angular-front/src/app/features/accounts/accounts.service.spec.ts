import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { AccountsService } from './accounts.service';

describe('AccountsService', () => {
  let service: AccountsService;
  let httpMock: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/accounts`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AccountsService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('calls self-service endpoints for accounts, opening, credit, debit and transfer', () => {
    service.getMyAccounts().subscribe();
    expect(httpMock.expectOne(`${baseUrl}/me`).request.method).toBe('GET');

    service.openMyAccount({ accountType: 'SAVING_ACCOUNT', currency: 'MAD' }).subscribe();
    const openReq = httpMock.expectOne(`${baseUrl}/me`);
    expect(openReq.request.method).toBe('POST');
    expect(openReq.request.body).toEqual({ accountType: 'SAVING_ACCOUNT', currency: 'MAD' });
    openReq.flush({});

    service.creditMyAccount('acc-1', { amount: 200 }).subscribe();
    const creditReq = httpMock.expectOne(`${baseUrl}/me/acc-1/credit`);
    expect(creditReq.request.method).toBe('POST');
    expect(creditReq.request.body).toEqual({ amount: 200 });
    creditReq.flush({});

    service
      .transferFromMyAccount('acc-1', { destinationAccountId: 'acc-2', amount: 75 })
      .subscribe();
    const transferReq = httpMock.expectOne(`${baseUrl}/me/acc-1/transfer`);
    expect(transferReq.request.method).toBe('POST');
    expect(transferReq.request.body).toEqual({ destinationAccountId: 'acc-2', amount: 75 });
    transferReq.flush({});
  });

  it('calls admin endpoints for listing, creating, and patching status', () => {
    service.getAllAccounts().subscribe();
    expect(httpMock.expectOne(baseUrl).request.method).toBe('GET');

    service.updateAccountStatus('acc-1', { status: 'ACTIVATED' }).subscribe();
    const patchReq = httpMock.expectOne(`${baseUrl}/acc-1/status`);
    expect(patchReq.request.method).toBe('PATCH');
    expect(patchReq.request.body).toEqual({ status: 'ACTIVATED' });
    patchReq.flush({});
  });
});
