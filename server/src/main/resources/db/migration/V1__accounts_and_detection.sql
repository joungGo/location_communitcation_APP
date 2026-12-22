create table users (
    id uuid primary key,
    kakao_user_id bigint not null unique,
    status text not null check (status in ('ONBOARDING', 'ACTIVE', 'SUSPENDED', 'WITHDRAWN')),
    onboarding_step text not null check (onboarding_step in ('IDENTITY', 'TERMS', 'PROFILE', 'DONE')),
    created_at timestamptz not null
);

-- 토큰 원문은 저장하지 않고 SHA-256 해시만 둔다.
create table refresh_tokens (
    token_hash bytea primary key,
    user_id uuid not null references users (id) on delete cascade,
    created_at timestamptz not null,
    expires_at timestamptz not null,
    revoked_at timestamptz
);
create index refresh_tokens_user on refresh_tokens (user_id);

-- 진행 중인 본인인증. 끝나면 지운다.
create table identity_verification_requests (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    created_at timestamptz not null
);

create table identity_verifications (
    user_id uuid primary key references users (id) on delete cascade,
    provider text not null,
    ci_hash bytea not null constraint identity_verifications_ci_unique unique,
    real_name_encrypted bytea not null,
    birth_date date not null,
    gender text not null check (gender in ('FEMALE', 'MALE')),
    verified_at timestamptz not null
);

create table terms_agreements (
    user_id uuid not null references users (id) on delete cascade,
    terms_type text not null check (terms_type in ('SERVICE', 'PRIVACY', 'LOCATION')),
    version text not null,
    agreed_at timestamptz not null,
    primary key (user_id, terms_type, version)
);

create table profiles (
    user_id uuid primary key references users (id) on delete cascade,
    nickname text not null,
    gender text not null check (gender in ('FEMALE', 'MALE')),
    mbti text,
    updated_at timestamptz not null
);

-- 누가 언제 감지를 켰는지만 남긴다. 누구와 가까이 있었는지는 여기 적지 않는다.
create table detection_sessions (
    id uuid primary key,
    user_id uuid not null references users (id) on delete cascade,
    started_at timestamptz not null,
    ended_at timestamptz,
    end_reason text check (end_reason in ('USER', 'TIME_LIMIT', 'LOST', 'SUSPENDED', 'REPLACED')),
    check ((ended_at is null) = (end_reason is null))
);
create unique index detection_sessions_one_open on detection_sessions (user_id) where ended_at is null;
