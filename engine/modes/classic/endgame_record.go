package classic

import (
	"encoding/json"
	"time"

	"lexico/engine/events"
	"lexico/engine/internal/core"
)

func CanRetryRecord(log string) bool {
	past, err := endgameLog(log)
	return err == nil && past != nil
}

func RetryRecord(log, gcg string, timeMs, overtimeMs int64, invalidLosesTurn bool, l events.Listener) (*Match, error) {
	c, err := gameFromRecord(log, gcg)
	if err != nil {
		return nil, err
	}
	return rememberStart(newMatch(c, timeMs, overtimeMs, invalidLosesTurn, l))
}

func endgameLog(text string) (*gameLog, error) {
	var past gameLog
	if err := json.Unmarshal([]byte(text), &past); err != nil {
		return nil, err
	}
	if past.Mode != ModeEndgame || past.StartTurn >= len(past.Turns) {
		return nil, errNoRetry
	}
	return &past, nil
}

func gameFromRecord(text, gcg string) (*Game, error) {
	past, err := endgameLog(text)
	if err != nil {
		return nil, err
	}
	g, plays, err := core.GameAtTurn(gcg, past.StartTurn)
	if err != nil {
		return nil, err
	}
	humanIdx := humanSeat(past, g.PlayerOnTurn())
	first, second := playerNames(humanIdx, past.HumanName, past.BotName)
	if err := core.RenamePlayers(g, first, second); err != nil {
		return nil, err
	}
	c, err := newGame(g, past.BotName, humanIdx, past.restarted())
	if err != nil {
		return nil, err
	}
	c.moves = pastMoves(plays, humanIdx)
	return c, nil
}

func humanSeat(past *gameLog, onTurn int) int {
	if past.Turns[past.StartTurn].PlayerName == past.HumanName {
		return onTurn
	}
	return 1 - onTurn
}

func (l *gameLog) restarted() *gameLog {
	return &gameLog{StartedAt: time.Now(), HumanName: l.HumanName, BotName: l.BotName, Mode: l.Mode,
		StartTurn: l.StartTurn, Local: l.Local, Turns: append([]turnRecord(nil), l.Turns[:l.StartTurn]...)}
}

func pastMoves(plays []core.PastPlay, humanIdx int) []*Move {
	totals := [2]int{}
	moves := make([]*Move, 0, len(plays))
	for _, p := range plays {
		totals[p.Player] = p.Total
		moves = append(moves, moveOf(p.Play, p.Player == humanIdx, totals[humanIdx], totals[1-humanIdx]))
	}
	return moves
}
