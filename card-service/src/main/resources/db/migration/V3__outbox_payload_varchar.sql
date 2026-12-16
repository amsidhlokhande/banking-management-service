ALTER TABLE `outbox_events`
    MODIFY COLUMN `payload` varchar(4000) COLLATE utf8mb4_unicode_ci NOT NULL;
