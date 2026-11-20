package com.moadok.server.image;

import com.moadok.server.common.exception.BusinessException;
import com.moadok.server.common.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ServiceIconController {
    private final ServiceIconSearch search;

    @GetMapping("/api/service-icons")
    public List<ServiceIconSearch.Icon> find(@RequestParam(defaultValue = "") String serviceName) {
        String name = serviceName.strip();
        if (name.isEmpty() || name.length() > 30 || name.codePoints().noneMatch(Character::isLetterOrDigit)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return search.find(name);
    }
}
