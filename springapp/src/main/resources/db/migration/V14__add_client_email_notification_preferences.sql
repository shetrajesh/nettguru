ALTER TABLE clients
ADD COLUMN report_ready_notification BOOLEAN NOT NULL DEFAULT TRUE,
ADD COLUMN document_request_notification BOOLEAN NOT NULL DEFAULT TRUE;