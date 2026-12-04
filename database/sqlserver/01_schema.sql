-- SQL Server 2022. Run in SSMS. Change both occurrences of carcare_db for a separate test database.
USE master;
GO
IF DB_ID(N'carcare_db') IS NULL
    CREATE DATABASE [carcare_db] COLLATE Latin1_General_100_CI_AS_SC;
GO
USE [carcare_db];
GO
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET XACT_ABORT ON;
BEGIN TRANSACTION;
CREATE TABLE dbo.roles (
    [role_id] INT IDENTITY(1,1) PRIMARY KEY,
    [role_name] NVARCHAR(50) NOT NULL UNIQUE,
    [description] NVARCHAR(255) NULL,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP
);


CREATE TABLE dbo.users (
    [user_id] INT IDENTITY(1,1) PRIMARY KEY,
    [username] NVARCHAR(50) NOT NULL UNIQUE,
    [password_hash] NVARCHAR(255) NOT NULL,
    [full_name] NVARCHAR(100) NOT NULL,
    [email] NVARCHAR(100) NOT NULL UNIQUE,
    [phone] NVARCHAR(20) NOT NULL UNIQUE,
    [role_id] INT NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    [updated_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_users_role] FOREIGN KEY ([role_id]) REFERENCES [roles] ([role_id]) ON DELETE SET NULL,
    CONSTRAINT ck_users_status CHECK ([status] IN ('ACTIVE', 'INACTIVE', 'LOCKED'))
);


CREATE TABLE dbo.user_roles (
    [user_id] INT NOT NULL,
    [role_id] INT NOT NULL,
    PRIMARY KEY ([user_id], [role_id]),
    CONSTRAINT [fk_ur_user] FOREIGN KEY ([user_id]) REFERENCES [users] ([user_id]) ON DELETE CASCADE,
    CONSTRAINT [fk_ur_role] FOREIGN KEY ([role_id]) REFERENCES [roles] ([role_id]) ON DELETE CASCADE
);


CREATE TABLE dbo.password_reset_tokens (
    [token_id] INT IDENTITY(1,1) PRIMARY KEY,
    [user_id] INT NOT NULL,
    [token_hash] CHAR(64) NOT NULL UNIQUE,
    [expires_at] DATETIME2(0) NOT NULL,
    [used_at] DATETIME2(0) NULL,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_prt_user] FOREIGN KEY ([user_id]) REFERENCES [users] ([user_id]) ON DELETE CASCADE
);
CREATE INDEX idx_prt_user ON dbo.password_reset_tokens ([user_id]);

CREATE TABLE dbo.customers (
    [customer_id] INT IDENTITY(1,1) PRIMARY KEY,
    [user_id] INT NULL,
    [customer_code] NVARCHAR(20) NULL,
    [full_name] NVARCHAR(100) NOT NULL,
    [phone] NVARCHAR(20) NOT NULL UNIQUE,
    [email] NVARCHAR(100) NULL,
    [address] NVARCHAR(255) NULL,
    [membership_level] NVARCHAR(32) NOT NULL DEFAULT 'STANDARD',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    [updated_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_customers_user] FOREIGN KEY ([user_id]) REFERENCES [users] ([user_id]) ON DELETE SET NULL,
    CONSTRAINT ck_customers_membership_level CHECK ([membership_level] IN ('STANDARD', 'SILVER', 'GOLD', 'PLATINUM'))
);
CREATE UNIQUE INDEX uq_customers_user_id ON dbo.customers ([user_id]) WHERE [user_id] IS NOT NULL;
CREATE UNIQUE INDEX uq_customers_customer_code ON dbo.customers ([customer_code]) WHERE [customer_code] IS NOT NULL;

