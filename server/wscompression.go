package main

import (
	"net/http"
	"strings"

	"github.com/coder/websocket"
)

func acceptOptions(r *http.Request) *websocket.AcceptOptions {
	o := &websocket.AcceptOptions{InsecureSkipVerify: true}
	if inflatesWell(r.UserAgent()) {
		o.CompressionMode = websocket.CompressionNoContextTakeover
	}
	return o
}

func inflatesWell(agent string) bool {
	for _, apple := range []string{"iPhone", "iPad", "iPod", "CriOS"} {
		if strings.Contains(agent, apple) {
			return false
		}
	}
	return strings.HasPrefix(agent, "okhttp/4.") || strings.Contains(agent, "Chrome/")
}
