import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { CustomersService } from './customers.service';

describe('CustomersService', () => {
  let service: CustomersService;
  let httpMock: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/customers`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CustomersService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('calls /me and admin customer endpoints', () => {
    service.getMyProfile().subscribe();
    expect(httpMock.expectOne(`${baseUrl}/me`).request.method).toBe('GET');

    service.onboardMe({ name: 'Omar', email: 'omar@ebank.local', phone: '0600000000' }).subscribe();
    const onboardReq = httpMock.expectOne(`${baseUrl}/me`);
    expect(onboardReq.request.method).toBe('POST');
    expect(onboardReq.request.body).toEqual({
      name: 'Omar',
      email: 'omar@ebank.local',
      phone: '0600000000',
    });
    onboardReq.flush({});

    service.getAllCustomers().subscribe();
    expect(httpMock.expectOne(baseUrl).request.method).toBe('GET');

    service.createCustomer({ name: 'Amina', email: 'amina@ebank.local' }).subscribe();
    const createReq = httpMock.expectOne(baseUrl);
    expect(createReq.request.method).toBe('POST');
    expect(createReq.request.body).toEqual({ name: 'Amina', email: 'amina@ebank.local' });
    createReq.flush({});
  });
});
