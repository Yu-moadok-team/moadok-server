package com.moadok.server.cancellation;

public record CancellationLinkResponse(
        String serviceCode,
        String serviceName,
        String cancellationUrl
) {
}
