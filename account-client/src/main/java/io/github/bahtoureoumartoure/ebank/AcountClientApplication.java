package io.github.bahtoureoumartoure.ebank;

import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class AcountClientApplication {

    public static void main(String[] args) {

        SpringApplication.run(AcountClientApplication.class, args);
    }

    @Bean
    CommandLineRunner commandLineRunner(EBankService ebankService){
        return args -> {
            ebankService.saveNewAccount(65000, AccountType.CURRENT_ACCOUNT,"MAD",Long.valueOf(1) );
            ebankService.saveNewAccount(55000, AccountType.CURRENT_ACCOUNT,"MAD",Long.valueOf(1) );
            ebankService.saveNewAccount(10000, AccountType.CURRENT_ACCOUNT,"MAD",Long.valueOf(2) );
                ebankService.getAllAccounts().forEach(
                        account ->{
                            for (int i=0 ; i<5 ; i++){
                                ebankService.credit(account.getId(),230000+Math.random()*1000);
                                ebankService.debit(account.getId(),200+Math.random()*23000);
                            }
                        }
                ) ;
        };
    }

}
