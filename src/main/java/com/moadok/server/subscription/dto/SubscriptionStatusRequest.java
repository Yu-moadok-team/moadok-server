package com.moadok.server.subscription.dto;

import com.moadok.server.subscription.domain.SubscriptionStatus;
import jakarta.validation.constraints.NotNull;

public record SubscriptionStatusRequest(@NotNull SubscriptionStatus status) {}
