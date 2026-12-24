package core

import (
	"errors"
	"os"
	"path/filepath"
	"strings"
	"sync"

	"github.com/rs/zerolog"

	"github.com/domino14/macondo/board"
	"github.com/domino14/macondo/config"
	"github.com/domino14/macondo/game"
	pb "github.com/domino14/macondo/gen/api/proto/macondo"
	"github.com/domino14/word-golib/tilemapping"

	"lexico/engine/internal/vault"
)

const Lexicon = "FILE2017"

const distribution = "spanish"

var ErrNotInitialized = errors.New("motor sin inicializar: llama a Init primero")

var (
	initMu   sync.Mutex
	cfg      *config.Config
	rules    *game.GameRules
	savesDir string
)

func Init(dataDir, saves string) error {
	initMu.Lock()
	defer initMu.Unlock()
	if rules != nil {
		return nil
	}
	zerolog.SetGlobalLevel(zerolog.ErrorLevel)
	return setUp(dataDir, saves)
}

func Ready() error {
	if rules == nil {
		return ErrNotInitialized
	}
	return nil
}

func NewGame(first, second string) (*game.Game, error) {
	if err := Ready(); err != nil {
		return nil, err
	}
	return game.NewGame(rules, players(first, second))
}

func NewGameFromBoard(rows [][]tilemapping.MachineLetter, rack string) (*game.Game, error) {
	if err := Ready(); err != nil {
		return nil, err
	}
	g, err := game.NewFromSnapshot(rules, players("tu", "rival"), []string{rack, ""}, []int{0, 0}, rows)
	if err != nil {
		return nil, err
	}
	g.RecalculateBoard()
	return g, nil
}

func RenamePlayers(g *game.Game, first, second string) error {
	p := players(first, second)
	if err := g.RenamePlayer(0, p[0]); err != nil {
		return err
	}
	return g.RenamePlayer(1, p[1])
}

func setUp(dataDir, saves string) error {
	if err := vault.Open(filepath.Join(dataDir, "lexica", "gaddag", Lexicon+".kwg")); err != nil {
		return err
	}
	c := newConfig(dataDir)
	r, err := newRules(c)
	if err != nil {
		return err
	}
	if err := os.MkdirAll(saves, 0o755); err != nil {
		return err
	}
	cfg, rules, savesDir = c, r, saves
	return nil
}

func newConfig(dataDir string) *config.Config {
	c := config.DefaultConfig()
	c.Set(config.ConfigDataPath, dataDir)
	c.Set(config.ConfigDefaultLexicon, Lexicon)
	c.Set(config.ConfigDefaultLetterDistribution, distribution)
	return c
}

func newRules(c *config.Config) (*game.GameRules, error) {
	return game.NewBasicGameRules(c, Lexicon, board.CrosswordGameLayout, distribution,
		game.CrossScoreAndSet, game.VarClassic)
}

func players(first, second string) []*pb.PlayerInfo {
	return []*pb.PlayerInfo{player(first, ""), player(second, nickname(first))}
}

func player(name, taken string) *pb.PlayerInfo {
	nick := nickname(name)
	if nick == taken {
		nick += "2"
	}
	return &pb.PlayerInfo{Nickname: nick, RealName: name}
}

func nickname(name string) string {
	nick := strings.Map(keepNickRune, withoutAccents.Replace(strings.ToLower(name)))
	if nick == "" {
		return "jugador"
	}
	return nick
}

func keepNickRune(r rune) rune {
	if r >= 'a' && r <= 'z' || r >= '0' && r <= '9' {
		return r
	}
	return -1
}

var withoutAccents = strings.NewReplacer("á", "a", "é", "e", "í", "i", "ó", "o", "ú", "u", "ü", "u", "ñ", "n")