CREATE TABLE dbo.vehicles (
    [vehicle_id] INT IDENTITY(1,1) PRIMARY KEY,
    [customer_id] INT NOT NULL,
    [license_plate] NVARCHAR(20) NOT NULL UNIQUE,
    [brand] NVARCHAR(50) NOT NULL,
    [model] NVARCHAR(50) NOT NULL,
    [year] INT NULL,
    [color] NVARCHAR(30) NULL,
    [vehicle_type] NVARCHAR(32) NOT NULL DEFAULT 'SEDAN',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_vehicles_customer] FOREIGN KEY ([customer_id]) REFERENCES [customers] ([customer_id]) ON DELETE CASCADE,
    CONSTRAINT ck_vehicles_vehicle_type CHECK ([vehicle_type] IN ('SEDAN', 'SUV', 'CUV', 'MPV', 'HATCHBACK', 'PICKUP', 'OTHER', 'TRUCK', 'VAN'))
);


CREATE TABLE dbo.employees (
    [employee_id] INT IDENTITY(1,1) PRIMARY KEY,
    [user_id] INT NULL,
    [employee_code] NVARCHAR(20) NOT NULL UNIQUE,
    [full_name] NVARCHAR(100) NOT NULL,
    [phone] NVARCHAR(20) NOT NULL UNIQUE,
    [email] NVARCHAR(100) NULL,
    [position] NVARCHAR(50) NOT NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    [updated_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_employees_user] FOREIGN KEY ([user_id]) REFERENCES [users] ([user_id]) ON DELETE SET NULL,
    CONSTRAINT ck_employees_status CHECK ([status] IN ('ACTIVE', 'INACTIVE', 'OFF_DUTY'))
);
CREATE UNIQUE INDEX uq_employees_user_id ON dbo.employees ([user_id]) WHERE [user_id] IS NOT NULL;

CREATE TABLE dbo.staff (
    [staff_id] INT IDENTITY(1,1) PRIMARY KEY,
    [employee_id] INT NULL,
    [user_id] INT NOT NULL UNIQUE,
    [position] NVARCHAR(50) NOT NULL,
    [experience_level] NVARCHAR(50) NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_staff_user] FOREIGN KEY ([user_id]) REFERENCES [users] ([user_id]) ON DELETE CASCADE,
    CONSTRAINT [fk_staff_employee] FOREIGN KEY ([employee_id]) REFERENCES [employees] ([employee_id]),
    CONSTRAINT ck_staff_status CHECK ([status] IN ('AVAILABLE', 'BUSY', 'OFF_DUTY'))
);


CREATE TABLE dbo.services (
    [service_id] INT IDENTITY(1,1) PRIMARY KEY,
    [service_name] NVARCHAR(100) NOT NULL,
    [description] NVARCHAR(MAX) NULL,
    [base_price] DECIMAL(12,2) NOT NULL,
    [estimated_duration_minutes] INT NOT NULL DEFAULT 60,
    [bay_type] NVARCHAR(32) NOT NULL DEFAULT 'WASHING',
    [status] NVARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [chk_srv_price] CHECK ([base_price] >= 0),
    CONSTRAINT [chk_srv_duration] CHECK ([estimated_duration_minutes] > 0),
    CONSTRAINT ck_services_bay_type CHECK ([bay_type] IN ('WASHING', 'DETAILING', 'MECHANICAL')),
    CONSTRAINT ck_services_status CHECK ([status] IN ('ACTIVE', 'INACTIVE'))
);
CREATE INDEX idx_srv_status ON dbo.services ([status]);
CREATE INDEX idx_srv_bay_type ON dbo.services ([bay_type]);

CREATE TABLE dbo.service_price_history (
    [history_id] INT IDENTITY(1,1) PRIMARY KEY,
    [service_id] INT NOT NULL,
    [old_price] DECIMAL(12,2) NOT NULL,
    [new_price] DECIMAL(12,2) NOT NULL,
    [effective_date] DATETIME2(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    [changed_by] INT NULL,
    CONSTRAINT [fk_price_service] FOREIGN KEY ([service_id]) REFERENCES [services] ([service_id]) ON DELETE CASCADE,
    CONSTRAINT [fk_price_changed_by] FOREIGN KEY ([changed_by]) REFERENCES [users] ([user_id]) ON DELETE SET NULL
);


CREATE TABLE dbo.technician_skills (
    [skill_id] INT IDENTITY(1,1) PRIMARY KEY,
    [staff_id] INT NOT NULL,
    [service_id] INT NOT NULL,
    [proficiency_level] NVARCHAR(32) NOT NULL DEFAULT 'INTERMEDIATE',
    CONSTRAINT uk_staff_service UNIQUE ([staff_id], [service_id]),
    CONSTRAINT [fk_skill_staff] FOREIGN KEY ([staff_id]) REFERENCES [staff] ([staff_id]) ON DELETE CASCADE,
    CONSTRAINT [fk_skill_service] FOREIGN KEY ([service_id]) REFERENCES [services] ([service_id]) ON DELETE CASCADE,
    CONSTRAINT ck_technician_skills_proficiency_level CHECK ([proficiency_level] IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'EXPERT'))
);


