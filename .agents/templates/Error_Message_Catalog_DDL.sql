-- ==============================================================================
-- Reusable Multi-Lingual Error Catalog DDL (Optional Good-to-Have: G2 i18n)
-- Compatible with MySQL 8.0+ & H2 (MODE=MySQL)
-- ==============================================================================

CREATE TABLE IF NOT EXISTS error_message_catalog (
    service_name VARCHAR(64) NOT NULL,
    error_code VARCHAR(64) NOT NULL,
    language_code VARCHAR(10) NOT NULL,
    error_message VARCHAR(500) NOT NULL,
    http_status_code INT NOT NULL,
    remediation_hint VARCHAR(500) DEFAULT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP NOT NULL,
    PRIMARY KEY (service_name, error_code, language_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_service_error ON error_message_catalog (service_name, error_code);

-- Sample Baseline Seed Rows (Replace {{SERVICE_NAME}} per microservice)
INSERT INTO error_message_catalog (service_name, error_code, language_code, error_message, http_status_code, remediation_hint)
VALUES
    ('{{SERVICE_NAME}}', 'ERR_RESOURCE_NOT_FOUND', 'en', 'Requested resource was not found: {0}', 404, 'Verify identifier and retry.'),
    ('{{SERVICE_NAME}}', 'ERR_RESOURCE_NOT_FOUND', 'hi', 'अनुरोधित संसाधन नहीं मिला: {0}', 404, 'पहचानकर्ता जांचें और पुनः प्रयास करें।'),
    ('{{SERVICE_NAME}}', 'ERR_RESOURCE_NOT_FOUND', 'mr', 'विनंती केलेला डेटा सापडला नाही: {0}', 404, 'आयडी तपासा आणि पुन्हा प्रयत्न करा.'),
    ('{{SERVICE_NAME}}', 'ERR_VALIDATION_FAILED', 'en', 'Request validation failed: {0}', 400, 'Fix validationErrors fields and resubmit.'),
    ('{{SERVICE_NAME}}', 'ERR_INTERNAL_SERVER_ERROR', 'en', 'An unexpected internal error occurred.', 500, 'Contact support with correlationId.');
