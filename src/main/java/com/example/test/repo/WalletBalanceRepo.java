package com.example.test.repo;

import com.example.test.model.Account;
import com.example.test.model.WalletBalance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WalletBalanceRepo extends JpaRepository<WalletBalance,Long> {
    Optional<WalletBalance> findByAccount(Account account);

}