CREATE TABLE dbo.work_shifts (
    [shift_id] INT IDENTITY(1,1) PRIMARY KEY,
    [staff_id] INT NOT NULL,
    [shift_date] DATE NOT NULL,
    [start_time] TIME(0) NOT NULL,
    [end_time] TIME(0) NOT NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    CONSTRAINT [fk_shift_staff] FOREIGN KEY ([staff_id]) REFERENCES [staff] ([staff_id]) ON DELETE CASCADE,
    CONSTRAINT ck_work_shifts_status CHECK ([status] IN ('SCHEDULED', 'ATTENDED', 'ABSENT'))
);
CREATE INDEX idx_ws_staff_date ON dbo.work_shifts ([staff_id], [shift_date], [start_time], [end_time]);

CREATE TABLE dbo.service_bays (
    [bay_id] INT IDENTITY(1,1) PRIMARY KEY,
    [bay_name] NVARCHAR(50) NOT NULL UNIQUE,
    [bay_type] NVARCHAR(50) NOT NULL DEFAULT 'WASHING',
    [status] NVARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_service_bays_status CHECK ([status] IN ('AVAILABLE', 'OCCUPIED', 'MAINTENANCE'))
);


CREATE TABLE dbo.bay_maintenance_schedules (
    [maintenance_id] INT IDENTITY(1,1) PRIMARY KEY,
    [bay_id] INT NOT NULL,
    [start_time] DATETIME2(0) NOT NULL,
    [end_time] DATETIME2(0) NOT NULL,
    [reason] NVARCHAR(255) NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    [updated_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_bms_bay] FOREIGN KEY ([bay_id]) REFERENCES [service_bays] ([bay_id]) ON DELETE CASCADE,
    CONSTRAINT ck_bay_maintenance_schedules_status CHECK ([status] IN ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX idx_bms_bay ON dbo.bay_maintenance_schedules ([bay_id]);
CREATE INDEX idx_bms_bay_time ON dbo.bay_maintenance_schedules ([bay_id], [start_time], [end_time], [status]);

CREATE TABLE dbo.operating_settings (
    [setting_id] INT IDENTITY(1,1) PRIMARY KEY,
    [setting_key] NVARCHAR(50) NOT NULL UNIQUE,
    [setting_value] NVARCHAR(255) NOT NULL,
    [description] NVARCHAR(255) NULL,
    [updated_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP
);


CREATE TABLE dbo.holiday_schedules (
    [holiday_id] INT IDENTITY(1,1) PRIMARY KEY,
    [holiday_date] DATE NOT NULL UNIQUE,
    [holiday_name] NVARCHAR(100) NOT NULL,
    [is_closed] BIT NOT NULL DEFAULT 1,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP
);


CREATE TABLE dbo.bookings (
    [booking_id] INT IDENTITY(1,1) PRIMARY KEY,
    [booking_code] NVARCHAR(20) NOT NULL UNIQUE,
    [customer_id] INT NOT NULL,
    [vehicle_id] INT NOT NULL,
    [booking_time] DATETIME2(0) NOT NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'PENDING',
    [notes] NVARCHAR(MAX) NULL,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    [updated_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_bookings_customer] FOREIGN KEY ([customer_id]) REFERENCES [customers] ([customer_id]),
    CONSTRAINT [fk_bookings_vehicle] FOREIGN KEY ([vehicle_id]) REFERENCES [vehicles] ([vehicle_id]),
    CONSTRAINT ck_bookings_status CHECK ([status] IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX idx_bk_time_status ON dbo.bookings ([booking_time], [status]);

CREATE TABLE dbo.booking_services (
    [booking_service_id] INT IDENTITY(1,1) PRIMARY KEY,
    [booking_id] INT NOT NULL,
    [service_id] INT NOT NULL,
    [price] DECIMAL(12,2) NOT NULL,
    [notes] NVARCHAR(255) NULL,
    CONSTRAINT uk_bs_booking_service UNIQUE ([booking_id], [service_id]),
    CONSTRAINT [fk_bs_booking] FOREIGN KEY ([booking_id]) REFERENCES [bookings] ([booking_id]) ON DELETE CASCADE,
    CONSTRAINT [fk_bs_service] FOREIGN KEY ([service_id]) REFERENCES [services] ([service_id])
);


CREATE TABLE dbo.booking_history (
    [history_id] INT IDENTITY(1,1) PRIMARY KEY,
    [booking_id] INT NOT NULL,
    [previous_status] NVARCHAR(50) NULL,
    [new_status] NVARCHAR(50) NOT NULL,
    [changed_by] INT NULL,
    [change_time] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    [comment] NVARCHAR(MAX) NULL,
    CONSTRAINT [fk_bh_booking] FOREIGN KEY ([booking_id]) REFERENCES [bookings] ([booking_id]) ON DELETE CASCADE,
    CONSTRAINT [fk_bh_changed_by] FOREIGN KEY ([changed_by]) REFERENCES [users] ([user_id]) ON DELETE SET NULL
);


CREATE TABLE dbo.assignments (
    [assignment_id] INT IDENTITY(1,1) PRIMARY KEY,
    [booking_id] INT NOT NULL,
    [bay_id] INT NOT NULL,
    [technician_id] INT NOT NULL,
    [start_time] DATETIME2(0) NOT NULL,
    [estimated_end_time] DATETIME2(0) NOT NULL,
    [actual_end_time] DATETIME2(0) NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'ASSIGNED',
    CONSTRAINT [fk_as_booking] FOREIGN KEY ([booking_id]) REFERENCES [bookings] ([booking_id]),
    CONSTRAINT [fk_as_bay] FOREIGN KEY ([bay_id]) REFERENCES [service_bays] ([bay_id]),
    CONSTRAINT [fk_as_tech] FOREIGN KEY ([technician_id]) REFERENCES [staff] ([staff_id]),
    CONSTRAINT ck_assignments_status CHECK ([status] IN ('ASSIGNED', 'IN_PROGRESS', 'COMPLETED', 'REASSIGNED'))
);
CREATE INDEX idx_as_bay_time ON dbo.assignments ([bay_id], [start_time], [estimated_end_time], [status]);
CREATE INDEX idx_as_tech_time ON dbo.assignments ([technician_id], [start_time], [estimated_end_time], [status]);

CREATE TABLE dbo.job_cards (
    [job_id] INT IDENTITY(1,1) PRIMARY KEY,
    [booking_id] INT NOT NULL UNIQUE,
    [assignment_id] INT NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'CREATED',
    [start_time] DATETIME2(0) NULL,
    [completed_time] DATETIME2(0) NULL,
    [notes] NVARCHAR(MAX) NULL,
    CONSTRAINT [fk_job_booking] FOREIGN KEY ([booking_id]) REFERENCES [bookings] ([booking_id]),
    CONSTRAINT [fk_job_assignment] FOREIGN KEY ([assignment_id]) REFERENCES [assignments] ([assignment_id]),
    CONSTRAINT ck_job_cards_status CHECK ([status] IN ('CREATED', 'INSPECTING', 'IN_SERVICE', 'QC_PENDING', 'QC_PASSED', 'DONE'))
);
CREATE INDEX idx_jc_status ON dbo.job_cards ([status]);

CREATE TABLE dbo.vehicle_inspections (
    [inspection_id] INT IDENTITY(1,1) PRIMARY KEY,
    [job_id] INT NOT NULL,
    [inspector_id] INT NOT NULL,
    [odometer_km] INT NULL,
    [fuel_level] NVARCHAR(20) NULL,
    [exterior_condition] NVARCHAR(MAX) NULL,
    [belongings] NVARCHAR(MAX) NULL,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_vi_job] FOREIGN KEY ([job_id]) REFERENCES [job_cards] ([job_id]),
    CONSTRAINT [fk_vi_inspector] FOREIGN KEY ([inspector_id]) REFERENCES [staff] ([staff_id])
);


CREATE TABLE dbo.inspection_photos (
    [photo_id] INT IDENTITY(1,1) PRIMARY KEY,
    [inspection_id] INT NOT NULL,
    [photo_url] NVARCHAR(255) NOT NULL,
    [caption] NVARCHAR(255) NULL,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_photo_insp] FOREIGN KEY ([inspection_id]) REFERENCES [vehicle_inspections] ([inspection_id]) ON DELETE CASCADE
);


CREATE TABLE dbo.additional_service_requests (
    [request_id] INT IDENTITY(1,1) PRIMARY KEY,
    [job_id] INT NOT NULL,
    [service_id] INT NOT NULL,
    [reason] NVARCHAR(MAX) NOT NULL,
    [estimated_cost] DECIMAL(12,2) NOT NULL,
    [customer_approved] NVARCHAR(32) NOT NULL DEFAULT 'PENDING',
    [approval_time] DATETIME2(0) NULL,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_asr_job] FOREIGN KEY ([job_id]) REFERENCES [job_cards] ([job_id]),
    CONSTRAINT [fk_asr_service] FOREIGN KEY ([service_id]) REFERENCES [services] ([service_id]),
    CONSTRAINT ck_additional_service_requests_customer_approved CHECK ([customer_approved] IN ('PENDING', 'APPROVED', 'REJECTED'))
);


CREATE TABLE dbo.job_card_services (
    [job_service_id] INT IDENTITY(1,1) PRIMARY KEY,
    [job_id] INT NOT NULL,
    [service_id] INT NOT NULL,
    [booking_service_id] INT NULL,
    [additional_request_id] INT NULL,
    [final_price] DECIMAL(12,2) NOT NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'PENDING',
    [result] NVARCHAR(MAX) NULL,
    [completed_at] DATETIME2(0) NULL,
    CONSTRAINT [fk_jcs_job] FOREIGN KEY ([job_id]) REFERENCES [job_cards] ([job_id]),
    CONSTRAINT [fk_jcs_service] FOREIGN KEY ([service_id]) REFERENCES [services] ([service_id]),
    CONSTRAINT [fk_jcs_booking] FOREIGN KEY ([booking_service_id]) REFERENCES [booking_services] ([booking_service_id]),
    CONSTRAINT [fk_jcs_additional] FOREIGN KEY ([additional_request_id]) REFERENCES [additional_service_requests] ([request_id]),
    CONSTRAINT ck_job_card_services_status CHECK ([status] IN ('PENDING', 'IN_PROGRESS', 'COMPLETED'))
);
CREATE UNIQUE INDEX uq_job_booking_service ON dbo.job_card_services ([booking_service_id]) WHERE [booking_service_id] IS NOT NULL;
CREATE UNIQUE INDEX uq_job_additional_request ON dbo.job_card_services ([additional_request_id]) WHERE [additional_request_id] IS NOT NULL;

CREATE TABLE dbo.quality_checks (
    [qc_id] INT IDENTITY(1,1) PRIMARY KEY,
    [job_id] INT NOT NULL,
    [checker_id] INT NOT NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'PASSED',
    [checklist_result] NVARCHAR(MAX) NULL,
    [notes] NVARCHAR(MAX) NULL,
    [checked_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_qc_job] FOREIGN KEY ([job_id]) REFERENCES [job_cards] ([job_id]),
    CONSTRAINT [fk_qc_checker] FOREIGN KEY ([checker_id]) REFERENCES [staff] ([staff_id]),
    CONSTRAINT ck_quality_checks_status CHECK ([status] IN ('PASSED', 'FAILED', 'REWORK_REQUIRED'))
);


CREATE TABLE dbo.invoices (
    [invoice_id] INT IDENTITY(1,1) PRIMARY KEY,
    [booking_id] INT NOT NULL UNIQUE,
    [subtotal] DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    [discount_amount] DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    [tax_amount] DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    [total_amount] DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'UNPAID',
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_inv_booking] FOREIGN KEY ([booking_id]) REFERENCES [bookings] ([booking_id]),
    CONSTRAINT [chk_inv_amounts] CHECK ([subtotal] >= 0 AND [discount_amount] >= 0 AND [tax_amount] >= 0 AND [total_amount] >= 0),
    CONSTRAINT ck_invoices_status CHECK ([status] IN ('UNPAID', 'PARTIALLY_PAID', 'PAID', 'CANCELLED'))
);
CREATE INDEX idx_inv_status ON dbo.invoices ([status]);

CREATE TABLE dbo.invoice_items (
    [item_id] INT IDENTITY(1,1) PRIMARY KEY,
    [invoice_id] INT NOT NULL,
    [item_type] NVARCHAR(32) NOT NULL DEFAULT 'SERVICE',
    [item_name] NVARCHAR(150) NOT NULL,
    [quantity] INT NOT NULL DEFAULT 1,
    [unit_price] DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    [total_price] DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_ii_invoice] FOREIGN KEY ([invoice_id]) REFERENCES [invoices] ([invoice_id]) ON DELETE CASCADE,
    CONSTRAINT ck_invoice_items_item_type CHECK ([item_type] IN ('SERVICE', 'ADDITIONAL_SERVICE', 'PART', 'OTHER'))
);
CREATE INDEX idx_ii_invoice ON dbo.invoice_items ([invoice_id]);

