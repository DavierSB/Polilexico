package classic

import "lexico/engine/internal/core"

type Replay struct {
	Log string `json:"log"`
	GCG string `json:"gcg"`
}

func (c *Game) PublicReplay() (*Replay, error) {
	c.mu.Lock()
	defer c.mu.Unlock()
	log, err := core.JSON(c.log.withoutIDs())
	if err != nil {
		return nil, err
	}
	gcg, err := core.GCG(c.g)
	return &Replay{Log: log, GCG: gcg}, err
}

func (l gameLog) withoutIDs() *gameLog {
	l.IDs = nil
	return &l
}
