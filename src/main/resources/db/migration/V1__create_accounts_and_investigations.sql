-- Every business table carries tenant_id; every query filters on it.

create table customer_account (
    id              bigserial    primary key,
    tenant_id       varchar(50)  not null,
    account_number  varchar(30)  not null,
    customer_name   varchar(120) not null,
    phone_number    varchar(20)  not null,
    product         varchar(80)  not null,
    status          varchar(20)  not null,
    created_at      timestamptz  not null default now(),
    constraint uq_account_tenant_number unique (tenant_id, account_number),
    constraint ck_account_status check (status in ('ACTIVE', 'SUSPENDED', 'CLOSED'))
);

create table payment_investigation (
    id                  uuid         primary key,
    tenant_id           varchar(50)  not null,
    account_id          bigint       not null references customer_account (id),
    payment_reference   varchar(50)  not null,
    outcome             varchar(40)  not null,
    token_available     boolean      not null,
    case_eligible       boolean      not null,
    eligible_case_type  varchar(30),
    created_at          timestamptz  not null default now(),
    constraint ck_investigation_outcome check (outcome in (
        'APPLIED_TOKEN_AVAILABLE', 'APPLIED_TOKEN_MISSING', 'PENDING',
        'REVERSED', 'NOT_FOUND', 'PROVIDER_UNAVAILABLE')),
    constraint ck_investigation_case_type check (eligible_case_type in ('PAYMENT_REVIEW', 'MISSING_PAYMENT')),
    -- a case type is recorded exactly when a case is allowed
    constraint ck_investigation_eligibility check (
        (case_eligible and eligible_case_type is not null)
        or (not case_eligible and eligible_case_type is null))
);

create index idx_investigation_tenant_created on payment_investigation (tenant_id, created_at desc);
