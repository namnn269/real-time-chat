package com.namnn.myrealtimechat.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscriptionEntity, Long> {
    Optional<PushSubscriptionEntity> findByEndpointHash(String endpointHash);

    List<PushSubscriptionEntity> findByUserId(Long userId);
}
