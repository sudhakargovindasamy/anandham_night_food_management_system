package com.anandham.foodmonitor.scheduler;

import com.anandham.foodmonitor.service.NotificationService;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final NotificationService notificationService;

    public ReminderScheduler(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "${app.scheduler.reminder-cron:0 0 18 * * *}")
    public void sendNextDayReminders() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        int count = notificationService.dispatchUpcomingReminders(tomorrow);
        if (count > 0) {
            log.info("Dispatched {} upcoming duty reminders for {}", count, tomorrow);
        }
    }
}
