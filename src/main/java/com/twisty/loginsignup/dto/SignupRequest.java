package com.twisty.loginsignup.dto;

import lombok.Data;

@Data
public class SignupRequest {
    private String username;
    private String email;
    private String password;
    private String role; // "ADMIN", "SELLER", or "BUYER"
}