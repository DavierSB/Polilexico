alter table public.game_players
  add column if not exists best_bingo_word text not null default '',
  add column if not exists best_plain int not null default 0,
  add column if not exists best_plain_word text not null default '';

update public.game_players gp
set best_bingo_word = 'CABALLAJE'
from (
  select p.game_id, p.name
  from public.game_players p
  join public.games g on g.id = p.game_id
  join public.profiles pr on pr.id = p.user_id
  where g.mode = 'classic' and not pr.unranked
  order by p.best_bingo desc, p.game_id asc
  limit 1
) top
where gp.game_id = top.game_id and gp.name = top.name;

select p.name, p.best_bingo, p.best_bingo_word
from public.game_players p
join public.games g on g.id = p.game_id
join public.profiles pr on pr.id = p.user_id
where g.mode = 'classic' and not pr.unranked
order by p.best_bingo desc, p.game_id asc
limit 1;
