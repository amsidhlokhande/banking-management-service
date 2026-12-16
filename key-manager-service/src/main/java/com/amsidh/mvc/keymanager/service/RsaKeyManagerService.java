package com.amsidh.mvc.keymanager.service;

import com.amsidh.mvc.keymanager.dto.KeyRotationResponse;
import com.amsidh.mvc.keymanager.entity.SigningKey;
import com.amsidh.mvc.keymanager.repository.SigningKeyRepository;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/**
 * Manages persisted RSA-2048 signing keys across replicas so all pods publish identical JWKS
 * and support zero-downtime key rotation.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RsaKeyManagerService implements JWKSource<SecurityContext> {

    private final SigningKeyRepository signingKeyRepository;

    @Transactional
    public SigningKey getOrCreateActiveSigningKey() {
        return signingKeyRepository.findFirstByStatusOrderByActivatedAtDesc(SigningKey.SigningKeyStatus.ACTIVE)
                .orElseGet(this::createInitialActiveKey);
    }

    private SigningKey createInitialActiveKey() {
        try {
            SigningKey created = generateRsaSigningKey("k1-" + UUID.randomUUID().toString().substring(0, 8));
            SigningKey saved = signingKeyRepository.saveAndFlush(created);
            log.info("Initialized persisted RSA-2048 signing key kid={}", saved.getKid());
            return saved;
        } catch (DataIntegrityViolationException ex) {
            return signingKeyRepository.findFirstByStatusOrderByActivatedAtDesc(SigningKey.SigningKeyStatus.ACTIVE)
                    .orElseThrow(() -> ex);
        }
    }

    @Transactional
    public KeyRotationResponse rotateActiveKey() {
        Instant now = Instant.now();
        List<SigningKey> currentActive = signingKeyRepository.findAllByStatusIn(
                List.of(SigningKey.SigningKeyStatus.ACTIVE));
        for (SigningKey old : currentActive) {
            old.setStatus(SigningKey.SigningKeyStatus.VERIFY_ONLY);
            old.setRetiredAt(now);
            signingKeyRepository.save(old);
        }
        SigningKey next = signingKeyRepository.save(generateRsaSigningKey("k-" + UUID.randomUUID().toString().substring(0, 8)));
        int verifyCount = signingKeyRepository.findAllByStatusIn(
                List.of(SigningKey.SigningKeyStatus.VERIFY_ONLY)).size();
        log.info("Rotated signing key to activeKid={} (verifyOnlyCount={})", next.getKid(), verifyCount);
        return new KeyRotationResponse(next.getKid(), next.getAlgorithm(), next.getActivatedAt(), verifyCount);
    }

    @Transactional(readOnly = true)
    public JWKSet publicJwkSet() {
        List<SigningKey> usable = signingKeyRepository.findAllByStatusIn(
                List.of(SigningKey.SigningKeyStatus.ACTIVE, SigningKey.SigningKeyStatus.VERIFY_ONLY));
        if (usable.isEmpty()) {
            usable = List.of(getOrCreateActiveSigningKey());
        }
        List<JWK> publicKeys = usable.stream()
                .map(sk -> (JWK) toRsaJwk(sk).toPublicJWK())
                .toList();
        return new JWKSet(publicKeys);
    }

    @Override
    public List<JWK> get(JWKSelector jwkSelector, SecurityContext context) {
        SigningKey active = getOrCreateActiveSigningKey();
        List<SigningKey> usable = signingKeyRepository.findAllByStatusIn(
                List.of(SigningKey.SigningKeyStatus.ACTIVE, SigningKey.SigningKeyStatus.VERIFY_ONLY));
        if (usable.isEmpty()) {
            usable = List.of(active);
        }
        List<JWK> all = usable.stream().map(sk -> (JWK) toRsaJwk(sk)).toList();
        return jwkSelector.select(new JWKSet(all));
    }

    private SigningKey generateRsaSigningKey(String kid) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair kp = generator.generateKeyPair();
            return SigningKey.builder()
                    .kid(kid)
                    .algorithm("RS256")
                    .publicKeyPem(Base64.getEncoder().encodeToString(kp.getPublic().getEncoded()))
                    .privateKeyPem(Base64.getEncoder().encodeToString(kp.getPrivate().getEncoded()))
                    .status(SigningKey.SigningKeyStatus.ACTIVE)
                    .activatedAt(Instant.now())
                    .build();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate RSA signing key", ex);
        }
    }

    private RSAKey toRsaJwk(SigningKey entity) {
        try {
            KeyFactory kf = KeyFactory.getInstance("RSA");
            RSAPublicKey pub = (RSAPublicKey) kf.generatePublic(
                    new X509EncodedKeySpec(Base64.getDecoder().decode(entity.getPublicKeyPem())));
            RSAPrivateKey priv = (RSAPrivateKey) kf.generatePrivate(
                    new PKCS8EncodedKeySpec(Base64.getDecoder().decode(entity.getPrivateKeyPem())));
            return new RSAKey.Builder(pub)
                    .privateKey(priv)
                    .keyID(entity.getKid())
                    .build();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to reconstruct RSA JWK for kid=" + entity.getKid(), ex);
        }
    }
}
