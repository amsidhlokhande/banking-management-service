package com.amsidh.mvc.keymanager.dto;

import java.time.Instant;

public record KeyRotationResponse(
        String activeKid,
        String algorithm,
        Instant activatedAt,
        int verifyOnlyKeyCount
) {
}
