-- Fictional demo accounts (no real customer data). Repeatable migration, safe to re-run.
insert into customer_account (tenant_id, account_number, customer_name, phone_number, product, status) values
    ('tenant-ke', 'ACC-KE-1001', 'Amina Otieno',   '+254700000101', 'Solar Home System X850', 'ACTIVE'),
    ('tenant-ke', 'ACC-KE-1002', 'Brian Kamau',    '+254700000102', 'Solar Lantern S300',     'ACTIVE'),
    ('tenant-ug', 'ACC-UG-2001', 'Grace Nakato',   '+256700000201', 'Solar Home System X850', 'ACTIVE'),
    ('tenant-ug', 'ACC-UG-2002', 'Peter Ssemwogerere', '+256700000202', 'Solar TV Bundle',    'ACTIVE')
on conflict (tenant_id, account_number) do nothing;
