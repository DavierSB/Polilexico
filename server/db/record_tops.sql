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
