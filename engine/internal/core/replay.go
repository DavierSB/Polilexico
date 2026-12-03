package core

import (
	"errors"
	"strings"

	"google.golang.org/protobuf/proto"

	"github.com/domino14/macondo/game"
	"github.com/domino14/macondo/gcgio"
	pb "github.com/domino14/macondo/gen/api/proto/macondo"
)

var ErrNoTurn = errors.New("el registro no llega a ese turno")

type PastPlay struct {
	Player int
	Play   Play
	Total  int
}

func GameAtTurn(gcg string, turn int) (*game.Game, []PastPlay, error) {
	if err := Ready(); err != nil {
		return nil, nil, err
	}
	full, err := gcgio.ParseGCGFromReader(cfg, strings.NewReader(gcg))
	if err != nil {
		return nil, nil, err
	}
	if turn >= len(full.Events) {
		return nil, nil, ErrNoTurn
	}
	past, err := pastPlays(full, turn)
	if err != nil {
		return nil, nil, err
	}
	g, err := game.NewFromHistory(cutAt(full, turn), rules, turn)
	return g, past, err
}

func cutAt(full *pb.GameHistory, turn int) *pb.GameHistory {
	h := proto.Clone(full).(*pb.GameHistory)
	h.Events = h.Events[:turn]
	h.LastKnownRacks = racksFrom(full.Events[turn:])
	h.FinalScores = nil
	return h
}

func racksFrom(events []*pb.GameEvent) []string {
	racks := []string{"", ""}
	for _, e := range events {
		if racks[e.PlayerIndex] == "" && carriesRack(e) {
			racks[e.PlayerIndex] = e.Rack
		}
	}
	return racks
}

func carriesRack(e *pb.GameEvent) bool {
	switch e.Type {
	case pb.GameEvent_TILE_PLACEMENT_MOVE, pb.GameEvent_EXCHANGE, pb.GameEvent_PASS:
		return e.Rack != ""
	}
	return false
}

func pastPlays(full *pb.GameHistory, turn int) ([]PastPlay, error) {
	plays := make([]PastPlay, 0, turn)
	for i, e := range full.Events[:turn] {
		before, err := game.NewFromHistory(cutAt(full, i), rules, i)
		if err != nil {
			return nil, err
		}
		m, err := game.MoveFromEvent(e, before.Alphabet(), before.Board())
		if err != nil {
			return nil, err
		}
		plays = append(plays, PastPlay{Player: int(e.PlayerIndex), Play: PlayOf(m), Total: int(e.Cumulative)})
	}
	return plays, nil
}
