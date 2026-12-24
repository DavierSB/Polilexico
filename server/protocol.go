package main

const (
	protocolVersion = 8
	minProtocol     = 3
	tellProtocol    = 4
	claimProtocol   = 5
	recordProtocol  = 6
	finalProtocol   = 7
	multiProtocol   = 8
)

const (
	modeClassic   = "classic"
	modeDuplicate = "duplicate"
)

type message struct {
	T          string          `json:"t"`
	Version    int             `json:"version,omitempty"`
	Token      string          `json:"token,omitempty"`
	Name       string          `json:"name,omitempty"`
	Mode       string          `json:"mode,omitempty"`
	Code       string          `json:"code,omitempty"`
	TimeMs     int64           `json:"timeMs,omitempty"`
	OvertimeMs int64           `json:"overtimeMs,omitempty"`
	TurnMs     int64           `json:"turnMs,omitempty"`
	Rounds     int             `json:"rounds,omitempty"`
	Live       bool            `json:"live,omitempty"`
	Void       bool            `json:"void,omitempty"`
	Untimed    bool            `json:"untimed,omitempty"`
	DeadlineMs int64           `json:"deadlineMs,omitempty"`
	Input      string          `json:"input,omitempty"`
	Text       string          `json:"text,omitempty"`
	Reason     string          `json:"reason,omitempty"`
	Save       string          `json:"save,omitempty"`
	View       string          `json:"view,omitempty"`
	First      bool            `json:"first,omitempty"`
	Host       string          `json:"host,omitempty"`
	HostAway   bool            `json:"hostAway,omitempty"`
	Players    []string        `json:"players,omitempty"`
	Online     bool            `json:"online,omitempty"`
	Elsewhere  bool            `json:"elsewhere,omitempty"`
	Country    string          `json:"country,omitempty"`
	Seeks      []seek          `json:"seeks,omitempty"`
	Invites    []seek          `json:"invites,omitempty"`
	People     []person        `json:"people,omitempty"`
	Games      []liveGame      `json:"games,omitempty"`
	Watching   bool            `json:"watching,omitempty"`
	Watchers   int             `json:"watchers,omitempty"`
	Accept     bool            `json:"accept,omitempty"`
	AwayMs     int64           `json:"awayMs,omitempty"`
	FinalMs    int64           `json:"finalMs,omitempty"`
	Adjourned  []adjournedItem `json:"adjourned,omitempty"`
	LiveSeats  []liveSeat      `json:"liveSeats,omitempty"`
	Resume     bool            `json:"resume,omitempty"`
	Record     string          `json:"record,omitempty"`
	GCG        string          `json:"gcg,omitempty"`
	Kind       string          `json:"kind,omitempty"`
	Word       string          `json:"word,omitempty"`
	Points     int             `json:"points,omitempty"`
	Tiles      int             `json:"tiles,omitempty"`
	Scores     []int           `json:"scores,omitempty"`
	DueAt      int64           `json:"dueAt,omitempty"`
}

const involvedReason = "Termina la partida en la que estás involucrado primero."

func notice(kind, reason string) message {
	return message{T: kind, Reason: reason}
}
