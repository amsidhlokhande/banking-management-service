package com.amsidh.mvc.keymanager.repository;

import com.amsidh.mvc.keymanager.entity.SigningKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SigningKeyRepository extends JpaRepository<SigningKey, Long> {
    Optional<SigningKey> findFirstByStatusOrderByActivatedAtDesc(SigningKey.SigningKeyStatus status);
    List<SigningKey> findAllByStatusIn(Collection<SigningKey.SigningKeyStatus> statuses);
}
