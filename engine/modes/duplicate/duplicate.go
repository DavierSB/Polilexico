package duplicate

import (
	"sync"
	"time"

	"github.com/domino14/macondo/ai/bot"
	"github.com/domino14/macondo/game"
	pb "github.com/domino14/macondo/gen/api/proto/macondo"
	"github.com/domino14/macondo/move"

	"lexico/engine/internal/core"
)

const (
	TurnSeconds        = 180
	CancelSeconds      = 10
	InvalidRackSeconds = 5
)

const masterIdx = 0

type Game struct {
	mu                            sync.Mutex
	g                             *game.Game
	master                        *bot.BotTurnPlayer
	turn                          int
	rack                          string
	boardBefore                   string
	plays                         []*move.Move
	masterTotal, humanTotal, hits int
	turns                         []*Turn
	log                           *gameLog
	ended                         bool
	invalidLosesTurn              bool
	revealAtEnd                   bool
	maxRounds                     int
	recordPath                    string
	noRecord                      bool
	feed                          *feed
	rounds                        []poliRound
}

func Start() (*Game, error) {
	g, err := core.NewGame("Máster", "Máster 2")
	if err != nil {
		return nil, err
	}
	g.StartGame()
	return newGame(g, &gameLog{StartedAt: time.Now()})
}

func (d *Game) SetInvalidPlayLosesTurn(on bool) {
	d.mu.Lock()
	defer d.mu.Unlock()
	d.invalidLosesTurn = on
}

func (d *Game) SetRevealAtEnd(on bool) {
	d.mu.Lock()
	defer d.mu.Unlock()
	d.revealAtEnd = on
}

func (d *Game) SetMaxRounds(rounds int) {
	d.mu.Lock()
	defer d.mu.Unlock()
	d.maxRounds = max(rounds, 0)
}

func (d *Game) InvalidPlayLosesTurn() bool {
	d.mu.Lock()
	defer d.mu.Unlock()
	return d.invalidLosesTurn
}

func (d *Game) RevealAtEnd() bool {
	d.mu.Lock()
	defer d.mu.Unlock()
	return d.revealAtEnd
}

func (d *Game) MaxRounds() int {
	d.mu.Lock()
	defer d.mu.Unlock()
	return d.maxRounds
}

func newGame(g *game.Game, log *gameLog) (*Game, error) {
	seatMaster(g)
	master, err := core.NewMasterBot(g)
	if err != nil {
		return nil, err
	}
	return &Game{g: g, master: master, log: log}, nil
}

func seatMaster(g *game.Game) {
	g.ThrowRacksInFor(1 - masterIdx)
	g.SetPlayerOnTurn(masterIdx)
	keepPlaying(g)
}

func keepPlaying(g *game.Game) {
	if g.Playing() == pb.PlayState_WAITING_FOR_FINAL_PASS {
		g.SetPlaying(pb.PlayState_PLAYING)
	}
}