CREATE TABLE dbo.payments (
    [payment_id] INT IDENTITY(1,1) PRIMARY KEY,
    [invoice_id] INT NOT NULL,
    [payment_method] NVARCHAR(32) NOT NULL,
    [amount] DECIMAL(12,2) NOT NULL,
    [transaction_reference] NVARCHAR(100) NULL,
    [paid_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_pay_invoice] FOREIGN KEY ([invoice_id]) REFERENCES [invoices] ([invoice_id]),
    CONSTRAINT [chk_pay_amount] CHECK ([amount] > 0),
    CONSTRAINT ck_payments_payment_method CHECK ([payment_method] IN ('CASH', 'CREDIT_CARD', 'BANK_TRANSFER', 'E_WALLET'))
);
CREATE UNIQUE INDEX uk_pay_tx_ref ON dbo.payments ([transaction_reference]) WHERE [transaction_reference] IS NOT NULL;
CREATE INDEX idx_pay_inv_method ON dbo.payments ([invoice_id], [payment_method]);

CREATE TABLE dbo.reviews (
    [review_id] INT IDENTITY(1,1) PRIMARY KEY,
    [booking_id] INT NOT NULL UNIQUE,
    [customer_id] INT NOT NULL,
    [rating] TINYINT NOT NULL CHECK ([rating] BETWEEN 1 AND 5),
    [comment] NVARCHAR(MAX) NULL,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_rev_booking] FOREIGN KEY ([booking_id]) REFERENCES [bookings] ([booking_id]),
    CONSTRAINT [fk_rev_customer] FOREIGN KEY ([customer_id]) REFERENCES [customers] ([customer_id])
);


