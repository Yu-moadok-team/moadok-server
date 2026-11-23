package com.moadok.server.cancellation;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cancel-urls")
@RequiredArgsConstructor
public class CancellationLinkController {
    private final CancellationLinkService service;

    @GetMapping
    public List<CancellationLinkResponse> getAll(@RequestParam(defaultValue = "false") boolean viaGooglePlay) {
        return service.findAll(viaGooglePlay);
    }

    @GetMapping("/{serviceCode}")
    public CancellationLinkResponse getOne(@PathVariable String serviceCode,
            @RequestParam(defaultValue = "false") boolean viaGooglePlay) {
        return service.findOne(serviceCode, viaGooglePlay);
    }
}
