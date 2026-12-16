package com.amsidh.mvc.account.dto;

import java.time.Instant;
import java.util.List;

/**
 * Result of sweeping inactive accounts into DORMANT status.
 */
public record DormancySweepResponse(
        int sweptCount,
        int inactiveDaysThreshold,
        Instant cutoffTimestamp,
        List<String> affectedAccountNumbers
) {
}
