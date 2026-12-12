package com.crossborder.procurement.common;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ErrorResponse(
        String code,
        String message,
        Map<String, String> fieldErrors,
        List<String> details,
        String path,
        Instant timestamp
) {
}
