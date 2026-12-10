import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { LoadingService } from '../services/loading.service';
import { loadingInterceptor } from './loading.interceptor';

describe('loadingInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let loading: LoadingService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([loadingInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    loading = TestBed.inject(LoadingService);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('tracks concurrent in-flight requests accurately', () => {
    expect(loading.isLoading()).toBe(false);

    http.get('/api/accounts/me').subscribe();
    http.get('/api/customers/me').subscribe();
    expect(loading.isLoading()).toBe(true);

    httpMock.expectOne('/api/accounts/me').flush([]);
    expect(loading.isLoading()).toBe(true);

    httpMock.expectOne('/api/customers/me').flush({});
    expect(loading.isLoading()).toBe(false);
  });
});
