package com.anandham.foodmonitor.notification;

public interface SmsGateway {
    String getProviderName();
    SmsDeliveryResult sendSms(String phoneNumber, String message);
}
