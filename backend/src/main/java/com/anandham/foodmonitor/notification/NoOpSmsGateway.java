package com.anandham.foodmonitor.notification;

import com.anandham.foodmonitor.entity.NotificationDeliveryStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.sms.provider", havingValue = "NONE", matchIfMissing = true)
public class NoOpSmsGateway implements SmsGateway {

    @Override
    public String getProviderName() {
        return "NONE";
    }

    @Override
    public SmsDeliveryResult sendSms(String phoneNumber, String message) {
        return new SmsDeliveryResult(
                NotificationDeliveryStatus.PROVIDER_NOT_CONFIGURED,
                getProviderName(),
                null,
                "External SMS gateway is not configured (set SMS_PROVIDER=HTTP_GATEWAY to enable)");
    }
}
