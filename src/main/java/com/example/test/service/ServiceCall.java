package com.example.test.service;

import com.example.test.dto.CreateUserDto;
import com.example.test.dto.DoTransDto;
import com.example.test.dto.FundAccountDto;
import com.example.test.dto.response.ApiResponse;
import com.example.test.dto.response.UserAccountResponse;
import com.example.test.model.Transaction;

import java.util.List;

public interface ServiceCall {
    ApiResponse<UserAccountResponse> createUserAndAccount(CreateUserDto dto);
    ApiResponse<String> doIntraTransfer(DoTransDto request);
    ApiResponse<String> fundAccount(FundAccountDto request);
    ApiResponse<UserAccountResponse> getAccountBalance(String accountNumber);
    ApiResponse<List<Transaction>> getTransactionHistory(String accountNumber);





}

