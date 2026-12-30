package com.familiemunshi.service.mail;

/** Keeps addresses out of logs: "jane.doe@example.com" → "j***@example.com". */
final class EmailMasking {

    private EmailMasking() {
    }

    static String mask(String address) {
        int at = address == null ? -1 : address.indexOf('@');
        if (at <= 0) return "***";
        return address.charAt(0) + "***" + address.substring(at);
    }
}
