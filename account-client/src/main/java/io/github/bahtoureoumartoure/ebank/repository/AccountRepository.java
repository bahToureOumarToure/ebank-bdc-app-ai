package io.github.bahtoureoumartoure.ebank.repository;

import io.github.bahtoureoumartoure.ebank.domain.Account;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository  extends JpaRepository<Account, String> {
}
