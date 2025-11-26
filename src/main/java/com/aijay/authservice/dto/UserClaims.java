package com.aijay.authservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

//User Claims
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserClaims {
 private Long id;
 private String email;
 private String firstName;
 private String lastName;
 private String role;
}