package com.example.test.service;

import com.example.test.dto.CreateUserDto;
import com.example.test.dto.DoTransDto;
import com.example.test.dto.FundAccountDto;
import com.example.test.dto.response.ApiResponse;
import com.example.test.dto.response.UserAccountResponse;
import com.example.test.model.Account;
import com.example.test.model.Transaction;
import com.example.test.model.User;
import com.example.test.model.WalletBalance;
import com.example.test.model.enums.TransactionType;
import com.example.test.repo.AccountRepo;
import com.example.test.repo.TransactionRepo;
import com.example.test.repo.UserRepo;
import com.example.test.repo.WalletBalanceRepo;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Random;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class DoService implements ServiceCall{

    @Autowired
    private UserRepo userRepo;
    @Autowired
    private AccountRepo accountRepo;
    @Autowired
    private WalletBalanceRepo walletBalanceRepo;
    @Autowired
    private TransactionRepo transactionRepo;

    @Override
    @Transactional
    public ApiResponse<UserAccountResponse> createUserAndAccount(CreateUserDto dto) {
        log.info("creating user for email: " + dto.getEmail());

        if (dto.getEmail() == null || dto.getEmail().isBlank()) {
            return ApiResponse.error("Email is required");
        }
        if (dto.getFirstName() == null || dto.getFirstName().isBlank()) {
            return ApiResponse.error("First name is required");
        }
        if (dto.getLastName() == null || dto.getLastName().isBlank()) {
            return ApiResponse.error("Last name is required");
        }

        if (userRepo.existsByEmail(dto.getEmail().toLowerCase().trim())) {
            log.warn("Duplicate email registration attempt: {}",  dto.getEmail());
            return ApiResponse.error("Email already exists for this account");
        }

        User user = new User();
        user.setFirstName(dto.getFirstName().trim());
        user.setLastName(dto.getLastName() != null ? dto.getLastName().trim(): "");
        user.setEmail(dto.getEmail().toLowerCase().trim());
        user.setPhoneNumber(dto.getPhoneNumber());
        userRepo.save(user);

        String accountNumber = generateUniqueAccountNumber();

        Account account = new Account();
        account.setAccountNumber(accountNumber);
        account.setUser(user);
        accountRepo.save(account);

        WalletBalance walletBalance = new WalletBalance();
        walletBalance.setBalance(BigDecimal.ZERO);
        walletBalance.setAccount(account);
        walletBalanceRepo.save(walletBalance);

        log.info("User has been successfully created. userId={}, accountNumber={}", user.getId(), accountNumber);

        UserAccountResponse userAccountResponse = UserAccountResponse.builder()
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .accountNumber(accountNumber)
                .balance(BigDecimal.ZERO)
                .createdAt(user.getCreatedAt())
                .build();

        return ApiResponse.success("User and account created successfully", userAccountResponse);
    }

    private String generateUniqueAccountNumber() {
        Random random = new Random();
        String accountNumber;
        int attempts = 0;
        do{
            long number = 1_000_000_000L + (long) (random.nextDouble() * 9_000_000_000L);
            accountNumber = String.valueOf(number);
            attempts++;
            if (attempts > 10) {
                throw new RuntimeException("Failed to generate an account number after multiple attempts");
            }
        }while (accountRepo.existsByAccountNumber(accountNumber));
        return accountNumber;
    }

    @Override
    @Transactional
    public ApiResponse<String> doIntraTransfer(DoTransDto request) {
        log.info("Initiating transfer of {} from {} to {}",
                request.getAmount(), request.getFromAccount(), request.getToAccount());

        // --- Basic validation ---
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return ApiResponse.error("Transfer amount must be greater than zero");
        }
        if (request.getFromAccount() == null || request.getToAccount() == null) {
            return ApiResponse.error("Both source and destination account numbers are required");
        }
        if (request.getFromAccount().equals(request.getToAccount())) {
            return ApiResponse.error("Source and destination accounts cannot be the same");
        }

//        // --- Resolve accounts ---
//        Account fromAccount = accountRepo.findByAccountNumber(request.getFromAccount())
//                .orElse(null);
//        if (fromAccount == null) {
//            return ApiResponse.error("Source account not found: " + request.getFromAccount());
//        }
//
//        Account toAccount = accountRepo.findByAccountNumber(request.getToAccount())
//                .orElse(null);
//        if (toAccount == null) {
//            return ApiResponse.error("Destination account not found: " + request.getToAccount());
//        }

        // --- Resolve & LOCK accounts (consistent ordering prevents deadlock) ---
        String first  = request.getFromAccount().compareTo(request.getToAccount()) < 0
                ? request.getFromAccount() : request.getToAccount();
        String second = request.getFromAccount().compareTo(request.getToAccount()) < 0
                ? request.getToAccount() : request.getFromAccount();

        Account firstAccount = accountRepo.findByAccountNumberWithLock(first).orElse(null);
        Account secondAccount = accountRepo.findByAccountNumberWithLock(second).orElse(null);

        if (firstAccount == null || secondAccount == null) {
            return ApiResponse.error("One or both accounts not found");
        }

        // Map back to from/to after locking
        Account fromAccount = request.getFromAccount().equals(firstAccount.getAccountNumber())
                ? firstAccount : secondAccount;
        Account toAccount = request.getToAccount().equals(firstAccount.getAccountNumber())
                ? firstAccount : secondAccount;

        // --- Resolve & LOCK wallets ---
        WalletBalance fromWallet = walletBalanceRepo.findByAccountWithLock(fromAccount).orElse(null);
        WalletBalance toWallet   = walletBalanceRepo.findByAccountWithLock(toAccount).orElse(null);

        if (fromWallet == null) return ApiResponse.error("Source wallet not found");
        if (toWallet == null)   return ApiResponse.error("Destination wallet not found");

//        // --- Resolve wallets ---
//        WalletBalance fromWallet = walletBalanceRepo.findByAccount(fromAccount)
//                .orElse(null);
//        if (fromWallet == null) {
//            return ApiResponse.error("Source wallet not found");
//        }
//
//        WalletBalance toWallet = walletBalanceRepo.findByAccount(toAccount)
//                .orElse(null);
//        if (toWallet == null) {
//            return ApiResponse.error("Destination wallet not found");
//        }

        // --- Sufficient balance check ---
        if (fromWallet.getBalance().compareTo(request.getAmount()) < 0) {
            log.warn("Insufficient balance. Available: {}, Requested: {}",
                    fromWallet.getBalance(), request.getAmount());
            return ApiResponse.error(String.format(
                    "Insufficient balance. Available balance: %.2f", fromWallet.getBalance()));
        }

        // --- Debit & Credit ---
        fromWallet.setBalance(fromWallet.getBalance().subtract(request.getAmount()));
        toWallet.setBalance(toWallet.getBalance().add(request.getAmount()));

        walletBalanceRepo.save(fromWallet);
        walletBalanceRepo.save(toWallet);

        String reference = UUID.randomUUID().toString();

        User fromUser = fromAccount.getUser();
        User toUser   = toAccount.getUser();


        Transaction debitEntry = Transaction.builder()
                .accountNumber(fromAccount.getAccountNumber())
                .ownerName(fromUser.getFirstName() + " " + fromUser.getLastName())
                .amount(request.getAmount())
                .type(TransactionType.DEBIT)
                .narration("Transfer to " + toAccount.getAccountNumber())
                .reference(reference)
                .build();

        Transaction creditEntry = Transaction.builder()
                .accountNumber(toAccount.getAccountNumber())
                .ownerName(toUser.getFirstName() + " " + toUser.getLastName())
                .amount(request.getAmount())
                .type(TransactionType.CREDIT)
                .narration("Transfer from " + fromAccount.getAccountNumber())
                .reference(reference)
                .build();

        transactionRepo.save(debitEntry);
        transactionRepo.save(creditEntry);


        log.info("Transfer successful. {} debited from {}, credited to {}",
                request.getAmount(), request.getFromAccount(), request.getToAccount());

        String message = String.format("Successfully transferred %.2f from account %s to account %s",
                request.getAmount(), request.getFromAccount(), request.getToAccount());

        return ApiResponse.success("Transfer successful", message);
    }

    @Override
    @Transactional
    public ApiResponse<String> fundAccount(FundAccountDto request) {
        log.info("Funding account {} with {}", request.getAccountNumber(), request.getAmount());

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return ApiResponse.error("Fund amount must be greater than zero");
        }

        Account account = accountRepo.findByAccountNumber(request.getAccountNumber())
                .orElse(null);
        if (account == null) {
            return ApiResponse.error("Account not found: " + request.getAccountNumber());
        }

        WalletBalance wallet = walletBalanceRepo.findByAccount(account)
                .orElse(null);
        if (wallet == null) {
            return ApiResponse.error("Wallet not found for account: " + request.getAccountNumber());
        }

        wallet.setBalance(wallet.getBalance().add(request.getAmount()));
        walletBalanceRepo.save(wallet);

        log.info("Account {} funded successfully. New balance: {}", request.getAccountNumber(), wallet.getBalance());

        return ApiResponse.success("Account funded successfully",
                String.format("Account %s credited with %.2f. New balance: %.2f",
                        request.getAccountNumber(), request.getAmount(), wallet.getBalance()));
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponse<UserAccountResponse> getAccountBalance(String accountNumber) {
        Account account = accountRepo.findByAccountNumber(accountNumber)
                .orElse(null);
        if (account == null) {
            return ApiResponse.error("Account not found: " + accountNumber);
        }

        WalletBalance wallet = walletBalanceRepo.findByAccount(account)
                .orElse(null);
        if (wallet == null) {
            return ApiResponse.error("Wallet not found for account: " + accountNumber);
        }

        User user = account.getUser();

        UserAccountResponse response = UserAccountResponse.builder()
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .accountNumber(account.getAccountNumber())
                .balance(wallet.getBalance())
                .createdAt(user.getCreatedAt())
                .build();

        return ApiResponse.success("Account details retrieved", response);
    }

    @Override
    public ApiResponse<List<Transaction>> getTransactionHistory(String accountNumber) {
        List<Transaction> txns = transactionRepo
                .findByAccountNumberOrderByCreatedAtDesc(accountNumber);

        if (txns.isEmpty()) {
            return ApiResponse.success("No transactions found", txns);
        }
        return ApiResponse.success("Transactions received", txns);
    }


//    @Override
//    public void createUserAndAccount(User user) {
//
//    }
//
//    @Override
//    public void doIntraTransfer(DoTransDto request) {
//
//    }


}
