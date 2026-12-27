create table ai_daily_usage (
    usage_day date primary key,
    moderation integer not null default 0,
    generation integer not null default 0,
    questions integer not null default 0
);
