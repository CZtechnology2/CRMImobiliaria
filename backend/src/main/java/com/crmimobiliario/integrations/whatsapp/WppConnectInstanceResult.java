package com.crmimobiliario.integrations.whatsapp;

public record WppConnectInstanceResult(String status, String qrCodeBase64, String phoneCode, String token) {
}