CREATE TABLE dbo.notifications (
    [notification_id] INT IDENTITY(1,1) PRIMARY KEY,
    [user_id] INT NOT NULL,
    [title] NVARCHAR(150) NOT NULL,
    [message] NVARCHAR(MAX) NOT NULL,
    [is_read] BIT NOT NULL DEFAULT 0,
    [created_at] DATETIME2(0) DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_notif_user] FOREIGN KEY ([user_id]) REFERENCES [users] ([user_id]) ON DELETE CASCADE
);
CREATE INDEX idx_notif_user_read ON dbo.notifications ([user_id], [is_read], [created_at] DESC);

CREATE TABLE dbo.audit_logs (
    [audit_id] BIGINT IDENTITY(1,1) PRIMARY KEY,
    [actor_user_id] INT NULL,
    [actor_username] NVARCHAR(50) NULL,
    [actor_role] NVARCHAR(30) NOT NULL DEFAULT 'ANONYMOUS',
    [module_name] NVARCHAR(50) NOT NULL,
    [action_name] NVARCHAR(80) NOT NULL,
    [entity_type] NVARCHAR(60) NULL,
    [entity_id] NVARCHAR(64) NULL,
    [target_summary] NVARCHAR(255) NULL,
    [old_value] NVARCHAR(MAX) NULL,
    [new_value] NVARCHAR(MAX) NULL,
    [status] NVARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    [error_message] NVARCHAR(500) NULL,
    [ip_address] NVARCHAR(64) NULL,
    [user_agent] NVARCHAR(255) NULL,
    [created_at] DATETIME2(0) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT [fk_al_actor_user] FOREIGN KEY ([actor_user_id]) REFERENCES [users] ([user_id]) ON DELETE SET NULL,
    CONSTRAINT ck_audit_logs_status CHECK ([status] IN ('SUCCESS', 'FAILED'))
);
CREATE INDEX idx_al_created ON dbo.audit_logs ([created_at] DESC);
CREATE INDEX idx_al_actor_user ON dbo.audit_logs ([actor_user_id], [created_at] DESC);
CREATE INDEX idx_al_actor_username ON dbo.audit_logs ([actor_username], [created_at] DESC);
CREATE INDEX idx_al_role_module ON dbo.audit_logs ([actor_role], [module_name], [created_at] DESC);
CREATE INDEX idx_al_action_status ON dbo.audit_logs ([action_name], [status], [created_at] DESC);
CREATE INDEX idx_al_entity ON dbo.audit_logs ([entity_type], [entity_id]);
COMMIT;
GO

