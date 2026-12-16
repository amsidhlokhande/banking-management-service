package com.amsidh.mvc.keymanager.dto;

import java.util.List;

public record UserInfoResponse(
        String username,
        String fullName,
        String email,
        String customerId,
        List<String> roles,
        List<String> scope
) {
}
