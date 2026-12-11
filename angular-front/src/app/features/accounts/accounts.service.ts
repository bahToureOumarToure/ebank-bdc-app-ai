import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { getRuntimeConfig } from '../../core/config/runtime-config';
import {
  Account,
  AccountOperationRequest,
  AccountTransaction,
  CreateAccountRequest,
  OpenMyAccountRequest,
  TransferRequest,
  TransferResponse,
  UpdateAccountStatusRequest,
} from '../../core/models/account.model';

@Injectable({ providedIn: 'root' })
export class AccountsService {
  private readonly http = inject(HttpClient);
  private get baseUrl(): string {
    return `${getRuntimeConfig().apiUrl}/api/accounts`;
  }

  getMyAccounts(): Observable<Account[]> {
    return this.http.get<Account[]>(`${this.baseUrl}/me`);
  }

  openMyAccount(request: OpenMyAccountRequest): Observable<Account> {
    return this.http.post<Account>(`${this.baseUrl}/me`, request);
  }

  getMyAccountById(accountId: string): Observable<Account> {
    return this.http.get<Account>(`${this.baseUrl}/me/${encodeURIComponent(accountId)}`);
  }

  getMyAccountTransactions(accountId: string): Observable<AccountTransaction[]> {
    return this.http.get<AccountTransaction[]>(
      `${this.baseUrl}/me/${encodeURIComponent(accountId)}/transactions`,
    );
  }

  creditMyAccount(
    accountId: string,
    request: AccountOperationRequest,
  ): Observable<AccountTransaction> {
    return this.http.post<AccountTransaction>(
      `${this.baseUrl}/me/${encodeURIComponent(accountId)}/credit`,
      request,
    );
  }

  debitMyAccount(
    accountId: string,
    request: AccountOperationRequest,
  ): Observable<AccountTransaction> {
    return this.http.post<AccountTransaction>(
      `${this.baseUrl}/me/${encodeURIComponent(accountId)}/debit`,
      request,
    );
  }

  transferFromMyAccount(accountId: string, request: TransferRequest): Observable<TransferResponse> {
    return this.http.post<TransferResponse>(
      `${this.baseUrl}/me/${encodeURIComponent(accountId)}/transfer`,
      request,
    );
  }

  getAllAccounts(): Observable<Account[]> {
    return this.http.get<Account[]>(this.baseUrl);
  }

  createAdminAccount(request: CreateAccountRequest): Observable<Account> {
    return this.http.post<Account>(this.baseUrl, request);
  }

  updateAccountStatus(accountId: string, request: UpdateAccountStatusRequest): Observable<Account> {
    return this.http.patch<Account>(
      `${this.baseUrl}/${encodeURIComponent(accountId)}/status`,
      request,
    );
  }
}
