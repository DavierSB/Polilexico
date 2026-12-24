package main

import "testing"

func TestDeletingNeedsThePassword(t *testing.T) {
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	if code := srv.post(t, "/account/delete", account{Name: "Ana", Country: "CU", Password: "otra123"}, nil); code != 400 {
		t.Fatalf("borró con contraseña mala: %d", code)
	}
	srv.logIn(t, "Ana", "CU")
}

func TestDeletedAccountIsGone(t *testing.T) {
	srv := newTestServer(t)
	srv.signUp(t, "Ana", "CU")
	if code := srv.post(t, "/account/delete", account{Name: "ana", Country: "CU", Password: "secreta"}, nil); code != 200 {
		t.Fatalf("no se borró: %d", code)
	}
	if code := srv.post(t, "/login", account{Name: "Ana", Country: "CU", Password: "secreta"}, nil); code != 400 {
		t.Fatalf("sigue entrando: %d", code)
	}
	srv.signUp(t, "Ana", "CU")
}

func TestDeletingConcedesTheCorrespondence(t *testing.T) {
	srv := newTestServer(t)
	mover, waiting := startedCorrespondence(t, srv)
	waiting.send(message{T: "park"})
	mover.send(message{T: "park"})
	waitRoomsClosed(t, srv)
	if code := srv.post(t, "/account/delete", account{Name: mover.name, Country: mover.country, Password: "secreta"}, nil); code != 200 {
		t.Fatalf("no se borró: %d", code)
	}
	waitStats(t, srv, waiting.name, waiting.country, "win")
}

func TestDeletingLeavesTheLiveGame(t *testing.T) {
	srv := newTestServer(t)
	mover, waiting := startedCorrespondence(t, srv)
	if code := srv.post(t, "/account/delete", account{Name: mover.name, Country: mover.country, Password: "secreta"}, nil); code != 200 {
		t.Fatalf("no se borró: %d", code)
	}
	waitStats(t, srv, waiting.name, waiting.country, "win")
}
