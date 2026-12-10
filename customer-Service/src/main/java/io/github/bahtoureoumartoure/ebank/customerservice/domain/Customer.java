package io.github.bahtoureoumartoure.ebank.customerservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(
    name = "customer",
    indexes = @Index(name = "idx_customer_user_id", columnList = "user_id", unique = true))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer {
  @Id @GeneratedValue private Long id;

  // Lie le profil client au claim sub du JWT Keycloak (unique pour chaque utilisateur).
  @Column(name = "user_id", unique = true, length = 128)
  private String userId;

  @Column(nullable = false)
  private String name;

  @Column(nullable = false)
  private String email;

  @Column(length = 32)
  private String phone;

  @Column(name = "discord_user_id", unique = true, length = 64)
  private String discordUserId;
}
