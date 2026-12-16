package com.amsidh.mvc.account.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Set;

/**
 * Helper validating staff roles vs customer resource ownership from the current JWT security context.
 */
public final class SecurityContextHelper {

    private static final Set<String> PRIV_ROLES = Set.of(
            "ROLE_ADMIN", "ROLE_BANK_TELLER", "ROLE_KYC_OFFICER", "ROLE_SERVICE"
    );

    private SecurityContextHelper() {
    }

    public static boolean isPrivilegedStaffOrService() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return true;
        }
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(PRIV_ROLES::contains);
    }

    public static String currentCustomerIdOrThrow() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            String cid = jwt.getClaimAsString("customerId");
            if (cid != null && !cid.isBlank()) {
                return cid;
            }
        }
        throw new AccessDeniedException("Customer token does not contain a valid customerId claim.");
    }

    public static void assertOwnerOrStaff(String resourceCustomerId) {
        if (isPrivilegedStaffOrService()) {
            return;
        }
        String tokenCustomerId = currentCustomerIdOrThrow();
        if (!tokenCustomerId.equals(resourceCustomerId)) {
            throw new AccessDeniedException("Forbidden: you can only access your own bank account.");
        }
    }
}
