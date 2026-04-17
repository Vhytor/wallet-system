package com.example.test.repo;

import com.example.test.model.Account;
import com.example.test.model.WalletBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WalletBalanceRepo extends JpaRepository<WalletBalance,Long> {
    Optional<WalletBalance> findByAccount(Account account);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WalletBalance w WHERE w.account = :account")
    Optional<WalletBalance> findByAccountWithLock(@Param("account") Account account);

}
