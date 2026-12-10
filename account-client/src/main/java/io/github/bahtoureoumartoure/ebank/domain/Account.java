package io.github.bahtoureoumartoure.ebank.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Account {
  @Id private String id;
  private LocalDateTime createdAt;

  // BigDecimal conserve une représentation décimale exacte pour les montants.
  @Column(nullable = false, precision = 19, scale = 4)
  private BigDecimal balance;

  @Enumerated(EnumType.STRING)
  private AccountType type;

  @Enumerated(EnumType.STRING)
  private AccountStatus status;

  private String currency;
  private Long customerId;
}
