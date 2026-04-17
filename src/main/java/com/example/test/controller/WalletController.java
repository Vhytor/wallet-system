package com.example.test.controller;

import com.example.test.dto.CreateUserDto;
import com.example.test.dto.DoTransDto;
import com.example.test.dto.FundAccountDto;
import com.example.test.dto.response.ApiResponse;
import com.example.test.dto.response.UserAccountResponse;
import com.example.test.model.Transaction;
import com.example.test.service.ServiceCall;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
@Slf4j
public class WalletController {

    private final ServiceCall serviceCall;

    @PostMapping("/create-user")
    public ResponseEntity<ApiResponse<UserAccountResponse>> createUser(@Valid
            @RequestBody CreateUserDto dto) {

        ApiResponse<UserAccountResponse> response = serviceCall.createUserAndAccount(dto);
        HttpStatus status = response.isSuccess() ? HttpStatus.CREATED : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(response);
    }

    @PostMapping("/fund")
    public ResponseEntity<ApiResponse<String>> fundAccount(
            @RequestBody FundAccountDto dto) {

        ApiResponse<String> response = serviceCall.fundAccount(dto);
        HttpStatus status = response.isSuccess() ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(response);
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<String>> transfer(
            @RequestBody DoTransDto dto) {

        ApiResponse<String> response = serviceCall.doIntraTransfer(dto);
        HttpStatus status = response.isSuccess() ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/balance/{accountNumber}")
    public ResponseEntity<ApiResponse<UserAccountResponse>> getBalance(
            @PathVariable String accountNumber) {

        ApiResponse<UserAccountResponse> response = serviceCall.getAccountBalance(accountNumber);
        HttpStatus status = response.isSuccess() ? HttpStatus.OK : HttpStatus.NOT_FOUND;
        return ResponseEntity.status(status).body(response);
    }
    @GetMapping("/transactions/{accountNumber}")
    public ResponseEntity<ApiResponse<List<Transaction>>> getTransactions(
            @PathVariable String accountNumber) {
        return ResponseEntity.ok(serviceCall.getTransactionHistory(accountNumber));
    }
}
