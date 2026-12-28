package main

import (
	"bytes"
	"compress/gzip"
	"encoding/base64"
	"errors"
	"io"
	"log"
	"strings"
)

const (
	packedPrefix = "gz1:"
	packFrom     = 1024
)

var errPackedSave = errors.New("partida comprimida ilegible")

func packSave(text string) string {
	if len(text) < packFrom || strings.HasPrefix(text, packedPrefix) {
		return text
	}
	packed := packedPrefix + base64.StdEncoding.EncodeToString(gzipped(text))
	if back, err := unpackSave(packed); err != nil || back != text {
		log.Printf("comprimir partida: %v", err)
		return text
	}
	return packed
}

func gzipped(text string) []byte {
	var out bytes.Buffer
	w := gzip.NewWriter(&out)
	w.Write([]byte(text))
	w.Close()
	return out.Bytes()
}

func unpackSave(text string) (string, error) {
	packed, ok := strings.CutPrefix(text, packedPrefix)
	if !ok {
		return text, nil
	}
	raw, err := base64.StdEncoding.DecodeString(packed)
	if err != nil {
		return "", errors.Join(errPackedSave, err)
	}
	r, err := gzip.NewReader(bytes.NewReader(raw))
	if err != nil {
		return "", errors.Join(errPackedSave, err)
	}
	plain, err := io.ReadAll(r)
	if err != nil {
		return "", errors.Join(errPackedSave, err)
	}
	return string(plain), nil
}

func unpackAll(rows []adjourned) []adjourned {
	out := make([]adjourned, 0, len(rows))
	for _, a := range rows {
		save, err := unpackSave(a.Save)
		if err != nil {
			log.Printf("leer aplazada %s: %v", a.ID, err)
			continue
		}
		a.Save = save
		out = append(out, a)
	}
	return out
}
