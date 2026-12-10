package io.github.bahtoureoumartoure.ebank.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AccountCustomerResponse(Long id, String name, String email) {}
