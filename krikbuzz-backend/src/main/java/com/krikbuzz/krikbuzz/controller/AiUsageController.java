package com.krikbuzz.krikbuzz.controller;

import com.krikbuzz.krikbuzz.service.AiQuota;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AiUsageController {
    private final AiQuota quota;

    @GetMapping("/api/admin/ai-usage")
    public AiQuota.Usage usage() {
        return quota.today();
    }
}
