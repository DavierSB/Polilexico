package main

import (
	"context"
	"crypto/subtle"
	"net/http"
	"os"
)

func resetPassword(st store) http.HandlerFunc {
	return adminOnly(withAccount(false, func(w http.ResponseWriter, r *http.Request, a account) {
		if len(a.Password) < 6 {
			reply(w)(nil, errBadPassword)
			return
		}
		reply(w)(map[string]bool{"ok": true}, st.SetPassword(r.Context(), a))
	}))
}

func adminOnly(next http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		key := os.Getenv("LEXICO_ADMIN_KEY")
		if key == "" || subtle.ConstantTimeCompare([]byte(r.Header.Get("X-Admin-Key")), []byte(key)) != 1 {
			writeJSON(w, http.StatusForbidden, map[string]string{"error": "No autorizado."})
			return
		}
		next(w, r)
	}
}

func (s *memoryStore) SetPassword(_ context.Context, a account) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	u := s.users[s.byName[memoryKey(a)]]
	if u == nil {
		return errNoAccount
	}
	u.hash = hashOf(a.Password)
	return nil
}

func (s *supabaseStore) SetPassword(ctx context.Context, a account) error {
	p, err := s.profileByName(ctx, a)
	if err != nil || p == nil {
		return errorOr(err, errNoAccount)
	}
	body := map[string]string{"password": a.Password}
	return s.call(ctx, request{method: "PUT", path: "/auth/v1/admin/users/" + p.ID, body: body}, nil)
}
