package classic

import (
	"errors"
	"strings"

	"github.com/domino14/macondo/game"
	"github.com/domino14/macondo/move"
	"github.com/domino14/macondo/turnplayer"

	"lexico/engine/internal/core"
	"lexico/engine/internal/preendgame"
)

const reviewCandidates = 15

var (
	errNotYourTurn = errors.New("no es tu turno")
	errNotBotTurn  = errors.New("no es el turno del bot")
)

func (c *Game) Play(input string) (*Move, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if !c.playerToMove() {
		return nil, errNotYourTurn
	}
	if core.IsClaim(input) {
		return c.claim()
	}
	if err := c.checkFinalPass(input); err != nil {
		return nil, err
	}
	m, play, err := c.humanMove(input)
	if err != nil {
		return nil, err
	}
	return c.apply(m, play, c.candidates())
}

func (c *Game) PlayBot() (*Move, error) {
	choice, err := c.chooseBotMove()
	if err != nil {
		return nil, err
	}
	return c.applyBotMove(choice)
}

type botChoice struct {
	move       *move.Move
	candidates []core.Candidate
	turn       int
	endgame    *game.Game
	preEndgame *preendgame.Turn
}

func (c *Game) chooseBotMove() (*botChoice, error) {
	choice, err := c.prepareBotMove()
	if err == nil {
		choice.think()
	}
	return choice, err
}

func (c *Game) prepareBotMove() (*botChoice, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if !c.botToMove() {
		return nil, errNotBotTurn
	}
	candidates := c.candidates()
	m := new(move.Move)
	m.CopyFrom(c.bot.GenerateMoves(1)[0])
	return &botChoice{move: m, candidates: candidates, turn: len(c.moves),
		endgame: c.endgameSnapshot(), preEndgame: c.preEndgameTurn()}, nil
}

func (c *Game) applyBotMove(choice *botChoice) (*Move, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if !c.botToMove() || choice.turn != len(c.moves) {
		return nil, errNotBotTurn
	}
	return c.apply(choice.move, core.PlayOf(choice.move), choice.candidates)
}

func (c *Game) LoseOnTime() {
	c.mu.Lock()
	defer c.mu.Unlock()
	if c.over() {
		return
	}
	if c.local && c.botToMove() {
		c.rivalLostOnTime = true
	} else {
		c.lostOnTime = true
	}
	c.finish()
}

func (c *Game) humanMove(input string) (*move.Move, core.Play, error) {
	m, err := core.ParseInput(c.g, c.g.PlayerOnTurn(), input)
	if invalid, ok := core.AsInvalidWords(err); ok && (c.claims || c.invalidLosesTurn) {
		return c.acceptInvalid(input, invalid.Play)
	}
	if err != nil {
		return nil, core.Play{}, err
	}
	return m, core.PlayOf(m), nil
}

func (c *Game) acceptInvalid(input string, attempt core.Play) (*move.Move, core.Play, error) {
	if c.claims {
		return c.unchecked(input)
	}
	return c.loseTurn(attempt)
}

func (c *Game) unchecked(input string) (*move.Move, core.Play, error) {
	m, err := core.PlacementMove(c.g, c.g.PlayerOnTurn(), input)
	if err != nil {
		return nil, core.Play{}, err
	}
	return m, core.PlayOf(m), nil
}

func (c *Game) loseTurn(attempt core.Play) (*move.Move, core.Play, error) {
	tp := &turnplayer.BaseTurnPlayer{Game: c.g}
	m, err := tp.NewPassMove(c.g.PlayerOnTurn())
	return m, attempt, err
}

func (c *Game) apply(m *move.Move, play core.Play, candidates []core.Candidate) (*Move, error) {
	byHuman := c.humanToMove()
	record := c.newTurnRecord(m, play, candidates)
	c.g.SetMaxScorelessTurns(noScorelessEnd)
	if err := c.g.PlayMove(m, true, 0); err != nil {
		return nil, err
	}
	play = c.withWords(play)
	if err := c.settleFinalPass(); err != nil {
		return nil, err
	}
	c.dropOutBonus()
	c.log.Turns = append(c.log.Turns, record)
	played := c.newMove(play, byHuman)
	c.moves = append(c.moves, played)
	c.settleEnding()
	c.finishIfOver()
	return played, nil
}

func (c *Game) candidates() []core.Candidate {
	return core.Candidates(c.bot.GenerateMoves(reviewCandidates))
}

func (c *Game) withWords(p core.Play) core.Play {
	if p.Kind == core.KindPlay && len(p.Words) == 0 {
		p.Words, _ = core.LastWords(c.g)
	}
	return p
}

func (c *Game) newMove(p core.Play, byHuman bool) *Move {
	if c.local {
		p = hideExchange(p)
	}
	return moveOf(p, byHuman, c.points(true), c.points(false))
}

func moveOf(p core.Play, byHuman bool, humanTotal, botTotal int) *Move {
	if !byHuman {
		p = hideExchange(p)
	}
	return &Move{ByHuman: byHuman, Kind: p.Kind, Coords: p.Coords, Tiles: p.Tiles,
		TileCount: p.TileCount, Score: p.Score, HumanTotal: humanTotal, BotTotal: botTotal, Words: strings.Join(p.Words, " ")}
}

func hideExchange(p core.Play) core.Play {
	if p.Kind == core.KindExchange {
		p.Tiles = ""
	}
	return p
}