CREATE OR ALTER TRIGGER dbo.tr_users_updated_at ON dbo.users
AFTER UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF NOT UPDATE(updated_at)
        UPDATE t SET updated_at = CURRENT_TIMESTAMP
        FROM dbo.users t JOIN inserted i ON i.[user_id] = t.[user_id];
END;
GO

CREATE OR ALTER TRIGGER dbo.tr_customers_updated_at ON dbo.customers
AFTER UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF NOT UPDATE(updated_at)
        UPDATE t SET updated_at = CURRENT_TIMESTAMP
        FROM dbo.customers t JOIN inserted i ON i.[customer_id] = t.[customer_id];
END;
GO

CREATE OR ALTER TRIGGER dbo.tr_employees_updated_at ON dbo.employees
AFTER UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF NOT UPDATE(updated_at)
        UPDATE t SET updated_at = CURRENT_TIMESTAMP
        FROM dbo.employees t JOIN inserted i ON i.[employee_id] = t.[employee_id];
END;
GO

CREATE OR ALTER TRIGGER dbo.tr_bay_maintenance_schedules_updated_at ON dbo.bay_maintenance_schedules
AFTER UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF NOT UPDATE(updated_at)
        UPDATE t SET updated_at = CURRENT_TIMESTAMP
        FROM dbo.bay_maintenance_schedules t JOIN inserted i ON i.[maintenance_id] = t.[maintenance_id];
END;
GO

CREATE OR ALTER TRIGGER dbo.tr_operating_settings_updated_at ON dbo.operating_settings
AFTER UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF NOT UPDATE(updated_at)
        UPDATE t SET updated_at = CURRENT_TIMESTAMP
        FROM dbo.operating_settings t JOIN inserted i ON i.[setting_id] = t.[setting_id];
END;
GO

CREATE OR ALTER TRIGGER dbo.tr_bookings_updated_at ON dbo.bookings
AFTER UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF NOT UPDATE(updated_at)
        UPDATE t SET updated_at = CURRENT_TIMESTAMP
        FROM dbo.bookings t JOIN inserted i ON i.[booking_id] = t.[booking_id];
END;
GO

-- SQL Server rejects the two referential paths from users to staff through employees.
CREATE OR ALTER TRIGGER dbo.tr_employees_clear_staff ON dbo.employees
INSTEAD OF DELETE AS
BEGIN
    SET NOCOUNT ON;
    UPDATE s SET employee_id = NULL FROM dbo.staff s JOIN deleted d ON d.employee_id = s.employee_id;
    DELETE e FROM dbo.employees e JOIN deleted d ON d.employee_id = e.employee_id;
END;
GO
