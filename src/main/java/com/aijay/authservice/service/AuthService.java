package com.aijay.authservice.service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.beans.factory.annotation.Autowired;


import com.aijay.authservice.dto.ApiResponse;
import com.aijay.authservice.dto.AuthResponse;
import com.aijay.authservice.dto.ForgotPasswordRequest;
import com.aijay.authservice.dto.LoginRequest;
import com.aijay.authservice.dto.RefreshTokenRequest;
import com.aijay.authservice.dto.ResetPasswordRequest;
import com.aijay.authservice.dto.UserClaims;
import com.aijay.authservice.model.RefreshToken;
import com.aijay.authservice.model.User;
import com.aijay.authservice.repository.RefreshTokenRepository;
import com.aijay.authservice.repository.UserRepository;


import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {
    
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtilService jwtUtil;
    private final AuthenticationManager authenticationManager;
    
    
    Autowired
    private final WebClient webClient;
    
    @Value("${jwt.refresh-token-expiration}")
    private Long REFRESH_TOKEN_EXPIRATION;
    
    @Value("${otp.expiration-minutes}")
    private Integer OTP_EXPIRATION_MINUTES;
    
    @Transactional
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
        );
        
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow();
        
        if (!user.isEnabled()) {
            throw new RuntimeException("Account is disabled");
        }
        
        return generateAuthResponse(user);
    }
    
    @Transactional
    public ApiResponse forgotPassword(ForgotPasswordRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("User not found with this email"));
        
        String otp = generateOTP();
        user.setResetOtp(passwordEncoder.encode(otp));
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(OTP_EXPIRATION_MINUTES));
        userRepository.save(user);
        
        emailService.sendOtpEmail(user.getEmail(), otp);
        
        return ApiResponse.builder()
                .success(true)
                .message("OTP has been sent to your email")
                .build();
    }
    
    @Transactional
    public ApiResponse resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new RuntimeException("Passwords do not match");
        }
        
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        if (user.getResetOtp() == null || user.getOtpExpiry() == null) {
            throw new RuntimeException("No OTP request found. Please request a new OTP");
        }
        
        if (LocalDateTime.now().isAfter(user.getOtpExpiry())) {
            throw new RuntimeException("OTP has expired. Please request a new one");
        }
        
        if (!passwordEncoder.matches(request.getOtp(), user.getResetOtp())) {
            throw new RuntimeException("Invalid OTP");
        }
        
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setResetOtp(null);
        user.setOtpExpiry(null);
        userRepository.save(user);
        
        refreshTokenRepository.deleteByUser(user);
        
        return ApiResponse.builder()
                .success(true)
                .message("Password reset successful")
                .build();
    }
    
    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(request.getRefreshToken())
                .orElseThrow(() -> new RuntimeException("Invalid refresh token"));
        
        if (refreshToken.isExpired()) {
            refreshTokenRepository.delete(refreshToken);
            throw new RuntimeException("Refresh token has expired");
        }
        
        return generateAuthResponse(refreshToken.getUser());
    }
    
    private AuthResponse generateAuthResponse(User user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("role", user.getRole());
        claims.put("firstName", user.getFirstName());
        claims.put("lastName", user.getLastName());
        
        UserDetails userDetails = new org.springframework.security.core.userdetails.User(
                user.getEmail(),
                user.getPassword(),
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + user.getRole()))
        );
        
        String accessToken = jwtUtil.generateToken(userDetails, claims);
        String refreshTokenString = generateRefreshToken(user);
        
        UserClaims userClaims = UserClaims.builder()
                .id(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .role(user.getRole())
                .build();
        
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenString)
                .tokenType("Bearer")
                .user(userClaims)
                .build();
    }
    
    private String generateRefreshToken(User user) {
        refreshTokenRepository.deleteByUser(user);
        
        String token = UUID.randomUUID().toString();
        
        RefreshToken refreshToken = RefreshToken.builder()
                .token(token)
                .user(user)
                .expiryDate(LocalDateTime.now().plusMinutes(REFRESH_TOKEN_EXPIRATION))
                .createdAt(LocalDateTime.now())
                .build();
        
        refreshTokenRepository.save(refreshToken);
        return token;
    }
    
    private String generateOTP() {
        Random random = new Random();
        int otp = 100000 + random.nextInt(900000);
        return String.valueOf(otp);
    }
}
//
//import java.time.LocalDateTime;
//import java.time.ZoneId;
//import java.util.Map;
//import java.util.Set;
//import java.util.UUID;
//
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.security.authentication.AuthenticationManager;
//import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
//import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
//import org.springframework.stereotype.Service;
//
//import com.aijay.authservice.dto.EmailRequest;
//import com.aijay.authservice.dto.RegisterRequest;
//import com.aijay.authservice.model.User;
//import com.aijay.authservice.model.VerificationToken;
//import com.aijay.authservice.model.PasswordResetToken;
//import com.aijay.authservice.repository.UserRepository;
//import com.aijay.authservice.repository.VerificationTokenRepository;
//import com.aijay.authservice.repository.PasswordResetTokenRepository;
//import com.aijay.authservice.utils.JwtUtil;
//
//@Service
//public class AuthService {
//
//    @Autowired
//    private AuthenticationManager authenticationManager;
//
//    @Autowired
//    private UserRepository userRepository;
//
//    @Autowired
//    private JwtUtil jwtUtil;
//
//    @Autowired
//    private VerificationTokenRepository verificationTokenRepository;
//
//    @Autowired
//    private PasswordResetTokenRepository passwordResetTokenRepository;
//
//    @Autowired 
//    private NotificationPublisher notificationPublisher;
//
//    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
//
//    // ---------- LOGIN ----------
//    public Map<String, Object> login(String username, String password) {
//        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, password));
//        User user = userRepository.findByUsername(username).orElseThrow(() -> new RuntimeException("User not found"));
//        String token = jwtUtil.generateToken(username);
//        return Map.of("user", user, "accessToken", token);
//    }
//
//    // ---------- REGISTER ----------
//    public User register(RegisterRequest request) {
//        User user = new User();
//        user.setFullname(request.getFullName());
//        user.setUsername(request.getUsername());
//        user.setPassword(passwordEncoder.encode(request.getPassword()));
//        user.setEmail(request.getEmail());
//        user.setPhoneNo(request.getPhoneNumber());
//        user.setRoles(Set.of("ROLE_USER"));
//        user.setVerified(false);
//        userRepository.save(user);
//
//        String token = UUID.randomUUID().toString();
//        VerificationToken vt = new VerificationToken(token,user);
//        verificationTokenRepository.save(vt);
//
//
//		notificationPublisher.publishEmailEvent(new EmailRequest(
//        	    user.getEmail(),
//        	    "Welcome to B2B Services!",
//        	    "Please verify your account by clicking the link: http://localhost:8080/auth/verify?token=\" + token"
//        	));
////        sendEmail(user.getEmail(), "Verify your email",
////                "Click to verify: http://localhost:8080/auth/verify?token=" + token);
//        return user;
//    }
//
//    // ---------- EMAIL VERIFICATION ----------
//    public void verifyEmail(String token) {
//        VerificationToken vt = verificationTokenRepository.findByToken(token)
//                .orElseThrow(() -> new RuntimeException("Invalid token"));
//
//        // Convert Date → LocalDateTime
//        LocalDateTime expiryDateTime = vt.getExpiryDate().toInstant(null)
//                .atZone(ZoneId.systemDefault())
//                .toLocalDateTime();
//
//        if (expiryDateTime.isBefore(LocalDateTime.now())) {
//            throw new RuntimeException("Token expired");
//        }
//
//        User user = vt.getUser();
//        user.setVerified(true);
//        userRepository.save(user);
//    }
//
//    // ---------- PASSWORD RESET ----------
//    public void requestPasswordReset(String email) {
//        User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("Email not found"));
//        String token = UUID.randomUUID().toString();
//        PasswordResetToken prt = new PasswordResetToken(token, LocalDateTime.now().plusHours(1), user);
//        passwordResetTokenRepository.save(prt);
//        
//        notificationPublisher.publishEmailEvent(new EmailRequest(
//        	    user.getEmail(), "Reset your password", "Click to reset: http://localhost:8080/auth/reset-password?token=" + token));
//    }
//
//    public void resetPassword(String token, String newPassword) {
//        PasswordResetToken prt = passwordResetTokenRepository.findByToken(token)
//                .orElseThrow(() -> new RuntimeException("Invalid token"));
//        if (prt.getExpiryDate().isBefore(LocalDateTime.now()))
//            throw new RuntimeException("Token expired");
//
//        User user = prt.getUser();
//        user.setPassword(passwordEncoder.encode(newPassword));
//        userRepository.save(user);
//    }
//
//
//}