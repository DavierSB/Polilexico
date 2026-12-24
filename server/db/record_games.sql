create table if not exists public.record_games (
  game_id bigint primary key references public.games on delete cascade,
  data text not null,
  created_at timestamptz not null default now()
);
alter table public.record_games enable row level security;
grant all on public.record_games to service_role;
