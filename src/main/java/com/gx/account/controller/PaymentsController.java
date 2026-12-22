package com.gx.account.controller;

import com.gx.account.api.PaymentsApi;
import com.gx.account.model.CreatePaymentRequest;
import com.gx.account.model.Payment;
import com.gx.account.model.PaymentEntity;
import com.gx.account.service.BankingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class PaymentsController implements PaymentsApi {
    private final BankingService bankingService;

    public PaymentsController(BankingService bankingService) {
        this.bankingService = bankingService;
    }

    @Override
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Payment> createPayment(CreatePaymentRequest request) {
        PaymentEntity entity = bankingService.createPayment(
                SecurityContextHolder.getContext().getAuthentication(),
                request.getSourceAccountNumber(),
                request.getDestinationAccountNumber(),
                request.getDestinationIfscCode(),
                BigDecimal.valueOf(request.getAmount()));
        String direction = bankingService.getPaymentDirections(
            SecurityContextHolder.getContext().getAuthentication(), List.of(entity)).get(entity.getPaymentId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toContract(entity, direction));
    }

    @Override
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<List<Payment>> getCustomerPayments() {
        List<PaymentEntity> transactions = bankingService.getCustomerPayments(
            SecurityContextHolder.getContext().getAuthentication());
        Map<String, String> directions = bankingService.getPaymentDirections(
            SecurityContextHolder.getContext().getAuthentication(), transactions);
        List<Payment> result = transactions.stream()
            .map(entity -> toContract(entity, directions.get(entity.getPaymentId())))
                .toList();
        return ResponseEntity.ok(result);
    }

    private static Payment toContract(PaymentEntity entity, String direction) {
        Payment payment = new Payment(
                UUID.fromString(entity.getPaymentId()),
                entity.getSourceAccountNumber(),
                entity.getDestinationAccountNumber(),
                entity.getDestinationIfscCode(),
                entity.getAmount().doubleValue(),
                Payment.CurrencyEnum.INR,
                Payment.StatusEnum.COMPLETED,
                OffsetDateTime.ofInstant(entity.getCreatedAt(), ZoneOffset.UTC));
            payment.setDirection(Payment.DirectionEnum.fromValue(direction));
            return payment;
    }
}
