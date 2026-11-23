package com.moadok.server.subscription.controller;

import com.moadok.server.subscription.domain.SubscriptionStatus;
import com.moadok.server.subscription.dto.SubscriptionBatchRequest;
import com.moadok.server.subscription.dto.SubscriptionBatchResponse;
import com.moadok.server.subscription.dto.SubscriptionCreateRequest;
import com.moadok.server.subscription.dto.SubscriptionResponse;
import com.moadok.server.subscription.service.SubscriptionService;
import com.moadok.server.subscription.dto.SubscriptionStatusRequest;
import com.moadok.server.subscription.dto.PaymentResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubscriptionResponse create(@Valid @RequestBody SubscriptionCreateRequest request) {
        return subscriptionService.create(request);
    }

    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public SubscriptionBatchResponse createBatch(
            @Valid @RequestBody SubscriptionBatchRequest request) {
        return subscriptionService.createBatch(request);
    }

    @GetMapping
    public List<SubscriptionResponse> findAll(
            @RequestParam(required = false) SubscriptionStatus status) {
        return subscriptionService.findAll(status);
    }

    @GetMapping("/{id}")
    public SubscriptionResponse findById(@PathVariable Long id) {
        return subscriptionService.findById(id);
    }

    @PutMapping("/{id}")
    public SubscriptionResponse update(@PathVariable Long id,
            @Valid @RequestBody SubscriptionCreateRequest request) {
        return subscriptionService.update(id, request);
    }

    @PatchMapping("/{id}")
    public SubscriptionResponse changeStatus(@PathVariable Long id,
            @Valid @RequestBody SubscriptionStatusRequest request) {
        return subscriptionService.changeStatus(id, request.status());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        subscriptionService.delete(id);
    }

    @GetMapping("/{id}/payments")
    public List<PaymentResponse> payments(@PathVariable Long id) {
        return subscriptionService.payments(id);
    }
}
