import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  CreateCustomerRequest,
  Customer,
  OnboardCustomerRequest,
} from '../../core/models/customer.model';

@Injectable({ providedIn: 'root' })
export class CustomersService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/customers`;

  getMyProfile(): Observable<Customer> {
    return this.http.get<Customer>(`${this.baseUrl}/me`);
  }

  onboardMe(request: OnboardCustomerRequest): Observable<Customer> {
    return this.http.post<Customer>(`${this.baseUrl}/me`, request);
  }

  getAllCustomers(): Observable<Customer[]> {
    return this.http.get<Customer[]>(this.baseUrl);
  }

  createCustomer(request: CreateCustomerRequest): Observable<Customer> {
    return this.http.post<Customer>(this.baseUrl, request);
  }
}
