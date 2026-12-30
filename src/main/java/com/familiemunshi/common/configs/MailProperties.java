package com.familiemunshi.common.configs;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Outgoing e-mail. {@code provider=none} (default) only logs that a mail
 * would have been sent; {@code provider=microsoft} sends through Microsoft
 * Graph with an Entra ID app (client credentials, Mail.Send application
 * permission limited to the sender mailbox).
 */
@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "mail")
public class MailProperties {

    /** none | microsoft */
    private String provider = "none";

    /** Mailbox the app sends as, e.g. noreply@familiemunshi.de. */
    private String from = "";

    private Microsoft microsoft = new Microsoft();

    @Getter
    @Setter
    public static class Microsoft {
        private String tenantId = "";
        private String clientId = "";
        private String clientSecret = "";
        /** Copy sent mails into the sender's Sent Items folder. */
        private boolean saveToSentItems = false;
        /** Overridable for tests only. */
        private String authorityUrl = "https://login.microsoftonline.com";
        private String graphUrl = "https://graph.microsoft.com";
    }
}
