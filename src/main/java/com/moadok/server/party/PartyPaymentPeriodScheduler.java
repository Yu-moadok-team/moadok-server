package com.moadok.server.party;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PartyPaymentPeriodScheduler {
    private final PartyService service;

    // 구독의 다음 결제일이 갱신된 파티를 정기적으로 정산 주기와 동기화합니다.
    // 서버가 꺼져 있던 동안의 변경도 다음 실행 시 처리됩니다.
    @Scheduled(cron = "0 */5 * * * *", zone = "Asia/Seoul")
    public void reconcile() {
        service.reconcilePaymentPeriods();
    }
}
