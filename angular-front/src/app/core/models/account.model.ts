export type AccountType = 'CURRENT_ACCOUNT' | 'SAVING_ACCOUNT';

export type AccountStatus = 'PENDING' | 'CREATED' | 'ACTIVATED' | 'SUSPENDED' | 'BLOCKED';

export type TransactionType = 'CREDIT' | 'DEBIT';

export interface AccountCustomer {
  id: number;
  name: string;
  email: string | null;
}

export interface Account {
  id: string;
  createdAt: string;
  balance: number;
  type: AccountType;
  status: AccountStatus;
  currency: string;
  customerId: number;
  customer: AccountCustomer | null;
}

export interface AccountTransaction {
  id: number;
  transactionDate: string;
  amount: number;
  type: TransactionType;
  accountId: string;
  customerId: number;
}

export interface OpenMyAccountRequest {
  accountType: AccountType;
  currency: string;
}

export interface AccountOperationRequest {
  amount: number;
}

export interface TransferRequest {
  destinationAccountId: string;
  amount: number;
}

export interface TransferResponse {
  debitTransaction: AccountTransaction;
  creditTransaction: AccountTransaction;
}

export interface CreateAccountRequest {
  initialBalance: number;
  accountType: AccountType;
  currency: string;
  customerId: number;
}

export interface UpdateAccountStatusRequest {
  status: AccountStatus;
}
