package classic

import (
	"errors"

	"lexico/engine/events"
)

var errNoRetry = errors.New("esta partida no se puede reintentar")

func (m *Match) CanRetry() bool {
	m.mu.Lock()
	defer m.mu.Unlock()
	return m.start != ""
}

func (m *Match) Retry(l events.Listener) (*Match, error) {
	m.mu.Lock()
	start := m.start
	m.mu.Unlock()
	if start == "" {
		return nil, errNoRetry
	}
	return retryFrom(start, l)
}

func retryFrom(start string, l events.Listener) (*Match, error) {
	retried, err := LoadMatch(start, l)
	if err != nil {
		return nil, err
	}
	retried.start = start
	retried.Resume()
	return retried, nil
}

func rememberStart(m *Match) (*Match, error) {
	start, err := m.Save()
	if err != nil {
		return nil, err
	}
	m.mu.Lock()
	m.start = start
	m.mu.Unlock()
	return m, nil
}
