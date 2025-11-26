package com.aijay.authservice.service;

import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.aijay.authservice.dto.EmailRequest;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;

@Service
public class EmailClient {
    
    private final WebClient webClient;
    
    public EmailClient(WebClient webClient) {
        this.webClient = webClient;
    }
    
    // Synchronous (blocking) call
    public void sendEmailSync(String to, String subject, String body) {
        EmailRequest request = new EmailRequest(to, subject, body);
        
        webClient.post()
                .uri("/api/emails/send")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(String.class)
                .block(); // Blocks until response received
    }
    
    // Asynchronous (non-blocking) call - recommended
    public Mono<String> sendEmailAsync(String to, String subject, String body) {
        EmailRequest request = new EmailRequest(to, subject, body);
        
        return webClient.post()
                .uri("/api/emails/send")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(String.class);
    }
    
    public void sendEmailWithErrorHandling(String to, String subject, String body) {
        EmailRequest request = new EmailRequest(to, subject, body);

        webClient.post()
                .uri("/api/v1/email/send") // ← fixed path
                .bodyValue(request)
                .retrieve()
                .onStatus(
                    HttpStatusCode::isError,
                    response -> response.bodyToMono(String.class)
                            .flatMap(errorBody ->
                                    Mono.error(new RuntimeException("Failed to send email: " + errorBody))
                            )
                )
                .bodyToMono(String.class)
                .doOnSuccess(result ->
                        System.out.println("Email sent: " + result)
                )
                .doOnError(error ->
                        System.err.println("Error sending email: " + error.getMessage())
                )
                .subscribe(); // non-blocking, fire-and-forget
    }
}