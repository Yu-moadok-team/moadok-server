package com.moadok.server.subscription.domain;

import java.time.LocalDate;

public enum BillingCycle {
    MONTHLY, YEARLY, WEEKLY;

    public LocalDate advance(LocalDate date, int billingDay) {
        LocalDate next = switch (this) {
            case MONTHLY -> date.plusMonths(1);
            case YEARLY -> date.plusYears(1);
            case WEEKLY -> date.plusWeeks(1);
        };
        return this == WEEKLY ? next : next.withDayOfMonth(Math.min(billingDay, next.lengthOfMonth()));
    }
}
