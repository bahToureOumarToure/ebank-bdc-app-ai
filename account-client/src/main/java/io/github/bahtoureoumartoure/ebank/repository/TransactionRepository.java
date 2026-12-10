package io.github.bahtoureoumartoure.ebank.repository;

import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<AccountTransaction, Long> {
  List<AccountTransaction> findByAccountId(String accountId);

  List<AccountTransaction> findByAccountIdOrderByTransactionDateDesc(String accountId);
}
