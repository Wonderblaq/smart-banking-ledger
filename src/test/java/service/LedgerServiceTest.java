package service;

import com.banking.core_ledger.dto.TransferRequest;
import com.banking.core_ledger.entity.Account;
import com.banking.core_ledger.entity.TransactionRecord;
import com.banking.core_ledger.repository.AccountRepository;
import com.banking.core_ledger.repository.TransactionRecordRepository;
import com.banking.core_ledger.service.LedgerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class) // Enables Mockito
class LedgerServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRecordRepository transactionRecordRepository;

    @InjectMocks
    private LedgerService ledgerService; // The real service being tested

    private Account sourceAccount;
    private Account destinationAccount;
    private TransferRequest request;

    @BeforeEach
    void setUp() {
        // This runs before EVERY test to give us fresh data
        sourceAccount = new Account();
        sourceAccount.setAccountNumber("SRC-123");
        sourceAccount.setBalance(new BigDecimal("1000.00"));

        destinationAccount = new Account();
        destinationAccount.setAccountNumber("DST-456");
        destinationAccount.setBalance(new BigDecimal("500.00"));

        request = new TransferRequest();
        request.setSourceAcctNumber("SRC-123");
        request.setDestinationAcctNumber("DST-456");
        request.setAmount(new BigDecimal("200.00"));
    }

    @Test
    void processTransfer_SuccessfulTransfer_UpdatesBalances() {
        // 1. ARRANGE: Train the mock database
        when(accountRepository.findByAccountNumber("SRC-123"))
                .thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByAccountNumber("DST-456"))
                .thenReturn(Optional.of(destinationAccount));

        // 2. ACT: Call the real method
        ledgerService.processTransfer(request);

        // 3. ASSERT: Prove the math worked
        assertEquals(new BigDecimal("800.00"), sourceAccount.getBalance());
        assertEquals(new BigDecimal("700.00"), destinationAccount.getBalance());

        // Prove that the database 'save' method was called exactly twice for accounts
        verify(accountRepository, times(2)).save(any(Account.class));
        // Prove that a transaction record was saved
        verify(transactionRecordRepository, times(1)).save(any(TransactionRecord.class));
    }
    @Test
    void processTransfer_InsufficientFunds_ThrowsException() {
        // 1. Change the request amount to something higher than 1000.00
        request.setAmount(new BigDecimal(1500));

        // 2. Train the mock database to return the source account just like in the first test
        when(accountRepository.findByAccountNumber("SRC-123"))
                .thenReturn(Optional.of(sourceAccount));

        // 3. ACT & ASSERT: Tell JUnit to expect a RuntimeException when the transfer runs
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            ledgerService.processTransfer(request);
        });

        // 4. Prove the exception message is exactly "Insufficient funds"
        assertEquals("Insufficient funds", exception.getMessage());

        // 5. Prove the database NEVER saved the source account (to prevent money loss)
        verify(accountRepository, never()).save(any(Account.class));
    }
}