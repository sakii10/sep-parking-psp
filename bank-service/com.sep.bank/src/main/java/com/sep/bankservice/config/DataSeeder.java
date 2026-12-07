package com.sep.bankservice.config;

import com.sep.bankservice.entities.BankAccount;
import com.sep.bankservice.entities.BankMerchant;
import com.sep.bankservice.entities.Card;
import com.sep.bankservice.repositories.BankAccountRepository;
import com.sep.bankservice.repositories.BankMerchantRepository;
import com.sep.bankservice.repositories.CardRepository;
import com.sep.bankservice.utils.PanHasher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bank.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final String MERCHANT_ID = "PSP-PARKING";

    private final BankAccountRepository accountRepository;
    private final BankMerchantRepository merchantRepository;
    private final CardRepository cardRepository;
    private final PanHasher panHasher;

    @Override
    @Transactional
    public void run(String... args) {
        if (merchantRepository.findByBankMerchantId(MERCHANT_ID).isPresent()) {
            return;
        }

        BankAccount merchantAccount = createAccount("160000000000000001", "Parking Servis d.o.o.", "0");
        BankMerchant merchant = new BankMerchant();
        merchant.setBankMerchantId(MERCHANT_ID);
        merchant.setName("Parking Servis");
        merchant.setAccount(merchantAccount);
        merchant.setHmacSecretRef("PSP_PARKING_HMAC_SECRET");
        merchantRepository.save(merchant);

        BankAccount happyAccount = createAccount("160000000000000101", "Petar Petrovic", "100000");
        createCard(happyAccount, "Petar Petrovic", "4111111111111111", YearMonth.of(2030, 12));

        BankAccount poorAccount = createAccount("160000000000000102", "Ana Anic", "100");
        createCard(poorAccount, "Ana Anic", "5500000000000004", YearMonth.of(2030, 12));

        BankAccount expiredAccount = createAccount("160000000000000103", "Marko Markovic", "100000");
        createCard(expiredAccount, "Marko Markovic", "4000000000000002", YearMonth.of(2020, 1));
    }

    private BankAccount createAccount(String accountNumber, String ownerName, String balance) {
        BankAccount account = new BankAccount();
        account.setAccountNumber(accountNumber);
        account.setOwnerName(ownerName);
        account.setCurrency("RSD");
        account.setBalance(new BigDecimal(balance));
        account.setReserved(BigDecimal.ZERO);
        return accountRepository.save(account);
    }

    private void createCard(BankAccount account, String holderName, String pan, YearMonth expiry) {
        LocalDate expiryDate = expiry.atEndOfMonth();

        Card card = new Card();
        card.setAccount(account);
        card.setPanHash(panHasher.hashPan(pan));
        card.setCardHolderName(holderName);
        card.setExpiryDate(expiryDate);
        cardRepository.save(card);

        log.info("Seeded test card: pan={} holder={} expiry={}/{} cvv={}",
                pan, holderName,
                String.format("%02d", expiry.getMonthValue()),
                String.format("%02d", expiry.getYear() % 100),
                panHasher.expectedCvv(pan, expiryDate));
    }
}