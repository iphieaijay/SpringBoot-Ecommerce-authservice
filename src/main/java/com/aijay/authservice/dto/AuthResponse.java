package com.aijay.authservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

//Auth Response
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
 private String accessToken;
 private String refreshToken;
 private String tokenType = "Bearer";
 private UserClaims user; 
 private Long expiresIn;
}