export interface Customer {
  id: number;
  name: string;
  email: string;
  phone?: string | null;
  userId?: string | null;
}

export interface OnboardCustomerRequest {
  name: string;
  email: string;
  phone?: string | null;
}

export interface CreateCustomerRequest {
  name: string;
  email: string;
}
