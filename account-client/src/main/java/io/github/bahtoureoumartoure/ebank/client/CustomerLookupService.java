package io.github.bahtoureoumartoure.ebank.client;

import feign.FeignException;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.CustomerServiceUnavailableException;
import io.github.bahtoureoumartoure.ebank.exception.InvalidCustomerIdException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CustomerLookupService {
  private static final Logger logger = LoggerFactory.getLogger(CustomerLookupService.class);

  private final CustomerClient customerClient;

  public CustomerLookupService(CustomerClient customerClient) {
    this.customerClient = customerClient;
  }

  // La lecture du compte reste disponible si le service client est indisponible.
  @CircuitBreaker(name = "customerService", fallbackMethod = "unknownCustomer")
  public AccountCustomerResponse findCustomerForRead(Long customerId) {
    return customerClient.getCustomerById(customerId);
  }

  public AccountCustomerResponse requireCustomer(Long customerId) {
    if (customerId == null || customerId <= 0) {
      throw new InvalidCustomerIdException();
    }

    try {
      return customerClient.getCustomerById(customerId);
    } catch (FeignException.NotFound exception) {
      throw new CustomerNotFoundException();
    } catch (FeignException exception) {
      throw new CustomerServiceUnavailableException(exception);
    }
  }

  public AccountCustomerResponse requireCurrentCustomer() {
    try {
      return customerClient.getMyCustomer();
    } catch (FeignException.NotFound exception) {
      throw new CustomerNotFoundException();
    } catch (FeignException exception) {
      throw new CustomerServiceUnavailableException(exception);
    }
  }

  private AccountCustomerResponse unknownCustomer(Long customerId, Throwable exception) {
    logger.warn("Customer lookup failed; returning an unknown customer", exception);
    return new AccountCustomerResponse(customerId, "Unknown customer", null);
  }
}
