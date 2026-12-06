package com.anandham.foodmonitor.repository;

import com.anandham.foodmonitor.entity.Notification;
import com.anandham.foodmonitor.entity.NotificationChannel;
import com.anandham.foodmonitor.entity.NotificationType;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface NotificationRepository extends JpaRepository<Notification, Long>, JpaSpecificationExecutor<Notification> {
    List<Notification> findByRecipientMemberIdAndChannelOrderByCreatedAtDesc(Long memberId, NotificationChannel channel);
    long countByRecipientMemberIdAndChannelAndReadFalse(Long memberId, NotificationChannel channel);
    List<Notification> findAllByOrderByCreatedAtDesc();

    boolean existsByRecipientMemberIdAndTypeAndReferenceDateAndChannel(
            Long memberId,
            NotificationType type,
            LocalDate referenceDate,
            NotificationChannel channel);

    boolean existsByRecipientMemberIdAndTypeAndReferenceDateAndChannelAndTitle(
            Long memberId,
            NotificationType type,
            LocalDate referenceDate,
            NotificationChannel channel,
            String title);
}
