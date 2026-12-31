create table public.profiles (
  id uuid primary key references auth.users on delete cascade,
  username text not null check (char_length(username) between 3 and 20),
  username_key text generated always as (lower(username)) stored,
  country char(2) not null check (country ~ '^[A-Z]{2}$'),
  created_at timestamptz not null default now(),
  unique (username_key, country)
);

create table public.games (
  id bigint generated always as identity primary key,
  mode text not null check (mode in ('classic', 'duplicate')),
  settings jsonb not null default '{}',
  started_at timestamptz,
  ended_at timestamptz not null default now()
);

create table public.game_players (
  game_id bigint not null references public.games on delete cascade,
  user_id uuid references public.profiles on delete set null,
  name text not null,
  score int not null,
  result text not null check (result in ('win', 'loss', 'draw')),
  place int not null,
  best_bingo int not null default 0,
  best_play int not null default 0,
  efficiency real,
  primary key (game_id, name)
);

create index game_players_user on public.game_players (user_id);

create table public.backups (
  user_id uuid primary key references public.profiles on delete cascade,
  data text not null,
  updated_at timestamptz not null default now()
);

create table public.photos (
  user_id uuid primary key references public.profiles on delete cascade,
  data text not null,
  updated_at timestamptz not null default now()
);

create view public.player_stats with (security_invoker = true) as
select
  p.user_id,
  g.mode,
  count(*)::int as games,
  (count(*) filter (where p.result = 'win'))::int as wins,
  (count(*) filter (where p.result = 'loss'))::int as losses,
  (count(*) filter (where p.result = 'draw'))::int as draws,
  max(p.best_bingo)::int as best_bingo,
  max(p.best_play)::int as best_play,
  avg(p.score)::float8 as avg_score,
  avg(p.efficiency)::float8 as avg_efficiency
from public.game_players p
join public.games g on g.id = p.game_id
where p.user_id is not null
group by p.user_id, g.mode;

alter table public.profiles enable row level security;
alter table public.games enable row level security;
alter table public.game_players enable row level security;
alter table public.backups enable row level security;
alter table public.photos enable row level security;

create policy "Perfiles públicos" on public.profiles for select using (true);
create policy "Partidas públicas" on public.games for select using (true);
create policy "Resultados públicos" on public.game_players for select using (true);

grant select on public.player_stats to anon, authenticated;
grant all on public.profiles, public.games, public.game_players, public.backups, public.photos, public.player_stats to service_role;
grant usage, select on all sequences in schema public to service_role;

create table public.adjourned_games (
  id text primary key,
  player_a uuid not null references public.profiles on delete cascade,
  player_b uuid not null references public.profiles on delete cascade,
  name_a text not null,
  name_b text not null,
  country_a char(2) not null,
  country_b char(2) not null,
  time_ms bigint not null default 0,
  overtime_ms bigint not null default 0,
  void boolean not null default false,
  untimed boolean not null default false,
  save text not null,
  created_at timestamptz not null default now()
);

create index adjourned_games_a on public.adjourned_games (player_a);
create index adjourned_games_b on public.adjourned_games (player_b);
alter table public.adjourned_games enable row level security;

alter table public.adjourned_games add column mode text not null default 'classic';
alter table public.adjourned_games add column responsible text not null default '';
alter table public.adjourned_games add column after_play boolean not null default false;
alter table public.adjourned_games add column outcome text not null default '';
alter table public.adjourned_games add column seen_a boolean not null default false;
alter table public.adjourned_games add column seen_b boolean not null default false;

alter table public.adjourned_games
  add column if not exists deadline_ms bigint not null default 0,
  add column if not exists turn_at text not null default '',
  add column if not exists strikes_a int not null default 0,
  add column if not exists strikes_b int not null default 0,
  add column if not exists score_a int not null default 0,
  add column if not exists score_b int not null default 0,
  add column if not exists a_to_move boolean not null default false,
  add column if not exists moves int not null default 0,
  add column if not exists reason text not null default '';

alter table public.profiles add column if not exists unranked boolean not null default false;

create table if not exists public.tournaments (
  id text primary key,
  data jsonb not null,
  ended boolean not null default false,
  updated_at timestamptz not null default now()
);
alter table public.tournaments enable row level security;
grant all on public.tournaments to service_role;

alter table public.adjourned_games
  add column if not exists tournament text not null default '',
  add column if not exists tour_name text not null default '',
  add column if not exists leg int not null default 0;

create or replace view public.player_ranking with (security_invoker = true) as
select pr.id as user_id, pr.username as name, pr.country,
  coalesce(sum(s.games), 0)::int as games, coalesce(sum(s.wins), 0)::int as wins,
  coalesce(sum(s.losses), 0)::int as losses, coalesce(sum(s.draws), 0)::int as draws
from public.profiles pr
left join public.player_stats s on s.user_id = pr.id
where not pr.unranked
group by pr.id, pr.username, pr.country;
grant select on public.player_ranking to service_role;

alter table public.game_players
  add column if not exists best_bingo_word text not null default '',
  add column if not exists best_plain int not null default 0,
  add column if not exists best_plain_word text not null default '';

create table if not exists public.record_games (
  game_id bigint primary key references public.games on delete cascade,
  data text not null,
  created_at timestamptz not null default now()
);
alter table public.record_games enable row level security;
grant all on public.record_games to service_role;

create index if not exists games_ended on public.games (ended_at);

create or replace function public.record_tops(starts timestamptz[])
returns table (period int, kind text, name text, country text, value int, word text, game_id bigint)
language sql stable security invoker set search_path = '' as $$
  with played as (
    select s.ord::int as period, p.user_id, p.game_id, p.result, p.score,
      p.best_bingo, p.best_bingo_word, p.best_plain, p.best_plain_word
    from unnest(starts) with ordinality as s(since, ord)
    join public.games g on g.ended_at >= s.since and g.mode = 'classic'
    join public.game_players p on p.game_id = g.id
    join public.profiles pr on pr.id = p.user_id
    where not pr.unranked
  ),
  marks as (
    select period, 'games' as kind, user_id, count(*)::int as value, '' as word, 0::bigint as game_id, max(game_id) as reached
    from played group by period, user_id
    union all
    select period, 'wins', user_id, count(*)::int, '', 0, max(game_id)
    from played where result = 'win' group by period, user_id
    union all
    select period, 'bingo', user_id, best_bingo, best_bingo_word, game_id, game_id from played
    union all
    select period, 'plain', user_id, best_plain, best_plain_word, game_id, game_id from played
    union all
    select period, 'score', user_id, score, '', game_id, game_id from played
  )
  select distinct on (m.period, m.kind) m.period, m.kind, pr.username, pr.country::text, m.value, m.word, m.game_id
  from marks m
  join public.profiles pr on pr.id = m.user_id
  where m.value > 0
  order by m.period, m.kind, m.value desc, m.reached asc
$$;

revoke execute on function public.record_tops(timestamptz[]) from public, anon, authenticated;
grant execute on function public.record_tops(timestamptz[]) to service_role;
