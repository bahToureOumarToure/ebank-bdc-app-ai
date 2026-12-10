package io.github.bahtoureoumartoure.ebank.client;

import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "customer-service")
public interface CustomerClient {
  @GetMapping("/api/customers/{id}")
  AccountCustomerResponse getCustomerById(@PathVariable("id") Long id);

  @GetMapping("/api/customers/me")
  AccountCustomerResponse getMyCustomer();
}
