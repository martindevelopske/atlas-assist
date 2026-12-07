create table support_case (
    id                     uuid          primary key,
    tenant_id              varchar(50)   not null,
    investigation_id       uuid          not null references payment_investigation (id),
    account_id             bigint        not null references customer_account (id),
    -- snapshot of what was investigated, so the case reads the same even if the account changes later
    account_number         varchar(30)   not null,
    payment_reference      varchar(50)   not null,
    case_type              varchar(30)   not null,
    status                 varchar(20)   not null,
    notes                  varchar(1000) not null,
    idempotency_key        varchar(100)  not null,
    request_hash           varchar(64)   not null,
    notification_status    varchar(20)   not null,
    notification_attempts  integer       not null default 0,
    created_at             timestamptz   not null,
    updated_at             timestamptz   not null,
    -- a retried request (same key) can never create a second case, even under concurrency
    constraint uq_case_tenant_idempotency_key unique (tenant_id, idempotency_key),
    -- one case per investigation
    constraint uq_case_tenant_investigation unique (tenant_id, investigation_id),
    constraint ck_case_type check (case_type in ('PAYMENT_REVIEW', 'MISSING_PAYMENT')),
    constraint ck_case_status check (status in ('OPEN', 'IN_PROGRESS', 'RESOLVED')),
    constraint ck_case_notification_status check (notification_status in ('PENDING', 'SENT', 'FAILED')),
    constraint ck_case_notification_attempts check (notification_attempts >= 0)
);

create index idx_case_tenant_created on support_case (tenant_id, created_at desc);
create index idx_case_notification_retry on support_case (notification_status) where notification_status <> 'SENT';
