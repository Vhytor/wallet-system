package com.example.test;

import com.example.test.dto.CreateUserDto;
import com.example.test.dto.DoTransDto;
import com.example.test.dto.FundAccountDto;
import com.example.test.dto.response.ApiResponse;
import com.example.test.dto.response.UserAccountResponse;
import com.example.test.model.Account;
import com.example.test.model.Transaction;
import com.example.test.model.User;
import com.example.test.model.WalletBalance;
import com.example.test.repo.AccountRepo;
import com.example.test.repo.TransactionRepo;
import com.example.test.repo.UserRepo;
import com.example.test.repo.WalletBalanceRepo;
import com.example.test.service.DoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;


import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DoServiceTest {

    @Mock
    private UserRepo userRepo;
    @Mock private AccountRepo accountRepo;
    @Mock private WalletBalanceRepo walletBalanceRepo;
    @Mock private TransactionRepo transactionRepo;

    @InjectMocks
    private DoService doService;

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers — reusable test fixtures
    // ─────────────────────────────────────────────────────────────────────────

    private User buildUser(Long id, String email) {
        User user = new User();
        user.setId(id);
        user.setFirstName("John");
        user.setLastName("Doe");
        user.setEmail(email);
        user.setPhoneNumber("08012345678");
        return user;
    }

    private Account buildAccount(Long id, String accountNumber, User user) {
        Account account = new Account();
        account.setId(id);
        account.setAccountNumber(accountNumber);
        account.setUser(user);
        return account;
    }

    private WalletBalance buildWallet(Long id, BigDecimal balance, Account account) {
        WalletBalance wallet = new WalletBalance();
        wallet.setId(id);
        wallet.setBalance(balance);
        wallet.setAccount(account);
        return wallet;
    }

    // =========================================================================
    // CREATE USER & ACCOUNT
    // =========================================================================

    @Nested
    @DisplayName("createUserAndAccount()")
    class CreateUserAndAccountTests {

        private CreateUserDto validDto;

        @BeforeEach
        void setUp() {
            validDto = new CreateUserDto("Vendor", "Doe", "Vendor@example.com", "08012345698");
        }

        @Test
        @DisplayName("Should create user and account successfully")
        void shouldCreateUserAndAccountSuccessfully() {
            User savedUser = buildUser(1L, "vendor@example.com");
            Account savedAccount = buildAccount(1L, "08012345698", savedUser);

            when(userRepo.existsByEmail("vendor@example.com")).thenReturn(false);
            when(accountRepo.existsByAccountNumber(anyString())).thenReturn(false);
            when(userRepo.save(any(User.class))).thenReturn(savedUser);
            when(accountRepo.save(any(Account.class))).thenReturn(savedAccount);
            when(walletBalanceRepo.save(any(WalletBalance.class))).thenAnswer(i -> i.getArgument(0));

            ApiResponse<UserAccountResponse> response = doService.createUserAndAccount(validDto);

            assertThat(response.isSuccess()).isTrue();
            assertThat(response.getMessage()).isEqualTo("User and account created successfully");
            assertThat(response.getData().getEmail()).isEqualTo("vendor@example.com");
            assertThat(response.getData().getBalance()).isEqualByComparingTo(BigDecimal.ZERO);

            verify(userRepo).save(any(User.class));
            verify(accountRepo).save(any(Account.class));
            verify(walletBalanceRepo).save(any(WalletBalance.class));
        }



        @Test
        @DisplayName("Should fail when email is null")
        void shouldFailWhenEmailIsNull() {
            validDto.setEmail(null);

            ApiResponse<UserAccountResponse> response = doService.createUserAndAccount(validDto);

            assertThat(response.isSuccess()).isFalse();
            assertThat(response.getMessage()).isEqualTo("Email is required");
        }

        @Test
        @DisplayName("Should fail when email is blank")
        void shouldFailWhenEmailIsBlank() {
            validDto.setEmail("   ");

            ApiResponse<UserAccountResponse> response = doService.createUserAndAccount(validDto);

            assertThat(response.isSuccess()).isFalse();
            assertThat(response.getMessage()).isEqualTo("Email is required");
        }



        @Test
        @DisplayName("Should normalise email to lowercase before saving")
        void shouldNormaliseEmailToLowercase() {
            validDto.setEmail("JOHN@EXAMPLE.COM");
            User savedUser = buildUser(1L, "john@example.com");
            Account savedAccount = buildAccount(1L, "1234567890", savedUser);

            when(userRepo.existsByEmail("john@example.com")).thenReturn(false);
            when(accountRepo.existsByAccountNumber(anyString())).thenReturn(false);
            when(userRepo.save(any(User.class))).thenReturn(savedUser);
            when(accountRepo.save(any(Account.class))).thenReturn(savedAccount);
            when(walletBalanceRepo.save(any(WalletBalance.class))).thenAnswer(i -> i.getArgument(0));

            ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
            doService.createUserAndAccount(validDto);
            verify(userRepo).save(userCaptor.capture());

            assertThat(userCaptor.getValue().getEmail()).isEqualTo("john@example.com");
        }

        @Test
        @DisplayName("Should set initial wallet balance to zero")
        void shouldSetInitialBalanceToZero() {
            User savedUser = buildUser(1L, "john@example.com");
            Account savedAccount = buildAccount(1L, "1234567890", savedUser);

            when(userRepo.existsByEmail(anyString())).thenReturn(false);
            when(accountRepo.existsByAccountNumber(anyString())).thenReturn(false);
            when(userRepo.save(any())).thenReturn(savedUser);
            when(accountRepo.save(any())).thenReturn(savedAccount);

            ArgumentCaptor<WalletBalance> walletCaptor = ArgumentCaptor.forClass(WalletBalance.class);
            when(walletBalanceRepo.save(walletCaptor.capture())).thenAnswer(i -> i.getArgument(0));

            doService.createUserAndAccount(validDto);

            assertThat(walletCaptor.getValue().getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        }
    }

    // =========================================================================
    // FUND ACCOUNT
    // =========================================================================

    @Nested
    @DisplayName("fundAccount()")
    class FundAccountTests {

        @Test
        @DisplayName("Should fund account successfully")
        void shouldFundAccountSuccessfully() {
            User user = buildUser(1L, "john@example.com");
            Account account = buildAccount(1L, "1234567890", user);
            WalletBalance wallet = buildWallet(1L, BigDecimal.ZERO, account);

            when(accountRepo.findByAccountNumber("1234567890")).thenReturn(Optional.of(account));
            when(walletBalanceRepo.findByAccount(account)).thenReturn(Optional.of(wallet));
            when(walletBalanceRepo.save(any())).thenAnswer(i -> i.getArgument(0));

            FundAccountDto dto = new FundAccountDto("1234567890", new BigDecimal("5000.00"));
            ApiResponse<String> response = doService.fundAccount(dto);

            assertThat(response.isSuccess()).isTrue();
            assertThat(wallet.getBalance()).isEqualByComparingTo(new BigDecimal("5000.00"));
        }

        @Test
        @DisplayName("Should fail when account does not exist")
        void shouldFailWhenAccountNotFound() {
            when(accountRepo.findByAccountNumber("9999999999")).thenReturn(Optional.empty());

            FundAccountDto dto = new FundAccountDto("9999999999", new BigDecimal("1000.00"));
            ApiResponse<String> response = doService.fundAccount(dto);

            assertThat(response.isSuccess()).isFalse();
            assertThat(response.getMessage()).contains("Account not found");
        }

        @Test
        @DisplayName("Should fail when amount is zero")
        void shouldFailWhenAmountIsZero() {
            FundAccountDto dto = new FundAccountDto("1234567890", BigDecimal.ZERO);
            ApiResponse<String> response = doService.fundAccount(dto);

            assertThat(response.isSuccess()).isFalse();
            assertThat(response.getMessage()).isEqualTo("Fund amount must be greater than zero");
        }

        @Test
        @DisplayName("Should fail when amount is negative")
        void shouldFailWhenAmountIsNegative() {
            FundAccountDto dto = new FundAccountDto("1234567890", new BigDecimal("-500.00"));
            ApiResponse<String> response = doService.fundAccount(dto);

            assertThat(response.isSuccess()).isFalse();
            assertThat(response.getMessage()).isEqualTo("Fund amount must be greater than zero");
        }

        @Test
        @DisplayName("Should accumulate balance on multiple fundings")
        void shouldAccumulateBalance() {
            User user = buildUser(1L, "john@example.com");
            Account account = buildAccount(1L, "1234567890", user);
            WalletBalance wallet = buildWallet(1L, new BigDecimal("2000.00"), account);

            when(accountRepo.findByAccountNumber("1234567890")).thenReturn(Optional.of(account));
            when(walletBalanceRepo.findByAccount(account)).thenReturn(Optional.of(wallet));
            when(walletBalanceRepo.save(any())).thenAnswer(i -> i.getArgument(0));

            FundAccountDto dto = new FundAccountDto("1234567890", new BigDecimal("3000.00"));
            doService.fundAccount(dto);

            assertThat(wallet.getBalance()).isEqualByComparingTo(new BigDecimal("5000.00"));
        }
    }

    // =========================================================================
    // GET ACCOUNT BALANCE
    // =========================================================================

    @Nested
    @DisplayName("getAccountBalance()")
    class GetAccountBalanceTests {

        @Test
        @DisplayName("Should return account balance successfully")
        void shouldReturnBalanceSuccessfully() {
            User user = buildUser(1L, "john@example.com");
            Account account = buildAccount(1L, "1234567890", user);
            WalletBalance wallet = buildWallet(1L, new BigDecimal("3500.00"), account);

            when(accountRepo.findByAccountNumber("1234567890")).thenReturn(Optional.of(account));
            when(walletBalanceRepo.findByAccount(account)).thenReturn(Optional.of(wallet));

            ApiResponse<UserAccountResponse> response = doService.getAccountBalance("1234567890");

            assertThat(response.isSuccess()).isTrue();
            assertThat(response.getData().getBalance()).isEqualByComparingTo(new BigDecimal("3500.00"));
            assertThat(response.getData().getAccountNumber()).isEqualTo("1234567890");
        }

        @Test
        @DisplayName("Should fail when account does not exist")
        void shouldFailWhenAccountNotFound() {
            when(accountRepo.findByAccountNumber("0000000000")).thenReturn(Optional.empty());

            ApiResponse<UserAccountResponse> response = doService.getAccountBalance("0000000000");

            assertThat(response.isSuccess()).isFalse();
            assertThat(response.getMessage()).contains("Account not found");
        }

        @Test
        @DisplayName("Should return correct user details with balance")
        void shouldReturnCorrectUserDetails() {
            User user = buildUser(1L, "john@example.com");
            Account account = buildAccount(1L, "1234567890", user);
            WalletBalance wallet = buildWallet(1L, new BigDecimal("7500.00"), account);

            when(accountRepo.findByAccountNumber("1234567890")).thenReturn(Optional.of(account));
            when(walletBalanceRepo.findByAccount(account)).thenReturn(Optional.of(wallet));

            ApiResponse<UserAccountResponse> response = doService.getAccountBalance("1234567890");

            UserAccountResponse data = response.getData();
            assertThat(data.getFirstName()).isEqualTo("John");
            assertThat(data.getLastName()).isEqualTo("Doe");
            assertThat(data.getEmail()).isEqualTo("john@example.com");
            assertThat(data.getBalance()).isEqualByComparingTo(new BigDecimal("7500.00"));
        }
    }
}
