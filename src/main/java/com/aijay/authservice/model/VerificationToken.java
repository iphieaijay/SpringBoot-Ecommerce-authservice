package com.aijay.authservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
@Getter
@Setter
@NoArgsConstructor
@Entity

public class VerificationToken {

	public VerificationToken(String token, User user) {
	       this.setToken(token);
	       this.setUser(user);
	       this.setExpiryDate(LocalDateTime.now().plusMinutes(15)); 
	  }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String token;

    private LocalDateTime expiryDate;

    @ManyToOne
    private User user;


}
